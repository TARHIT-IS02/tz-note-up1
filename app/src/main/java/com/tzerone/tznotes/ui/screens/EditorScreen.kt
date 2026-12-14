package com.tzerone.tznotes.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.components.TzLabelBadge
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.state.EditorUiState
import com.tzerone.tznotes.ui.state.TzNotesViewModel
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditorScreen(
    viewModel: TzNotesViewModel,
    state: EditorUiState,
    activeNote: Note?,
    currentView: AppView,
    settings: AppSettings,
    menuOpen: Boolean,
    bodySelection: TextRange,
    onBodySelectionChange: (TextRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val textToolbar = LocalTextToolbar.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    val titleFocusRequester = remember { FocusRequester() }
    val bodyFocusRequester = remember { FocusRequester() }
    val codeTopFocusRequester = remember { FocusRequester() }
    val codeMiddleFocusRequester = remember { FocusRequester() }
    val codeBottomFocusRequester = remember { FocusRequester() }

    val titleBringIntoView = remember { BringIntoViewRequester() }
    val bodyBringIntoView = remember { BringIntoViewRequester() }
    val codeMiddleBringIntoView = remember { BringIntoViewRequester() }

    var focusedCodeZone by remember(state.sessionKey) { mutableIntStateOf(1) }

    var titleFocused by remember { mutableStateOf(false) }
    var bodyFocused by remember { mutableStateOf(false) }
    var codeMiddleFocused by remember { mutableStateOf(false) }

    var titleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var bodyLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var codeMiddleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    val scrollState = rememberScrollState()
    var viewportTopInRoot by remember { mutableFloatStateOf(0f) }
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    var titlePosInRoot by remember { mutableStateOf(Offset.Zero) }
    var bodyPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var codeMiddlePosInRoot by remember { mutableStateOf(Offset.Zero) }

    val titleGuard = remember(state.sessionKey) { DoubleTapSelectionGuard() }
    val bodyGuard = remember(state.sessionKey) { DoubleTapSelectionGuard() }
    val codeTopGuard = remember(state.sessionKey) { DoubleTapSelectionGuard() }
    val codeMiddleGuard = remember(state.sessionKey) { DoubleTapSelectionGuard() }
    val codeBottomGuard = remember(state.sessionKey) { DoubleTapSelectionGuard() }

    var titleFieldValue by remember(state.sessionKey) {
        val clamped = state.title.take(Note.MAX_TITLE_LENGTH)
        mutableStateOf(TextFieldValue(clamped, TextRange(clamped.length)))
    }
    var bodyFieldValue by remember(state.sessionKey) {
        mutableStateOf(TextFieldValue(state.body, TextRange(0)))
    }
    var codeTopFieldValue by remember(state.sessionKey) {
        mutableStateOf(TextFieldValue(state.codeTop, TextRange(state.codeTop.length)))
    }
    var codeMiddleFieldValue by remember(state.sessionKey) {
        mutableStateOf(TextFieldValue(state.codeMiddle, TextRange(0)))
    }
    var codeBottomFieldValue by remember(state.sessionKey) {
        mutableStateOf(TextFieldValue(state.codeBottom, TextRange(state.codeBottom.length)))
    }

    val hasTextSelection = !titleFieldValue.selection.collapsed ||
        !bodyFieldValue.selection.collapsed ||
        !codeTopFieldValue.selection.collapsed ||
        !codeMiddleFieldValue.selection.collapsed ||
        !codeBottomFieldValue.selection.collapsed

    fun collapseOtherSelections(activeTag: String) {
        if (activeTag != "title" && !titleFieldValue.selection.collapsed) {
            titleFieldValue = titleFieldValue.copy(selection = TextRange(titleFieldValue.selection.end))
        }
        if (activeTag != "body" && !bodyFieldValue.selection.collapsed) {
            val end = bodyFieldValue.selection.end
            bodyFieldValue = bodyFieldValue.copy(selection = TextRange(end))
            onBodySelectionChange(TextRange(end))
        }
        if (activeTag != "codeTop" && !codeTopFieldValue.selection.collapsed) {
            codeTopFieldValue = codeTopFieldValue.copy(selection = TextRange(codeTopFieldValue.selection.end))
        }
        if (activeTag != "codeMiddle" && !codeMiddleFieldValue.selection.collapsed) {
            val end = codeMiddleFieldValue.selection.end
            codeMiddleFieldValue = codeMiddleFieldValue.copy(selection = TextRange(end))
            onBodySelectionChange(TextRange(end))
        }
        if (activeTag != "codeBottom" && !codeBottomFieldValue.selection.collapsed) {
            codeBottomFieldValue = codeBottomFieldValue.copy(selection = TextRange(codeBottomFieldValue.selection.end))
        }
    }

    fun clearPreviewSelections() {
        titleGuard.clear()
        bodyGuard.clear()
        codeTopGuard.clear()
        codeMiddleGuard.clear()
        codeBottomGuard.clear()
        if (!titleFieldValue.selection.collapsed || titleFieldValue.selection != TextRange.Zero) {
            titleFieldValue = titleFieldValue.copy(selection = TextRange.Zero, composition = null)
        }
        if (!bodyFieldValue.selection.collapsed || bodyFieldValue.selection != TextRange.Zero) {
            bodyFieldValue = bodyFieldValue.copy(selection = TextRange.Zero, composition = null)
        }
        if (!codeTopFieldValue.selection.collapsed || codeTopFieldValue.selection != TextRange.Zero) {
            codeTopFieldValue = codeTopFieldValue.copy(selection = TextRange.Zero, composition = null)
        }
        if (!codeMiddleFieldValue.selection.collapsed || codeMiddleFieldValue.selection != TextRange.Zero) {
            codeMiddleFieldValue = codeMiddleFieldValue.copy(selection = TextRange.Zero, composition = null)
        }
        if (!codeBottomFieldValue.selection.collapsed || codeBottomFieldValue.selection != TextRange.Zero) {
            codeBottomFieldValue = codeBottomFieldValue.copy(selection = TextRange.Zero, composition = null)
        }
        onBodySelectionChange(TextRange.Zero)
        textToolbar.hide()
        focusManager.clearFocus(force = true)
    }

    LaunchedEffect(state.title) {
        val clamped = state.title.take(Note.MAX_TITLE_LENGTH)
        if (titleFieldValue.text != clamped) {
            val pos = titleFieldValue.selection.end.coerceIn(0, clamped.length)
            titleFieldValue = TextFieldValue(clamped, TextRange(pos))
        }
    }

    LaunchedEffect(state.codeTop, state.codeBottom, state.isCode) {
        if (state.isCode) {
            if (codeTopFieldValue.text != state.codeTop) {
                val delta = (state.codeTop.length - codeTopFieldValue.text.length).coerceAtLeast(0)
                val base = codeTopFieldValue.selection.min.coerceIn(0, state.codeTop.length)
                val pos = (base + delta).coerceIn(0, state.codeTop.length)
                codeTopFieldValue = TextFieldValue(state.codeTop, TextRange(pos))
            }
            if (codeBottomFieldValue.text != state.codeBottom) {
                val delta = (state.codeBottom.length - codeBottomFieldValue.text.length).coerceAtLeast(0)
                val base = codeBottomFieldValue.selection.min.coerceIn(0, state.codeBottom.length)
                val pos = (base + delta).coerceIn(0, state.codeBottom.length)
                codeBottomFieldValue = TextFieldValue(state.codeBottom, TextRange(pos))
            }
        }
    }

    LaunchedEffect(state.body, state.codeMiddle, state.activeSelection, state.isCode) {
        val targetSel = state.activeSelection?.let {
            val len = if (state.isCode) state.codeMiddle.length else state.body.length
            TextRange(it.start.coerceIn(0, len), it.end.coerceIn(0, len))
        }
        if (state.isCode) {
            if (codeMiddleFieldValue.text != state.codeMiddle || (targetSel != null && codeMiddleFieldValue.selection != targetSel)) {
                val nextSel = targetSel ?: TextRange(
                    codeMiddleFieldValue.selection.start.coerceIn(0, state.codeMiddle.length),
                    codeMiddleFieldValue.selection.end.coerceIn(0, state.codeMiddle.length)
                )
                codeMiddleFieldValue = TextFieldValue(state.codeMiddle, nextSel)
                onBodySelectionChange(nextSel)
                if (targetSel != null && !targetSel.collapsed) {
                    runCatching { codeMiddleFocusRequester.requestFocus() }
                }
            }
        } else {
            if (bodyFieldValue.text != state.body || (targetSel != null && bodyFieldValue.selection != targetSel)) {
                val nextSel = targetSel ?: TextRange(
                    bodyFieldValue.selection.start.coerceIn(0, state.body.length),
                    bodyFieldValue.selection.end.coerceIn(0, state.body.length)
                )
                bodyFieldValue = TextFieldValue(state.body, nextSel)
                onBodySelectionChange(nextSel)
                if (targetSel != null && !targetSel.collapsed) {
                    runCatching { bodyFocusRequester.requestFocus() }
                }
            }
        }
    }

    CursorAutoScrollEffect(
        bringIntoViewRequester = titleBringIntoView,
        layoutResult = titleLayout,
        fieldValue = titleFieldValue,
        isFocused = titleFocused,
        readOnly = !state.isEditing,
        imeVisible = imeVisible
    )
    CursorAutoScrollEffect(
        bringIntoViewRequester = bodyBringIntoView,
        layoutResult = bodyLayout,
        fieldValue = bodyFieldValue,
        isFocused = bodyFocused,
        readOnly = !state.isEditing,
        imeVisible = imeVisible
    )
    CursorAutoScrollEffect(
        bringIntoViewRequester = codeMiddleBringIntoView,
        layoutResult = codeMiddleLayout,
        fieldValue = codeMiddleFieldValue,
        isFocused = codeMiddleFocused,
        readOnly = false,
        imeVisible = imeVisible
    )

    LaunchedEffect(state.sessionKey) {
        if (state.isOpen && state.isNew) {
            delay(60L)
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    val isPreviewMode = !state.isNew && !state.isEditing
    val label = remember(activeNote?.label) { activeNote?.label?.normalized() }
    val isTrash = currentView == AppView.TRASH || state.trashed
    val deleteLabel = if (isTrash) "Delete forever" else "Delete note"
    val archiveLabel = if (state.archived) "Unarchive note" else "Archive note"

    val showEditFab = isPreviewMode &&
        settings.fabEdit &&
        !hasTextSelection &&
        !imeVisible

    val showPasteAction = settings.fabPaste &&
        !hasTextSelection &&
        (state.isNew || state.isEditing || state.isCode)
    val showCopyAction = !state.isNew &&
        settings.fabCopy &&
        !hasTextSelection
    val showRightActionGroup = showPasteAction || showCopyAction

    val editFabBottom by animateDpAsState(
        targetValue = if (settings.wordCount) 56.dp else 22.dp,
        animationSpec = tween(200),
        label = "editFabBottom"
    )
    val rightFabBottom by animateDpAsState(
        targetValue = when {
            imeVisible && settings.wordCount -> 48.dp
            imeVisible -> 14.dp
            settings.wordCount -> 56.dp
            else -> 22.dp
        },
        animationSpec = tween(200),
        label = "rightFabBottom"
    )

    val highlightAccent = TzColors.Accent
    val highlightOnAccent = TzColors.OnAccent
    val normalTextColor = TzColors.Text
    val mutedTextColor = TzColors.TextMuted
    val codeSurfaceColor = TzColors.SubtleSurface
    val hasCustomAccent = remember(settings.accentColorHex) {
        !settings.accentColorHex.equals(AppSettings.DEFAULT_ACCENT_HEX, ignoreCase = true)
    }
    val listNumberColor = if (hasCustomAccent) TzColors.AccentStrong else normalTextColor

    val codeHighlightTransformation = remember(state.searchHighlights, highlightAccent, highlightOnAccent) {
        SearchHighlightTransformation(state.searchHighlights, highlightAccent, highlightOnAccent)
    }
    val bodyVisualTransformation = remember(
        isPreviewMode,
        state.isCode,
        state.searchHighlights,
        highlightAccent,
        highlightOnAccent,
        normalTextColor,
        mutedTextColor,
        listNumberColor,
        codeSurfaceColor
    ) {
        MarkdownPreviewTransformation(
            enabled = isPreviewMode && !state.isCode,
            normalTextColor = normalTextColor,
            mutedTextColor = mutedTextColor,
            listNumberColor = listNumberColor,
            codeSurfaceColor = codeSurfaceColor,
            searchRanges = state.searchHighlights,
            highlightBg = highlightAccent,
            highlightText = highlightOnAccent
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TzColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Editor Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                TzIconButton(onClick = { viewModel.closeEditor(save = true) }) {
                    TzIcons.Back(modifier = Modifier.size(21.dp), tint = TzColors.Text)
                }

                Spacer(modifier = Modifier.weight(1f))

                TzIconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
                    TzIcons.Undo(modifier = Modifier.size(20.dp), tint = TzColors.Text)
                }

                TzIconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
                    TzIcons.Redo(modifier = Modifier.size(20.dp), tint = TzColors.Text)
                }

                TzIconButton(onClick = { viewModel.openSearchModal() }) {
                    TzIcons.Search(modifier = Modifier.size(20.dp), tint = TzColors.Text)
                }

                if (settings.aiFormat) {
                    TzIconButton(onClick = { viewModel.formatEditorWithAi(focusedCodeZone) }) {
                        TzIcons.Sparkles(modifier = Modifier.size(20.dp), tint = TzColors.Text)
                    }
                }

                TzIconButton(onClick = { viewModel.toggleEditorPin() }) {
                    TzIcons.Pin(
                        modifier = Modifier.size(20.dp),
                        tint = if (state.pinned) TzColors.Pin else TzColors.Text
                    )
                }

                Box {
                    TzIconButton(
                        onClick = { viewModel.setEditorMenuOpen(!menuOpen) },
                        isMenuOpen = menuOpen
                    ) {
                        TzIcons.MoreVert(modifier = Modifier.size(20.dp), tint = TzColors.Text)
                    }

                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { viewModel.setEditorMenuOpen(false) },
                        offset = DpOffset(0.dp, 6.dp),
                        containerColor = TzColors.BgElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .widthIn(min = 172.dp)
                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        EditorMenuItem(label = "Label", onClick = { viewModel.openLabelFromEditor() }) { tint ->
                            TzIcons.LabelTag(modifier = Modifier.size(18.dp), tint = tint)
                        }
                        EditorMenuItem(label = "History", onClick = { viewModel.openHistoryFromEditor() }) { tint ->
                            TzIcons.HistoryClock(modifier = Modifier.size(18.dp), tint = tint)
                        }
                        EditorMenuItem(label = "Download", onClick = { viewModel.openDownloadFromEditor() }) { tint ->
                            TzIcons.DownloadTray(modifier = Modifier.size(18.dp), tint = tint)
                        }
                        EditorMenuItem(label = "Share", onClick = { viewModel.shareFromEditor(context) }) { tint ->
                            TzIcons.Share(modifier = Modifier.size(18.dp), tint = tint)
                        }
                        if (!isTrash) {
                            EditorMenuItem(label = archiveLabel, onClick = { viewModel.requestArchiveFromEditor() }) { tint ->
                                TzIcons.ArchiveBox(modifier = Modifier.size(18.dp), tint = tint)
                            }
                        }
                        EditorMenuItem(label = deleteLabel, isDanger = true, onClick = { viewModel.requestDeleteFromEditor() }) { tint ->
                            TzIcons.TrashBin(modifier = Modifier.size(18.dp), tint = tint)
                        }
                        EditorMenuItem(label = "Clear note", isDanger = true, onClick = { viewModel.requestClearNoteFromEditor() }) { tint ->
                            TzIcons.ClearNote(modifier = Modifier.size(18.dp), tint = tint)
                        }
                    }
                }
            }

            // Editor Scrollable Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { viewportTopInRoot = it.positionInRoot().y }
                    .onSizeChanged { viewportHeightPx = it.height.toFloat() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .pointerInput(isPreviewMode) {
                            if (isPreviewMode) {
                                detectTapGestures(onTap = { clearPreviewSelections() })
                            }
                        }
                        .padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 116.dp)
                ) {
                    val handleTitleChange: (TextFieldValue) -> Unit = { nextVal ->
                        val rawClamped = nextVal.text.take(Note.MAX_TITLE_LENGTH)
                        val baseVal = if (rawClamped.length == nextVal.text.length) {
                            nextVal
                        } else {
                            nextVal.copy(
                                text = rawClamped,
                                selection = TextRange(
                                    nextVal.selection.start.coerceIn(0, rawClamped.length),
                                    nextVal.selection.end.coerceIn(0, rawClamped.length)
                                )
                            )
                        }
                        val guarded = titleGuard.filter(titleFieldValue, baseVal)
                        val prevText = titleFieldValue.text
                        titleFieldValue = guarded
                        if (guarded.text != prevText) {
                            viewModel.onTitleChanged(guarded.text)
                        }
                    }

                    // Title field (max 200 characters) + Preview badges row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectableTextContainer(
                            fieldValue = titleFieldValue,
                            layoutResult = titleLayout,
                            isFocused = titleFocused,
                            readOnly = !state.isEditing,
                            focusRequester = titleFocusRequester,
                            scrollState = scrollState,
                            fieldPosInRoot = titlePosInRoot,
                            viewportTopInRoot = viewportTopInRoot,
                            viewportHeightPx = viewportHeightPx,
                            guard = titleGuard,
                            maxLength = Note.MAX_TITLE_LENGTH,
                            onApplyValue = { updated ->
                                collapseOtherSelections("title")
                                titleFieldValue = updated
                            },
                            onTextEdited = handleTitleChange,
                            onClearPreviewSelection = if (isPreviewMode) ::clearPreviewSelections else null,
                            onCopiedToast = null,
                            modifier = Modifier.weight(1f)
                        ) { touchModifier ->
                            if (titleFieldValue.text.isEmpty()) {
                                Text(
                                    text = "Title",
                                    style = TzTypography.EditorTitle,
                                    color = TzColors.TextFaint
                                )
                            }
                            BasicTextField(
                                value = titleFieldValue,
                                onValueChange = handleTitleChange,
                                readOnly = !state.isEditing,
                                textStyle = TzTypography.EditorTitle.copy(color = TzColors.Text),
                                cursorBrush = SolidColor(if (state.isEditing) TzColors.AccentStrong else Color.Transparent),
                                onTextLayout = { titleLayout = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { titlePosInRoot = it.positionInRoot() }
                                    .then(touchModifier)
                                    .bringIntoViewRequester(titleBringIntoView)
                                    .focusRequester(titleFocusRequester)
                                    .onFocusChanged {
                                        titleFocused = it.isFocused
                                        if (it.isFocused) collapseOtherSelections("title")
                                    }
                            )
                        }

                        if (isPreviewMode || label != null) {
                            Row(
                                modifier = Modifier.padding(top = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isPreviewMode) {
                                    ReadPreviewBadge()
                                }
                                if (label != null) {
                                    TzLabelBadge(
                                        label = label,
                                        minHeight = 24.dp,
                                        fontSizeSp = 10f
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = TzColors.CardBorder)
                    Spacer(modifier = Modifier.height(16.dp))

                    if (state.isCode) {
                        CodeZoneField(
                            value = codeTopFieldValue,
                            onValueChange = { nextVal ->
                                val prevText = codeTopFieldValue.text
                                val autoList = SmartListContinuation.applyIfEnterInserted(codeTopFieldValue, nextVal)
                                codeTopFieldValue = autoList
                                if (autoList.text != prevText) {
                                    viewModel.onCodeTopChanged(autoList.text)
                                }
                            },
                            onSelectionOnlyChange = { updated ->
                                collapseOtherSelections("codeTop")
                                codeTopFieldValue = updated
                            },
                            placeholder = "Header / prefix instructions...",
                            readOnly = !state.isEditing,
                            minHeightDp = 76,
                            focusRequester = codeTopFocusRequester,
                            imeVisible = imeVisible,
                            scrollState = scrollState,
                            viewportTopInRoot = viewportTopInRoot,
                            viewportHeightPx = viewportHeightPx,
                            guard = codeTopGuard,
                            onClearPreviewSelection = if (isPreviewMode) ::clearPreviewSelections else null,
                            onFocused = {
                                focusedCodeZone = 0
                                collapseOtherSelections("codeTop")
                            },
                            onCopiedToast = null
                        )

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = TzColors.CardBorder,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        val handleCodeMiddleChange: (TextFieldValue) -> Unit = { nextVal ->
                            val guarded = codeMiddleGuard.filter(codeMiddleFieldValue, nextVal)
                            val prevText = codeMiddleFieldValue.text
                            codeMiddleFieldValue = guarded
                            onBodySelectionChange(guarded.selection)
                            if (guarded.text != prevText) {
                                viewModel.onCodeMiddleChanged(guarded.text)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(TzColors.SubtleSurface)
                                .border(1.dp, TzColors.SubtleBorder, RoundedCornerShape(12.dp))
                        ) {
                            SelectableTextContainer(
                                fieldValue = codeMiddleFieldValue,
                                layoutResult = codeMiddleLayout,
                                isFocused = codeMiddleFocused,
                                readOnly = false,
                                focusRequester = codeMiddleFocusRequester,
                                scrollState = scrollState,
                                fieldPosInRoot = codeMiddlePosInRoot,
                                viewportTopInRoot = viewportTopInRoot,
                                viewportHeightPx = viewportHeightPx,
                                guard = codeMiddleGuard,
                                onApplyValue = { updated ->
                                    collapseOtherSelections("codeMiddle")
                                    codeMiddleFieldValue = updated
                                    onBodySelectionChange(updated.selection)
                                },
                                onTextEdited = handleCodeMiddleChange,
                                onClearPreviewSelection = if (isPreviewMode) ::clearPreviewSelections else null,
                                onCopiedToast = null,
                                modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 20.dp, end = 56.dp)
                            ) { touchModifier ->
                                if (codeMiddleFieldValue.text.isEmpty()) {
                                    Text(
                                        text = "Tap to paste or edit middle snippet...",
                                        style = TzTypography.CodeZoneBody,
                                        color = TzColors.TextFaint
                                    )
                                }
                                BasicTextField(
                                    value = codeMiddleFieldValue,
                                    onValueChange = handleCodeMiddleChange,
                                    readOnly = false,
                                    visualTransformation = codeHighlightTransformation,
                                    textStyle = TzTypography.CodeZoneBody.copy(color = TzColors.Text),
                                    cursorBrush = SolidColor(TzColors.AccentStrong),
                                    onTextLayout = { codeMiddleLayout = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 110.dp)
                                        .onGloballyPositioned { codeMiddlePosInRoot = it.positionInRoot() }
                                        .then(touchModifier)
                                        .bringIntoViewRequester(codeMiddleBringIntoView)
                                        .focusRequester(codeMiddleFocusRequester)
                                        .onFocusChanged {
                                            codeMiddleFocused = it.isFocused
                                            if (it.isFocused) {
                                                focusedCodeZone = 1
                                                collapseOtherSelections("codeMiddle")
                                            }
                                        }
                                )
                            }

                            if (state.codeMiddle.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 8.dp)
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(TzColors.DangerWash)
                                        .border(1.dp, TzColors.Danger.copy(alpha = 0.35f), CircleShape)
                                        .clickable {
                                            codeMiddleFieldValue = TextFieldValue("", TextRange.Zero)
                                            onBodySelectionChange(TextRange.Zero)
                                            viewModel.clearCodeMiddle()
                                            runCatching { codeMiddleFocusRequester.requestFocus() }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    TzIcons.TrashBin(
                                        modifier = Modifier.size(18.dp),
                                        tint = TzColors.Danger
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = TzColors.CardBorder,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        CodeZoneField(
                            value = codeBottomFieldValue,
                            onValueChange = { nextVal ->
                                val prevText = codeBottomFieldValue.text
                                val autoList = SmartListContinuation.applyIfEnterInserted(codeBottomFieldValue, nextVal)
                                codeBottomFieldValue = autoList
                                if (autoList.text != prevText) {
                                    viewModel.onCodeBottomChanged(autoList.text)
                                }
                            },
                            onSelectionOnlyChange = { updated ->
                                collapseOtherSelections("codeBottom")
                                codeBottomFieldValue = updated
                            },
                            placeholder = "Footer / suffix instructions...",
                            readOnly = !state.isEditing,
                            minHeightDp = 76,
                            focusRequester = codeBottomFocusRequester,
                            imeVisible = imeVisible,
                            scrollState = scrollState,
                            viewportTopInRoot = viewportTopInRoot,
                            viewportHeightPx = viewportHeightPx,
                            guard = codeBottomGuard,
                            onClearPreviewSelection = if (isPreviewMode) ::clearPreviewSelections else null,
                            onFocused = {
                                focusedCodeZone = 2
                                collapseOtherSelections("codeBottom")
                            },
                            onCopiedToast = null
                        )
                    } else {
                        val handleBodyChange: (TextFieldValue) -> Unit = { nextVal ->
                            val guarded = bodyGuard.filter(bodyFieldValue, nextVal)
                            val autoList = SmartListContinuation.applyIfEnterInserted(bodyFieldValue, guarded)
                            val prevText = bodyFieldValue.text
                            bodyFieldValue = autoList
                            onBodySelectionChange(autoList.selection)
                            if (autoList.text != prevText) {
                                viewModel.onBodyChanged(autoList.text)
                            }
                        }

                        SelectableTextContainer(
                            fieldValue = bodyFieldValue,
                            layoutResult = bodyLayout,
                            isFocused = bodyFocused,
                            readOnly = !state.isEditing,
                            focusRequester = bodyFocusRequester,
                            scrollState = scrollState,
                            fieldPosInRoot = bodyPosInRoot,
                            viewportTopInRoot = viewportTopInRoot,
                            viewportHeightPx = viewportHeightPx,
                            guard = bodyGuard,
                            onApplyValue = { updated ->
                                collapseOtherSelections("body")
                                bodyFieldValue = updated
                                onBodySelectionChange(updated.selection)
                            },
                            onTextEdited = handleBodyChange,
                            onClearPreviewSelection = if (isPreviewMode) ::clearPreviewSelections else null,
                            onCopiedToast = null
                        ) { touchModifier ->
                            if (bodyFieldValue.text.isEmpty()) {
                                Text(
                                    text = "Note",
                                    style = TzTypography.EditorBody,
                                    color = TzColors.TextFaint
                                )
                            }
                            BasicTextField(
                                value = bodyFieldValue,
                                onValueChange = handleBodyChange,
                                readOnly = !state.isEditing,
                                visualTransformation = bodyVisualTransformation,
                                textStyle = TzTypography.EditorBody.copy(color = TzColors.Text),
                                cursorBrush = SolidColor(if (state.isEditing) TzColors.AccentStrong else Color.Transparent),
                                onTextLayout = { bodyLayout = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 340.dp)
                                    .onGloballyPositioned { bodyPosInRoot = it.positionInRoot() }
                                    .then(touchModifier)
                                    .bringIntoViewRequester(bodyBringIntoView)
                                    .focusRequester(bodyFocusRequester)
                                    .onFocusChanged {
                                        bodyFocused = it.isFocused
                                        if (it.isFocused) collapseOtherSelections("body")
                                    }
                            )
                        }
                    }
                }


            }

            if (settings.wordCount) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 10.dp)
                        .alpha(0.82f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val wordText = if (state.wordCount == 1) "1 word" else "${state.wordCount} words"
                    val charText = if (state.charCount == 1) "1 character" else "${state.charCount} characters"
                    Text(
                        text = wordText,
                        color = TzColors.TextFaint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "·",
                        color = TzColors.TextFaint.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                    Text(
                        text = charText,
                        color = TzColors.TextFaint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showEditFab,
            enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { 20 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { 20 },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = editFabBottom)
        ) {
            FloatingEditPill(
                onClick = {
                    viewModel.enterEditMode()
                    if (state.isCode) {
                        val visibleMidOffset = if (scrollState.value > 0 && codeMiddleLayout != null && codeMiddlePosInRoot.y < viewportTopInRoot) {
                            val yInField = (viewportTopInRoot - codeMiddlePosInRoot.y + 24f).coerceAtLeast(0f)
                            codeMiddleLayout?.getOffsetForPosition(Offset(0f, yInField))
                        } else null
                        if (visibleMidOffset != null) {
                            val safeOffset = visibleMidOffset.coerceIn(0, codeMiddleFieldValue.text.length)
                            codeMiddleFieldValue = codeMiddleFieldValue.copy(selection = TextRange(safeOffset))
                            runCatching { codeMiddleFocusRequester.requestFocus() }
                        } else {
                            runCatching { codeTopFocusRequester.requestFocus() }
                        }
                    } else {
                        if (scrollState.value > 0 && bodyLayout != null && bodyFieldValue.selection == TextRange.Zero) {
                            val yInField = (viewportTopInRoot - bodyPosInRoot.y + 24f).coerceAtLeast(0f)
                            val offset = bodyLayout?.getOffsetForPosition(Offset(0f, yInField))
                                ?.coerceIn(0, bodyFieldValue.text.length) ?: 0
                            bodyFieldValue = bodyFieldValue.copy(selection = TextRange(offset))
                            onBodySelectionChange(TextRange(offset))
                        }
                        runCatching { bodyFocusRequester.requestFocus() }
                    }
                }
            )
        }

        val triggerPaste: () -> Unit = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip
            val clipText = if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
            } else ""
            if (clipText.isNotEmpty()) {
                if (state.isCode) {
                    val targetField = if (state.isEditing) focusedCodeZone else 1
                    val targetSelection = when (targetField) {
                        0 -> codeTopFieldValue.selection
                        2 -> codeBottomFieldValue.selection
                        else -> codeMiddleFieldValue.selection
                    }
                    viewModel.pasteIntoEditor(
                        clipText = clipText,
                        activeField = targetField,
                        selectionStart = targetSelection.start,
                        selectionEnd = targetSelection.end
                    )
                } else {
                    viewModel.pasteIntoEditor(
                        clipText = clipText,
                        activeField = 1,
                        selectionStart = bodyFieldValue.selection.start,
                        selectionEnd = bodyFieldValue.selection.end
                    )
                }
            }
        }

        val triggerCopy: () -> Unit = {
            val textToCopy = if (state.isCode) {
                Note.combineCodeParts(state.codeTop, state.codeMiddle, state.codeBottom)
            } else {
                state.body
            }
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("TZ Notes", textToCopy))
        }

        AnimatedVisibility(
            visible = showRightActionGroup,
            enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { 22 },
            exit = fadeOut(tween(200)) + slideOutVertically(tween(220)) { 22 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = rightFabBottom)
        ) {
            if (showPasteAction && !showCopyAction) {
                FloatingPastePill(onClick = triggerPaste)
            } else {
                val shape = RoundedCornerShape(999.dp)
                Row(
                    modifier = Modifier
                        .shadow(16.dp, shape)
                        .clip(shape)
                        .background(TzColors.BgElevated)
                        .border(1.dp, TzColors.CardBorder, shape)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showPasteAction) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(TzColors.Accent)
                                .clickable(onClick = triggerPaste),
                            contentAlignment = Alignment.Center
                        ) {
                            TzIcons.PasteClipboard(
                                modifier = Modifier.size(19.dp),
                                tint = TzColors.OnAccent
                            )
                        }
                    }

                    if (showCopyAction) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .clickable(onClick = triggerCopy),
                            contentAlignment = Alignment.Center
                        ) {
                            TzIcons.CopySquares(
                                modifier = Modifier.size(19.dp),
                                tint = TzColors.Text
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadPreviewBadge() {
    Box(
        modifier = Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(TzColors.SubtleSurface)
            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "READ PREVIEW",
            color = TzColors.TextMuted,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}
