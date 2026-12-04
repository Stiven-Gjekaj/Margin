package io.github.stivengjekaj.margin.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathTest {
    @Test
    fun parsesAllHexForms() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.parseHex("#F00"))
        assertEquals(0xFF336699.toInt(), ColorMath.parseHex("336699"))
        assertEquals(0x80336699.toInt(), ColorMath.parseHex("#80336699"))
        assertNull(ColorMath.parseHex("#12"))
        assertNull(ColorMath.parseHex("#GGGGGG"))
    }

    @Test
    fun hexRoundTrip() {
        assertEquals("#336699", ColorMath.toHex(ColorMath.parseHex("#336699")!!))
        assertEquals("#80336699", ColorMath.toHex(ColorMath.parseHex("#80336699")!!))
    }

    @Test
    fun contrastMatchesWcagReferenceValues() {
        val black = ColorMath.parseHex("#000000")!!
        val white = ColorMath.parseHex("#FFFFFF")!!
        assertEquals(21.0, ColorMath.contrast(black, white), 0.01)
        // #767676 on white is the classic 4.54:1 pair.
        assertEquals(4.54, ColorMath.contrast(ColorMath.parseHex("#767676")!!, white), 0.01)
        assertTrue(ColorMath.meetsAa(ColorMath.parseHex("#767676")!!, white))
        assertFalse(ColorMath.meetsAa(ColorMath.parseHex("#777777")!!, white))
    }

    @Test
    fun hsvRoundTrip() {
        for (hex in listOf("#336699", "#FF0000", "#00FF00", "#0000FF", "#808080", "#C2410C")) {
            val c = ColorMath.parseHex(hex)!!
            val hsv = ColorMath.toHsv(c)
            assertEquals(hex, ColorMath.toHex(ColorMath.fromHsv(hsv[0], hsv[1], hsv[2])))
        }
    }

    @Test
    fun presetTextPassesAaOnItsBackground() {
        for (p in ThemePresets.all) {
            val bg = ColorMath.parseHex(p.colors.background)!!
            val surface = ColorMath.parseHex(p.colors.surface)!!
            for (fg in listOf(p.colors.textPrimary, p.colors.textSecondary, p.colors.textTertiary)) {
                val c = ColorMath.parseHex(fg)!!
                assertTrue("${p.id} $fg on background", ColorMath.meetsAa(c, bg))
                assertTrue("${p.id} $fg on surface", ColorMath.meetsAa(c, surface))
            }
            assertTrue(
                "${p.id} onPrimary",
                ColorMath.meetsAa(ColorMath.parseHex(p.colors.onPrimary)!!, ColorMath.parseHex(p.colors.primary)!!)
            )
        }
    }
}
