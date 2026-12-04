package io.github.stivengjekaj.margin.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.window.core.layout.WindowSizeClass
import io.github.stivengjekaj.margin.R
import io.github.stivengjekaj.margin.core.model.AppSettings
import io.github.stivengjekaj.margin.core.model.AppTab
import io.github.stivengjekaj.margin.core.model.NavStyle
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.BackgroundMode
import io.github.stivengjekaj.margin.core.ui.MarginBackground
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.feature.calendar.CalendarScreen
import io.github.stivengjekaj.margin.feature.calendar.InboxScreen
import io.github.stivengjekaj.margin.feature.dashboard.DashboardScreen
import io.github.stivengjekaj.margin.feature.notes.browser.NotesScreen
import io.github.stivengjekaj.margin.feature.notes.editor.EditorScreen
import io.github.stivengjekaj.margin.feature.notes.search.SearchScreen
import io.github.stivengjekaj.margin.feature.notes.trash.TrashScreen
import io.github.stivengjekaj.margin.feature.settings.BatteryGuideScreen
import io.github.stivengjekaj.margin.feature.settings.SettingsScreen
import kotlin.reflect.KClass

private data class TabInfo(val tab: AppTab, val route: Any, val routeClass: KClass<*>, @StringRes val label: Int, val icon: AppIcon)

private val tabInfo = mapOf(
    AppTab.DASHBOARD to TabInfo(AppTab.DASHBOARD, Routes.Dashboard, Routes.Dashboard::class, R.string.tab_dashboard, AppIcon.Dashboard),
    AppTab.NOTES to TabInfo(AppTab.NOTES, Routes.Notes, Routes.Notes::class, R.string.tab_notes, AppIcon.Notes),
    AppTab.CALENDAR to TabInfo(AppTab.CALENDAR, Routes.Calendar, Routes.Calendar::class, R.string.tab_calendar, AppIcon.Calendar),
    AppTab.SETTINGS to TabInfo(AppTab.SETTINGS, Routes.Settings, Routes.Settings::class, R.string.tab_settings, AppIcon.Settings)
)

@Composable
fun MarginShell(settings: AppSettings, openRequest: OpenRequest? = null, onOpenHandled: () -> Unit = {}) {
    val nav = rememberNavController()
    LaunchedEffect(openRequest) {
        openRequest?.let {
            nav.navigate(Routes.Editor(it.path, it.offset))
            onOpenHandled()
        }
    }
    val tabs = settings.layout.visibleTabs.mapNotNull { tabInfo[it] }
    val windowInfo = currentWindowAdaptiveInfo()
    val wide = windowInfo.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    // Tablets and open foldables show the note list and the open note side by side.
    val expanded = windowInfo.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    val useRail = when (settings.layout.navStyle) {
        NavStyle.AUTO -> wide
        NavStyle.RAIL -> true
        NavStyle.BOTTOM_BAR -> false
    }
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination
    val showNav = tabs.any { t -> current?.hasRoute(t.routeClass) == true } || current == null
    val start = tabInfo[settings.layout.startTab]?.takeIf { it in tabs } ?: tabs.first()

    Row(Modifier.fillMaxSize()) {
        if (useRail && showNav) {
            NavigationRail(containerColor = Margin.colors.surface) {
                tabs.forEach { t ->
                    val selected = current?.hasRoute(t.routeClass) == true
                    NavigationRailItem(
                        selected = selected,
                        onClick = { nav.goToTab(t.route) },
                        icon = { MarginIcon(t.icon, null, tint = if (selected) Margin.colors.primary else Margin.colors.textSecondary) },
                        label = { Text(stringResource(t.label)) },
                        colors = NavigationRailItemDefaults.colors(
                            indicatorColor = Margin.colors.surfaceHighest,
                            selectedTextColor = Margin.colors.textPrimary,
                            unselectedTextColor = Margin.colors.textSecondary
                        )
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (!useRail && showNav) {
                    NavigationBar(containerColor = Margin.colors.surface) {
                        tabs.forEach { t ->
                            val selected = current?.hasRoute(t.routeClass) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { nav.goToTab(t.route) },
                                icon = {
                                    MarginIcon(t.icon, null, tint = if (selected) Margin.colors.primary else Margin.colors.textSecondary)
                                },
                                label = { Text(stringResource(t.label)) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = Margin.colors.surfaceHighest,
                                    selectedTextColor = Margin.colors.textPrimary,
                                    unselectedTextColor = Margin.colors.textSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            NavHost(navController = nav, startDestination = start.route, modifier = Modifier.padding(padding)) {
                composable<Routes.Dashboard> {
                    MarginBackground(BackgroundMode.DASHBOARD) {
                        DashboardScreen(
                            onOpenNote = { path, offset -> nav.navigate(Routes.Editor(path, offset)) },
                            onOpenCalendar = { nav.goToTab(Routes.Calendar) },
                            onOpenInbox = { nav.navigate(Routes.Inbox) },
                            onSearchTag = { nav.navigate(Routes.Search(it)) }
                        )
                    }
                }
                composable<Routes.Notes> {
                    MarginBackground(BackgroundMode.NOTES) {
                        if (expanded) {
                            NotesListDetail(nav)
                        } else {
                            NotesScreen(
                                onOpenNote = { nav.navigate(Routes.Editor(it)) },
                                onOpenSearch = { nav.navigate(Routes.Search()) },
                                onOpenTrash = { nav.navigate(Routes.Trash) }
                            )
                        }
                    }
                }
                composable<Routes.Editor> { entry ->
                    val route = entry.toRoute<Routes.Editor>()
                    MarginBackground(BackgroundMode.NOTES) {
                        EditorScreen(
                            onBack = { nav.popBackStack() },
                            onOpenNote = { nav.navigate(Routes.Editor(it)) },
                            initialOffset = route.offset.takeIf { it >= 0 },
                            onOpenCalendar = { nav.goToTab(Routes.Calendar) }
                        )
                    }
                }
                composable<Routes.Search> {
                    MarginBackground(BackgroundMode.NOTES) {
                        SearchScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(Routes.Editor(it)) })
                    }
                }
                composable<Routes.Trash> { MarginBackground(BackgroundMode.NOTES) { TrashScreen(onBack = { nav.popBackStack() }) } }
                composable<Routes.Calendar> {
                    MarginBackground(BackgroundMode.CALENDAR) {
                        CalendarScreen(
                            onOpenNote = { path, offset -> nav.navigate(Routes.Editor(path, offset)) },
                            onOpenInbox = { nav.navigate(Routes.Inbox) }
                        )
                    }
                }
                composable<Routes.Inbox> {
                    MarginBackground(BackgroundMode.CALENDAR) {
                        InboxScreen(onBack = { nav.popBackStack() }, onOpenNote = { path, offset -> nav.navigate(Routes.Editor(path, offset)) })
                    }
                }
                composable<Routes.Settings> {
                    MarginBackground(BackgroundMode.DASHBOARD) {
                        SettingsScreen(
                            onOpenBattery = { nav.navigate(Routes.BatteryGuide) },
                            appIcons = mapOf(
                                "Default" to R.mipmap.ic_launcher,
                                "Dark" to R.mipmap.ic_launcher_dark,
                                "Ink" to R.mipmap.ic_launcher_ink,
                                "Ember" to R.mipmap.ic_launcher_ember
                            )
                        )
                    }
                }
                composable<Routes.BatteryGuide> { MarginBackground(BackgroundMode.DASHBOARD) { BatteryGuideScreen(onBack = { nav.popBackStack() }) } }
            }
        }
    }
}

private fun NavHostController.goToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The notes on a wide screen: the list at the start, the open note at the end.
 * The detail pane has its own small back stack, so links between notes and the back gesture work in the pane.
 */
@Composable
private fun NotesListDetail(nav: NavHostController) {
    val detail = rememberNavController()
    Row(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Box(Modifier.weight(0.4f)) {
            NotesScreen(
                onOpenNote = { path ->
                    detail.navigate(Routes.Editor(path)) {
                        popUpTo(Routes.NoNoteOpen)
                        launchSingleTop = true
                    }
                },
                onOpenSearch = { nav.navigate(Routes.Search()) },
                onOpenTrash = { nav.navigate(Routes.Trash) }
            )
        }
        androidx.compose.material3.VerticalDivider(color = Margin.colors.border)
        NavHost(detail, startDestination = Routes.NoNoteOpen, modifier = Modifier.weight(0.6f)) {
            composable<Routes.NoNoteOpen> {
                io.github.stivengjekaj.margin.core.ui.EmptyState(
                    AppIcon.Note,
                    stringResource(R.string.pane_no_note_title),
                    stringResource(R.string.pane_no_note_message)
                )
            }
            composable<Routes.Editor> { entry ->
                val route = entry.toRoute<Routes.Editor>()
                EditorScreen(
                    onBack = { detail.popBackStack() },
                    onOpenNote = { detail.navigate(Routes.Editor(it)) },
                    initialOffset = route.offset.takeIf { it >= 0 },
                    onOpenCalendar = { nav.goToTab(Routes.Calendar) }
                )
            }
        }
    }
}
