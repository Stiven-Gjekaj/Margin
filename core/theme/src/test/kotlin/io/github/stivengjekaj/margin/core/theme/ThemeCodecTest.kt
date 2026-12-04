package io.github.stivengjekaj.margin.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCodecTest {
    @Test
    fun everyPresetSurvivesJsonRoundTrip() {
        for (preset in ThemePresets.all) {
            assertEquals(preset, ThemeCodec.decode(ThemeCodec.encode(preset)))
        }
    }

    @Test
    fun everyPresetSurvivesShareStringRoundTrip() {
        for (preset in ThemePresets.all) {
            val text = ThemeCodec.toShareString(preset)
            assertTrue(text.startsWith(ThemeCodec.SHARE_PREFIX))
            assertEquals(preset, ThemeCodec.fromShareString(text))
        }
    }

    @Test
    fun schemaOneMovesCornerRadiusIntoShape() {
        val v1 = ThemeCodec.encode(ThemePresets.Light)
            .replace("\"schemaVersion\": 2", "\"schemaVersion\": 1, \"cornerRadius\": 7")
        val theme = ThemeCodec.decode(v1)
        assertEquals(7f, theme.shape.cornerRadiusDp)
        assertEquals(ThemeCodec.CURRENT_SCHEMA, theme.schemaVersion)
    }

    @Test
    fun aNewerSchemaIsRefused() {
        val future = ThemeCodec.encode(ThemePresets.Light).replace("\"schemaVersion\": 2", "\"schemaVersion\": 99")
        assertThrows(ThemeFormatException::class.java) { ThemeCodec.decode(future) }
    }

    @Test
    fun badInputGivesAFormatError() {
        assertThrows(ThemeFormatException::class.java) { ThemeCodec.decode("not json") }
        assertThrows(ThemeFormatException::class.java) { ThemeCodec.fromShareString("hello") }
        assertThrows(ThemeFormatException::class.java) { ThemeCodec.fromShareString("margin1:!!!") }
    }
}
