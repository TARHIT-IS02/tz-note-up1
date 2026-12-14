package com.tzerone.tznotes.ui.state

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseUser
import com.tzerone.tznotes.auth.GoogleAuthHelper
import com.tzerone.tznotes.auth.GoogleSignInResult
import com.tzerone.tznotes.data.NotesRepository
import com.tzerone.tznotes.data.local.LocalStorage
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.DownloadFormat
import com.tzerone.tznotes.data.model.FooterTabItem
import com.tzerone.tznotes.data.model.HistorySnapshot
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.NoteLabel
import com.tzerone.tznotes.data.model.PdfTheme
import com.tzerone.tznotes.data.model.SavedAccount
import com.tzerone.tznotes.data.model.SortMode
import com.tzerone.tznotes.data.remote.FirebaseNotesRepository
import com.tzerone.tznotes.export.NoteExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

class TzNotesViewModel(application: Application) : AndroidViewModel(application) {

    private val localStorage = LocalStorage(application)
    private val firebaseRepo = FirebaseNotesRepository(application)
    private val repository = NotesRepository(localStorage, firebaseRepo)

    private val _sortMode = MutableStateFlow(repository.loadSortMode())
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    private val _settings = MutableStateFlow(repository.loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _activeTabId = MutableStateFlow(_settings.value.resolveLandingTabId())
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _view = MutableStateFlow(
        resolveAppView(_settings.value, _activeTabId.value)
    )
    val view: StateFlow<AppView> = _view.asStateFlow()

    private val _rawSearchInput = MutableStateFlow("")
    val rawSearchInput: StateFlow<String> = _rawSearchInput.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectionMode = MutableStateFlow(false)
    val selectionMode: StateFlow<Boolean> = _selectionMode.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _isOnline = MutableStateFlow(checkNetworkOnline(application))
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _toast = MutableStateFlow<ToastState?>(null)
    val toast: StateFlow<ToastState?> = _toast.asStateFlow()

    private val _confirmDialog = MutableStateFlow<ConfirmDialogState?>(null)
    val confirmDialog: StateFlow<ConfirmDialogState?> = _confirmDialog.asStateFlow()

    // Overlays & modals
    private val _drawerOpen = MutableStateFlow(false)
    val drawerOpen: StateFlow<Boolean> = _drawerOpen.asStateFlow()

    private val _sortMenuOpen = MutableStateFlow(false)
    val sortMenuOpen: StateFlow<Boolean> = _sortMenuOpen.asStateFlow()

    private val _editorMenuOpen = MutableStateFlow(false)
    val editorMenuOpen: StateFlow<Boolean> = _editorMenuOpen.asStateFlow()

    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    private val _accountSwitcherOpen = MutableStateFlow(false)
    val accountSwitcherOpen: StateFlow<Boolean> = _accountSwitcherOpen.asStateFlow()

    private val _footerCustomizerOpen = MutableStateFlow(false)
    val footerCustomizerOpen: StateFlow<Boolean> = _footerCustomizerOpen.asStateFlow()

    private val _creditsOpen = MutableStateFlow(false)
    val creditsOpen: StateFlow<Boolean> = _creditsOpen.asStateFlow()

    private val _historyNoteId = MutableStateFlow<String?>(null)
    val historyNoteId: StateFlow<String?> = _historyNoteId.asStateFlow()

    private val _historyEntries = MutableStateFlow<List<HistorySnapshot>>(emptyList())
    val historyEntries: StateFlow<List<HistorySnapshot>> = _historyEntries.asStateFlow()

    private val _labelTargetId = MutableStateFlow<String?>(null)
    val labelTargetId: StateFlow<String?> = _labelTargetId.asStateFlow()

    private val _downloadTargetId = MutableStateFlow<String?>(null)
    val downloadTargetId: StateFlow<String?> = _downloadTargetId.asStateFlow()

    private val _searchModalOpen = MutableStateFlow(false)
    val searchModalOpen: StateFlow<Boolean> = _searchModalOpen.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshCooldownActive = MutableStateFlow(false)
    val refreshCooldownActive: StateFlow<Boolean> = _refreshCooldownActive.asStateFlow()

    val savedAccounts: StateFlow<List<SavedAccount>> = repository.savedAccounts

    private val _authState = MutableStateFlow(
        initialAuthState(
            user = firebaseRepo.currentGoogleUser,
            offlineAccount = repository.getActiveSavedAccount(),
            accounts = repository.savedAccounts.value
        )
    )
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    val notes: StateFlow<List<Note>> = repository.notes
    val notesReady: StateFlow<Boolean> = repository.notesReady

    val activeEditorNote: StateFlow<Note?> = combine(
        repository.notes,
        _editorState
    ) { allNotes, ed ->
        val id = ed.editingId
        if (id == null) null else allNotes.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val editorController = EditorSessionController(
        repository = repository,
        scope = viewModelScope,
        _editorState = _editorState,
        getCurrentView = { _view.value },
        getActiveSectionId = { currentActiveSectionId() },
        showToast = { showToast(it) }
    )

    private var searchDebounceJob: Job? = null
    private var toastTimerJob: Job? = null
    private var refreshJob: Job? = null

    private var lastResetAt = 0L
    private var lastRefreshAt = 0L
    private var backExitArmedAt = 0L
    private val toastSeq = AtomicLong(0L)

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        repository.startSync(
            onUserAuthenticated = { user ->
                _authState.value = AuthUiState(
                    isSignedIn = true,
                    isSigningIn = false,
                    uid = user.uid,
                    displayName = user.displayName,
                    email = user.email,
                    photoUrl = user.photoUrl?.toString(),
                    isOfflineSession = false,
                    savedAccounts = repository.savedAccounts.value,
                    errorMessage = null
                )
            },
            onOfflineAccountRestored = { saved ->
                _authState.value = AuthUiState(
                    isSignedIn = true,
                    isSigningIn = false,
                    uid = saved.uid,
                    displayName = saved.displayName,
                    email = saved.email,
                    photoUrl = saved.photoUrl.ifBlank { null },
                    isOfflineSession = repository.getFirebaseUserId() != saved.uid,
                    savedAccounts = repository.savedAccounts.value,
                    errorMessage = null
                )
            },
            onUserSignedOut = {
                editorController.cancelJobs()
                _editorState.value = EditorUiState()
                _selectionMode.value = false
                _selectedIds.value = emptySet()
                _drawerOpen.value = false
                _sortMenuOpen.value = false
                _editorMenuOpen.value = false
                _settingsOpen.value = false
                _accountSwitcherOpen.value = false
                _footerCustomizerOpen.value = false
                _creditsOpen.value = false
                _historyNoteId.value = null
                _labelTargetId.value = null
                _downloadTargetId.value = null
                _searchModalOpen.value = false
                _confirmDialog.value = null
                _authState.value = _authState.value.copy(
                    isSignedIn = false,
                    uid = null,
                    displayName = null,
                    email = null,
                    photoUrl = null,
                    isOfflineSession = false,
                    savedAccounts = repository.savedAccounts.value
                )
            },
            onErrorToast = { msg -> showToast(msg) }
        )
        registerNetworkMonitor(application)
    }

    private fun resolveAppView(appSettings: AppSettings, tabId: String): AppView {
        val tab = appSettings.findTab(tabId)
        return tab?.builtInType?.toAppView() ?: AppView.HOME
    }

    private fun currentActiveSectionId(): String {
        if (_view.value.isFolder) return ""
        val tab = _settings.value.findTab(_activeTabId.value) ?: return ""
        return if (tab.isCustomSection) tab.id else ""
    }

    private fun initialAuthState(
        user: FirebaseUser?,
        offlineAccount: SavedAccount?,
        accounts: List<SavedAccount>
    ): AuthUiState = when {
        offlineAccount != null -> AuthUiState(
            isSignedIn = true,
            uid = offlineAccount.uid,
            displayName = offlineAccount.displayName,
            email = offlineAccount.email,
            photoUrl = offlineAccount.photoUrl.ifBlank { null },
            isOfflineSession = user?.uid != offlineAccount.uid,
            savedAccounts = accounts
        )
        user != null -> AuthUiState(
            isSignedIn = true,
            uid = user.uid,
            displayName = user.displayName,
            email = user.email,
            photoUrl = user.photoUrl?.toString(),
            isOfflineSession = false,
            savedAccounts = accounts
        )
        else -> AuthUiState(isSignedIn = false, savedAccounts = accounts)
    }

    fun getNoteCountForAccount(uid: String): Int = repository.getCachedNoteCount(uid)

    fun signInWithGoogle(activity: Activity?) {
        if (_authState.value.isSigningIn) return
        if (activity == null) {
            _authState.value = _authState.value.copy(
                errorMessage = "সাইন-ইন শুরু করা যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
            )
            return
        }
        if (!_isOnline.value) {
            val msg = "ইন্টারনেট সংযোগ নেই। সাইন-ইন করতে ইন্টারনেট চালু করে আবার চেষ্টা করুন।"
            _authState.value = _authState.value.copy(errorMessage = msg)
            showToast(msg)
            return
        }

        _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)
        viewModelScope.launch {
            when (val res = GoogleAuthHelper.signInWithGoogle(activity, firebaseRepo.getFirebaseAuth())) {
                is GoogleSignInResult.Success -> {
                    val user = res.user
                    repository.recordFirebaseUser(user)
                    repository.switchToAccount(
                        SavedAccount(
                            uid = user.uid,
                            displayName = user.displayName.orEmpty(),
                            email = user.email.orEmpty(),
                            photoUrl = user.photoUrl?.toString().orEmpty(),
                            lastActiveAt = System.currentTimeMillis()
                        )
                    )
                    _authState.value = AuthUiState(
                        isSignedIn = true,
                        isSigningIn = false,
                        uid = user.uid,
                        displayName = user.displayName,
                        email = user.email,
                        photoUrl = user.photoUrl?.toString(),
                        isOfflineSession = false,
                        savedAccounts = repository.savedAccounts.value,
                        errorMessage = null
                    )
                    firebaseRepo.retryIfNeeded()
                }
                GoogleSignInResult.Cancelled -> {
                    _authState.value = _authState.value.copy(isSigningIn = false, errorMessage = null)
                    showToast("সাইন-ইন বাতিল করা হয়েছে")
                }
                is GoogleSignInResult.Error -> {
                    _authState.value = _authState.value.copy(
                        isSigningIn = false,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun openAccountSwitcher() {
        _accountSwitcherOpen.value = true
    }

    fun closeAccountSwitcher() {
        _accountSwitcherOpen.value = false
    }

    fun switchToSavedAccount(account: SavedAccount) {
        if (_authState.value.uid == account.uid) {
            _accountSwitcherOpen.value = false
            return
        }
        _selectionMode.value = false
        _selectedIds.value = emptySet()
        clearSearch()
        editorController.cancelJobs()
        _editorState.value = EditorUiState()

        repository.switchToAccount(account, forceRemoteRefresh = true)
        val landingTabId = _settings.value.resolveLandingTabId()
        _activeTabId.value = landingTabId
        _view.value = resolveAppView(_settings.value, landingTabId)

        _authState.value = AuthUiState(
            isSignedIn = true,
            isSigningIn = false,
            uid = account.uid,
            displayName = account.displayName.ifBlank { null },
            email = account.email.ifBlank { null },
            photoUrl = account.photoUrl.ifBlank { null },
            isOfflineSession = repository.getFirebaseUserId() != account.uid,
            savedAccounts = repository.savedAccounts.value,
            errorMessage = null
        )
        _accountSwitcherOpen.value = false
        val label = account.displayName.ifBlank { account.email }.ifBlank { "Google account" }
        showToast("Switched to $label")
    }

    fun addGoogleAccount(activity: Activity?) {
        if (_authState.value.isSigningIn) return
        if (activity == null) {
            showToast("Unable to start Google sign-in right now")
            return
        }
        if (!_isOnline.value) {
            showToast("Connect to the internet to add a new Google account")
            return
        }

        _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)
        viewModelScope.launch {
            GoogleAuthHelper.clearCredentialState(activity)
            when (val res = GoogleAuthHelper.signInWithGoogle(activity, firebaseRepo.getFirebaseAuth())) {
                is GoogleSignInResult.Success -> {
                    val user = res.user
                    val saved = SavedAccount(
                        uid = user.uid,
                        displayName = user.displayName.orEmpty(),
                        email = user.email.orEmpty(),
                        photoUrl = user.photoUrl?.toString().orEmpty(),
                        lastActiveAt = System.currentTimeMillis()
                    )
                    repository.recordFirebaseUser(user)
                    repository.switchToAccount(saved, forceRemoteRefresh = true)

                    _selectionMode.value = false
                    _selectedIds.value = emptySet()
                    clearSearch()
                    editorController.cancelJobs()
                    _editorState.value = EditorUiState()
                    val landingTabId = _settings.value.resolveLandingTabId()
                    _activeTabId.value = landingTabId
                    _view.value = resolveAppView(_settings.value, landingTabId)

                    _authState.value = AuthUiState(
                        isSignedIn = true,
                        isSigningIn = false,
                        uid = user.uid,
                        displayName = user.displayName,
                        email = user.email,
                        photoUrl = user.photoUrl?.toString(),
                        isOfflineSession = false,
                        savedAccounts = repository.savedAccounts.value,
                        errorMessage = null
                    )
                    _accountSwitcherOpen.value = false
                    val label = user.displayName ?: user.email ?: "Google account"
                    showToast("Switched to $label")
                }
                GoogleSignInResult.Cancelled -> {
                    _authState.value = _authState.value.copy(isSigningIn = false)
                }
                is GoogleSignInResult.Error -> {
                    _authState.value = _authState.value.copy(isSigningIn = false)
                    showToast(res.message)
                }
            }
        }
    }

    fun removeSavedAccount(account: SavedAccount) {
        if (account.uid == _authState.value.uid) return
        val label = account.email.ifBlank { account.displayName }.ifBlank { "this account" }
        showConfirm(
            message = "Remove $label from offline account list on this device?",
            confirmLabel = "Remove",
            isDanger = true
        ) {
            repository.removeSavedAccount(account.uid)
            _authState.value = _authState.value.copy(savedAccounts = repository.savedAccounts.value)
        }
    }

    fun requestSignOut() {
        showConfirm(
            message = "Sign out of the current Google account?",
            confirmLabel = "Sign out",
            isDanger = true
        ) {
            performSignOut()
        }
    }

    private fun performSignOut() {
        _drawerOpen.value = false
        _sortMenuOpen.value = false
        _editorMenuOpen.value = false
        _settingsOpen.value = false
        _accountSwitcherOpen.value = false
        _footerCustomizerOpen.value = false
        _creditsOpen.value = false
        _selectionMode.value = false
        _selectedIds.value = emptySet()
        clearSearch()
        editorController.cancelJobs()
        _editorState.value = EditorUiState()

        viewModelScope.launch {
            GoogleAuthHelper.clearCredentialState(getApplication())
            repository.prepareForAccountSwitchOrSignOut()
            val landingTabId = _settings.value.resolveLandingTabId()
            _activeTabId.value = landingTabId
            _view.value = resolveAppView(_settings.value, landingTabId)
            _authState.value = AuthUiState(
                isSignedIn = false,
                isSigningIn = false,
                savedAccounts = repository.savedAccounts.value
            )
            showToast("Signed out")
        }
    }

    override fun onCleared() {
        super.onCleared()
        refreshJob?.cancel()
        editorController.cancelJobs()
        searchDebounceJob?.cancel()
        toastTimerJob?.cancel()
        repository.stopSync()
        unregisterNetworkMonitor(getApplication())
    }

    private fun registerNetworkMonitor(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val appContext = context.applicationContext
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    _isOnline.value = true
                    repository.onNetworkAvailable()
                }
            }

            override fun onLost(network: Network) {
                viewModelScope.launch(Dispatchers.Main.immediate) {
                    val stillOnline = checkNetworkOnline(appContext)
                    if (!stillOnline && _isOnline.value) {
                        _isOnline.value = false
                    }
                }
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    private fun unregisterNetworkMonitor(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        networkCallback = null
    }

    private fun checkNetworkOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /* ============================================================
       List Filtering & Sorting
       ============================================================ */
    fun getVisibleNotes(
        allNotes: List<Note>,
        forView: AppView,
        query: String,
        sort: SortMode
    ): List<Note> = NoteListLogic.getVisibleNotes(allNotes, forView, query, sort)

    fun getVisibleNotesForTab(
        allNotes: List<Note>,
        tab: FooterTabItem?,
        currentView: AppView,
        query: String,
        sort: SortMode
    ): List<Note> = NoteListLogic.getVisibleNotesForTab(allNotes, tab, currentView, query, sort)

    fun getEmptyMessage(forView: AppView, query: String): String =
        NoteListLogic.getEmptyMessage(forView, query)

    fun getEmptyMessageForTab(tab: FooterTabItem?, currentView: AppView, query: String): String =
        NoteListLogic.getEmptyMessageForTab(tab, currentView, query)

    /* ============================================================
       Navigation & Search
       ============================================================ */
    fun switchFooterTab(tabId: String) {
        val tab = _settings.value.findTab(tabId)
        _activeTabId.value = tabId
        _view.value = tab?.builtInType?.toAppView() ?: AppView.HOME
        _selectionMode.value = false
        _selectedIds.value = emptySet()
        clearSearch()
        _drawerOpen.value = false
        _sortMenuOpen.value = false
    }

    fun switchView(target: AppView) {
        _view.value = target
        if (!target.isFolder) {
            val matchingTab = _settings.value.footerTabs.firstOrNull {
                it.builtInType?.toAppView() == target
            }
            if (matchingTab != null) {
                _activeTabId.value = matchingTab.id
            }
        }
        _selectionMode.value = false
        _selectedIds.value = emptySet()
        clearSearch()
        _drawerOpen.value = false
        _sortMenuOpen.value = false
    }

    fun updateSearchInput(text: String) {
        _rawSearchInput.value = text
        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            delay(60L)
            _searchQuery.value = text.trim()
        }
    }

    fun clearSearch() {
        searchDebounceJob?.cancel()
        _rawSearchInput.value = ""
        _searchQuery.value = ""
    }

    fun setSortMode(mode: SortMode) {
        _sortMode.value = mode
        repository.saveSortMode(mode)
        _sortMenuOpen.value = false
    }

    fun setSortMenuOpen(open: Boolean) {
        _sortMenuOpen.value = open
    }

    fun openDrawer() {
        _sortMenuOpen.value = false
        _drawerOpen.value = true
    }

    fun closeDrawer() {
        _drawerOpen.value = false
    }

    /* ============================================================
       Pull-to-Refresh (5-second cooldown enforced)
       ============================================================ */
    fun triggerPullToRefresh() {
        if (!_settings.value.pullToRefresh || _isRefreshing.value || _refreshCooldownActive.value) return
        val now = System.currentTimeMillis()
        if (now - lastRefreshAt < ACTION_COOLDOWN_MS) return
        lastRefreshAt = now
        _isRefreshing.value = true
        _refreshCooldownActive.value = true
        repository.syncNow()
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            try {
                delay(550L)
                lastRefreshAt = System.currentTimeMillis()
                _isRefreshing.value = false
                showToast("Notes refreshed")
                delay(ACTION_COOLDOWN_MS)
            } finally {
                _isRefreshing.value = false
                _refreshCooldownActive.value = false
            }
        }
    }

    /* ============================================================
       Multi-Selection & Batch Export
       ============================================================ */
    fun enterSelectionMode(initialId: String) {
        if (_view.value.isFolder) return
        _selectionMode.value = true
        _selectedIds.value = setOf(initialId)
    }

    fun toggleSelect(id: String) {
        val next = _selectedIds.value.toMutableSet()
        if (!next.add(id)) next.remove(id)
        if (next.isEmpty()) {
            exitSelectionMode()
        } else {
            _selectedIds.value = next
        }
    }

    fun toggleSelectAllVisible() {
        val v = _view.value
        if (v.isFolder) return
        val tab = _settings.value.findTab(_activeTabId.value)
        val visible = getVisibleNotesForTab(repository.notes.value, tab, v, _searchQuery.value, _sortMode.value)
        if (visible.isEmpty()) return
        val visibleIds = visible.mapTo(LinkedHashSet(visible.size)) { it.id }
        val currentSelected = _selectedIds.value
        if (visibleIds.all { it in currentSelected }) {
            exitSelectionMode()
        } else {
            _selectionMode.value = true
            _selectedIds.value = visibleIds
        }
    }

    fun exportSelectedNotes() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        val noteMap = repository.notes.value.associateBy { it.id }
        val tab = _settings.value.findTab(_activeTabId.value)
        val orderedVisible = getVisibleNotesForTab(
            repository.notes.value,
            tab,
            _view.value,
            _searchQuery.value,
            _sortMode.value
        ).filter { it.id in ids }
        val selectedNotes = orderedVisible.ifEmpty { ids.mapNotNull { noteMap[it] } }
        if (selectedNotes.isEmpty()) return

        exitSelectionMode()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                NoteExporter.exportNotesBatch(getApplication(), selectedNotes)
            }
            result.onSuccess { fileName ->
                showToast("Downloaded $fileName")
            }.onFailure {
                showToast("Download failed")
            }
        }
    }

    fun shareSelectedNote(context: Context) {
        val ids = _selectedIds.value
        if (ids.size != 1) return
        val note = repository.notes.value.firstOrNull { it.id == ids.first() } ?: return
        exitSelectionMode()
        launchShare(context, note.title, note.displayBody())
    }

    fun exitSelectionMode() {
        _selectionMode.value = false
        _selectedIds.value = emptySet()
    }

    fun togglePinSelected() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        val currentMap = repository.notes.value.associateBy { it.id }
        val allPinned = ids.all { currentMap[it]?.pinned == true }
        val newPin = !allPinned
        val now = System.currentTimeMillis()
        repository.batchPatch(
            ids = ids,
            transform = { it.copy(pinned = newPin, updatedAt = now) },
            firestorePatch = mapOf("pinned" to newPin, "updatedAt" to now)
        )
        val msg = when {
            allPinned && ids.size > 1 -> "Notes unpinned"
            allPinned -> "Note unpinned"
            ids.size > 1 -> "Notes pinned"
            else -> "Note pinned"
        }
        showToast(msg)
        exitSelectionMode()
    }

    fun requestDeleteSelected() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        val msg = if (ids.size > 1) "Move ${ids.size} notes to Trash?" else "Move this note to Trash?"
        showConfirm(msg, "Delete", isDanger = true) {
            archiveToTrash(ids)
            exitSelectionMode()
        }
    }

    fun requestArchiveSelected() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        val msg = if (ids.size > 1) "Move ${ids.size} notes to Archive?" else "Move this note to Archive?"
        showConfirm(msg, "Archive", isDanger = false) {
            val currentMap = repository.notes.value.associateBy { it.id }
            val wasPinned = ids.filter { currentMap[it]?.pinned == true }
            val now = System.currentTimeMillis()
            repository.batchPatch(
                ids = ids,
                transform = { it.copy(archived = true, pinned = false, updatedAt = now) },
                firestorePatch = mapOf("archived" to true, "pinned" to false, "updatedAt" to now)
            )
            showToast(
                message = if (ids.size > 1) "Notes archived" else "Note archived",
                actionLabel = "Undo"
            ) {
                val undoTs = System.currentTimeMillis()
                repository.batchPatch(
                    ids = ids,
                    transform = { it.copy(archived = false, updatedAt = undoTs) },
                    firestorePatch = mapOf("archived" to false, "updatedAt" to undoTs)
                )
                if (wasPinned.isNotEmpty()) {
                    repository.batchPatch(
                        ids = wasPinned,
                        transform = { it.copy(pinned = true, updatedAt = undoTs) },
                        firestorePatch = mapOf("pinned" to true, "updatedAt" to undoTs)
                    )
                }
            }
            exitSelectionMode()
        }
    }

    /* ============================================================
       Folder Actions (Archive / Trash)
       ============================================================ */
    fun requestUnarchive(noteId: String) {
        showConfirm("Unarchive this note?", "Unarchive", isDanger = false) {
            val now = System.currentTimeMillis()
            repository.patchNote(
                id = noteId,
                transform = { it.copy(archived = false, updatedAt = now) },
                firestorePatch = mapOf("archived" to false, "updatedAt" to now)
            )
            showToast("Note restored")
        }
    }

    fun requestMoveToTrash(noteId: String) {
        showConfirm("Move this note to Trash?", "Delete", isDanger = true) {
            archiveToTrash(listOf(noteId))
        }
    }

    fun requestRestoreFromTrash(noteId: String) {
        showConfirm("Restore this note from Trash?", "Restore", isDanger = false) {
            val now = System.currentTimeMillis()
            repository.patchNote(
                id = noteId,
                transform = { it.copy(trashed = false, updatedAt = now) },
                firestorePatch = mapOf("trashed" to false, "updatedAt" to now)
            )
            showToast("Note restored")
        }
    }

    fun requestPermanentDelete(noteId: String) {
        showConfirm(
            "Permanently delete this note? This action cannot be undone.",
            "Delete",
            isDanger = true
        ) {
            repository.batchDelete(listOf(noteId))
            showToast("Note deleted forever")
        }
    }

    fun requestEmptyTrash() {
        showConfirm(
            "Permanently delete all notes in Trash? This action cannot be undone.",
            "Empty trash",
            isDanger = true
        ) {
            val ids = repository.notes.value.filter { it.trashed }.map { it.id }
            repository.batchDelete(ids)
            showToast(if (ids.size > 1) "Notes deleted forever" else "Note deleted forever")
        }
    }

    private fun archiveToTrash(ids: List<String>) {
        val currentMap = repository.notes.value.associateBy { it.id }
        val fromArchive = ids.filter { currentMap[it]?.archived == true }
        val fromActive = ids.filterNot { it in fromArchive }
        val now = System.currentTimeMillis()
        repository.batchPatch(
            ids = ids,
            transform = { it.copy(archived = false, trashed = true, updatedAt = now) },
            firestorePatch = mapOf("archived" to false, "trashed" to true, "updatedAt" to now)
        )
        showToast("Note moved to Trash", "Undo") {
            val undoTs = System.currentTimeMillis()
            if (fromArchive.isNotEmpty()) {
                repository.batchPatch(
                    ids = fromArchive,
                    transform = { it.copy(trashed = false, archived = true, updatedAt = undoTs) },
                    firestorePatch = mapOf("trashed" to false, "archived" to true, "updatedAt" to undoTs)
                )
            }
            if (fromActive.isNotEmpty()) {
                repository.batchPatch(
                    ids = fromActive,
                    transform = { it.copy(trashed = false, archived = false, updatedAt = undoTs) },
                    firestorePatch = mapOf("trashed" to false, "archived" to false, "updatedAt" to undoTs)
                )
            }
        }
    }

    /* ============================================================
       Editor Delegation
       ============================================================ */
    fun openEditor(id: String?) {
        _sortMenuOpen.value = false
        _editorMenuOpen.value = false
        editorController.openEditor(id)
    }

    fun enterEditMode() = editorController.enterEditMode()
    fun onTitleChanged(value: String) = editorController.onTitleChanged(value)
    fun onBodyChanged(value: String) = editorController.onBodyChanged(value)
    fun onCodeTopChanged(value: String) = editorController.onCodeTopChanged(value)
    fun onCodeMiddleChanged(value: String) = editorController.onCodeMiddleChanged(value)
    fun onCodeBottomChanged(value: String) = editorController.onCodeBottomChanged(value)
    fun clearCodeMiddle() = editorController.clearCodeMiddle()
    fun undo() = editorController.undo()
    fun redo() = editorController.redo()
    fun toggleEditorPin() = editorController.toggleEditorPin()
    fun pasteIntoEditor(clipText: String, activeField: Int = 1, selectionStart: Int = 0, selectionEnd: Int = 0) =
        editorController.pasteIntoEditor(clipText, activeField, selectionStart, selectionEnd)

    fun formatEditorWithAi(focusedCodeField: Int = 1) = editorController.formatEditorWithAi(focusedCodeField)

    fun closeEditor(save: Boolean = true) {
        _editorMenuOpen.value = false
        editorController.closeEditor(save)
    }

    /* ============================================================
       Editor Overflow Actions
       ============================================================ */
    fun setEditorMenuOpen(open: Boolean) {
        _editorMenuOpen.value = open
    }

    fun openLabelFromEditor() {
        _editorMenuOpen.value = false
        val note = editorController.persistNewNoteIfNeeded() ?: return
        _labelTargetId.value = note.id
    }

    fun openHistoryFromEditor() {
        _editorMenuOpen.value = false
        val note = editorController.persistNewNoteIfNeeded() ?: return
        _historyEntries.value = repository.getNoteHistory(note.id)
        _historyNoteId.value = note.id
    }

    fun openDownloadFromEditor() {
        _editorMenuOpen.value = false
        val note = editorController.persistNewNoteIfNeeded() ?: return
        _downloadTargetId.value = note.id
    }

    fun shareFromEditor(context: Context) {
        _editorMenuOpen.value = false
        val ed = _editorState.value
        if (!ed.isOpen) return
        val bodyText = if (ed.isCode) {
            Note.combineCodeParts(ed.codeTop, ed.codeMiddle, ed.codeBottom)
        } else {
            ed.body
        }
        launchShare(context, ed.title, bodyText)
    }

    private fun launchShare(context: Context, title: String, body: String) {
        if (title.isBlank() && body.isBlank()) {
            showToast("শেয়ার করার মতো কোনো লেখা নেই")
            return
        }
        NoteExporter.shareNote(context, title, body).onFailure {
            showToast("নোট শেয়ার করা যায়নি")
        }
    }

    fun requestArchiveFromEditor() {
        _editorMenuOpen.value = false
        val note = editorController.persistNewNoteIfNeeded() ?: return
        val idToToggle = note.id
        val prevArchived = note.archived
        val prevPinned = note.pinned
        val willArchive = !prevArchived
        val msg = if (willArchive) "Move this note to Archive?" else "Unarchive this note?"
        val btn = if (willArchive) "Archive" else "Unarchive"

        showConfirm(msg, btn, isDanger = false) {
            val ed = _editorState.value
            if (!ed.isNew && (ed.isEditing || ed.isCode)) {
                editorController.commitEditor()
            }
            val now = System.currentTimeMillis()
            val newPin = if (willArchive) false else note.pinned
            repository.patchNote(
                id = idToToggle,
                transform = { it.copy(archived = willArchive, pinned = newPin, updatedAt = now) },
                firestorePatch = mapOf("archived" to willArchive, "pinned" to newPin, "updatedAt" to now)
            )
            _editorState.value = EditorUiState()
            showToast(if (willArchive) "Note archived" else "Note unarchived", "Undo") {
                val undoTs = System.currentTimeMillis()
                repository.patchNote(
                    id = idToToggle,
                    transform = { it.copy(archived = prevArchived, pinned = prevPinned, updatedAt = undoTs) },
                    firestorePatch = mapOf("archived" to prevArchived, "pinned" to prevPinned, "updatedAt" to undoTs)
                )
            }
        }
    }

    fun requestDeleteFromEditor() {
        _editorMenuOpen.value = false
        val ed = _editorState.value
        if (ed.isNew) {
            closeEditor(save = false)
            return
        }
        val idToDelete = ed.editingId ?: return
        if (_view.value == AppView.TRASH || ed.trashed) {
            showConfirm(
                "Permanently delete this note? This action cannot be undone.",
                "Delete forever",
                isDanger = true
            ) {
                repository.batchDelete(listOf(idToDelete))
                _editorState.value = EditorUiState()
                showToast("Note deleted forever")
            }
            return
        }
        showConfirm("Move this note to Trash?", "Delete", isDanger = true) {
            val prevNote = repository.notes.value.firstOrNull { it.id == idToDelete }
            val prevArchived = prevNote?.archived == true
            val prevPinned = prevNote?.pinned == true
            val now = System.currentTimeMillis()
            repository.patchNote(
                id = idToDelete,
                transform = { it.copy(trashed = true, archived = false, pinned = false, updatedAt = now) },
                firestorePatch = mapOf("trashed" to true, "archived" to false, "pinned" to false, "updatedAt" to now)
            )
            _editorState.value = EditorUiState()
            showToast("Note moved to Trash", "Undo") {
                val undoTs = System.currentTimeMillis()
                repository.patchNote(
                    id = idToDelete,
                    transform = { it.copy(trashed = false, archived = prevArchived, pinned = prevPinned, updatedAt = undoTs) },
                    firestorePatch = mapOf("trashed" to false, "archived" to prevArchived, "pinned" to prevPinned, "updatedAt" to undoTs)
                )
            }
        }
    }

    fun requestClearNoteFromEditor() {
        _editorMenuOpen.value = false
        val ed = _editorState.value
        if (!ed.isOpen) return
        showConfirm(
            message = "Clear all content inside this note? You can undo while editing.",
            confirmLabel = "Clear",
            isDanger = true
        ) {
            editorController.clearCurrentNoteContent()
        }
    }

    /* ============================================================
       History, Label, Download & Search Modals
       ============================================================ */
    fun closeHistoryModal() {
        _historyNoteId.value = null
    }

    fun restoreHistoryEntry(entry: HistorySnapshot) {
        editorController.restoreHistoryEntry(entry)
        closeHistoryModal()
    }

    fun closeLabelModal() {
        _labelTargetId.value = null
    }

    fun applyLabel(label: NoteLabel?) {
        val targetId = _labelTargetId.value ?: return
        val normalized = label?.normalized()
        repository.setNoteLabel(targetId, normalized)
        closeLabelModal()
        showToast(if (normalized != null) "Label set: ${normalized.text}" else "Label removed")
    }

    fun closeDownloadModal() {
        _downloadTargetId.value = null
    }

    fun executeDownload(format: DownloadFormat, theme: PdfTheme) {
        val targetId = _downloadTargetId.value ?: return
        val stored = repository.notes.value.firstOrNull { it.id == targetId }
        closeDownloadModal()
        if (stored == null) return

        val ed = _editorState.value
        val noteToExport = if (ed.isOpen && ed.editingId == stored.id) {
            stored.copy(
                title = ed.title.trim(),
                body = if (ed.isCode) {
                    Note.combineCodeParts(ed.codeTop, ed.codeMiddle, ed.codeBottom)
                } else {
                    ed.body.trim()
                },
                codeTop = ed.codeTop,
                codeMiddle = ed.codeMiddle,
                codeBottom = ed.codeBottom
            )
        } else {
            stored
        }

        if (format == DownloadFormat.PDF) {
            showToast("Preparing PDF…")
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                if (format == DownloadFormat.TXT) {
                    NoteExporter.exportTxt(getApplication(), noteToExport)
                } else {
                    NoteExporter.exportPdf(getApplication(), noteToExport, theme)
                }
            }
            result.onSuccess {
                showToast(if (format == DownloadFormat.TXT) "Note downloaded" else "PDF downloaded")
            }.onFailure {
                showToast(if (format == DownloadFormat.TXT) "Download failed" else "PDF export failed")
            }
        }
    }

    fun openSearchModal() {
        _searchModalOpen.value = true
    }

    fun closeSearchModal(clearHighlights: Boolean = true) {
        _searchModalOpen.value = false
        if (clearHighlights) {
            editorController.clearSearchHighlights()
        }
    }

    fun executeFindNext(
        rawQuery: String,
        caseSensitive: Boolean,
        useRegex: Boolean,
        wrapAround: Boolean,
        fromIndex: Int
    ) {
        if (editorController.executeFindNext(rawQuery, caseSensitive, useRegex, wrapAround, fromIndex)) {
            closeSearchModal(clearHighlights = false)
        }
    }

    fun executeReplaceSingle(
        rawQuery: String,
        replacement: String,
        caseSensitive: Boolean,
        useRegex: Boolean,
        wrapAround: Boolean,
        selStart: Int,
        selEnd: Int
    ) = editorController.executeReplaceSingle(rawQuery, replacement, caseSensitive, useRegex, wrapAround, selStart, selEnd)

    fun executeReplaceAll(
        rawQuery: String,
        replacement: String,
        caseSensitive: Boolean,
        useRegex: Boolean
    ) = editorController.executeReplaceAll(rawQuery, replacement, caseSensitive, useRegex)

    /* ============================================================
       Settings, Footer Customizer & Credits
       ============================================================ */
    fun openSettings() {
        _drawerOpen.value = false
        _sortMenuOpen.value = false
        _settingsOpen.value = true
    }

    fun closeSettings() {
        _accountSwitcherOpen.value = false
        _footerCustomizerOpen.value = false
        _settingsOpen.value = false
    }

    fun openFooterCustomizer() {
        _footerCustomizerOpen.value = true
    }

    fun closeFooterCustomizer() {
        _footerCustomizerOpen.value = false
    }

    fun openCredits() {
        _creditsOpen.value = true
    }

    fun closeCredits() {
        _creditsOpen.value = false
    }

    fun updateSetting(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        repository.saveSettings(next)
        ensureActiveTabValid(next)
    }

    fun updateFooterCustomization(tabs: List<FooterTabItem>, defaultLandingTabId: String) {
        val next = _settings.value.copy(
            footerTabs = tabs,
            defaultLandingTabId = defaultLandingTabId
        )
        val normalizedLanding = next.resolveLandingTabId()
        val finalSettings = next.copy(defaultLandingTabId = normalizedLanding)
        _settings.value = finalSettings
        repository.saveSettings(finalSettings)
        ensureActiveTabValid(finalSettings)
        _footerCustomizerOpen.value = false
        showToast("Footer navigation saved")
    }

    private fun ensureActiveTabValid(nextSettings: AppSettings) {
        if (_view.value.isFolder) return
        val enabled = nextSettings.enabledFooterTabs()
        if (enabled.isEmpty()) return
        if (enabled.none { it.id == _activeTabId.value }) {
            val fallbackId = nextSettings.resolveLandingTabId()
            _activeTabId.value = fallbackId
            _view.value = resolveAppView(nextSettings, fallbackId)
        }
    }

    fun requestResetSettings() {
        val now = System.currentTimeMillis()
        val remaining = ACTION_COOLDOWN_MS - (now - lastResetAt)
        if (remaining > 0L) {
            val sec = ((remaining + 999L) / 1000L).toInt()
            showToast("Please wait ${sec}s before resetting again")
            return
        }
        showConfirm("Reset all settings, theme, and accent color to defaults?", "Reset", isDanger = true) {
            lastResetAt = System.currentTimeMillis()
            val defaults = AppSettings()
            _settings.value = defaults
            repository.saveSettings(defaults)
            ensureActiveTabValid(defaults)
            showToast("Settings restored to defaults")
        }
    }

    /* ============================================================
       Dialogs, Toasts & Hierarchical Back Handling
       ============================================================ */
    fun showConfirm(
        message: String,
        confirmLabel: String,
        isDanger: Boolean = true,
        onConfirm: () -> Unit
    ) {
        _confirmDialog.value = ConfirmDialogState(
            message = message,
            confirmLabel = confirmLabel,
            isDanger = isDanger,
            onConfirm = onConfirm
        )
    }

    fun dismissConfirm() {
        _confirmDialog.value = null
    }

    fun showToast(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        toastTimerJob?.cancel()
        _toast.value = ToastState(
            id = toastSeq.incrementAndGet(),
            message = message,
            actionLabel = actionLabel,
            onAction = onAction
        )
        toastTimerJob = viewModelScope.launch {
            delay(4200L)
            _toast.value = null
        }
    }

    fun dismissToast() {
        toastTimerJob?.cancel()
        _toast.value = null
    }

    fun handleBackPress(): Boolean {
        if (!_authState.value.isSignedIn) return false
        if (_confirmDialog.value != null) { dismissConfirm(); return true }
        if (_historyNoteId.value != null) { closeHistoryModal(); return true }
        if (_labelTargetId.value != null) { closeLabelModal(); return true }
        if (_downloadTargetId.value != null) { closeDownloadModal(); return true }
        if (_searchModalOpen.value) { closeSearchModal(); return true }
        if (_creditsOpen.value) { closeCredits(); return true }
        if (_accountSwitcherOpen.value) { closeAccountSwitcher(); return true }
        if (_footerCustomizerOpen.value) { closeFooterCustomizer(); return true }
        if (_settingsOpen.value) { closeSettings(); return true }
        if (_sortMenuOpen.value) { setSortMenuOpen(false); return true }
        if (_editorMenuOpen.value) { setEditorMenuOpen(false); return true }
        if (_drawerOpen.value) { closeDrawer(); return true }
        if (_selectionMode.value) { exitSelectionMode(); return true }

        if (_editorState.value.isOpen) {
            closeEditor(save = true)
            return true
        }
        val landingTabId = _settings.value.resolveLandingTabId()
        if (_view.value.isFolder || _activeTabId.value != landingTabId) {
            switchFooterTab(landingTabId)
            return true
        }
        val now = System.currentTimeMillis()
        if (now - backExitArmedAt > 2000L) {
            backExitArmedAt = now
            showToast("Press back again to close")
            return true
        }
        return false
    }

    companion object {
        const val ACTION_COOLDOWN_MS = 5000L
    }
}
