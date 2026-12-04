package io.github.stivengjekaj.margin.feature.calendar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.stivengjekaj.margin.core.data.db.ReminderEntity
import io.github.stivengjekaj.margin.core.data.mentions.CalendarEntry
import io.github.stivengjekaj.margin.core.data.reminders.ReminderKind
import io.github.stivengjekaj.margin.core.data.reminders.ReminderRepository
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import io.github.stivengjekaj.margin.core.ui.MarginIconButton
import io.github.stivengjekaj.margin.core.ui.formatMoment
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@HiltViewModel
class ReminderViewModel @Inject constructor(private val repo: ReminderRepository) : ViewModel() {
    fun observe(mentionId: Long): Flow<List<ReminderEntity>> = repo.observe(mentionId)

    fun add(mentionId: Long, kind: ReminderKind) = viewModelScope.launch { repo.add(mentionId, kind) }

    fun remove(id: Long) = viewModelScope.launch { repo.remove(id) }

    fun exactAllowed() = repo.exactAllowed()
}

/** The reminder part of the detail sheet. */
val ReminderExtras = DetailExtras { entry -> ReminderSection(entry) }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ReminderSection(entry: CalendarEntry, vm: ReminderViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val id = entry.mention.id
    val flow = remember(id) { vm.observe(id) }
    val list by flow.collectAsStateWithLifecycle(emptyList())
    var pending by remember { mutableStateOf<ReminderKind?>(null) }
    val notifyGranted =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        pending?.let { vm.add(id, it) }
        pending = null
    }
    fun add(kind: ReminderKind) {
        if (!notifyGranted && Build.VERSION.SDK_INT >= 33) {
            pending = kind
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.add(id, kind)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Margin.spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MarginIcon(AppIcon.Alarm, null, size = 20.dp, tint = Margin.colors.primary)
            Text(stringResource(R.string.rem_title), style = Margin.type.label, color = Margin.colors.textPrimary, modifier = Modifier.weight(1f))
        }
        list.forEach { r ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        r.digest -> stringResource(R.string.rem_morning)
                        r.minutesBefore == 0 -> stringResource(R.string.rem_at_time)
                        else -> stringResource(R.string.rem_minutes_before, r.minutesBefore ?: 0)
                    } + " · " + stringResource(R.string.rem_at, formatMoment(r.triggerAt, true, true)),
                    style = Margin.type.bodySmall,
                    color = Margin.colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                MarginIconButton(AppIcon.Close, stringResource(R.string.rem_remove), { vm.remove(r.id) })
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Margin.spacing.sm)) {
            listOf(
                ReminderKind.Before(0) to R.string.rem_at_time,
                ReminderKind.Before(15) to R.string.rem_before_15,
                ReminderKind.Before(60) to R.string.rem_before_60,
                ReminderKind.Before(24 * 60) to R.string.rem_before_day,
                ReminderKind.MorningOf to R.string.rem_morning
            ).forEach { (kind, label) ->
                AssistChip(onClick = { add(kind) }, label = { Text(stringResource(label)) })
            }
        }
        if (!notifyGranted) {
            Text(stringResource(R.string.rem_no_notifications), style = Margin.type.caption, color = Margin.colors.error)
        }
        if (!vm.exactAllowed()) {
            Text(stringResource(R.string.rem_inexact), style = Margin.type.caption, color = Margin.colors.textSecondary)
            if (Build.VERSION.SDK_INT in Build.VERSION_CODES.S..Build.VERSION_CODES.S_V2) {
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(android.net.Uri.parse("package:" + context.packageName))
                        )
                    }
                }) { Text(stringResource(R.string.rem_allow_exact)) }
            }
        }
    }
}
