package com.tzerone.tznotes.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.NoteLabel
import com.tzerone.tznotes.domain.ColorUtils
import com.tzerone.tznotes.ui.state.ToastState
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography

@Composable
fun TzIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    enabled: Boolean = true,
    isMenuOpen: Boolean = false,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.88f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "iconBtnScale"
    )
    val bgColor = when {
        !enabled -> Color.Transparent
        pressed || isMenuOpen -> TzColors.NavHighlight
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .alpha(if (enabled) 1f else 0.3f),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun TzTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDanger: Boolean = false,
    isPrimary: Boolean = false,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "textBtnScale"
    )

    val shape = RoundedCornerShape(10.dp)
    val borderColor = when {
        isPrimary -> TzColors.AccentStrong.copy(alpha = 0.6f)
        isDanger && pressed -> TzColors.Danger
        isDanger -> TzColors.Danger.copy(alpha = 0.35f)
        pressed -> TzColors.Accent
        else -> TzColors.CardBorder
    }
    val textColor = when {
        isPrimary -> TzColors.OnAccent
        isDanger -> TzColors.Danger
        pressed -> TzColors.AccentStrong
        else -> TzColors.Text
    }

    val bgModifier = if (isPrimary) {
        val brush = if (pressed) {
            Brush.verticalGradient(listOf(TzColors.AccentStrong, TzColors.AccentStrong))
        } else {
            Brush.verticalGradient(listOf(TzColors.AccentStrong, TzColors.Accent))
        }
        Modifier.background(brush, shape)
    } else {
        val bg = when {
            isDanger && pressed -> TzColors.DangerWash
            pressed -> TzColors.AccentWash
            else -> TzColors.BgElevated
        }
        Modifier.background(bg, shape)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(bgModifier)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .alpha(if (enabled) 1f else 0.6f)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.07).sp,
            maxLines = 1
        )
    }
}

@Composable
fun TzLabelBadge(
    label: NoteLabel,
    modifier: Modifier = Modifier,
    minHeight: Dp = 24.dp,
    fontSizeSp: Float = 10f,
    horizontalPad: Dp = 9.dp
) {
    val bgInt = remember(label.background) { ColorUtils.parseColorInt(label.background, 0x2E8B5CF6) }
    val borderInt = remember(label.border) { ColorUtils.parseColorInt(label.border, 0xFF8B5CF6.toInt()) }

    Box(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(999.dp), clip = false)
            .height(minHeight)
            .clip(RoundedCornerShape(999.dp))
            .background(Color(bgInt))
            .border(1.dp, Color(borderInt), RoundedCornerShape(999.dp))
            .padding(horizontal = horizontalPad, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.text,
            color = TzColors.Text,
            style = TzTypography.LabelBadge.copy(fontSize = fontSizeSp.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TzSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val uncheckedTrack = if (TzColors.isLight) Color(0xFFD0D4E0) else Color(0xFF2B2C36)
    val uncheckedBorder = if (TzColors.isLight) Color(0xFFB8BECE) else Color(0xFF3A3B46)
    val uncheckedThumb = if (TzColors.isLight) Color(0xFFFAFBFD) else Color(0xFFD6D7DE)

    val trackBg by animateColorAsState(
        targetValue = if (checked) TzColors.Accent else uncheckedTrack,
        animationSpec = tween(180),
        label = "switchBg"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) TzColors.AccentStrong else uncheckedBorder,
        animationSpec = tween(180),
        label = "switchBorder"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(180),
        label = "switchThumb"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) TzColors.OnAccent else uncheckedThumb,
        animationSpec = tween(180),
        label = "switchThumbColor"
    )

    Box(
        modifier = modifier
            .size(width = 44.dp, height = 24.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(trackBg)
            .border(1.dp, trackBorder, RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                .size(18.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
fun TzSyncPill(
    visible: Boolean,
    modifier: Modifier = Modifier,
    text: String = "Offline — notes are saved on this device"
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { -it },
        exit = fadeOut(tween(260)) + slideOutVertically(tween(260)) { -it }
    ) {
        Row(
            modifier = Modifier
                .shadow(12.dp, RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .background(TzColors.ToastBg)
                .border(1.dp, TzColors.CardBorder, RoundedCornerShape(999.dp))
                .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(TzColors.Pin.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(TzColors.Pin)
                )
            }
            Text(
                text = text,
                color = TzColors.Text,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TzToast(
    toast: ToastState?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = toast != null,
        modifier = modifier,
        enter = fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 2 },
        exit = fadeOut(tween(250)) + slideOutVertically(tween(250)) { it / 2 }
    ) {
        if (toast != null) {
            Row(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .shadow(16.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(TzColors.ToastBg)
                    .border(1.dp, TzColors.CardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = toast.message,
                    color = TzColors.Text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!toast.actionLabel.isNullOrBlank() && toast.onAction != null) {
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = toast.actionLabel,
                        color = TzColors.AccentStrong,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                toast.onAction.invoke()
                                onDismiss()
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
