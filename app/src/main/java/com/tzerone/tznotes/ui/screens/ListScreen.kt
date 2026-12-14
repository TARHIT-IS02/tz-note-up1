package com.tzerone.tznotes.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.FooterTabItem
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.SortMode
import com.tzerone.tznotes.ui.components.AccountAvatar
import com.tzerone.tznotes.ui.components.FooterNavigationBar
import com.tzerone.tznotes.ui.components.NoteCard
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.components.TzTextButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.state.AuthUiState
import com.tzerone.tznotes.ui.state.TzNotesViewModel
import com.tzerone.tznotes.ui.theme.TzColors
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    viewModel: TzNotesViewModel,
    notes: List<Note>,
    notesReady: Boolean,
    authState: AuthUiState,
    currentView: AppView,
    activeTabId: String,
    sortMode: SortMode,
    settings: AppSettings,
    rawSearchInput: String,
    searchQuery: String,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    sortMenuOpen: Boolean,
    isRefreshing: Boolean,
    refreshCooldownActive: Boolean,
    onExportSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabledTabs = remember(settings.footerTabs) { settings.enabledFooterTabs() }
    val activeTab = remember(enabledTabs, activeTabId) {
        enabledTabs.firstOrNull { it.id == activeTabId } ?: settings.findTab(activeTabId)
    }
    val useSwipePager = !currentView.isFolder &&
        settings.swipeNav &&
        enabledTabs.size > 1 &&
        enabledTabs.any { it.id == activeTabId }

    var isListScrolled by remember { mutableStateOf(false) }
    var swipeHighlightTabId by remember(activeTabId) { mutableStateOf(activeTabId) }

    val visibleForSelection = remember(notes, activeTab, currentView, searchQuery, sortMode, selectionMode) {
        if (!selectionMode) emptyList()
        else viewModel.getVisibleNotesForTab(notes, activeTab, currentView, searchQuery, sortMode)
    }
    val allVisibleSelected = remember(visibleForSelection, selectedIds, selectionMode) {
        selectionMode && visibleForSelection.isNotEmpty() && visibleForSelection.all { it.id in selectedIds }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TzColors.Bg)
            .statusBarsPadding()
    ) {
        // Top bar / Selection bar / Folder banner
        when {
            selectionMode -> {
                val context = LocalContext.current
                SelectionActionBar(
                    count = selectedIds.size,
                    allSelected = allVisibleSelected,
                    onClose = { viewModel.exitSelectionMode() },
                    onSelectAll = { viewModel.toggleSelectAllVisible() },
                    onShare = { viewModel.shareSelectedNote(context) },
                    onExport = onExportSelected,
                    onPin = { viewModel.togglePinSelected() },
                    onDelete = { viewModel.requestDeleteSelected() },
                    onArchive = { viewModel.requestArchiveSelected() }
                )
            }
            currentView.isFolder -> {
                val hasTrashed = remember(notes) { notes.any { it.trashed } }
                FolderBanner(
                    title = currentView.title,
                    showEmptyTrash = currentView == AppView.TRASH && hasTrashed,
                    onBack = { viewModel.switchFooterTab(settings.resolveLandingTabId()) },
                    onEmptyTrash = { viewModel.requestEmptyTrash() }
                )
            }
            else -> {
                DefaultTopBar(
                    authState = authState,
                    searchInput = rawSearchInput,
                    sortMode = sortMode,
                    sortMenuOpen = sortMenuOpen,
                    onOpenDrawer = { viewModel.openDrawer() },
                    onOpenAccountSwitcher = { viewModel.openAccountSwitcher() },
                    onSearchChange = { viewModel.updateSearchInput(it) },
                    onClearSearch = { viewModel.clearSearch() },
                    onToggleSortMenu = { viewModel.setSortMenuOpen(!sortMenuOpen) },
                    onDismissSortMenu = { viewModel.setSortMenuOpen(false) },
                    onSelectSort = { viewModel.setSortMode(it) }
                )
            }
        }

        // Main Notes Content + FAB container
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val ptrBlocked = !settings.pullToRefresh || selectionMode || refreshCooldownActive || isRefreshing
            val latestPtrBlocked by rememberUpdatedState(ptrBlocked)
            val ptrState = rememberPullToRefreshState()

            val blockPtrConnection = remember {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        return if (latestPtrBlocked && available.y > 0f) {
                            Offset(0f, available.y)
                        } else {
                            Offset.Zero
                        }
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        return if (latestPtrBlocked && available.y > 0f) {
                            Velocity(0f, available.y)
                        } else {
                            Velocity.Zero
                        }
                    }
                }
            }

            LaunchedEffect(isRefreshing, ptrBlocked) {
                if (!isRefreshing && ptrBlocked && ptrState.distanceFraction > 0f) {
                    runCatching { ptrState.animateToHidden() }
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.triggerPullToRefresh() },
                state = ptrState,
                indicator = {
                    if (isRefreshing || !ptrBlocked) {
                        PullToRefreshDefaults.Indicator(
                            state = ptrState,
                            isRefreshing = isRefreshing,
                            containerColor = TzColors.BgElevated,
                            color = TzColors.AccentStrong,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(blockPtrConnection)
                ) {
                    if (useSwipePager) {
                        val tabIdsKey = remember(enabledTabs) { enabledTabs.map { it.id } }
                        key(tabIdsKey) {
                            val targetPage = enabledTabs.indexOfFirst { it.id == activeTabId }.coerceAtLeast(0)
                            val pagerState = rememberPagerState(
                                initialPage = targetPage,
                                pageCount = { enabledTabs.size }
                            )
                            val latestActiveTabId by rememberUpdatedState(activeTabId)
                            val latestTabs by rememberUpdatedState(enabledTabs)
                            var programmaticScrollTarget by remember { mutableStateOf<Int?>(null) }

                            LaunchedEffect(activeTabId) {
                                val idx = latestTabs.indexOfFirst { it.id == activeTabId }
                                if (idx >= 0 && idx != pagerState.currentPage) {
                                    programmaticScrollTarget = idx
                                    swipeHighlightTabId = activeTabId
                                    try {
                                        pagerState.animateScrollToPage(
                                            page = idx,
                                            animationSpec = tween(durationMillis = 190)
                                        )
                                    } finally {
                                        programmaticScrollTarget = null
                                    }
                                }
                            }

                            LaunchedEffect(pagerState) {
                                snapshotFlow { pagerState.currentPage }
                                    .distinctUntilChanged()
                                    .collect { page ->
                                        if (programmaticScrollTarget == null) {
                                            latestTabs.getOrNull(page)?.let { swipeHighlightTabId = it.id }
                                        }
                                    }
                            }

                            LaunchedEffect(pagerState) {
                                snapshotFlow { pagerState.settledPage }
                                    .distinctUntilChanged()
                                    .collect { settled ->
                                        val pending = programmaticScrollTarget
                                        if (pending != null && settled != pending) return@collect
                                        val newTab = latestTabs.getOrNull(settled)
                                        if (newTab != null && newTab.id != latestActiveTabId) {
                                            viewModel.switchFooterTab(newTab.id)
                                        }
                                    }
                            }

                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = !selectionMode,
                                beyondViewportPageCount = 1,
                                pageSpacing = 12.dp,
                                key = { idx -> enabledTabs.getOrNull(idx)?.id ?: idx },
                                modifier = Modifier.fillMaxSize()
                            ) { pageIndex ->
                                val pageTab = enabledTabs.getOrNull(pageIndex) ?: return@HorizontalPager
                                val pageAppView = pageTab.builtInType?.toAppView() ?: AppView.HOME
                                NotesPageContent(
                                    viewModel = viewModel,
                                    notes = notes,
                                    notesReady = notesReady,
                                    pageTab = pageTab,
                                    pageView = pageAppView,
                                    sortMode = sortMode,
                                    searchQuery = searchQuery,
                                    selectionMode = selectionMode,
                                    selectedIds = selectedIds,
                                    isActivePage = pageTab.id == activeTabId,
                                    onScrolledStateChange = { scrolled ->
                                        if (pageTab.id == latestActiveTabId) {
                                            isListScrolled = scrolled
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        NotesPageContent(
                            viewModel = viewModel,
                            notes = notes,
                            notesReady = notesReady,
                            pageTab = if (currentView.isFolder) null else activeTab,
                            pageView = currentView,
                            sortMode = sortMode,
                            searchQuery = searchQuery,
                            selectionMode = selectionMode,
                            selectedIds = selectedIds,
                            isActivePage = true,
                            onScrolledStateChange = { scrolled -> isListScrolled = scrolled }
                        )
                    }
                }
            }

            // FAB (+ Create a note) — hidden in Archive / Trash
            if (!currentView.isFolder) {
                CreateNoteFab(
                    compact = isListScrolled,
                    onClick = { viewModel.openEditor(null) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .then(if (enabledTabs.isEmpty()) Modifier.navigationBarsPadding() else Modifier)
                        .padding(end = 18.dp, bottom = 16.dp)
                )
            }
        }

        // Docked full-width Footer Navigation Bar
        if (!currentView.isFolder) {
            FooterNavigationBar(
                enabledTabs = enabledTabs,
                activeTabId = if (useSwipePager) swipeHighlightTabId else activeTabId,
                showLabels = settings.showFooterLabels,
                onSelectTab = { targetId ->
                    if (targetId != activeTabId) {
                        viewModel.switchFooterTab(targetId)
                    }
                }
            )
        }
    }
}

@Composable
private fun DefaultTopBar(
    authState: AuthUiState,
    searchInput: String,
    sortMode: SortMode,
    sortMenuOpen: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenAccountSwitcher: () -> Unit,
    onSearchChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onToggleSortMenu: () -> Unit,
    onDismissSortMenu: () -> Unit,
    onSelectSort: (SortMode) -> Unit
) {
    val searchFocusRequester = remember { FocusRequester() }
    val logoInteraction = remember { MutableInteractionSource() }
    val logoPressed by logoInteraction.collectIsPressedAsState()
    val logoScale by animateFloatAsState(
        targetValue = if (logoPressed) 0.9f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "logoScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Logo -> Drawer
        Box(
            modifier = Modifier
                .size(50.dp)
                .graphicsLayer {
                    scaleX = logoScale
                    scaleY = logoScale
                }
                .clip(CircleShape)
                .background(if (logoPressed) TzColors.NavHighlight else Color.Transparent)
                .clickable(
                    interactionSource = logoInteraction,
                    indication = null,
                    onClick = onOpenDrawer
                ),
            contentAlignment = Alignment.Center
        ) {
            TzIcons.BrandMark(
                modifier = Modifier.size(width = 42.dp, height = 46.dp),
                tint = TzColors.Text
            )
        }

        // Pill Search Bar
        Row(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(TzColors.BgElevated)
                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TzIcons.Search(modifier = Modifier.size(17.dp), tint = TzColors.TextMuted)
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchInput.isEmpty()) {
                    Text(
                        text = "Search notes",
                        color = TzColors.TextMuted,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = searchInput,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TzColors.Text,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.075).sp
                    ),
                    cursorBrush = SolidColor(TzColors.AccentStrong),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
                )
            }
            if (searchInput.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            onClearSearch()
                            runCatching { searchFocusRequester.requestFocus() }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    TzIcons.Close(modifier = Modifier.size(16.dp), tint = TzColors.TextMuted)
                }
            }
        }

        // Sort menu button
        Box {
            TzIconButton(
                onClick = onToggleSortMenu,
                isMenuOpen = sortMenuOpen
            ) {
                TzIcons.Sort(modifier = Modifier.size(19.dp), tint = TzColors.Text)
            }

            DropdownMenu(
                expanded = sortMenuOpen,
                onDismissRequest = onDismissSortMenu,
                offset = DpOffset(0.dp, 6.dp),
                containerColor = TzColors.BgElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .widthIn(min = 158.dp)
                    .border(1.dp, TzColors.CardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                SortMode.entries.forEach { mode ->
                    val isActive = mode == sortMode
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isActive) TzColors.NavHighlight else Color.Transparent)
                            .clickable { onSelectSort(mode) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (isActive) TzColors.NavActiveTint else TzColors.Text,
                            fontSize = 13.5.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Google Keep-style Profile Avatar with Dropdown Chevron positioned neatly beside it
        val profileName = authState.displayName?.takeIf { it.isNotBlank() } ?: "Google Account"
        val profileEmail = authState.email?.takeIf { it.isNotBlank() } ?: ""
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(TzColors.BgElevated)
                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(999.dp))
                .clickable(onClick = onOpenAccountSwitcher)
                .semantics { contentDescription = "Switch account" }
                .padding(start = 4.dp, end = 7.dp)
                .testTag("top_bar_account_switcher_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            AccountAvatar(
                photoUrl = authState.photoUrl,
                displayName = profileName,
                email = profileEmail,
                modifier = Modifier.size(30.dp)
            )
            TzIcons.ChevronDown(
                modifier = Modifier.size(13.dp),
                tint = TzColors.TextMuted
            )
        }
    }
}

@Composable
private fun SelectionActionBar(
    count: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
    onArchive: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TzIconButton(onClick = onClose, size = 36.dp) {
            TzIcons.Close(modifier = Modifier.size(20.dp), tint = TzColors.Text)
        }
        Text(
            text = "$count selected",
            color = TzColors.Text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.16).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (allSelected) TzColors.AccentWash else TzColors.Card)
                .border(
                    width = 1.dp,
                    color = if (allSelected) TzColors.AccentStrong else TzColors.CardBorder,
                    shape = RoundedCornerShape(999.dp)
                )
                .clickable(onClick = onSelectAll)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "All Select",
                color = if (allSelected) TzColors.AccentStrong else TzColors.Text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (count == 1) {
                TzIconButton(onClick = onShare, size = 36.dp) {
                    TzIcons.Share(modifier = Modifier.size(18.dp), tint = TzColors.Text)
                }
            }
            TzIconButton(onClick = onExport, size = 36.dp) {
                TzIcons.DownloadTray(modifier = Modifier.size(19.dp), tint = TzColors.Text)
            }
            TzIconButton(onClick = onPin, size = 36.dp) {
                TzIcons.Pin(modifier = Modifier.size(19.dp), tint = TzColors.Text)
            }
            TzIconButton(onClick = onDelete, size = 36.dp) {
                TzIcons.TrashBin(modifier = Modifier.size(19.dp), tint = TzColors.Text)
            }
            TzIconButton(onClick = onArchive, size = 36.dp) {
                TzIcons.ArchiveBox(modifier = Modifier.size(19.dp), tint = TzColors.Text)
            }
        }
    }
}

@Composable
private fun FolderBanner(
    title: String,
    showEmptyTrash: Boolean,
    onBack: () -> Unit,
    onEmptyTrash: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TzIconButton(onClick = onBack) {
            TzIcons.Back(modifier = Modifier.size(21.dp), tint = TzColors.Text)
        }
        Text(
            text = title,
            color = TzColors.Text,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.2).sp,
            modifier = Modifier.weight(1f)
        )
        if (showEmptyTrash) {
            TzTextButton(
                text = "Empty trash",
                isDanger = true,
                onClick = onEmptyTrash
            )
        }
    }
}

@Composable
private fun NotesPageContent(
    viewModel: TzNotesViewModel,
    notes: List<Note>,
    notesReady: Boolean,
    pageTab: FooterTabItem?,
    pageView: AppView,
    sortMode: SortMode,
    searchQuery: String,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    isActivePage: Boolean = true,
    onScrolledStateChange: (Boolean) -> Unit
) {
    val gridState = rememberLazyStaggeredGridState()
    val isScrolled by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 48
        }
    }

    LaunchedEffect(isScrolled, isActivePage) {
        if (isActivePage) {
            onScrolledStateChange(isScrolled)
        }
    }

    val list = remember(notes, pageTab, pageView, searchQuery, sortMode) {
        viewModel.getVisibleNotesForTab(notes, pageTab, pageView, searchQuery, sortMode)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columnCount = when {
            maxWidth >= 600.dp -> 3
            maxWidth < 340.dp -> 1
            else -> 2
        }

        if (!notesReady || list.isEmpty()) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columnCount),
                state = gridState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 92.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyStateBox(
                        message = if (!notesReady) "Loading your notes…" else viewModel.getEmptyMessageForTab(pageTab, pageView, searchQuery)
                    )
                }
            }
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columnCount),
                state = gridState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 92.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalItemSpacing = 10.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = list,
                    key = { it.id },
                    contentType = { "note_card" }
                ) { note ->
                    NoteCard(
                        note = note,
                        forView = pageView,
                        isSelectionMode = selectionMode,
                        isSelected = selectionMode && note.id in selectedIds,
                        onClick = {
                            if (selectionMode && !pageView.isFolder) {
                                viewModel.toggleSelect(note.id)
                            } else {
                                viewModel.openEditor(note.id)
                            }
                        },
                        onLongClick = {
                            viewModel.enterSelectionMode(note.id)
                        },
                        onRestoreOrUnarchive = if (pageView == AppView.ARCHIVE) {
                            { viewModel.requestUnarchive(note.id) }
                        } else if (pageView == AppView.TRASH) {
                            { viewModel.requestRestoreFromTrash(note.id) }
                        } else null,
                        onDelete = if (pageView == AppView.ARCHIVE) {
                            { viewModel.requestMoveToTrash(note.id) }
                        } else if (pageView == AppView.TRASH) {
                            { viewModel.requestPermanentDelete(note.id) }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStateBox(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 110.dp, start = 30.dp, end = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TzIcons.EmptyNotesIllustration(
            modifier = Modifier.size(72.dp),
            tint = TzColors.TextFaint.copy(alpha = 0.55f)
        )
        Text(
            text = message,
            color = TzColors.TextFaint.copy(alpha = 0.85f),
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 240.dp)
        )
    }
}

@Composable
private fun CreateNoteFab(
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "fabScale"
    )
    val startPad by animateDpAsState(
        targetValue = if (compact) 16.dp else 18.dp,
        animationSpec = tween(220),
        label = "fabStartPad"
    )
    val endPad by animateDpAsState(
        targetValue = if (compact) 16.dp else 20.dp,
        animationSpec = tween(220),
        label = "fabEndPad"
    )

    Row(
        modifier = modifier
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(10.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(if (pressed) TzColors.AccentStrong else TzColors.Accent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(start = startPad, end = endPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TzIcons.Plus(modifier = Modifier.size(20.dp), tint = TzColors.OnAccent)
        AnimatedVisibility(
            visible = !compact,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(120))
        ) {
            Row {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Create a note",
                    color = TzColors.OnAccent,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
            }
        }
    }
}
