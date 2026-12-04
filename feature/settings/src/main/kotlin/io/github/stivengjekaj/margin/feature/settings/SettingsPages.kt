package io.github.stivengjekaj.margin.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.data.calendar.DailyNotes
import io.github.stivengjekaj.margin.core.model.AppSettings
import io.github.stivengjekaj.margin.core.model.AppTab
import io.github.stivengjekaj.margin.core.model.DateOrder
import io.github.stivengjekaj.margin.core.model.NavStyle
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.SectionHeader
import io.github.stivengjekaj.margin.extraction.ModelStatus
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
internal fun tabLabel(t: AppTab) = stringResource(
    when (t) {
        AppTab.DASHBOARD -> R.string.tab_dashboard
        AppTab.NOTES -> R.string.tab_notes
        AppTab.CALENDAR -> R.string.tab_calendar
        AppTab.SETTINGS -> R.string.tab_settings
    }
)

@Composable
internal fun LayoutPage(s: AppSettings, vm: SettingsViewModel) {
    val l = s.layout
    SectionHeader(stringResource(R.string.lay_start))
    ChoiceRows(l.visibleTabs.map { it to tabLabel(it) }, l.startTab) { t -> vm.update { it.copy(layout = it.layout.copy(startTab = t)) } }
    SectionHeader(stringResource(R.string.lay_nav))
    ChipChoice(
        listOf(
            NavStyle.AUTO to stringResource(R.string.lay_nav_auto),
            NavStyle.BOTTOM_BAR to stringResource(R.string.lay_nav_bar),
            NavStyle.RAIL to stringResource(R.string.lay_nav_rail)
        ),
        l.navStyle
    ) { n -> vm.update { it.copy(layout = it.layout.copy(navStyle = n)) } }
    SectionHeader(stringResource(R.string.lay_tabs))
    Text(
        stringResource(R.string.lay_tabs_note),
        style = Margin.type.caption,
        color = Margin.colors.textSecondary,
        modifier = Modifier.padding(horizontal = Margin.spacing.lg)
    )
    val order = (l.tabs + AppTab.entries.filter { it !in l.tabs }).distinct()
    order.forEachIndexed { i, tab ->
        val on = tab in l.tabs || tab == AppTab.SETTINGS
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = Margin.spacing.sm, end = Margin.spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.Checkbox(
                checked = on,
                enabled = tab != AppTab.SETTINGS,
                onCheckedChange = { c ->
                    vm.update { st ->
                        val tabs = if (c) (st.layout.tabs + tab).distinct() else st.layout.tabs - tab
                        st.copy(layout = st.layout.copy(tabs = tabs, startTab = if (!c && st.layout.startTab == tab) AppTab.SETTINGS else st.layout.startTab))
                    }
                }
            )
            Text(tabLabel(tab), style = Margin.type.body, color = Margin.colors.textPrimary, modifier = Modifier.weight(1f))
            MarginIconButton(AppIcon.ExpandLess, stringResource(R.string.lay_up), { move(vm, order, i, -1) }, enabled = i > 0)
            MarginIconButton(AppIcon.ExpandMore, stringResource(R.string.lay_down), { move(vm, order, i, 1) }, enabled = i < order.lastIndex)
        }
    }
    SwitchRow(stringResource(R.string.lay_week), l.weekStartsOnMonday, { w -> vm.update { it.copy(layout = it.layout.copy(weekStartsOnMonday = w)) } })
    SwitchRow(stringResource(R.string.lay_24h), l.use24Hour, { w -> vm.update { it.copy(layout = it.layout.copy(use24Hour = w)) } })
    SwitchRow(stringResource(R.string.set_follow_system), s.followSystemDarkMode, { f -> vm.update { it.copy(followSystemDarkMode = f) } })
}

private fun move(vm: SettingsViewModel, order: List<AppTab>, i: Int, d: Int) {
    val list = order.toMutableList()
    val j = (i + d).coerceIn(0, list.lastIndex)
    list.add(j, list.removeAt(i))
    vm.update { st -> st.copy(layout = st.layout.copy(tabs = list.filter { it in st.layout.tabs || it == AppTab.SETTINGS })) }
}

@Composable
internal fun DatesPage(s: AppSettings, vm: SettingsViewModel, status: ModelStatus) {
    val e = s.extraction
    SectionHeader(stringResource(R.string.dt_order))
    ChoiceRows(
        listOf(
            DateOrder.LOCALE to stringResource(R.string.dt_order_locale),
            DateOrder.DAY_FIRST to stringResource(R.string.dt_order_dmy),
            DateOrder.MONTH_FIRST to stringResource(R.string.dt_order_mdy)
        ),
        e.dateOrder
    ) { o -> vm.update { it.copy(extraction = it.extraction.copy(dateOrder = o)) } }
    SectionHeader(stringResource(R.string.dt_parts))
    val p = e.dayParts
    HourSlider(stringResource(R.string.dt_morning), p.morning, 5..11) { h ->
        vm.update { it.copy(extraction = it.extraction.copy(dayParts = it.extraction.dayParts.copy(morning = h))) }
    }
    HourSlider(stringResource(R.string.dt_afternoon), p.afternoon, 12..17) { h ->
        vm.update { it.copy(extraction = it.extraction.copy(dayParts = it.extraction.dayParts.copy(afternoon = h))) }
    }
    HourSlider(stringResource(R.string.dt_evening), p.evening, 17..22) { h ->
        vm.update { it.copy(extraction = it.extraction.copy(dayParts = it.extraction.dayParts.copy(evening = h))) }
    }
    HourSlider(stringResource(R.string.dt_night), p.night, 19..23) { h ->
        vm.update { it.copy(extraction = it.extraction.copy(dayParts = it.extraction.dayParts.copy(night = h))) }
    }
    SliderRow(stringResource(R.string.dt_threshold), e.planThreshold, 0.3f..0.8f, "${(e.planThreshold * 100).roundToInt()}", { v ->
        vm.update { it.copy(extraction = it.extraction.copy(planThreshold = v)) }
    })
    Text(
        stringResource(R.string.dt_threshold_note),
        style = Margin.type.caption,
        color = Margin.colors.textSecondary,
        modifier = Modifier.padding(horizontal = Margin.spacing.lg)
    )
    SwitchRow(stringResource(R.string.dt_mlkit), e.useMlKit, { u ->
        vm.update { it.copy(extraction = it.extraction.copy(useMlKit = u)) }
    }, subtitle = stringResource(R.string.dt_mlkit_note))
    val statusText = stringResource(
        when (status) {
            ModelStatus.Ready -> R.string.dt_model_ready
            is ModelStatus.Downloading -> R.string.dt_model_downloading
            is ModelStatus.Failed -> R.string.dt_model_failed
            ModelStatus.Unavailable -> R.string.dt_model_unavailable
            else -> R.string.dt_model_missing
        }
    )
    Text(
        stringResource(R.string.dt_model, statusText),
        style = Margin.type.label,
        color = Margin.colors.textPrimary,
        modifier = Modifier.padding(horizontal = Margin.spacing.lg)
    )
    if (status != ModelStatus.Ready && status != ModelStatus.Unavailable && status !is ModelStatus.Downloading) {
        OutlinedButton(onClick = vm::downloadModel, modifier = Modifier.padding(horizontal = Margin.spacing.lg)) { Text(stringResource(R.string.dt_download)) }
    }
    Button(onClick = vm::rescan, modifier = Modifier.padding(Margin.spacing.lg)) { Text(stringResource(R.string.dt_rescan)) }
}

@Composable
private fun HourSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    SliderRow(
        label,
        value.toFloat(),
        range.first.toFloat()..range.last.toFloat(),
        stringResource(R.string.hour_value, value),
        {
            onChange(it.roundToInt())
        },
        steps =
            range.last - range.first - 1
    )
}

@Composable
internal fun NotesPage(s: AppSettings, vm: SettingsViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            vm.changeFolder(uri.toString())
        }
    }
    SectionHeader(stringResource(R.string.nt_folder))
    Text(
        s.notesRootUri?.let {
            android.net.Uri.decode(it).substringAfterLast(':')
        } ?: "-",
        style = Margin.type.bodySmall,
        color = Margin.colors.textSecondary,
        modifier = Modifier.padding(horizontal = Margin.spacing.lg)
    )
    OutlinedButton(onClick = { picker.launch(null) }, modifier = Modifier.padding(horizontal = Margin.spacing.lg)) { Text(stringResource(R.string.nt_change)) }
    SectionHeader(stringResource(R.string.nt_daily_folder))
    var folder by remember { mutableStateOf(s.daily.folder) }
    OutlinedTextField(
        value = folder,
        onValueChange = { v ->
            folder = v
            vm.update { it.copy(daily = it.daily.copy(folder = v.trim('/'))) }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg)
    )
    SectionHeader(stringResource(R.string.nt_daily_pattern))
    var pattern by remember { mutableStateOf(s.daily.fileNamePattern) }
    val valid = runCatching { java.time.format.DateTimeFormatter.ofPattern(pattern).format(LocalDate.now()) }.isSuccess && pattern.isNotBlank()
    OutlinedTextField(
        value = pattern,
        onValueChange = { v ->
            pattern = v
            if (runCatching { java.time.format.DateTimeFormatter.ofPattern(v).format(LocalDate.now()) }.isSuccess && v.isNotBlank()) {
                vm.update { it.copy(daily = it.daily.copy(fileNamePattern = v)) }
            }
        },
        isError = !valid,
        supportingText = {
            Text(
                if (valid) {
                    stringResource(
                        R.string.nt_daily_example,
                        DailyNotes.pathFor(LocalDate.now(), s.daily.copy(fileNamePattern = pattern))
                    )
                } else {
                    stringResource(R.string.nt_pattern_bad)
                }
            )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg)
    )
}

@Composable
internal fun RemindersPage(s: AppSettings, vm: SettingsViewModel, onBattery: () -> Unit) {
    val r = s.reminders
    SliderRow(
        stringResource(R.string.rm_default),
        r.defaultMinutesBefore.toFloat(),
        0f..120f,
        stringResource(R.string.percent, r.defaultMinutesBefore).dropLast(1) + " min",
        { v ->
            vm.update { it.copy(reminders = it.reminders.copy(defaultMinutesBefore = (v / 5).roundToInt() * 5)) }
        }
    )
    SwitchRow(stringResource(R.string.rm_digest), r.morningDigest, { d ->
        vm.updateAndReschedule { it.copy(reminders = it.reminders.copy(morningDigest = d)) }
    })
    if (r.morningDigest) {
        HourSlider(stringResource(R.string.rm_digest_hour), r.digestHour, 5..11) { h ->
            vm.updateAndReschedule { it.copy(reminders = it.reminders.copy(digestHour = h)) }
        }
    }
    SwitchRow(stringResource(R.string.set_widgets_dynamic), s.widgetsFollowDynamicColor, { d -> vm.update { it.copy(widgetsFollowDynamicColor = d) } })
    OutlinedButton(onClick = onBattery, modifier = Modifier.padding(Margin.spacing.lg)) { Text(stringResource(R.string.bat_title)) }
}

/** The launcher icons that ship with the app, and a pinned shortcut with a picture of the user. */
@Composable
internal fun AppIconPage(vm: SettingsViewModel, current: String, icons: Map<String, Int>) {
    val label = stringResource(R.string.ai_shortcut_label)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.pinShortcut(uri, label) }
    Text(stringResource(R.string.ai_note), style = Margin.type.bodySmall, color = Margin.colors.textSecondary, modifier = Modifier.padding(Margin.spacing.lg))
    val names = mapOf("Default" to R.string.ai_default, "Dark" to R.string.ai_dark, "Ink" to R.string.ai_ink, "Ember" to R.string.ai_ember)
    Row(Modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg), horizontalArrangement = Arrangement.SpaceBetween) {
        icons.forEach { (alias, res) ->
            Column(
                Modifier.clip(Margin.shapes.medium).selectable(selected = alias == current, role = Role.RadioButton) {
                    vm.selectAppIcon(alias)
                }.padding(Margin.spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // An adaptive icon is not a vector or a bitmap, so it is drawn into a bitmap first.
                val context = androidx.compose.ui.platform.LocalContext.current
                val bitmap = remember(res) {
                    androidx.core.content.res.ResourcesCompat.getDrawable(context.resources, res, context.theme)
                        ?.let { d ->
                            val b = android.graphics.Bitmap.createBitmap(192, 192, android.graphics.Bitmap.Config.ARGB_8888)
                            d.setBounds(0, 0, 192, 192)
                            d.draw(android.graphics.Canvas(b))
                            b.asImageBitmap()
                        }
                }
                if (bitmap != null) Image(bitmap, contentDescription = null, modifier = Modifier.size(56.dp).clip(Margin.shapes.pill))
                Text(
                    stringResource(names[alias] ?: R.string.ai_default),
                    style = Margin.type.caption,
                    color = if (alias ==
                        current
                    ) {
                        Margin.colors.primary
                    } else {
                        Margin.colors.textPrimary
                    }
                )
                androidx.compose.material3.RadioButton(selected = alias == current, onClick = null)
            }
        }
    }
    OutlinedButton(onClick = {
        picker.launch(arrayOf("image/*"))
    }, modifier = Modifier.padding(Margin.spacing.lg)) { Text(stringResource(R.string.ai_shortcut)) }
}

@Composable
internal fun NavRow(title: String, subtitle: String?, icon: AppIcon, onClick: () -> Unit) {
    io.github.stivengjekaj.margin.core.ui.MarginListItem(
        title = title,
        subtitle = subtitle,
        leading = { io.github.stivengjekaj.margin.core.ui.MarginIcon(icon, null, tint = Margin.colors.primary) },
        trailing = { io.github.stivengjekaj.margin.core.ui.MarginIcon(AppIcon.ChevronRight, null) },
        onClick = onClick,
        modifier = Modifier.clickable(onClick = onClick)
    )
}
