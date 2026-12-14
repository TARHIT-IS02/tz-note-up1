package com.tzerone.tznotes.ui.modals

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.ui.components.TzIconButton
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography

@Composable
fun CreditsModal(
    isOpen: Boolean,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    fun openUrl(url: String) {
        runCatching {
            val uri = Uri.parse(url)
            if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        }
    }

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
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val modalHeight = maxHeight.coerceAtMost(540.dp)

            Column(
                modifier = Modifier
                    .widthIn(max = 436.dp)
                    .fillMaxWidth()
                    .height(modalHeight)
                    .shadow(24.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(TzColors.ModalBg)
                    .border(1.dp, TzColors.ModalBorder, RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Credits",
                            style = TzTypography.ModalTitle,
                            color = TzColors.Text
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "About TZ Notes and the developer.",
                            color = TzColors.TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    TzIconButton(onClick = onDismiss, size = 34.dp) {
                        TzIcons.Close(modifier = Modifier.size(18.dp), tint = TzColors.Text)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .shadow(10.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFEAB020))
                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        TzIcons.AppIcon(
                            modifier = Modifier.fillMaxSize(),
                            contentDescription = "TZ Notes icon"
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "TZ Notes",
                        color = TzColors.Text,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )

                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp, bottom = 12.dp)
                            .size(width = 44.dp, height = 3.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(TzColors.AccentStrong, TzColors.Accent)))
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CreditsInfoRow(
                            icon = { TzIcons.Smartphone(modifier = Modifier.size(18.dp), tint = TzColors.AccentStrong) },
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = TzColors.Text, fontWeight = FontWeight.Bold)) {
                                    append("TZ Notes")
                                }
                                append(" — fast, private notes & code vault.")
                            }
                        )
                        CreditsInfoRow(
                            icon = { TzIcons.UserPerson(modifier = Modifier.size(18.dp), tint = TzColors.AccentStrong) },
                            text = buildAnnotatedString {
                                append("Developed by ")
                                withStyle(SpanStyle(color = TzColors.Text, fontWeight = FontWeight.Bold)) {
                                    append("Tzerone - Tarhit")
                                }
                            }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(TzColors.Card)
                            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = "About TZ Notes",
                            color = TzColors.AccentStrong,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                        Text(
                            text = "A clean workspace for notes, code snippets, and AI prompts with pins, labels, find & replace, recovery history, PDF export, and cross-device sync.",
                            color = TzColors.TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .size(width = 44.dp, height = 3.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(TzColors.AccentStrong, TzColors.Accent)))
                    )

                    Row(
                        modifier = Modifier.padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SocialButton(
                            brandColor = Color(0xFF1877F2),
                            onClick = { openUrl("https://www.facebook.com/share/1JNygDgz3Z/") }
                        ) { pressed ->
                            TzIcons.Facebook(
                                modifier = Modifier.size(18.dp),
                                tint = if (pressed) Color(0xFF1877F2) else TzColors.TextMuted
                            )
                        }
                        SocialButton(
                            brandColor = Color(0xFFDD2A7B),
                            onClick = { openUrl("https://www.instagram.com/tzerone01") }
                        ) { pressed ->
                            TzIcons.Instagram(
                                modifier = Modifier.size(18.dp),
                                useBrandGradient = pressed,
                                tint = TzColors.TextMuted
                            )
                        }
                        SocialButton(
                            brandColor = Color(0xFFFF0000),
                            onClick = { openUrl("https://youtube.com/@tzerone01") }
                        ) { pressed ->
                            TzIcons.YouTube(
                                modifier = Modifier.size(18.dp),
                                tint = if (pressed) Color(0xFFFF0000) else TzColors.TextMuted
                            )
                        }
                        SocialButton(
                            brandColor = Color(0xFF26A5E4),
                            onClick = { openUrl("https://t.me/tzeron01") }
                        ) { pressed ->
                            TzIcons.Telegram(
                                modifier = Modifier.size(18.dp),
                                tint = if (pressed) Color(0xFF26A5E4) else TzColors.TextMuted
                            )
                        }
                    }

                    Text(
                        text = "© TZ Notes - Tzerone",
                        color = TzColors.TextFaint,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.24.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditsInfoRow(
    icon: @Composable () -> Unit,
    text: androidx.compose.ui.text.AnnotatedString
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(TzColors.Card)
            .border(1.dp, TzColors.CardBorder, RoundedCornerShape(13.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(TzColors.AccentWash),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            color = TzColors.TextMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun SocialButton(
    brandColor: Color,
    onClick: () -> Unit,
    icon: @Composable (Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(40.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(TzColors.Card)
            .border(1.dp, if (pressed) brandColor.copy(alpha = 0.45f) else TzColors.CardBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .graphicsLayer {
                val scale = if (pressed) 1.08f else 1f
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center
    ) {
        icon(pressed)
    }
}
