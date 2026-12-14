package com.tzerone.tznotes.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class HsvColor(
    val h: Float,
    val s: Float,
    val v: Float
)

object ColorUtils {
    val PRESET_COLORS = listOf(
        "#E5484D",
        "#F5A623",
        "#F4C724",
        "#3DD68C",
        "#22D3EE",
        "#5F76FF",
        "#8B5CF6",
        "#F472B6"
    )

    private val HEX6_REGEX = Regex("^#[0-9a-fA-F]{6}$")
    private val RGBA_REGEX = Regex("rgba?\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)(?:\\s*,\\s*([\\d.]+))?\\s*\\)")

    fun isValidHex6(hex: String?): Boolean =
        hex != null && HEX6_REGEX.matches(hex.trim())

    fun normalizeHexOrDefault(hex: String?, fallback: String = "#8B5CF6"): String {
        val trimmed = hex?.trim().orEmpty()
        val withHash = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
        return if (HEX6_REGEX.matches(withHash)) withHash.uppercase() else fallback
    }

    fun hexToHsv(hex: String?): HsvColor {
        val clean = normalizeHexOrDefault(hex).removePrefix("#")
        val r = clean.substring(0, 2).toInt(16) / 255f
        val g = clean.substring(2, 4).toInt(16) / 255f
        val b = clean.substring(4, 6).toInt(16) / 255f
        val cMax = max(r, max(g, b))
        val cMin = min(r, min(g, b))
        val d = cMax - cMin

        var h = 0f
        if (d != 0f) {
            h = when (cMax) {
                r -> 60f * (((g - b) / d) % 6f)
                g -> 60f * (((b - r) / d) + 2f)
                else -> 60f * (((r - g) / d) + 4f)
            }
        }
        if (h < 0f) h += 360f
        val s = if (cMax == 0f) 0f else d / cMax
        return HsvColor(h = h, s = s, v = cMax)
    }

    fun hsvToHex(h: Float, s: Float, v: Float): String {
        val normH = ((h % 360f) + 360f) % 360f
        val sat = s.coerceIn(0f, 1f)
        val value = v.coerceIn(0f, 1f)
        val c = value * sat
        val x = c * (1f - abs((normH / 60f) % 2f - 1f))
        val m = value - c
        val (r, g, b) = when {
            normH < 60f -> Triple(c, x, 0f)
            normH < 120f -> Triple(x, c, 0f)
            normH < 180f -> Triple(0f, c, x)
            normH < 240f -> Triple(0f, x, c)
            normH < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun toHex(component: Float): String =
            ((component + m) * 255f).roundToInt().coerceIn(0, 255).toString(16).padStart(2, '0')
        return "#${toHex(r)}${toHex(g)}${toHex(b)}".uppercase()
    }

    fun hexToRgbaString(hex: String?, alpha: Float): String {
        val clean = normalizeHexOrDefault(hex).removePrefix("#")
        val r = clean.substring(0, 2).toInt(16)
        val g = clean.substring(2, 4).toInt(16)
        val b = clean.substring(4, 6).toInt(16)
        val aStr = if (alpha == 0.18f) "0.18" else alpha.toString()
        return "rgba($r,$g,$b,$aStr)"
    }

    fun parseColorInt(colorStr: String?, fallback: Int = 0xFF8B5CF6.toInt()): Int {
        if (colorStr.isNullOrBlank()) return fallback
        val s = colorStr.trim()
        if (s.startsWith("#")) {
            val clean = s.removePrefix("#")
            return when (clean.length) {
                3 -> {
                    val r = clean[0].toString().repeat(2).toIntOrNull(16) ?: return fallback
                    val g = clean[1].toString().repeat(2).toIntOrNull(16) ?: return fallback
                    val b = clean[2].toString().repeat(2).toIntOrNull(16) ?: return fallback
                    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
                6 -> {
                    val rgb = clean.toIntOrNull(16) ?: return fallback
                    (0xFF shl 24) or rgb
                }
                8 -> clean.toLongOrNull(16)?.toInt() ?: fallback
                else -> fallback
            }
        }
        val rgba = RGBA_REGEX.matchEntire(s)
        if (rgba != null) {
            val r = rgba.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return fallback
            val g = rgba.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return fallback
            val b = rgba.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return fallback
            val aFloat = rgba.groupValues.getOrNull(4)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
            val a = (aFloat * 255f).roundToInt().coerceIn(0, 255)
            return (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        return fallback
    }
}
