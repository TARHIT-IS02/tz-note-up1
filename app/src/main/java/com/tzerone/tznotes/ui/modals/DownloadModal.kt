package com.tzerone.tznotes.ui.modals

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.DownloadFormat
import com.tzerone.tznotes.data.model.PdfTheme
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.components.TzTextButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography

@Composable
fun DownloadModal(
    isOpen: Boolean,
    onDownload: (DownloadFormat, PdfTheme) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    var format by remember(isOpen) { mutableStateOf(DownloadFormat.PDF) }
    var theme by remember(isOpen) { mutableStateOf(PdfTheme.DARK) }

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
                .widthIn(max = 390.dp)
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Download note",
                        style = TzTypography.ModalTitle,
                        color = TzColors.Text
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "Choose a format and style before downloading.",
                        color = TzColors.TextMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                }
                TzIconButton(onClick = onDismiss, size = 36.dp) {
                    TzIcons.Close(modifier = Modifier.size(18.dp), tint = TzColors.Text)
                }
            }

            // Format section
            Text(
                text = "Format",
                color = TzColors.TextMuted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.12.sp,
                modifier = Modifier.padding(bottom = 9.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                DownloadOptionCard(
                    label = "PDF",
                    isCurrent = format == DownloadFormat.PDF,
                    onClick = { format = DownloadFormat.PDF },
                    modifier = Modifier.weight(1f)
                ) { tint ->
                    TzIcons.DocumentFile(modifier = Modifier.size(22.dp), tint = tint, withLines = false)
                }
                DownloadOptionCard(
                    label = "Text (.txt)",
                    isCurrent = format == DownloadFormat.TXT,
                    onClick = { format = DownloadFormat.TXT },
                    modifier = Modifier.weight(1f)
                ) { tint ->
                    TzIcons.DocumentFile(modifier = Modifier.size(22.dp), tint = tint, withLines = true)
                }
            }

            // Slot: PDF Theme or Plain text info
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 92.dp)
                    .padding(bottom = 16.dp)
            ) {
                if (format == DownloadFormat.PDF) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "PDF theme",
                            color = TzColors.TextMuted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.12.sp,
                            modifier = Modifier.padding(bottom = 9.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            DownloadOptionCard(
                                label = "Light",
                                isCurrent = theme == PdfTheme.LIGHT,
                                onClick = { theme = PdfTheme.LIGHT },
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 26.dp, height = 18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(0xFFF4F4F6))
                                        .border(1.dp, TzColors.CardBorder, RoundedCornerShape(5.dp))
                                )
                            }
                            DownloadOptionCard(
                                label = "Dark",
                                isCurrent = theme == PdfTheme.DARK,
                                onClick = { theme = PdfTheme.DARK },
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 26.dp, height = 18.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(0xFF0D0E11))
                                        .border(1.dp, TzColors.CardBorder, RoundedCornerShape(5.dp))
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 90.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(TzColors.Card)
                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(13.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Plain text export",
                            color = TzColors.TextMuted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                        Text(
                            text = buildAnnotatedString {
                                append("Exports a clean UTF-8 ")
                                withStyle(SpanStyle(color = TzColors.Text, fontWeight = FontWeight.Bold)) {
                                    append(".txt")
                                }
                                append(" file containing your note title, label, and body content—ready for quick sharing or editing in any text editor.")
                            },
                            color = TzColors.TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.4.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                TzTextButton(text = "Cancel", onClick = onDismiss)
                TzTextButton(
                    text = "Download",
                    isPrimary = true,
                    onClick = { onDownload(format, theme) }
                )
            }
        }
    }
}

@Composable
private fun DownloadOptionCard(
    label: String,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    val tint = if (isCurrent) TzColors.Text else TzColors.TextMuted
    val borderColor = if (isCurrent) TzColors.AccentStrong else TzColors.CardBorder

    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .then(if (isCurrent) Modifier.border(2.dp, TzColors.AccentWash, shape) else Modifier)
            .clip(shape)
            .background(TzColors.Card)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically)
    ) {
        icon(tint)
        Text(
            text = label,
            color = tint,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
