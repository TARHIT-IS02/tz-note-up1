package com.tzerone.tznotes.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.domain.ColorUtils

@Immutable
data class TzColorPalette(
    val isLight: Boolean,
    val bg: Color,
    val bgOuter: Color,
    val bgElevated: Color,
    val modalBg: Color,
    val modalBorder: Color,
    val inputBg: Color,
    val card: Color,
    val cardBorder: Color,
    val cardHover: Color,
    val rowDivider: Color,
    val toastBg: Color,
    val text: Color,
    val textMuted: Color,
    val textFaint: Color,
    val accent: Color,
    val accentStrong: Color,
    val accentWash: Color,
    val onAccent: Color,
    val pin: Color,
    val danger: Color,
    val dangerWash: Color,
    val success: Color,
    val successWash: Color,
    val navHighlight: Color,
    val navActiveTint: Color,
    val selectionHighlight: Color,
    val overlayScrim: Color,
    val subtleSurface: Color,
    val subtleBorder: Color
)

fun buildTzColorPalette(isLight: Boolean, accentHex: String): TzColorPalette {
    val cleanHex = ColorUtils.normalizeHexOrDefault(accentHex, AppSettings.DEFAULT_ACCENT_HEX)
    val baseAccent = Color(ColorUtils.parseColorInt(cleanHex, 0xFF4A63E7.toInt()))
    val accentStrong = when {
        cleanHex.equals(AppSettings.DEFAULT_ACCENT_HEX, ignoreCase = true) && !isLight -> Color(0xFF5F76FF)
        isLight -> lerp(baseAccent, Color.Black, 0.10f)
        else -> lerp(baseAccent, Color.White, 0.16f)
    }
    val onAccent = if (baseAccent.luminance() > 0.62f) Color(0xFF161820) else Color.White

    return if (isLight) {
        TzColorPalette(
            isLight = true,
            bg = Color(0xFFF2F3F7),
            bgOuter = Color(0xFFE7E9F0),
            bgElevated = Color(0xFFFAFBFD),
            modalBg = Color(0xFFF6F7FB),
            modalBorder = Color(0xFFD4D8E4),
            inputBg = Color(0xFFECEEF4),
            card = Color(0xFFFCFDFE),
            cardBorder = Color(0xFFDCE0EC),
            cardHover = Color(0xFFEEF0F6),
            rowDivider = Color(0xFFE3E6F0),
            toastBg = Color(0xFFF8F9FC),
            text = Color(0xFF1A1C24),
            textMuted = Color(0xFF595E70),
            textFaint = Color(0xFF888D9F),
            accent = baseAccent,
            accentStrong = accentStrong,
            accentWash = baseAccent.copy(alpha = 0.14f),
            onAccent = onAccent,
            pin = Color(0xFFD19318),
            danger = Color(0xFFD9383E),
            dangerWash = Color(0x1BD9383E),
            success = Color(0xFF16995F),
            successWash = Color(0x1B16995F),
            navHighlight = Color(0x121A1C24),
            navActiveTint = Color(0xFF1A1C24),
            selectionHighlight = baseAccent.copy(alpha = 0.28f),
            overlayScrim = Color.Black.copy(alpha = 0.42f),
            subtleSurface = Color(0xFFEAECEF),
            subtleBorder = Color(0xFFD5D9E4)
        )
    } else {
        TzColorPalette(
            isLight = false,
            bg = Color(0xFF0D0E11),
            bgOuter = Color(0xFF08090B),
            bgElevated = Color(0xFF17181D),
            modalBg = Color(0xFF14151B),
            modalBorder = Color(0xFF30313A),
            inputBg = Color(0xFF181920),
            card = Color(0xFF1A1B21),
            cardBorder = Color(0xFF2A2B33),
            cardHover = Color(0xFF202127),
            rowDivider = Color(0xFF25262E),
            toastBg = Color(0xFF232430),
            text = Color(0xFFECECEF),
            textMuted = Color(0xFF8B8C96),
            textFaint = Color(0xFF55565F),
            accent = baseAccent,
            accentStrong = accentStrong,
            accentWash = baseAccent.copy(alpha = 0.16f),
            onAccent = onAccent,
            pin = Color(0xFFE8B34E),
            danger = Color(0xFFE5484D),
            dangerWash = Color(0x24E5484D),
            success = Color(0xFF3DD68C),
            successWash = Color(0x243DD68C),
            navHighlight = Color(0x1AFFFFFF),
            navActiveTint = Color.White,
            selectionHighlight = baseAccent.copy(alpha = 0.45f),
            overlayScrim = Color.Black.copy(alpha = 0.74f),
            subtleSurface = Color.White.copy(alpha = 0.03f),
            subtleBorder = Color.White.copy(alpha = 0.08f)
        )
    }
}

val LocalTzColors = staticCompositionLocalOf {
    buildTzColorPalette(isLight = false, accentHex = AppSettings.DEFAULT_ACCENT_HEX)
}

object TzColors {
    val isLight: Boolean @Composable @ReadOnlyComposable get() = LocalTzColors.current.isLight
    val Bg: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.bg
    val BgOuter: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.bgOuter
    val BgElevated: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.bgElevated
    val ModalBg: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.modalBg
    val ModalBorder: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.modalBorder
    val InputBg: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.inputBg
    val Card: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.card
    val CardBorder: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.cardBorder
    val CardHover: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.cardHover
    val RowDivider: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.rowDivider
    val ToastBg: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.toastBg

    val Text: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.text
    val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.textMuted
    val TextFaint: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.textFaint

    val Accent: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.accent
    val AccentStrong: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.accentStrong
    val AccentWash: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.accentWash
    val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.onAccent

    val Pin: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.pin
    val Danger: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.danger
    val DangerWash: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.dangerWash
    val Success: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.success
    val SuccessWash: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.successWash

    val NavHighlight: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.navHighlight
    val NavActiveTint: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.navActiveTint
    val SelectionHighlight: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.selectionHighlight
    val OverlayScrim: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.overlayScrim
    val SubtleSurface: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.subtleSurface
    val SubtleBorder: Color @Composable @ReadOnlyComposable get() = LocalTzColors.current.subtleBorder
}
