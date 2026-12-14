package com.tzerone.tznotes.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.ThemeMode

@Composable
fun resolveIsLightTheme(themeMode: ThemeMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (themeMode) {
        ThemeMode.LIGHT -> true
        ThemeMode.DARK -> false
        ThemeMode.SYSTEM -> !systemDark
    }
}

@Composable
fun TzNotesTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColorHex: String = AppSettings.DEFAULT_ACCENT_HEX,
    content: @Composable () -> Unit
) {
    val isLight = resolveIsLightTheme(themeMode)
    val palette = remember(isLight, accentColorHex) {
        buildTzColorPalette(isLight = isLight, accentHex = accentColorHex)
    }
    val colorScheme = remember(palette) {
        if (palette.isLight) {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                secondary = palette.accentStrong,
                background = palette.bg,
                onBackground = palette.text,
                surface = palette.bgElevated,
                onSurface = palette.text,
                surfaceVariant = palette.card,
                onSurfaceVariant = palette.textMuted,
                outline = palette.cardBorder,
                error = palette.danger
            )
        } else {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                secondary = palette.accentStrong,
                background = palette.bg,
                onBackground = palette.text,
                surface = palette.bgElevated,
                onSurface = palette.text,
                surfaceVariant = palette.card,
                onSurfaceVariant = palette.textMuted,
                outline = palette.cardBorder,
                error = palette.danger
            )
        }
    }
    val selectionColors = remember(palette) {
        TextSelectionColors(
            handleColor = palette.accentStrong,
            backgroundColor = palette.selectionHighlight
        )
    }

    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(
            LocalTzColors provides palette,
            LocalTextSelectionColors provides selectionColors
        ) {
            content()
        }
    }
}
