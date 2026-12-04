package io.github.stivengjekaj.margin.feature.settings

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.theme.FontResolver
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.MarginTopBar
import io.github.stivengjekaj.margin.core.ui.SectionHeader

private enum class Page { MAIN, THEMES, LAYOUT, DATES, NOTES, REMINDERS, APP_ICON, TIPS, ABOUT }

/**
 * The settings, with its own small page stack. Back goes to the main list first.
 * [extraRows] lets the app add rows, such as backup and about.
 */
@Composable
fun SettingsScreen(
    onOpenBattery: () -> Unit,
    appIcons: Map<String, Int>,
    modifier: Modifier = Modifier,
    extraRows: @Composable () -> Unit = {},
    vm: SettingsViewModel = hiltViewModel()
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val themes by vm.allThemes.collectAsStateWithLifecycle()
    val working by vm.working.collectAsStateWithLifecycle()
    val pendingImport by vm.pendingImport.collectAsStateWithLifecycle()
    val packs by vm.packs.collectAsStateWithLifecycle()
    val appIcon by vm.appIcon.collectAsStateWithLifecycle()
    val status by vm.modelStatus.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(Page.MAIN) }
    val fonts = remember(vm.fontDir) { FontResolver(vm.fontDir) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    vm.systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    LaunchedEffect(Unit) {
        vm.messages.collect { m ->
            when (m) {
                is SettingsMessage.Text -> snackbar.showSnackbar(resources.getString(m.res, *listOfNotNull(m.arg, m.arg2).toTypedArray()))

                is SettingsMessage.Share -> context.startActivity(
                    Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m.text), null)
                )
            }
        }
    }
    working?.let { spec ->
        ThemeEditor(vm, spec, fonts, packs, onClose = vm::closeEditor)
        return
    }
    BackHandler(enabled = page != Page.MAIN) { page = Page.MAIN }
    val title = when (page) {
        Page.MAIN -> stringResource(R.string.set_title)
        Page.THEMES -> stringResource(R.string.th_gallery)
        Page.LAYOUT -> stringResource(R.string.set_layout)
        Page.DATES -> stringResource(R.string.set_dates)
        Page.NOTES -> stringResource(R.string.set_notes)
        Page.REMINDERS -> stringResource(R.string.set_reminders)
        Page.APP_ICON -> stringResource(R.string.ai_title)
        Page.TIPS -> stringResource(R.string.tips_title)
        Page.ABOUT -> stringResource(R.string.ab_title)
    }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            MarginTopBar(title, onBack = if (page == Page.MAIN) null else ({ page = Page.MAIN }), backDescription = stringResource(R.string.set_back))
        }
    ) { padding ->
        // Each page opens at its top.
        val scroll = remember(page) { androidx.compose.foundation.ScrollState(0) }
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(scroll).padding(bottom = Margin.spacing.xl)) {
            when (page) {
                Page.MAIN -> {
                    SectionHeader(stringResource(R.string.set_section_look))
                    NavRow(stringResource(R.string.set_themes), stringResource(R.string.set_themes_sub), AppIcon.Palette) { page = Page.THEMES }
                    NavRow(stringResource(R.string.set_layout), stringResource(R.string.set_layout_sub), AppIcon.Dashboard) { page = Page.LAYOUT }
                    NavRow(stringResource(R.string.set_app_icon), stringResource(R.string.set_app_icon_sub), AppIcon.Apps) { page = Page.APP_ICON }
                    SectionHeader(stringResource(R.string.set_section_app))
                    NavRow(stringResource(R.string.set_dates), stringResource(R.string.set_dates_sub), AppIcon.Event) { page = Page.DATES }
                    NavRow(stringResource(R.string.set_notes), null, AppIcon.Folder) { page = Page.NOTES }
                    NavRow(stringResource(R.string.set_reminders), stringResource(R.string.set_reminders_sub), AppIcon.Alarm) { page = Page.REMINDERS }
                    NavRow(stringResource(R.string.bat_title), null, AppIcon.Battery, onOpenBattery)
                    SectionHeader(stringResource(R.string.set_section_data))
                    BackupRows(vm)
                    extraRows()
                    NavRow(stringResource(R.string.tips_title), stringResource(R.string.tips_sub), AppIcon.Bolt) { page = Page.TIPS }
                    NavRow(stringResource(R.string.ab_title), stringResource(R.string.ab_sub), AppIcon.Info) { page = Page.ABOUT }
                }

                Page.THEMES -> ThemeGallery(vm, themes, fonts, onEdit = vm::startEditing)

                Page.LAYOUT -> LayoutPage(settings, vm)

                Page.DATES -> DatesPage(settings, vm, status)

                Page.NOTES -> NotesPage(settings, vm)

                Page.REMINDERS -> RemindersPage(settings, vm, onOpenBattery)

                Page.APP_ICON -> AppIconPage(vm, appIcon, appIcons)

                Page.TIPS -> TipsPage()

                Page.ABOUT -> AboutPage()
            }
        }
    }
    pendingImport?.let { ImportPreviewDialog(it, vm, fonts) }
}
