package com.tzerone.tznotes.ui.modals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.LabelPresetType
import com.tzerone.tznotes.data.model.NoteLabel
import com.tzerone.tznotes.domain.ColorUtils
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.components.TzLabelBadge
import com.tzerone.tznotes.ui.components.TzTextButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography

@Composable
fun LabelPickerModal(
    isOpen: Boolean,
    currentLabel: NoteLabel?,
    onApplyLabel: (NoteLabel?) -> Unit,
    onMissingText: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    val normalizedCurrent = remember(currentLabel) { currentLabel?.normalized() }
    var showCustomPanel by remember(isOpen) { mutableStateOf(false) }
    var customText by remember(isOpen, normalizedCurrent) {
        mutableStateOf(
            if (normalizedCurrent?.type == "custom") normalizedCurrent.text else ""
        )
    }
    var customColorHex by remember(isOpen, normalizedCurrent) {
        mutableStateOf(
            if (normalizedCurrent != null && ColorUtils.isValidHex6(normalizedCurrent.border)) {
                normalizedCurrent.border.uppercase()
            } else {
                "#8B5CF6"
            }
        )
    }
    var showColorPicker by remember(isOpen) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TzColors.OverlayScrim)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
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
                .widthIn(max = 390.dp)
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(TzColors.ModalBg)
                .border(1.dp, TzColors.ModalBorder, RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Label note",
                        style = TzTypography.ModalTitle,
                        color = TzColors.Text
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "Choose a priority or create your own label.",
                        color = TzColors.TextMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }
                TzIconButton(onClick = onDismiss, size = 36.dp) {
                    TzIcons.Close(modifier = Modifier.size(18.dp), tint = TzColors.Text)
                }
            }

            // 2-column preset grid
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    LabelOptionCard(
                        swatchText = "×",
                        title = "None",
                        subtitle = "Remove current label",
                        swatchBg = TzColors.SubtleSurface,
                        swatchBorder = TzColors.CardBorder,
                        swatchTextColor = TzColors.TextMuted,
                        isCurrent = !showCustomPanel && normalizedCurrent == null,
                        onClick = { onApplyLabel(null) },
                        modifier = Modifier.weight(1f)
                    )
                    LabelOptionCard(
                        swatchText = "U",
                        title = "Ultra",
                        subtitle = "Yellow accent",
                        swatchBg = Color(0x2EF4C724),
                        swatchBorder = Color(0xFFF4C724),
                        swatchTextColor = if (TzColors.isLight) Color(0xFF946B00) else Color(0xFFFFF4CC),
                        isCurrent = !showCustomPanel && normalizedCurrent?.type == "ultra",
                        onClick = { onApplyLabel(NoteLabel.forPreset(LabelPresetType.ULTRA)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    LabelOptionCard(
                        swatchText = "H",
                        title = "High",
                        subtitle = "Red accent",
                        swatchBg = Color(0x2EE5484D),
                        swatchBorder = Color(0xFFE5484D),
                        swatchTextColor = if (TzColors.isLight) Color(0xFFB4232A) else Color(0xFFFFE7E8),
                        isCurrent = !showCustomPanel && normalizedCurrent?.type == "high",
                        onClick = { onApplyLabel(NoteLabel.forPreset(LabelPresetType.HIGH)) },
                        modifier = Modifier.weight(1f)
                    )
                    LabelOptionCard(
                        swatchText = "M",
                        title = "Medium",
                        subtitle = "Blue accent",
                        swatchBg = Color(0x2E4A63E7),
                        swatchBorder = Color(0xFF5F76FF),
                        swatchTextColor = if (TzColors.isLight) Color(0xFF2D43B8) else Color(0xFFE7EDFF),
                        isCurrent = !showCustomPanel && normalizedCurrent?.type == "medium",
                        onClick = { onApplyLabel(NoteLabel.forPreset(LabelPresetType.MEDIUM)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    LabelOptionCard(
                        swatchText = "L",
                        title = "Low",
                        subtitle = "Green accent",
                        swatchBg = Color(0x293DD68C),
                        swatchBorder = Color(0xFF3DD68C),
                        swatchTextColor = if (TzColors.isLight) Color(0xFF0E7A48) else Color(0xFFDDFBEA),
                        isCurrent = !showCustomPanel && normalizedCurrent?.type == "low",
                        onClick = { onApplyLabel(NoteLabel.forPreset(LabelPresetType.LOW)) },
                        modifier = Modifier.weight(1f)
                    )
                    LabelOptionCard(
                        swatchText = "Aa",
                        title = "Custom",
                        subtitle = "Own text & color",
                        swatchBg = Color(0x2E8B5CF6),
                        swatchBorder = Color(0xFF8B5CF6),
                        swatchTextColor = if (TzColors.isLight) Color(0xFF6B3FD0) else Color.White,
                        isCurrent = showCustomPanel || normalizedCurrent?.type == "custom",
                        onClick = { showCustomPanel = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (showCustomPanel) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(TzColors.BgElevated, TzColors.ModalBg)))
                        .border(1.dp, TzColors.CardBorder, RoundedCornerShape(16.dp))
                        .padding(15.dp)
                ) {
                    Text(
                        text = "Label text",
                        color = TzColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TzColors.InputBg)
                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (customText.isEmpty()) {
                            Text(
                                text = "e.g. Work, Ideas, Urgent",
                                color = TzColors.TextFaint,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = customText,
                            onValueChange = { customText = it.take(32) },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = TzColors.Text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(TzColors.AccentStrong),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.width(78.dp)) {
                            Text(
                                text = "Accent color",
                                color = TzColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(width = 78.dp, height = 42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(TzColors.InputBg)
                                    .border(1.dp, TzColors.CardBorder, RoundedCornerShape(10.dp))
                                    .clickable { showColorPicker = true }
                                    .padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(Color(ColorUtils.parseColorInt(customColorHex)))
                                )
                            }
                        }

                        val previewLabel = NoteLabel.custom(
                            text = customText.trim().ifEmpty { "Preview" },
                            hexColor = customColorHex
                        )
                        TzLabelBadge(
                            label = previewLabel,
                            minHeight = 42.dp,
                            fontSizeSp = 11f,
                            horizontalPad = 12.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        TzTextButton(
                            text = "Back",
                            onClick = { showCustomPanel = false }
                        )
                        TzTextButton(
                            text = "Apply label",
                            isPrimary = true,
                            onClick = {
                                val trimmed = customText.trim().take(32)
                                if (trimmed.isEmpty()) {
                                    onMissingText()
                                } else {
                                    onApplyLabel(NoteLabel.custom(trimmed, customColorHex))
                                }
                            }
                        )
                    }
                }
            }
        }

        BackHandler(enabled = showColorPicker) {
            showColorPicker = false
        }

        ColorPickerModal(
            isOpen = showColorPicker,
            initialHex = customColorHex,
            onSetColor = { hex ->
                customColorHex = hex
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false }
        )
    }
}

@Composable
private fun LabelOptionCard(
    swatchText: String,
    title: String,
    subtitle: String,
    swatchBg: Color,
    swatchBorder: Color,
    swatchTextColor: Color,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(13.dp)
    val borderColor = if (isCurrent) TzColors.AccentStrong else TzColors.CardBorder
    Row(
        modifier = modifier
            .heightIn(min = 74.dp)
            .then(
                if (isCurrent) Modifier.border(2.dp, TzColors.AccentWash, shape) else Modifier
            )
            .clip(shape)
            .background(TzColors.Card)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(swatchBg)
                .border(1.dp, swatchBorder, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = swatchText,
                color = swatchTextColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TzColors.Text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 15.6.sp
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = TzColors.TextMuted,
                fontSize = 10.5.sp,
                lineHeight = 13.sp
            )
        }
    }
}
