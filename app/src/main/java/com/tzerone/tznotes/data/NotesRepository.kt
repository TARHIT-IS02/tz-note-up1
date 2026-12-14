package com.tzerone.tznotes.data

import com.google.firebase.auth.FirebaseUser
import com.tzerone.tznotes.data.local.LocalStorage
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.HistorySnapshot
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.NoteLabel
import com.tzerone.tznotes.data.model.SavedAccount
import com.tzerone.tznotes.data.model.SortMode
import com.tzerone.tznotes.data.remote.FirebaseNotesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet

/**
 * Single source of truth coordinating per-uid local cache + Firebase Firestore real-time sync
 * under `users/{uid}/notes/{noteId}` with multi-account offline support.
 */
class NotesRepository(
    private val localStorage: LocalStorage,
    private val firebase: FirebaseNotesRepository
) {
    private val _savedAccounts = MutableStateFlow(localStorage.loadSavedAccounts())
    val savedAccounts: StateFlow<List<SavedAccount>> = _savedAccounts.asStateFlow()

    private val initialUid: String = run {
        val storedActive = localStorage.loadActiveAccountUid()
        val firebaseUid = firebase.currentUserId
        when {
            !storedActive.isNullOrBlank() && _savedAccounts.value.any { it.uid == storedActive } -> storedActive
            !firebaseUid.isNullOrBlank() -> firebaseUid
            else -> ""
        }
    }

    private val _notes = MutableStateFlow(
        if (initialUid.isNotBlank()) localStorage.loadCachedNotes(initialUid) else emptyList()
    )
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _notesReady = MutableStateFlow(true)
    val notesReady: StateFlow<Boolean> = _notesReady.asStateFlow()

    private val _currentUid = MutableStateFlow(initialUid)
    val currentUid: StateFlow<String> = _currentUid.asStateFlow()

    private val sessionLock = Any()
    @Volatile private var activeUid: String? = initialUid.ifBlank { null }
    @Volatile private var hasSyncedRemote = false
    private val pendingMigrationLock = Any()
    private val pendingMigrationIds = LinkedHashSet<String>()

    fun getActiveSavedAccount(): SavedAccount? {
        val uid = activeUid ?: return null
        return _savedAccounts.value.firstOrNull { it.uid == uid }
    }

    fun getFirebaseUserId(): String? = firebase.currentUserId

    fun getCachedNoteCount(uid: String): Int =
        if (uid == activeUid) _notes.value.count { !it.trashed }
        else localStorage.getCachedNoteCount(uid)

    fun startSync(
        onUserAuthenticated: (FirebaseUser) -> Unit,
        onOfflineAccountRestored: (SavedAccount) -> Unit,
        onUserSignedOut: () -> Unit,
        onErrorToast: (String) -> Unit
    ) {
        val storedActiveUid = localStorage.loadActiveAccountUid()
        if (!storedActiveUid.isNullOrBlank()) {
            val saved = _savedAccounts.value.firstOrNull { it.uid == storedActiveUid }
            if (saved != null && firebase.currentUserId != storedActiveUid) {
                switchActiveAccount(saved.uid)
                onOfflineAccountRestored(saved)
            }
        }

        firebase.start(
            onUserAuthenticated = { user ->
                recordFirebaseUser(user)
                val preferredUid = localStorage.loadActiveAccountUid()
                val switchedOfflineToOther = !preferredUid.isNullOrBlank() &&
                    preferredUid != user.uid &&
                    _savedAccounts.value.any { it.uid == preferredUid }
                if (!switchedOfflineToOther) {
                    localStorage.saveActiveAccountUid(user.uid)
                    switchActiveAccount(user.uid)
                    onUserAuthenticated(user)
                }
            },
            onUserSignedOut = {
                val preferredUid = localStorage.loadActiveAccountUid()
                val saved = preferredUid?.let { uid -> _savedAccounts.value.firstOrNull { it.uid == uid } }
                if (saved != null) {
                    switchActiveAccount(saved.uid)
                    onOfflineAccountRestored(saved)
                } else {
                    clearSessionState()
                    onUserSignedOut()
                }
            },
            onNotesChanged = { snapshotUid, remoteNotes ->
                val merged: List<Note>? = synchronized(sessionLock) {
                    if (snapshotUid != activeUid || snapshotUid != firebase.currentUserId) return@synchronized null
                    hasSyncedRemote = true
                    val next = mergeRemoteAndPending(remoteNotes)
                    _notes.value = next
                    _notesReady.value = true
                    next
                }
                if (merged != null) {
                    localStorage.saveCachedNotes(snapshotUid, merged)
                }
            },
            onError = { msg ->
                _notesReady.value = true
                if (!hasSyncedRemote && msg != "Offline local mode active") {
                    onErrorToast(msg)
                }
            }
        )
        _notesReady.value = true
    }

    fun recordFirebaseUser(user: FirebaseUser) {
        val acc = SavedAccount(
            uid = user.uid,
            displayName = user.displayName.orEmpty(),
            email = user.email.orEmpty(),
            photoUrl = user.photoUrl?.toString().orEmpty(),
            lastActiveAt = System.currentTimeMillis()
        )
        _savedAccounts.value = localStorage.upsertSavedAccount(acc)
    }

    fun switchToAccount(account: SavedAccount, forceRemoteRefresh: Boolean = false) {
        val updated = account.copy(lastActiveAt = System.currentTimeMillis())
        _savedAccounts.value = localStorage.upsertSavedAccount(updated)
        localStorage.saveActiveAccountUid(account.uid)
        switchActiveAccount(account.uid)
        if (firebase.currentUserId == account.uid) {
            firebase.retryIfNeeded(forceResubscribe = forceRemoteRefresh)
        }
    }

    fun removeSavedAccount(uid: String) {
        _savedAccounts.value = localStorage.removeSavedAccount(uid)
    }

    private fun switchActiveAccount(uid: String) {
        if (uid.isBlank()) return
        synchronized(sessionLock) {
            val uidChanged = activeUid != uid
            if (uidChanged) {
                synchronized(pendingMigrationLock) {
                    pendingMigrationIds.clear()
                }
                hasSyncedRemote = false
                activeUid = uid
                _currentUid.value = uid
                _notes.value = localStorage.loadCachedNotes(uid)
            }
        }
        migrateLegacyLocalNotesOnce(uid)
    }

    private fun clearSessionState() {
        synchronized(sessionLock) {
            synchronized(pendingMigrationLock) {
                pendingMigrationIds.clear()
            }
            hasSyncedRemote = false
            activeUid = null
            _currentUid.value = ""
            _notes.value = emptyList()
        }
    }

    fun onNetworkAvailable() {
        val uid = activeUid
        if (uid != null && uid == firebase.currentUserId) {
            firebase.retryIfNeeded()
        }
    }

    fun syncNow() {
        val uid = activeUid
        uid?.let { migrateLegacyLocalNotesOnce(it) }
        if (uid != null && uid == firebase.currentUserId) {
            firebase.retryIfNeeded()
        }
    }

    private fun migrateLegacyLocalNotesOnce(targetUid: String) {
        if (targetUid.isBlank() || localStorage.hasCompletedLegacyMigration()) return
        val legacyNotes = localStorage.loadLegacyLocalNotes()
            .filter { it.id.isNotBlank() }
        localStorage.markLegacyMigrationCompleted(targetUid)
        if (legacyNotes.isEmpty()) return

        val migratedList = legacyNotes.map { note ->
            val ts = if (note.updatedAt > 0L) note.updatedAt else System.currentTimeMillis()
            note.copy(
                uid = targetUid,
                updatedAt = ts,
                createdAt = if (note.createdAt > 0L) note.createdAt else ts
            )
        }

        val mergedSnapshot = _notes.updateAndGet { current ->
            val byId = LinkedHashMap<String, Note>(current.size + migratedList.size)
            for (n in current) {
                byId[n.id] = n
            }
            for (migrated in migratedList) {
                val existing = byId[migrated.id]
                if (existing == null || migrated.updatedAt > existing.updatedAt) {
                    byId[migrated.id] = migrated
                }
            }
            byId.values.toList()
        }

        localStorage.saveCachedNotesSync(targetUid, mergedSnapshot)

        if (targetUid == firebase.currentUserId) {
            synchronized(pendingMigrationLock) {
                for (note in migratedList) {
                    pendingMigrationIds.add(note.id)
                }
            }
            for (note in migratedList) {
                firebase.createNote(targetUid, note)
            }
        }
    }

    private fun mergeRemoteAndPending(remoteNotes: List<Note>): List<Note> {
        val remoteById = HashMap<String, Note>(remoteNotes.size)
        for (n in remoteNotes) remoteById[n.id] = n

        val pendingKeep = mutableListOf<Note>()
        val resolvedById = LinkedHashMap<String, Note>(remoteNotes.size)
        for (n in remoteNotes) {
            resolvedById[n.id] = n
        }

        synchronized(pendingMigrationLock) {
            if (pendingMigrationIds.isEmpty()) return remoteNotes
            val localById = _notes.value.associateBy { it.id }
            val iter = pendingMigrationIds.iterator()
            while (iter.hasNext()) {
                val id = iter.next()
                val remote = remoteById[id]
                val local = localById[id]
                if (remote != null) {
                    if (local != null && local.updatedAt > remote.updatedAt) {
                        resolvedById[id] = local
                    } else {
                        iter.remove()
                    }
                } else if (local != null) {
                    pendingKeep.add(local)
                } else {
                    iter.remove()
                }
            }
        }

        return if (pendingKeep.isEmpty()) {
            resolvedById.values.toList()
        } else {
            resolvedById.values.toList() + pendingKeep
        }
    }

    fun stopSync() {
        firebase.stop()
    }

    fun prepareForAccountSwitchOrSignOut() {
        localStorage.saveActiveAccountUid(null)
        clearSessionState()
        firebase.signOut()
    }

    fun createNote(note: Note) {
        val uid = activeUid ?: firebase.currentUserId ?: return
        val now = System.currentTimeMillis()
        val withUid = note.copy(
            uid = uid,
            createdAt = if (note.createdAt > 0L) note.createdAt else now,
            updatedAt = if (note.updatedAt > 0L) note.updatedAt else now
        )
        val savedSnapshot = _notes.updateAndGet { current ->
            current.filterNot { it.id == withUid.id } + withUid
        }
        localStorage.saveCachedNotes(uid, savedSnapshot)
        if (uid == firebase.currentUserId) {
            firebase.createNote(uid, withUid)
        }
    }

    fun patchNote(id: String, transform: (Note) -> Note, firestorePatch: Map<String, Any?>) {
        val uid = activeUid ?: firebase.currentUserId ?: return
        val savedSnapshot = _notes.updateAndGet { current ->
            current.map { if (it.id == id) transform(it).copy(uid = uid) else it }
        }
        localStorage.saveCachedNotes(uid, savedSnapshot)
        if (uid == firebase.currentUserId) {
            firebase.patchNote(uid, id, firestorePatch)
        }
    }

    fun batchPatch(ids: List<String>, transform: (Note) -> Note, firestorePatch: Map<String, Any?>) {
        val uid = activeUid ?: firebase.currentUserId ?: return
        if (ids.isEmpty()) return
        val idSet = ids.toSet()
        val savedSnapshot = _notes.updateAndGet { current ->
            current.map { if (it.id in idSet) transform(it).copy(uid = uid) else it }
        }
        localStorage.saveCachedNotes(uid, savedSnapshot)
        if (uid == firebase.currentUserId) {
            firebase.batchPatch(uid, ids, firestorePatch)
        }
    }

    fun batchDelete(ids: List<String>) {
        val uid = activeUid ?: firebase.currentUserId ?: return
        if (ids.isEmpty()) return
        val idSet = ids.toSet()
        synchronized(pendingMigrationLock) {
            pendingMigrationIds.removeAll(idSet)
        }
        val savedSnapshot = _notes.updateAndGet { current ->
            current.filterNot { it.id in idSet }
        }
        localStorage.saveCachedNotes(uid, savedSnapshot)
        if (uid == firebase.currentUserId) {
            firebase.batchDelete(uid, ids)
        }
    }

    fun setNoteLabel(id: String, label: NoteLabel?) {
        val now = System.currentTimeMillis()
        patchNote(
            id = id,
            transform = { it.copy(label = label, updatedAt = now) },
            firestorePatch = mapOf(
                "label" to FirebaseNotesRepository.labelToFirestoreMap(label),
                "updatedAt" to now
            )
        )
    }

    fun loadSettings(): AppSettings = localStorage.loadSettings()
    fun saveSettings(settings: AppSettings) = localStorage.saveSettings(settings)

    fun loadSortMode(): SortMode = localStorage.loadSortMode()
    fun saveSortMode(mode: SortMode) = localStorage.saveSortMode(mode)

    fun getNoteHistory(noteId: String): List<HistorySnapshot> {
        val uid = activeUid ?: firebase.currentUserId ?: return emptyList()
        return localStorage.getNoteHistory(uid, noteId)
    }

    fun saveRecoverySnapshot(noteId: String, snap: HistorySnapshot) {
        val uid = activeUid ?: firebase.currentUserId ?: return
        localStorage.saveRecoverySnapshot(uid, noteId, snap)
    }
}

