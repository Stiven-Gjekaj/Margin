package io.github.stivengjekaj.margin.core.model

import kotlinx.serialization.Serializable

/** A top-level screen of the app. */
@Serializable
enum class AppTab { DASHBOARD, NOTES, CALENDAR, SETTINGS }

/** Where the main navigation shows. */
@Serializable
enum class NavStyle { AUTO, BOTTOM_BAR, RAIL }

/** The layout choices of the user. */
@Serializable
data class LayoutPrefs(
    val startTab: AppTab = AppTab.DASHBOARD,
    val navStyle: NavStyle = NavStyle.AUTO,
    val tabs: List<AppTab> = listOf(AppTab.DASHBOARD, AppTab.NOTES, AppTab.CALENDAR, AppTab.SETTINGS),
    val weekStartsOnMonday: Boolean = true,
    val use24Hour: Boolean = true,
) {
    /** Settings is always visible, so that the user cannot lock themself out. */
    val visibleTabs: List<AppTab>
        get() = (tabs.distinct() + if (AppTab.SETTINGS in tabs) emptyList() else listOf(AppTab.SETTINGS))
}
