package io.github.stivengjekaj.margin.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LayoutPrefsTest {
    @Test
    fun settingsTabIsAlwaysVisible() {
        val prefs = LayoutPrefs(tabs = listOf(AppTab.NOTES, AppTab.CALENDAR))
        assertEquals(listOf(AppTab.NOTES, AppTab.CALENDAR, AppTab.SETTINGS), prefs.visibleTabs)
    }

    @Test
    fun duplicateTabsShowOnce() {
        val prefs = LayoutPrefs(tabs = listOf(AppTab.NOTES, AppTab.NOTES, AppTab.SETTINGS))
        assertEquals(listOf(AppTab.NOTES, AppTab.SETTINGS), prefs.visibleTabs)
    }
}
