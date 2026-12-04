package io.github.stivengjekaj.margin.core.data.reminders

import io.github.stivengjekaj.margin.core.data.di.AppScope
import io.github.stivengjekaj.margin.core.data.mentions.MentionSync
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/** Moves alarms when the dates of entries change. The app starts it once. */
@Singleton
class ReminderSync @Inject constructor(
    private val sync: MentionSync,
    private val reminders: ReminderRepository,
    private val scheduler: ReminderScheduler,
    @param:AppScope private val scope: CoroutineScope
) {
    @OptIn(FlowPreview::class)
    fun start() {
        scheduler.createChannels()
        scope.launch { runCatching { reminders.rescheduleAll() } }
        scope.launch {
            sync.changes.debounce(1_000).collect { runCatching { reminders.rescheduleAll() } }
        }
    }
}
