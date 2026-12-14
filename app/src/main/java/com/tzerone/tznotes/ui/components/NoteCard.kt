package com.tzerone.tznotes.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note,
    forView: AppView,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onRestoreOrUnarchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "noteCardScale"
    )

    val inFolder = forView.isFolder
    val showPin = note.pinned && forView != AppView.PINNED && !isSelectionMode
    val normalizedLabel = remember(note.label) { note.label?.normalized() }
    val previewBody = remember(note.isCode, note.codeTop, note.codeMiddle, note.codeBottom, note.body) {
        val raw = note.displayBody()
        if (raw.length > 700) raw.take(700) else raw
    }

    val shape = RoundedCornerShape(18.dp)
    val bgColor = when {
        isSelected -> TzColors.Card
        pressed -> TzColors.CardHover
        else -> TzColors.Card
    }
    val borderColor = when {
        isSelected -> TzColors.AccentStrong
        pressed -> TzColors.ModalBorder
        else -> TzColors.CardBorder
    }
    val borderWidth = if (isSelected) 2.dp else 1.dp

    val cardModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (isSelected) {
                Modifier.shadow(
                    elevation = 10.dp,
                    shape = shape,
                    ambientColor = TzColors.AccentStrong.copy(alpha = 0.25f),
                    spotColor = TzColors.AccentStrong.copy(alpha = 0.25f)
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(bgColor)
        .border(borderWidth, borderColor, shape)
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = if (!inFolder && onLongClick != null) {
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            } else null
        )

    Box(modifier = cardModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
        ) {
            if (note.title.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = note.title,
                        style = TzTypography.CardTitle,
                        color = TzColors.Text,
                        modifier = Modifier.weight(1f)
                    )
                    if (showPin || normalizedLabel != null) {
                        Row(
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .widthIn(max = 140.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showPin) {
                                TzIcons.Pin(
                                    modifier = Modifier.size(15.dp),
                                    tint = TzColors.Pin
                                )
                            }
                            if (normalizedLabel != null) {
                                TzLabelBadge(
                                    label = normalizedLabel,
                                    minHeight = 22.dp,
                                    fontSizeSp = 9.5f,
                                    horizontalPad = 7.dp
                                )
                            }
                        }
                    }
                }
            }

            if (previewBody.isNotEmpty()) {
                Text(
                    text = previewBody,
                    style = TzTypography.CardBody,
                    color = TzColors.TextMuted,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (note.title.isEmpty() && (showPin || normalizedLabel != null)) {
                        Modifier.padding(end = 78.dp)
                    } else {
                        Modifier
                    }
                )
            } else if (note.title.isEmpty()) {
                Text(
                    text = "Empty note",
                    style = TzTypography.CardBody,
                    color = TzColors.TextFaint
                )
            }

            if (inFolder && (onRestoreOrUnarchive != null || onDelete != null)) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(thickness = 1.dp, color = TzColors.CardBorder)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onRestoreOrUnarchive != null) {
                        FolderActionButton(
                            label = if (forView == AppView.ARCHIVE) "Unarchive" else "Restore",
                            isRestore = true,
                            onClick = onRestoreOrUnarchive,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (onDelete != null) {
                        FolderActionButton(
                            label = "Delete",
                            isRestore = false,
                            onClick = onDelete,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Top-right badges row when note has no title
        if (note.title.isEmpty() && (showPin || normalizedLabel != null)) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .widthIn(max = 160.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showPin) {
                    TzIcons.Pin(
                        modifier = Modifier.size(15.dp),
                        tint = TzColors.Pin
                    )
                }
                if (normalizedLabel != null) {
                    TzLabelBadge(
                        label = normalizedLabel,
                        minHeight = 22.dp,
                        fontSizeSp = 9.5f,
                        horizontalPad = 7.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderActionButton(
    label: String,
    isRestore: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isRestore) TzColors.SuccessWash else TzColors.DangerWash
    val tint = if (isRestore) TzColors.Success else TzColors.Danger

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isRestore) {
            TzIcons.RestoreArrow(modifier = Modifier.size(14.dp), tint = tint)
        } else {
            TzIcons.TrashBin(modifier = Modifier.size(14.dp), tint = tint)
        }
        Text(
            text = label,
            color = tint,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.05.sp,
            maxLines = 1
        )
    }
}
