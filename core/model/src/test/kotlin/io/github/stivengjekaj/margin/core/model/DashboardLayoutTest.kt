package io.github.stivengjekaj.margin.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DashboardLayoutTest {
    private val base = DashboardLayout(listOf(CardConfig(CardType.TODAY), CardConfig(CardType.INBOX), CardConfig(CardType.TAG_CLOUD)))

    @Test
    fun moveReorders() {
        assertEquals(listOf(CardType.INBOX, CardType.TAG_CLOUD, CardType.TODAY), base.move(0, 2).cards.map { it.type })
        assertEquals(base, base.move(0, 9))
    }

    @Test
    fun resizeRemoveAdd() {
        assertTrue(base.toggleWide(1).cards[1].wide)
        assertFalse(base.remove(0).cards.any { it.type == CardType.TODAY })
        assertEquals(base, base.add(CardType.TODAY))
        assertTrue(CardType.LAST_YEAR in base.missing)
        assertEquals(CardType.LAST_YEAR, base.add(CardType.LAST_YEAR).cards.last().type)
    }

    @Test
    fun layoutSurvivesJson() {
        val json = kotlinx.serialization.json.Json.encodeToString(DashboardLayout.serializer(), base.toggleWide(2))
        assertEquals(base.toggleWide(2), kotlinx.serialization.json.Json.decodeFromString(DashboardLayout.serializer(), json))
    }
}
