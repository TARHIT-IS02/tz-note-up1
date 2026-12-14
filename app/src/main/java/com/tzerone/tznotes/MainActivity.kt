package com.tzerone.tznotes

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tzerone.tznotes.auth.findActivity
import com.tzerone.tznotes.data.model.DownloadFormat
import com.tzerone.tznotes.data.model.PdfTheme
import com.tzerone.tznotes.ui.components.TzNavigationDrawer
import com.tzerone.tznotes.ui.components.TzToast
import com.tzerone.tznotes.ui.modals.AccountSwitcherModal
import com.tzerone.tznotes.ui.modals.CreditsModal
import com.tzerone.tznotes.ui.modals.DownloadModal
import com.tzerone.tznotes.ui.modals.HistoryModal
import com.tzerone.tznotes.ui.modals.LabelPickerModal
import com.tzerone.tznotes.ui.modals.SearchReplaceModal
import com.tzerone.tznotes.ui.modals.SettingsModal
import com.tzerone.tznotes.ui.modals.TzConfirmDialog
import com.tzerone.tznotes.ui.screens.EditorScreen
import com.tzerone.tznotes.ui.screens.ListScreen
import com.tzerone.tznotes.ui.screens.SignInScreen
import com.tzerone.tznotes.ui.state.TzNotesViewModel
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzNotesTheme
import com.tzerone.tznotes.ui.theme.resolveIsLightTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val updateSystemBars: (Boolean) -> Unit = { isLight ->
            val barStyle = if (isLight) {
                SystemBarStyle.light(
                    0xFFF2F3F7.toInt(),
                    0xFFF2F3F7.toInt()
                )
            } else {
                SystemBarStyle.dark(0xFF0D0E11.toInt())
            }
            enableEdgeToEdge(
                statusBarStyle = barStyle,
                navigationBarStyle = barStyle
            )
        }
        updateSystemBars(false)
        setContent {
            TzNotesAppRoot(
                onExitApp = { finish() },
                onThemeChanged = updateSystemBars
            )
        }
    }
}

@Composable
fun TzNotesAppRoot(
    onExitApp: () -> Unit,
    onThemeChanged: (Boolean) -> Unit = {},
    viewModel: TzNotesViewModel = viewModel()
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val notesReady by viewModel.notesReady.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val currentView by viewModel.view.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val rawSearchInput by viewModel.rawSearchInput.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectionMode by viewModel.selectionMode.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val activeEditorNote by viewModel.activeEditorNote.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val confirmDialog by viewModel.confirmDialog.collectAsStateWithLifecycle()
    val drawerOpen by viewModel.drawerOpen.collectAsStateWithLifecycle()
    val sortMenuOpen by viewModel.sortMenuOpen.collectAsStateWithLifecycle()
    val editorMenuOpen by viewModel.editorMenuOpen.collectAsStateWithLifecycle()
    val settingsOpen by viewModel.settingsOpen.collectAsStateWithLifecycle()
    val accountSwitcherOpen by viewModel.accountSwitcherOpen.collectAsStateWithLifecycle()
    val footerCustomizerOpen by viewModel.footerCustomizerOpen.collectAsStateWithLifecycle()
    val creditsOpen by viewModel.creditsOpen.collectAsStateWithLifecycle()
    val historyNoteId by viewModel.historyNoteId.collectAsStateWithLifecycle()
    val historyEntries by viewModel.historyEntries.collectAsStateWithLifecycle()
    val labelTargetId by viewModel.labelTargetId.collectAsStateWithLifecycle()
    val downloadTargetId by viewModel.downloadTargetId.collectAsStateWithLifecycle()
    val searchModalOpen by viewModel.searchModalOpen.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val refreshCooldownActive by viewModel.refreshCooldownActive.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var bodySelection by remember(editorState.sessionKey) { mutableStateOf(TextRange.Zero) }
    var pendingDownload by remember { mutableStateOf<Pair<DownloadFormat, PdfTheme>?>(null) }
    var pendingBatchExport by remember { mutableStateOf(false) }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingDownload
        val batchPending = pendingBatchExport
        pendingDownload = null
        pendingBatchExport = false
        if (granted) {
            if (pending != null) {
                viewModel.executeDownload(pending.first, pending.second)
            } else if (batchPending) {
                viewModel.exportSelectedNotes()
            }
        } else {
            viewModel.showToast("Storage permission needed to save to Downloads")
        }
    }

    val isLightTheme = resolveIsLightTheme(settings.themeMode)
    LaunchedEffect(isLightTheme) {
        onThemeChanged(isLightTheme)
    }

    LaunchedEffect(settings.screenPrivacy) {
        val window = context.findActivity()?.window ?: return@LaunchedEffect
        if (settings.screenPrivacy) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    BackHandler(enabled = true) {
        val consumed = viewModel.handleBackPress()
        if (!consumed) {
            onExitApp()
        }
    }

    TzNotesTheme(
        themeMode = settings.themeMode,
        accentColorHex = settings.accentColorHex
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TzColors.BgOuter)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val mod = keyEvent.isCtrlPressed || keyEvent.isMetaPressed
                when {
                    keyEvent.key == Key.Escape -> {
                        viewModel.handleBackPress()
                        true
                    }
                    mod && keyEvent.key == Key.S -> {
                        if (editorState.isOpen) viewModel.closeEditor(save = true)
                        true
                    }
                    mod && keyEvent.key == Key.N -> {
                        if (!editorState.isOpen && !drawerOpen) viewModel.openEditor(null)
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .background(TzColors.Bg)
        ) {
            if (!authState.isSignedIn) {
                SignInScreen(
                    authState = authState,
                    savedAccounts = savedAccounts,
                    isOnline = isOnline,
                    onContinueWithGoogle = {
                        viewModel.signInWithGoogle(context.findActivity())
                    },
                    onSelectSavedAccount = { acc ->
                        viewModel.switchToSavedAccount(acc)
                    }
                )
            } else {
            // List Screen
            if (!editorState.isOpen) {
                ListScreen(
                    viewModel = viewModel,
                    notes = notes,
                    notesReady = notesReady,
                    authState = authState,
                    currentView = currentView,
                    activeTabId = activeTabId,
                    sortMode = sortMode,
                    settings = settings,
                    rawSearchInput = rawSearchInput,
                    searchQuery = searchQuery,
                    selectionMode = selectionMode,
                    selectedIds = selectedIds,
                    sortMenuOpen = sortMenuOpen,
                    isRefreshing = isRefreshing,
                    refreshCooldownActive = refreshCooldownActive,
                    onExportSelected = {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                        ) {
                            pendingBatchExport = true
                            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else {
                            viewModel.exportSelectedNotes()
                        }
                    }
                )
            }

            // Editor Screen
            AnimatedVisibility(
                visible = editorState.isOpen,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150))
            ) {
                EditorScreen(
                    viewModel = viewModel,
                    state = editorState,
                    activeNote = activeEditorNote,
                    currentView = currentView,
                    settings = settings,
                    menuOpen = editorMenuOpen,
                    bodySelection = bodySelection,
                    onBodySelectionChange = { bodySelection = it }
                )
            }

            // Navigation Drawer
            TzNavigationDrawer(
                isOpen = drawerOpen,
                currentView = currentView,
                onSelectView = { viewModel.switchView(it) },
                onOpenSettings = { viewModel.openSettings() },
                onDismiss = { viewModel.closeDrawer() }
            )

            // Search & Replace Modal
            SearchReplaceModal(
                isOpen = searchModalOpen,
                noteBody = if (editorState.isCode) editorState.codeMiddle else editorState.body,
                onSearch = { q, cs, re, wrap ->
                    viewModel.executeFindNext(q, cs, re, wrap, bodySelection.end)
                },
                onReplace = { q, rep, cs, re, wrap ->
                    viewModel.executeReplaceSingle(q, rep, cs, re, wrap, bodySelection.start, bodySelection.end)
                },
                onReplaceAll = { q, rep, cs, re ->
                    viewModel.executeReplaceAll(q, rep, cs, re)
                },
                onDismiss = { viewModel.closeSearchModal() }
            )

            // Full-Screen Settings Page
            SettingsModal(
                isOpen = settingsOpen,
                settings = settings,
                authState = authState,
                savedAccounts = savedAccounts,
                isOnline = isOnline,
                footerCustomizerOpen = footerCustomizerOpen,
                onOpenAccountSwitcher = { viewModel.openAccountSwitcher() },
                onOpenFooterCustomizer = { viewModel.openFooterCustomizer() },
                onCloseFooterCustomizer = { viewModel.closeFooterCustomizer() },
                onSaveFooterCustomization = { tabs, landing ->
                    viewModel.updateFooterCustomization(tabs, landing)
                },
                onUpdateSetting = { viewModel.updateSetting(it) },
                onOpenCredits = { viewModel.openCredits() },
                onRequestReset = { viewModel.requestResetSettings() },
                onDismiss = { viewModel.closeSettings() }
            )

            // Google Keep-style Account Switcher Modal (accessible from TopBar or Settings)
            AccountSwitcherModal(
                isOpen = accountSwitcherOpen,
                authState = authState,
                savedAccounts = savedAccounts,
                isOnline = isOnline,
                getNoteCountForAccount = { uid -> viewModel.getNoteCountForAccount(uid) },
                onSwitchAccount = { acc -> viewModel.switchToSavedAccount(acc) },
                onAddAccount = { viewModel.addGoogleAccount(context.findActivity()) },
                onRemoveAccount = { acc -> viewModel.removeSavedAccount(acc) },
                onSignOut = { viewModel.requestSignOut() },
                onDismiss = { viewModel.closeAccountSwitcher() }
            )

            // Label Picker Modal
            val targetLabelNote = remember(notes, labelTargetId) {
                labelTargetId?.let { id -> notes.firstOrNull { it.id == id } }
            }
            LabelPickerModal(
                isOpen = labelTargetId != null,
                currentLabel = targetLabelNote?.label,
                onApplyLabel = { viewModel.applyLabel(it) },
                onMissingText = { viewModel.showToast("Enter custom label text") },
                onDismiss = { viewModel.closeLabelModal() }
            )

            // Recovery History Modal
            HistoryModal(
                isOpen = historyNoteId != null,
                entries = historyEntries,
                onRestore = { viewModel.restoreHistoryEntry(it) },
                onDismiss = { viewModel.closeHistoryModal() }
            )

            // Download Modal
            DownloadModal(
                isOpen = downloadTargetId != null,
                onDownload = { format, theme ->
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingDownload = format to theme
                        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        viewModel.executeDownload(format, theme)
                    }
                },
                onDismiss = { viewModel.closeDownloadModal() }
            )

            // Credits Modal (above Settings)
            CreditsModal(
                isOpen = creditsOpen,
                onDismiss = { viewModel.closeCredits() }
            )

            // Confirm Dialog (always above modals)
            TzConfirmDialog(
                state = confirmDialog,
                onDismiss = { viewModel.dismissConfirm() }
            )
            } // end else (authState.isSignedIn)

            // Toast
            TzToast(
                toast = toast,
                onDismiss = { viewModel.dismissToast() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp, start = 16.dp, end = 16.dp)
            )
        }
        }
    }
}
