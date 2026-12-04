package io.github.stivengjekaj.margin.feature.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarLogicTest {
    @Test
    fun densityLevelsRise() {
        assertEquals(listOf(-1, 0, 1, 2, 2, 3, 3, 4, 4), listOf(0, 1, 2, 3, 4, 5, 6, 7, 20).map(::densityLevel))
    }
}
