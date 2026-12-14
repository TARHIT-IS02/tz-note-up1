package com.tzerone.tznotes.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val MAX_AVATAR_BYTES = 2 * 1024 * 1024
private const val TARGET_AVATAR_PX = 192
private val avatarCache = LruCache<String, ImageBitmap>(24)

private fun readBoundedStream(stream: InputStream, maxBytes: Int): ByteArray? {
    val out = ByteArrayOutputStream(8192)
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val read = stream.read(buffer)
        if (read <= 0) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

private fun decodeSampledAvatar(bytes: ByteArray, targetPx: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    while ((bounds.outWidth / (sampleSize * 2)) >= targetPx &&
        (bounds.outHeight / (sampleSize * 2)) >= targetPx
    ) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()
}

@Composable
fun TzNavigationDrawer(
    isOpen: Boolean,
    currentView: AppView,
    onSelectView: (AppView) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TzColors.OverlayScrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = isOpen,
            enter = slideInHorizontally(tween(240)) { -it },
            exit = slideOutHorizontally(tween(240)) { -it }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.78f)
                    .widthIn(max = 300.dp)
                    .background(TzColors.BgElevated)
                    .border(1.dp, TzColors.CardBorder)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TzIcons.BrandMark(
                        modifier = Modifier.size(width = 32.dp, height = 36.dp),
                        tint = TzColors.Text
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "TZ Notes",
                        color = TzColors.Text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.2).sp,
                        modifier = Modifier.weight(1f)
                    )
                    TzIconButton(onClick = onDismiss, size = 36.dp) {
                        TzIcons.Close(modifier = Modifier.size(18.dp), tint = TzColors.TextMuted)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    DrawerItem(
                        label = "Notes",
                        isActive = currentView == AppView.HOME,
                        onClick = { onSelectView(AppView.HOME) }
                    ) { tint -> TzIcons.Home(modifier = Modifier.size(18.dp), tint = tint) }

                    DrawerItem(
                        label = "Pinned",
                        isActive = currentView == AppView.PINNED,
                        onClick = { onSelectView(AppView.PINNED) }
                    ) { tint -> TzIcons.Pin(modifier = Modifier.size(18.dp), tint = tint) }

                    DrawerItem(
                        label = "Code",
                        isActive = currentView == AppView.CODE,
                        onClick = { onSelectView(AppView.CODE) }
                    ) { tint -> TzIcons.Code(modifier = Modifier.size(18.dp), tint = tint) }

                    DrawerItem(
                        label = "Archive",
                        isActive = currentView == AppView.ARCHIVE,
                        onClick = { onSelectView(AppView.ARCHIVE) }
                    ) { tint -> TzIcons.ArchiveBox(modifier = Modifier.size(18.dp), tint = tint) }

                    DrawerItem(
                        label = "Trash",
                        isActive = currentView == AppView.TRASH,
                        onClick = { onSelectView(AppView.TRASH) }
                    ) { tint -> TzIcons.TrashBin(modifier = Modifier.size(18.dp), tint = tint) }

                    DrawerItem(
                        label = "Settings",
                        isActive = false,
                        onClick = onOpenSettings
                    ) { tint -> TzIcons.SettingsGear(modifier = Modifier.size(18.dp), tint = tint) }
                }
            }
        }
    }
}

@Composable
fun AccountAvatar(
    photoUrl: String?,
    displayName: String,
    email: String,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<ImageBitmap?>(
        initialValue = photoUrl?.let { avatarCache.get(it) },
        key1 = photoUrl
    ) {
        val url = photoUrl?.takeIf { it.isNotBlank() } ?: run {
            value = null
            return@produceState
        }
        avatarCache.get(url)?.let {
            value = it
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            if (!url.startsWith("https://", ignoreCase = true)) {
                return@withContext null
            }
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    doInput = true
                }
                conn.connect()
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val bytes = conn.inputStream.use { stream -> readBoundedStream(stream, MAX_AVATAR_BYTES) }
                    bytes?.let { decodeSampledAvatar(it, TARGET_AVATAR_PX) }?.also { img ->
                        avatarCache.put(url, img)
                    }
                } else {
                    null
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
        }
    }

    val initial = (displayName.firstOrNull { it.isLetterOrDigit() }
        ?: email.firstOrNull { it.isLetterOrDigit() }
        ?: 'G').uppercaseChar().toString()

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(TzColors.AccentWash)
            .border(1.dp, TzColors.CardBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val loadedBitmap = bitmap
        if (loadedBitmap != null) {
            Image(
                bitmap = loadedBitmap,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                color = TzColors.AccentStrong,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DrawerItem(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val bg = if (isActive) TzColors.NavHighlight else Color.Transparent
    val tint = if (isActive) TzColors.NavActiveTint else TzColors.TextMuted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        icon(tint)
        Text(
            text = label,
            color = tint,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
