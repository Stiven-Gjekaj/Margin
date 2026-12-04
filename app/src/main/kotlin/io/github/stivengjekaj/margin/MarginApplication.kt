package io.github.stivengjekaj.margin

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import io.github.stivengjekaj.margin.core.data.reminders.ReminderSync
import io.github.stivengjekaj.margin.core.data.work.IndexWorker
import javax.inject.Inject

@HiltAndroidApp
class MarginApplication :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var reminderSync: ReminderSync

    override fun onCreate() {
        super.onCreate()
        IndexWorker.schedule(this)
        reminderSync.start()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
