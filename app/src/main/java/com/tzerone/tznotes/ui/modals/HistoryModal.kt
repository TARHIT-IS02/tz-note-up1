package com.tzerone.tznotes.ui.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.HistorySnapshot
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryModal(
    isOpen: Boolean,
    entries: List<HistorySnapshot>,
    onRestore: (HistorySnapshot) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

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
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(TzColors.ModalBg)
                .border(1.dp, TzColors.ModalBorder, RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recovery History",
                        style = TzTypography.ModalTitle,
                        color = TzColors.Text
                    )
                    if (entries.isNotEmpty()) {
                        val sessionLabel = if (entries.size == 1) "1 saved session" else "${entries.size} saved sessions"
                        Text(
                            text = sessionLabel,
                            color = TzColors.TextMuted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                TzIconButton(onClick = onDismiss, size = 36.dp) {
                    TzIcons.Close(modifier = Modifier.size(18.dp), tint = TzColors.Text)
                }
            }

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(TzColors.Card)
                        .border(1.dp, TzColors.CardBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No recovery sessions yet for this note. Snapshots are recorded per editing session, format, or clear action.",
                        color = TzColors.TextMuted,
                        fontSize = 13.5.sp,
                        lineHeight = 20.25.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    itemsIndexed(
                        items = entries,
                        key = { index, item -> "${item.sessionId}_${item.ts}_$index" }
                    ) { _, entry ->
                        HistoryNoteCard(
                            entry = entry,
                            timestampText = formatter.format(Date(entry.ts)),
                            onRestore = { onRestore(entry) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryNoteCard(
    entry: HistorySnapshot,
    timestampText: String,
    onRestore: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val previewBody = remember(entry) { entry.previewText().replace('\n', ' ').trim() }
    val wordTotal = remember(entry) { entry.wordCount() }
    val milestoneLabel = remember(entry.milestone, wordTotal) {
        val base = entry.milestone.ifBlank { "Edit session" }
        val words = if (wordTotal == 1) "1 word" else "$wordTotal words"
        "$base · $words"
    }
    val hasTitle = entry.title.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(158.dp)
            .clip(shape)
            .background(TzColors.Card)
            .border(1.dp, TzColors.CardBorder, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(TzColors.NavHighlight)
                    .border(1.dp, TzColors.CardBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = timestampText,
                    color = TzColors.Text,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = milestoneLabel,
                color = TzColors.TextFaint,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (hasTitle) entry.title.trim() else "Untitled note",
            style = TzTypography.CardTitle,
            color = if (hasTitle) TzColors.Text else TzColors.TextFaint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopStart
        ) {
            Text(
                text = previewBody,
                style = TzTypography.CardBody,
                color = TzColors.TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        HorizontalDivider(thickness = 1.dp, color = TzColors.CardBorder)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(TzColors.SuccessWash)
                .clickable(onClick = onRestore),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TzIcons.RestoreArrow(modifier = Modifier.size(14.dp), tint = TzColors.Success)
            Text(
                text = "Restore snapshot",
                color = TzColors.Success,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.05.sp,
                maxLines = 1
            )
        }
    }
}
