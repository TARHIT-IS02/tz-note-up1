package com.tzerone.tznotes.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.NoteLabel

/**
 * Firebase Auth (Google Sign-In) + Firestore client configured via app/google-services.json.
 * Notes are stored under `users/{uid}/notes/{noteId}` with persistent offline cache enabled.
 */
class FirebaseNotesRepository(context: Context) {

    private val firebaseApp: FirebaseApp?
    private val auth: FirebaseAuth?
    private val db: FirebaseFirestore?

    private val lock = Any()
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var snapshotListener: ListenerRegistration? = null
    private var subscribedUid: String? = null

    @Volatile private var userAuthenticatedCallback: ((FirebaseUser) -> Unit)? = null
    @Volatile private var userSignedOutCallback: (() -> Unit)? = null
    @Volatile private var notesChangedCallback: ((String, List<Note>) -> Unit)? = null
    @Volatile private var errorCallback: ((String) -> Unit)? = null

    init {
        val appContext = context.applicationContext
        firebaseApp = runCatching {
            FirebaseApp.getApps(appContext).firstOrNull()
                ?: FirebaseApp.initializeApp(appContext)
        }.getOrNull()

        auth = firebaseApp?.let { runCatching { FirebaseAuth.getInstance(it) }.getOrNull() }
        db = firebaseApp?.let { app ->
            runCatching { FirebaseFirestore.getInstance(app) }.getOrNull()?.also { instance ->
                // Preserve valid Firestore instance even if settings were already configured in this process
                runCatching {
                    instance.firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                        .build()
                }
            }
        }
    }

    val currentGoogleUser: FirebaseUser?
        get() = auth?.currentUser?.takeIf { !it.isAnonymous }

    val currentUserId: String?
        get() = currentGoogleUser?.uid

    fun getFirebaseAuth(): FirebaseAuth? = auth

    fun start(
        onUserAuthenticated: (FirebaseUser) -> Unit,
        onUserSignedOut: () -> Unit,
        onNotesChanged: (String, List<Note>) -> Unit,
        onError: (String) -> Unit
    ) {
        userAuthenticatedCallback = onUserAuthenticated
        userSignedOutCallback = onUserSignedOut
        notesChangedCallback = onNotesChanged
        errorCallback = onError

        val firebaseAuth = auth
        val firestore = db
        if (firebaseAuth == null || firestore == null) {
            onError("Offline local mode active")
            return
        }

        val alreadyStarted = synchronized(lock) { authStateListener != null }
        if (alreadyStarted) {
            retryIfNeeded()
            return
        }

        val listener = FirebaseAuth.AuthStateListener { fa ->
            val rawUser = fa.currentUser
            if (rawUser != null && rawUser.isAnonymous) {
                clearListener()
                runCatching { fa.signOut() }
                userSignedOutCallback?.invoke()
                return@AuthStateListener
            }

            if (rawUser != null) {
                userAuthenticatedCallback?.invoke(rawUser)
                val needsSubscribe = synchronized(lock) {
                    snapshotListener == null || subscribedUid != rawUser.uid
                }
                if (needsSubscribe) {
                    subscribeToNotes(firestore, rawUser.uid)
                }
            } else {
                clearListener()
                userSignedOutCallback?.invoke()
            }
        }
        synchronized(lock) {
            authStateListener = listener
        }
        firebaseAuth.addAuthStateListener(listener)
    }

    fun retryIfNeeded(forceResubscribe: Boolean = false) {
        val firebaseAuth = auth ?: return
        val firestore = db ?: return
        val user = firebaseAuth.currentUser?.takeIf { !it.isAnonymous }
        if (user != null) {
            userAuthenticatedCallback?.invoke(user)
            val needsSubscribe = synchronized(lock) {
                forceResubscribe || snapshotListener == null || subscribedUid != user.uid
            }
            if (needsSubscribe) {
                subscribeToNotes(firestore, user.uid)
            }
        } else {
            clearListener()
            userSignedOutCallback?.invoke()
        }
    }

    fun signOut() {
        clearListener()
        runCatching { auth?.signOut() }
    }

    fun clearListener() {
        val previous = synchronized(lock) {
            val reg = snapshotListener
            snapshotListener = null
            subscribedUid = null
            reg
        }
        previous?.remove()
    }

    private fun userNotesCollection(firestore: FirebaseFirestore, uid: String): CollectionReference =
        firestore.collection("users").document(uid).collection("notes")

    private fun subscribeToNotes(
        firestore: FirebaseFirestore,
        uid: String
    ) {
        val oldListener: ListenerRegistration?
        synchronized(lock) {
            oldListener = snapshotListener
            snapshotListener = null
            subscribedUid = uid
        }
        oldListener?.remove()

        val newListener = userNotesCollection(firestore, uid)
            .addSnapshotListener { snapshot, error ->
                val currentSubscribedUid = synchronized(lock) { subscribedUid }
                if (currentSubscribedUid != uid) return@addSnapshotListener
                if (error != null) {
                    errorCallback?.invoke("Sync error — check your connection")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val list = snapshot.documents.mapNotNull { docToNote(it, uid) }
                    notesChangedCallback?.invoke(uid, list)
                }
            }

        val stale = synchronized(lock) {
            if (subscribedUid == uid) {
                snapshotListener = newListener
                false
            } else {
                true
            }
        }
        if (stale) {
            newListener.remove()
        }
    }

    fun createNote(uid: String, note: Note) {
        val firestore = db ?: return
        if (uid.isBlank() || note.id.isBlank()) return
        userNotesCollection(firestore, uid)
            .document(note.id)
            .set(noteToMap(note.copy(uid = uid)), SetOptions.merge())
    }

    fun patchNote(uid: String, id: String, patch: Map<String, Any?>) {
        val firestore = db ?: return
        if (uid.isBlank() || id.isBlank()) return
        val fullPatch = if ("updatedAt" in patch) patch else patch + ("updatedAt" to System.currentTimeMillis())
        userNotesCollection(firestore, uid)
            .document(id)
            .set(fullPatch, SetOptions.merge())
    }

    fun batchPatch(uid: String, ids: List<String>, patch: Map<String, Any?>) {
        val firestore = db ?: return
        if (uid.isBlank() || ids.isEmpty()) return
        val fullPatch = if ("updatedAt" in patch) patch else patch + ("updatedAt" to System.currentTimeMillis())
        val col = userNotesCollection(firestore, uid)
        for (chunk in ids.chunked(MAX_BATCH_OPS)) {
            val batch = firestore.batch()
            for (id in chunk) {
                batch.set(col.document(id), fullPatch, SetOptions.merge())
            }
            batch.commit()
        }
    }

    fun batchDelete(uid: String, ids: List<String>) {
        val firestore = db ?: return
        if (uid.isBlank() || ids.isEmpty()) return
        val col = userNotesCollection(firestore, uid)
        for (chunk in ids.chunked(MAX_BATCH_OPS)) {
            val batch = firestore.batch()
            for (id in chunk) {
                batch.delete(col.document(id))
            }
            batch.commit()
        }
    }

    fun stop() {
        val listenerToRemove: ListenerRegistration?
        val authListenerToRemove: FirebaseAuth.AuthStateListener?
        synchronized(lock) {
            listenerToRemove = snapshotListener
            snapshotListener = null
            subscribedUid = null
            authListenerToRemove = authStateListener
            authStateListener = null
        }
        listenerToRemove?.remove()
        authListenerToRemove?.let { auth?.removeAuthStateListener(it) }
        userAuthenticatedCallback = null
        userSignedOutCallback = null
        notesChangedCallback = null
        errorCallback = null
    }

    private fun noteToMap(note: Note): Map<String, Any?> = buildMap {
        put("id", note.id)
        put("title", note.title.take(Note.MAX_TITLE_LENGTH))
        put("body", note.body)
        put("isCode", note.isCode)
        put("codeTop", note.codeTop)
        put("codeMiddle", note.codeMiddle)
        put("codeBottom", note.codeBottom)
        put("pinned", note.pinned)
        put("archived", note.archived)
        put("trashed", note.trashed)
        put("label", note.label?.let { labelToMap(it) })
        put("createdAt", note.createdAt)
        put("updatedAt", note.updatedAt)
        put("uid", note.uid)
        put("sectionId", note.sectionId)
    }

    private fun labelToMap(label: NoteLabel): Map<String, Any> = mapOf(
        "type" to label.type,
        "text" to label.text,
        "color" to label.color,
        "background" to label.background,
        "border" to label.border
    )

    @Suppress("UNCHECKED_CAST")
    private fun docToNote(doc: DocumentSnapshot, ownerUid: String): Note? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        val rawLabel = data["label"] as? Map<String, Any?>
        val label = rawLabel?.let {
            NoteLabel(
                type = (it["type"] as? String).orEmpty().ifEmpty { "custom" },
                text = (it["text"] as? String).orEmpty(),
                color = (it["color"] as? String).orEmpty().ifEmpty { "#FFFFFF" },
                background = (it["background"] as? String).orEmpty().ifEmpty { "rgba(139,92,246,0.18)" },
                border = (it["border"] as? String).orEmpty().ifEmpty { "#8B5CF6" }
            ).normalized()
        }
        return Note(
            id = (data["id"] as? String)?.ifEmpty { doc.id } ?: doc.id,
            title = (data["title"] as? String).orEmpty().take(Note.MAX_TITLE_LENGTH),
            body = (data["body"] as? String).orEmpty(),
            isCode = (data["isCode"] as? Boolean) ?: false,
            codeTop = (data["codeTop"] as? String).orEmpty(),
            codeMiddle = (data["codeMiddle"] as? String).orEmpty(),
            codeBottom = (data["codeBottom"] as? String).orEmpty(),
            pinned = (data["pinned"] as? Boolean) ?: false,
            archived = (data["archived"] as? Boolean) ?: false,
            trashed = (data["trashed"] as? Boolean) ?: false,
            label = label,
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L,
            uid = (data["uid"] as? String)?.ifBlank { ownerUid } ?: ownerUid,
            sectionId = (data["sectionId"] as? String).orEmpty()
        )
    }

    companion object {
        private const val MAX_BATCH_OPS = 450

        fun labelToFirestoreMap(label: NoteLabel?): Map<String, Any>? = label?.let {
            mapOf(
                "type" to it.type,
                "text" to it.text,
                "color" to it.color,
                "background" to it.background,
                "border" to it.border
            )
        }
    }
}
