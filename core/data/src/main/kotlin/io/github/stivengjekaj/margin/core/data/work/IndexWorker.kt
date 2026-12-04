package io.github.stivengjekaj.margin.core.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import java.util.concurrent.TimeUnit

/** Scans the notes folder in the background, so that changes from sync apps reach the calendar. */
@HiltWorker
class IndexWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val notes: NotesRepository
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        notes.scan()
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }

    companion object {
        private const val NAME = "margin-index"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<IndexWorker>(1, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
