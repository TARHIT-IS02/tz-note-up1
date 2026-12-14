package com.tzerone.tznotes

import com.tzerone.tznotes.domain.ColorUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorUtilsTest {

    @Test
    fun hsvRoundTrip_preservesPrimaryColors() {
        val redHsv = ColorUtils.hexToHsv("#FF0000")
        assertEquals(0f, redHsv.h, 0.5f)
        assertEquals(1f, redHsv.s, 0.01f)
        assertEquals(1f, redHsv.v, 0.01f)
        assertEquals("#FF0000", ColorUtils.hsvToHex(redHsv.h, redHsv.s, redHsv.v))

        val violetHsv = ColorUtils.hexToHsv("#8B5CF6")
        assertEquals("#8B5CF6", ColorUtils.hsvToHex(violetHsv.h, violetHsv.s, violetHsv.v))
    }

    @Test
    fun parseColorInt_parsesHexAndRgba() {
        assertEquals(0xFF4A63E7.toInt(), ColorUtils.parseColorInt("#4A63E7"))
        val rgba = ColorUtils.parseColorInt("rgba(244,199,36,0.18)")
        assertEquals(0x2EF4C724, rgba)
    }
}
