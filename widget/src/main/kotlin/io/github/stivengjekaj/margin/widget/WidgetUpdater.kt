package io.github.stivengjekaj.margin.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.stivengjekaj.margin.core.data.di.AppScope
import io.github.stivengjekaj.margin.core.data.mentions.MentionSync
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** Updates all widgets when entries, pinned notes or the theme change, and every hour so that "today" moves on. */
@Singleton
class WidgetUpdater @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val sync: MentionSync,
    private val notes: NotesRepository,
    private val themes: ThemeRepository,
    @param:AppScope private val scope: CoroutineScope
) {
    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            merge(sync.changes.map { }, notes.pinned.drop(1).map { }, themes.choice.drop(1).map { })
                .debounce(2_000)
                .collect { updateAll(context) }
        }
        val request = PeriodicWorkRequestBuilder<WidgetWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("margin-widgets", ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        suspend fun updateAll(context: Context) {
            runCatching {
                AgendaWidget().updateAll(context)
                MonthWidget().updateAll(context)
                CaptureWidget().updateAll(context)
                PinnedWidget().updateAll(context)
            }
        }
    }
}

@HiltWorker
class WidgetWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        WidgetUpdater.updateAll(applicationContext)
        return Result.success()
    }
}
