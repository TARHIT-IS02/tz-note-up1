package com.tzerone.tznotes.ui.modals

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.domain.ColorUtils
import com.tzerone.tznotes.ui.components.TzTextButton
import com.tzerone.tznotes.ui.theme.TzColors
import kotlin.math.roundToInt

@Composable
fun ColorPickerModal(
    isOpen: Boolean,
    initialHex: String,
    onSetColor: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    val seed = remember(isOpen, initialHex) { ColorUtils.normalizeHexOrDefault(initialHex, "#8B5CF6") }
    val initialHsv = remember(seed) { ColorUtils.hexToHsv(seed) }

    var hue by remember(seed) { mutableFloatStateOf(initialHsv.h) }
    var sat by remember(seed) { mutableFloatStateOf(initialHsv.s) }
    var value by remember(seed) { mutableFloatStateOf(initialHsv.v) }

    val safeHue = if (hue.isNaN()) 0f else hue.coerceIn(0f, 360f)
    val safeSat = if (sat.isNaN()) 0f else sat.coerceIn(0f, 1f)
    val safeVal = if (value.isNaN()) 0f else value.coerceIn(0f, 1f)
    val currentHex = ColorUtils.hsvToHex(safeHue, safeSat, safeVal)
    var hexField by remember(seed) { mutableStateOf(currentHex.removePrefix("#")) }

    LaunchedEffect(currentHex) {
        val clean = currentHex.removePrefix("#")
        if (hexField.uppercase() != clean) {
            hexField = clean
        }
    }

    val currentColor = Color(ColorUtils.parseColorInt(currentHex))
    val hueColor = Color.hsv(safeHue, 1f, 1f)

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
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(TzColors.ModalBg)
                .border(1.dp, TzColors.ModalBorder, RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(20.dp)
        ) {
            Text(
                text = "Select color",
                color = TzColors.Text,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(bottom = 14.dp)
            )

            // SV Saturation-Value square
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, TzColors.CardBorder, RoundedCornerShape(12.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            if (size.width > 0 && size.height > 0) {
                                sat = (offset.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            if (size.width > 0 && size.height > 0) {
                                sat = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                    }
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
                val cursorHalfPx = with(LocalDensity.current) { 9.dp.toPx() }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = hueColor)
                    drawRect(brush = Brush.horizontalGradient(listOf(Color.White, Color.Transparent)))
                    drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (safeSat * widthPx - cursorHalfPx).roundToInt(),
                                y = ((1f - safeVal) * heightPx - cursorHalfPx).roundToInt()
                            )
                        }
                        .size(18.dp)
                        .shadow(4.dp, CircleShape)
                        .border(2.dp, Color.White, CircleShape)
                        .border(1.dp, Color.Black.copy(alpha = 0.4f), CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Hue slider
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            if (size.width > 0) {
                                hue = ((offset.x / size.width).coerceIn(0f, 1f) * 360f)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            if (size.width > 0) {
                                hue = ((change.position.x / size.width).coerceIn(0f, 1f) * 360f)
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val thumbHalfPx = with(LocalDensity.current) { 11.dp.toPx() }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFFF0000),
                                    Color(0xFFFFFF00),
                                    Color(0xFF00FF00),
                                    Color(0xFF00FFFF),
                                    Color(0xFF0000FF),
                                    Color(0xFFFF00FF),
                                    Color(0xFFFF0000)
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = ((hue / 360f) * widthPx - thumbHalfPx).roundToInt(),
                                y = 0
                            )
                        }
                        .size(22.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(2.dp, TzColors.ModalBg, CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Preview swatch + hex field
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(currentColor)
                        .border(1.dp, TzColors.CardBorder, RoundedCornerShape(10.dp))
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TzColors.InputBg)
                        .border(1.dp, TzColors.CardBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#",
                        color = TzColors.TextMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    BasicTextField(
                        value = hexField,
                        onValueChange = { input ->
                            val clean = input.replace(Regex("[^0-9a-fA-F]"), "").take(6).uppercase()
                            hexField = clean
                            if (clean.length == 6) {
                                val parsed = ColorUtils.hexToHsv("#$clean")
                                hue = parsed.h
                                sat = parsed.s
                                value = parsed.v
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = TzColors.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        ),
                        cursorBrush = SolidColor(TzColors.AccentStrong),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 8 Preset Swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ColorUtils.PRESET_COLORS.forEach { presetHex ->
                    val isActive = presetHex.equals(currentHex, ignoreCase = true)
                    val presetColor = Color(ColorUtils.parseColorInt(presetHex))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .then(
                                if (isActive) {
                                    Modifier
                                        .border(2.dp, TzColors.AccentStrong, RoundedCornerShape(10.dp))
                                        .padding(3.dp)
                                } else Modifier
                            )
                            .clip(RoundedCornerShape(9.dp))
                            .background(presetColor)
                            .border(1.dp, TzColors.SubtleBorder, RoundedCornerShape(9.dp))
                            .clickable {
                                val parsed = ColorUtils.hexToHsv(presetHex)
                                hue = parsed.h
                                sat = parsed.s
                                value = parsed.v
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                TzTextButton(text = "Cancel", onClick = onDismiss)
                TzTextButton(
                    text = "Set",
                    isPrimary = true,
                    onClick = { onSetColor(currentHex) }
                )
            }
        }
    }
}
