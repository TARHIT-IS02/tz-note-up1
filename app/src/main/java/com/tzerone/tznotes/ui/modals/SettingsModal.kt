package com.tzerone.tznotes.ui.modals

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tzerone.tznotes.data.model.FooterPresetIcon
import com.tzerone.tznotes.data.model.FooterTabItem
import com.tzerone.tznotes.data.model.SavedAccount
import com.tzerone.tznotes.data.model.ThemeMode
import com.tzerone.tznotes.domain.ColorUtils
import com.tzerone.tznotes.ui.components.AccountAvatar
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.components.TzSwitch
import com.tzerone.tznotes.ui.components.TzTextButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.state.AuthUiState
import com.tzerone.tznotes.ui.theme.TzColors
import java.util.UUID

private val ACCENT_PRESETS = listOf(
    AppSettings.DEFAULT_ACCENT_HEX,
    "#5F76FF",
    "#8B5CF6",
    "#22D3EE",
    "#16995F",
    "#E5484D",
    "#F5A623",
    "#EC4899"
)

@Composable
fun SettingsModal(
    isOpen: Boolean,
    settings: AppSettings,
    authState: AuthUiState,
    savedAccounts: List<SavedAccount>,
    isOnline: Boolean,
    footerCustomizerOpen: Boolean,
    onOpenAccountSwitcher: () -> Unit,
    onOpenFooterCustomizer: () -> Unit,
    onCloseFooterCustomizer: () -> Unit,
    onSaveFooterCustomization: (List<FooterTabItem>, String) -> Unit,
    onUpdateSetting: ((AppSettings) -> AppSettings) -> Unit,
    onOpenCredits: () -> Unit,
    onRequestReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var showAccentPicker by remember(isOpen) { mutableStateOf(false) }

    AnimatedVisibility(
        visible = isOpen,
        enter = fadeIn(tween(170)) + slideInHorizontally(tween(220)) { it / 6 },
        exit = fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 6 }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TzColors.Bg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Full-screen Settings Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TzIconButton(onClick = onDismiss) {
                        TzIcons.Back(modifier = Modifier.size(21.dp), tint = TzColors.Text)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Settings",
                            color = TzColors.Text,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.25).sp
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)

                // Vertically stacked Settings Sections
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // 1. ACCOUNT
                    SettingsSection("ACCOUNT") {
                        val displayName = authState.displayName?.takeIf { it.isNotBlank() } ?: "Google Account"
                        val email = authState.email?.takeIf { it.isNotBlank() } ?: "Signed in on device"
                        val accountStatusText = when {
                            authState.isOfflineSession || !isOnline -> "Offline ready · Available on this device"
                            else -> "Synced · ${savedAccounts.size.coerceAtLeast(1)} account${if (savedAccounts.size > 1) "s" else ""} on device"
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenAccountSwitcher)
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AccountAvatar(
                                photoUrl = authState.photoUrl,
                                displayName = displayName,
                                email = email,
                                modifier = Modifier.size(44.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = displayName,
                                    color = TzColors.Text,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = email,
                                    color = TzColors.TextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = accountStatusText,
                                    color = TzColors.AccentStrong,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(TzColors.SubtleSurface)
                                    .border(1.dp, TzColors.CardBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                TzIcons.ChevronDown(
                                    modifier = Modifier.size(15.dp),
                                    tint = TzColors.Text
                                )
                            }
                        }
                    }

                    // 2. APPEARANCE
                    SettingsSection("APPEARANCE") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    ThemeMode.LIGHT,
                                    ThemeMode.DARK,
                                    ThemeMode.SYSTEM
                                ).forEach { mode ->
                                    val isActive = settings.themeMode == mode
                                    val modeBg = when (mode) {
                                        ThemeMode.LIGHT -> Color(0xFFF2F3F7)
                                        ThemeMode.DARK -> Color(0xFF14151B)
                                        ThemeMode.SYSTEM -> TzColors.SubtleSurface
                                    }
                                    val modeAccentBar = when (mode) {
                                        ThemeMode.LIGHT -> Color(0xFF1A1C24)
                                        ThemeMode.DARK -> Color(0xFFECECEF)
                                        ThemeMode.SYSTEM -> TzColors.AccentStrong
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (isActive) TzColors.AccentWash else TzColors.Bg)
                                            .border(
                                                width = if (isActive) 1.5.dp else 1.dp,
                                                color = if (isActive) TzColors.AccentStrong else TzColors.CardBorder,
                                                shape = RoundedCornerShape(11.dp)
                                            )
                                            .clickable {
                                                onUpdateSetting { it.copy(themeMode = mode) }
                                            }
                                            .padding(vertical = 10.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 28.dp, height = 18.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(modeBg)
                                                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(5.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 14.dp, height = 3.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(modeAccentBar)
                                            )
                                        }
                                        Text(
                                            text = mode.label,
                                            color = if (isActive) TzColors.Text else TzColors.TextMuted,
                                            fontSize = 12.sp,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Text(
                                text = when (settings.themeMode) {
                                    ThemeMode.SYSTEM -> "Automatically matches your device Light or Dark mode."
                                    ThemeMode.LIGHT -> "Soft eye-friendly light surfaces for comfortable daytime reading."
                                    ThemeMode.DARK -> "Low-glare obsidian dark workspace."
                                },
                                color = TzColors.TextMuted,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp
                            )
                        }

                        RowDivider()

                        val normalizedAccent = ColorUtils.normalizeHexOrDefault(
                            settings.accentColorHex,
                            AppSettings.DEFAULT_ACCENT_HEX
                        )
                        val accentPreview = Color(ColorUtils.parseColorInt(normalizedAccent, 0xFF4A63E7.toInt()))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(accentPreview)
                                    .border(1.dp, TzColors.CardBorder, RoundedCornerShape(9.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "App accent color",
                                    color = TzColors.Text,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (normalizedAccent.equals(AppSettings.DEFAULT_ACCENT_HEX, ignoreCase = true)) {
                                        "$normalizedAccent (Default)"
                                    } else {
                                        normalizedAccent
                                    },
                                    color = TzColors.TextMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                            TzTextButton(
                                text = "Customize",
                                onClick = { showAccentPicker = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ACCENT_PRESETS.forEach { presetHex ->
                                val isSelected = normalizedAccent.equals(presetHex, ignoreCase = true)
                                val presetColor = Color(ColorUtils.parseColorInt(presetHex))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .then(
                                            if (isSelected) {
                                                Modifier
                                                    .border(2.dp, TzColors.Text, RoundedCornerShape(9.dp))
                                                    .padding(2.dp)
                                            } else Modifier
                                        )
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(presetColor)
                                        .border(1.dp, TzColors.SubtleBorder, RoundedCornerShape(8.dp))
                                        .clickable {
                                            onUpdateSetting { it.copy(accentColorHex = presetHex) }
                                        }
                                )
                            }
                        }
                    }

                    // 3. NAVIGATION
                    SettingsSection("NAVIGATION") {
                        val enabledTabs = remember(settings.footerTabs) { settings.enabledFooterTabs() }
                        val resolvedLanding = remember(settings) { settings.resolveLandingTabId() }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenFooterCustomizer)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Customize footer bar",
                                    color = TzColors.Text,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${enabledTabs.size} active tab${if (enabledTabs.size == 1) "" else "s"} · Add custom sections & SVG icons",
                                    color = TzColors.TextMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                            TzTextButton(
                                text = "Customize",
                                onClick = onOpenFooterCustomizer,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }

                        RowDivider()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Default landing tab",
                                    color = TzColors.Text,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Choose which tab or section opens when the app starts",
                                    color = TzColors.TextMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                enabledTabs.forEach { tab ->
                                    val selected = tab.id == resolvedLanding
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) TzColors.AccentWash else TzColors.Bg)
                                            .border(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) TzColors.AccentStrong else TzColors.CardBorder,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                onUpdateSetting { it.copy(defaultLandingTabId = tab.id) }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TzIcons.FooterTabIcon(
                                            tab = tab,
                                            modifier = Modifier.size(14.dp),
                                            tint = if (selected) TzColors.AccentStrong else TzColors.TextMuted
                                        )
                                        Text(
                                            text = tab.title.ifBlank { "Section" },
                                            color = if (selected) TzColors.Text else TzColors.TextMuted,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        RowDivider()

                        SettingsToggleRow(
                            title = "Swipe navigation",
                            subtitle = "Swipe horizontally between enabled footer tabs",
                            checked = settings.swipeNav,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(swipeNav = v) } }
                        )

                        RowDivider()

                        SettingsToggleRow(
                            title = "Footer navigation labels",
                            subtitle = "Show text labels beneath footer navigation icons",
                            checked = settings.showFooterLabels,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(showFooterLabels = v) } }
                        )
                    }

                    // 4. FLOATING BAR
                    SettingsSection("FLOATING BAR") {
                        SettingsToggleRow(
                            title = "Edit button",
                            subtitle = "Show Edit action on the bottom left in preview",
                            checked = settings.fabEdit,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(fabEdit = v) } }
                        )
                        RowDivider()
                        SettingsToggleRow(
                            title = "Paste button",
                            subtitle = "Show floating Paste action when creating, editing, or in Code",
                            checked = settings.fabPaste,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(fabPaste = v) } }
                        )
                        RowDivider()
                        SettingsToggleRow(
                            title = "Copy button",
                            subtitle = "Show Copy action in preview and editor",
                            checked = settings.fabCopy,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(fabCopy = v) } }
                        )
                    }

                    // 5. EDITOR
                    SettingsSection("EDITOR") {
                        SettingsToggleRow(
                            title = "AI Format button",
                            subtitle = "Show AI text cleanup button in editor header",
                            checked = settings.aiFormat,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(aiFormat = v) } }
                        )
                        RowDivider()
                        SettingsToggleRow(
                            title = "Word & character count",
                            subtitle = "Display live counters below editor",
                            checked = settings.wordCount,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(wordCount = v) } }
                        )
                        RowDivider()
                        SettingsToggleRow(
                            title = "Pull to refresh",
                            subtitle = "Pull down from top of list to sync notes",
                            checked = settings.pullToRefresh,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(pullToRefresh = v) } }
                        )
                    }

                    // 6. SECURITY
                    SettingsSection("SECURITY") {
                        SettingsToggleRow(
                            title = "Screen privacy",
                            subtitle = "Block screenshots and hide app preview in recent apps",
                            checked = settings.screenPrivacy,
                            onCheckedChange = { v -> onUpdateSetting { it.copy(screenPrivacy = v) } }
                        )
                        RowDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Reset all settings",
                                    color = TzColors.Text,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Restore theme, accent, footer tabs, and preferences to defaults",
                                    color = TzColors.TextMuted,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            TzTextButton(
                                text = "Reset",
                                isDanger = true,
                                onClick = onRequestReset,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }

                    // 7. CREDITS (Very bottom / last position)
                    SettingsSection("CREDITS") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenCredits)
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Credits",
                                    color = TzColors.Text,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "About TZ Notes and the developer",
                                    color = TzColors.TextMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                            TzIcons.ChevronRight(
                                modifier = Modifier.size(17.dp),
                                tint = TzColors.TextFaint
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Custom Footer Bar & SVG Section Customizer Panel
            if (footerCustomizerOpen) {
                BackHandler(enabled = true) { onCloseFooterCustomizer() }
                FooterCustomizerPanel(
                    initialTabs = settings.footerTabs,
                    initialLandingTabId = settings.resolveLandingTabId(),
                    onSave = onSaveFooterCustomization,
                    onDismiss = onCloseFooterCustomizer
                )
            }

            BackHandler(enabled = showAccentPicker) {
                showAccentPicker = false
            }

            ColorPickerModal(
                isOpen = showAccentPicker,
                initialHex = settings.accentColorHex,
                onSetColor = { hex ->
                    onUpdateSetting { it.copy(accentColorHex = hex) }
                    showAccentPicker = false
                },
                onDismiss = { showAccentPicker = false }
            )
        }
    }
}

@Composable
private fun FooterCustomizerPanel(
    initialTabs: List<FooterTabItem>,
    initialLandingTabId: String,
    onSave: (List<FooterTabItem>, String) -> Unit,
    onDismiss: () -> Unit
) {
    var draftTabs by remember(initialTabs) { mutableStateOf(initialTabs) }
    var draftLandingId by remember(initialLandingTabId) { mutableStateOf(initialLandingTabId) }
    var editingTarget by remember { mutableStateOf<FooterTabItem?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TzColors.Bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TzIconButton(onClick = onDismiss) {
                    TzIcons.Back(modifier = Modifier.size(21.dp), tint = TzColors.Text)
                }
                Text(
                    text = "Customize Footer",
                    color = TzColors.Text,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                TzTextButton(
                    text = "Save",
                    isPrimary = true,
                    onClick = {
                        val ensured = if (draftTabs.any { it.isEnabled }) draftTabs else {
                            draftTabs.mapIndexed { idx, t -> if (idx == 0) t.copy(isEnabled = true) else t }
                        }
                        onSave(ensured, draftLandingId)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "FOOTER SECTIONS",
                        color = TzColors.TextFaint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.88.sp
                    )
                    TzTextButton(
                        text = "+ Add section",
                        onClick = {
                            isCreatingNew = true
                            editingTarget = FooterTabItem(
                                id = "sec_" + UUID.randomUUID().toString().take(8),
                                title = "",
                                iconKey = FooterPresetIcon.PROMPTS.key,
                                customSvg = "",
                                isEnabled = true,
                                builtInType = null
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                draftTabs.forEachIndexed { index, tab ->
                    val enabledCount = draftTabs.count { it.isEnabled }
                    val canDisable = !tab.isEnabled || enabledCount > 1

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(TzColors.Card)
                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TzColors.AccentWash)
                                .clickable {
                                    isCreatingNew = false
                                    editingTarget = tab
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            TzIcons.FooterTabIcon(
                                tab = tab,
                                modifier = Modifier.size(18.dp),
                                tint = TzColors.AccentStrong
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    isCreatingNew = false
                                    editingTarget = tab
                                },
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tab.title.ifBlank { "Untitled" },
                                color = TzColors.Text,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(if (tab.isCustomSection) "Custom section" else "Built-in tab")
                                    if (tab.isCustomSvg) append(" · Custom SVG")
                                },
                                color = TzColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }

                        // Reorder Up / Down
                        TzIconButton(
                            onClick = {
                                if (index > 0) {
                                    val mutable = draftTabs.toMutableList()
                                    val item = mutable.removeAt(index)
                                    mutable.add(index - 1, item)
                                    draftTabs = mutable
                                }
                            },
                            enabled = index > 0,
                            size = 30.dp
                        ) {
                            TzIcons.ArrowUp(modifier = Modifier.size(15.dp), tint = TzColors.TextMuted)
                        }
                        TzIconButton(
                            onClick = {
                                if (index < draftTabs.lastIndex) {
                                    val mutable = draftTabs.toMutableList()
                                    val item = mutable.removeAt(index)
                                    mutable.add(index + 1, item)
                                    draftTabs = mutable
                                }
                            },
                            enabled = index < draftTabs.lastIndex,
                            size = 30.dp
                        ) {
                            TzIcons.ArrowDown(modifier = Modifier.size(15.dp), tint = TzColors.TextMuted)
                        }

                        if (tab.isCustomSection) {
                            TzIconButton(
                                onClick = {
                                    val filtered = draftTabs.filterNot { it.id == tab.id }
                                    draftTabs = if (filtered.any { it.isEnabled }) filtered else {
                                        filtered.mapIndexed { idx, t -> if (idx == 0) t.copy(isEnabled = true) else t }
                                    }
                                    if (draftLandingId == tab.id) {
                                        draftLandingId = draftTabs.firstOrNull { it.isEnabled }?.id ?: FooterTabItem.TAB_ID_HOME
                                    }
                                },
                                size = 30.dp
                            ) {
                                TzIcons.TrashBin(modifier = Modifier.size(15.dp), tint = TzColors.Danger)
                            }
                        }

                        TzSwitch(
                            checked = tab.isEnabled,
                            onCheckedChange = { checked ->
                                if (!checked && !canDisable) return@TzSwitch
                                val updated = draftTabs.map {
                                    if (it.id == tab.id) it.copy(isEnabled = checked) else it
                                }
                                draftTabs = updated
                                if (!checked && draftLandingId == tab.id) {
                                    draftLandingId = updated.firstOrNull { it.isEnabled }?.id ?: draftLandingId
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Default Landing Page Selection right inside Customizer too
                val enabledDraftTabs = draftTabs.filter { it.isEnabled }
                if (enabledDraftTabs.isNotEmpty()) {
                    SettingsSection("DEFAULT LANDING TAB") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Select which tab opens automatically on app launch",
                                color = TzColors.TextMuted,
                                fontSize = 11.5.sp
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                enabledDraftTabs.forEach { tab ->
                                    val selected = tab.id == draftLandingId
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) TzColors.AccentWash else TzColors.Bg)
                                            .border(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) TzColors.AccentStrong else TzColors.CardBorder,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable { draftLandingId = tab.id }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TzIcons.FooterTabIcon(
                                            tab = tab,
                                            modifier = Modifier.size(14.dp),
                                            tint = if (selected) TzColors.AccentStrong else TzColors.TextMuted
                                        )
                                        Text(
                                            text = tab.title.ifBlank { "Section" },
                                            color = if (selected) TzColors.Text else TzColors.TextMuted,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        val currentEditorTab = editingTarget
        if (currentEditorTab != null) {
            BackHandler(enabled = true) { editingTarget = null }
            SectionIconEditorDialog(
                initialTab = currentEditorTab,
                isNew = isCreatingNew,
                onConfirm = { editedTab ->
                    draftTabs = if (isCreatingNew) {
                        draftTabs + editedTab
                    } else {
                        draftTabs.map { if (it.id == editedTab.id) editedTab else it }
                    }
                    editingTarget = null
                },
                onDismiss = { editingTarget = null }
            )
        }
    }
}

@Composable
private fun SectionIconEditorDialog(
    initialTab: FooterTabItem,
    isNew: Boolean,
    onConfirm: (FooterTabItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var titleInput by remember(initialTab) { mutableStateOf(initialTab.title) }
    var selectedIconKey by remember(initialTab) { mutableStateOf(initialTab.iconKey) }
    var customSvgInput by remember(initialTab) { mutableStateOf(initialTab.customSvg) }
    var showSvgEditor by remember(initialTab) {
        mutableStateOf(initialTab.iconKey == FooterTabItem.CUSTOM_SVG_ICON_KEY)
    }

    val svgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val content = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                            val buf = CharArray(16000)
                            val read = reader.read(buf)
                            if (read > 0) String(buf, 0, read) else null
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        null
                    }
                }
                if (!content.isNullOrBlank()) {
                    customSvgInput = content
                    selectedIconKey = FooterTabItem.CUSTOM_SVG_ICON_KEY
                    showSvgEditor = true
                }
            }
        }
    }

    val isSvgValid = remember(customSvgInput) { TzIcons.isValidSvg(customSvgInput) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TzColors.OverlayScrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .shadow(24.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(TzColors.ModalBg)
                .border(1.dp, TzColors.ModalBorder, RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNew) "New Footer Section" else "Edit Section",
                    color = TzColors.Text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                TzIconButton(onClick = onDismiss, size = 34.dp) {
                    TzIcons.Close(modifier = Modifier.size(18.dp), tint = TzColors.Text)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Title input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "SECTION TITLE",
                        color = TzColors.TextFaint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.88.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(TzColors.InputBg)
                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 13.dp, vertical = 11.dp)
                    ) {
                        if (titleInput.isEmpty()) {
                            Text(
                                text = "e.g. Prompts, Images, Ideas",
                                color = TzColors.TextFaint,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it.take(20) },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = TzColors.Text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(TzColors.AccentStrong),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Preset Icons + (+) Custom SVG trigger
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ICON",
                        color = TzColors.TextFaint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.88.sp
                    )

                    val presets = FooterPresetIcon.entries
                    val rows = presets.chunked(4)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEachIndexed { rowIdx, rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { preset ->
                                    val selected = !showSvgEditor && selectedIconKey == preset.key
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (selected) TzColors.AccentWash else TzColors.Card)
                                            .border(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) TzColors.AccentStrong else TzColors.CardBorder,
                                                shape = RoundedCornerShape(11.dp)
                                            )
                                            .clickable {
                                                showSvgEditor = false
                                                selectedIconKey = preset.key
                                                if (titleInput.isBlank()) {
                                                    titleInput = preset.label
                                                }
                                            }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        TzIcons.PresetFooterIcon(
                                            iconKey = preset.key,
                                            modifier = Modifier.size(18.dp),
                                            tint = if (selected) TzColors.AccentStrong else TzColors.Text
                                        )
                                        Text(
                                            text = preset.label,
                                            color = if (selected) TzColors.Text else TzColors.TextMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (rowIdx == rows.lastIndex) {
                                    // Fill if last row wasn't full, otherwise add SVG row below
                                }
                            }
                        }

                        // "+" Custom SVG Icon card
                        val svgSelected = showSvgEditor || selectedIconKey == FooterTabItem.CUSTOM_SVG_ICON_KEY
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (svgSelected) TzColors.AccentWash else TzColors.Card)
                                .border(
                                    width = if (svgSelected) 1.5.dp else 1.dp,
                                    color = if (svgSelected) TzColors.AccentStrong else TzColors.CardBorder,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clickable {
                                    showSvgEditor = true
                                    selectedIconKey = FooterTabItem.CUSTOM_SVG_ICON_KEY
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(TzColors.Bg),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSvgValid) {
                                    TzIcons.CustomSvgIcon(
                                        svgRaw = customSvgInput,
                                        modifier = Modifier.size(17.dp),
                                        tint = TzColors.AccentStrong
                                    )
                                } else {
                                    TzIcons.Plus(
                                        modifier = Modifier.size(16.dp),
                                        tint = TzColors.AccentStrong
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "+ Attach Custom SVG Icon",
                                    color = TzColors.Text,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Pick a .svg file or paste SVG code",
                                    color = TzColors.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // SVG Picker & Code Input when Custom SVG is active
                if (showSvgEditor) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(TzColors.Card)
                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TzTextButton(
                                text = "Choose .svg file",
                                onClick = {
                                    svgPickerLauncher.launch(arrayOf("image/svg+xml", "*/*"))
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                modifier = Modifier.weight(1f)
                            )
                            if (isSvgValid) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(TzColors.Bg)
                                        .border(1.dp, TzColors.AccentStrong, RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    TzIcons.CustomSvgIcon(
                                        svgRaw = customSvgInput,
                                        modifier = Modifier.size(20.dp),
                                        tint = TzColors.Text
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 72.dp, max = 120.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TzColors.InputBg)
                                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            if (customSvgInput.isEmpty()) {
                                Text(
                                    text = "Paste <svg viewBox=\"0 0 24 24\"><path d=\"...\"/></svg>",
                                    color = TzColors.TextFaint,
                                    fontSize = 11.5.sp
                                )
                            }
                            BasicTextField(
                                value = customSvgInput,
                                onValueChange = {
                                    customSvgInput = it.take(16000)
                                    selectedIconKey = FooterTabItem.CUSTOM_SVG_ICON_KEY
                                },
                                textStyle = TextStyle(
                                    color = TzColors.Text,
                                    fontSize = 11.5.sp
                                ),
                                cursorBrush = SolidColor(TzColors.AccentStrong),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text(
                            text = if (isSvgValid) "SVG parsed and ready" else "Enter valid <svg> markup or choose a .svg file",
                            color = if (isSvgValid) TzColors.Success else TzColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            val canSaveSection = titleInput.trim().isNotEmpty() &&
                (!showSvgEditor || isSvgValid)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TzTextButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                TzTextButton(
                    text = if (isNew) "Add Section" else "Apply",
                    isPrimary = true,
                    enabled = canSaveSection,
                    onClick = {
                        val finalIconKey = if (showSvgEditor && isSvgValid) {
                            FooterTabItem.CUSTOM_SVG_ICON_KEY
                        } else if (selectedIconKey == FooterTabItem.CUSTOM_SVG_ICON_KEY && !isSvgValid) {
                            FooterPresetIcon.NOTES.key
                        } else {
                            selectedIconKey
                        }
                        onConfirm(
                            initialTab.copy(
                                title = titleInput.trim(),
                                iconKey = finalIconKey,
                                customSvg = if (finalIconKey == FooterTabItem.CUSTOM_SVG_ICON_KEY) customSvgInput.trim() else ""
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .alpha(if (canSaveSection) 1f else 0.55f)
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = TzColors.TextFaint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.88.sp,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(TzColors.Card)
                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(14.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = TzColors.Text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = TzColors.TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 14.5.sp
            )
        }
        TzSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(thickness = 1.dp, color = TzColors.RowDivider)
}
