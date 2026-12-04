package io.github.stivengjekaj.margin

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import io.github.stivengjekaj.margin.core.data.reminders.ReminderSync
import io.github.stivengjekaj.margin.core.data.work.IndexWorker
import io.github.stivengjekaj.margin.widget.WidgetUpdater
import javax.inject.Inject

@HiltAndroidApp
class MarginApplication :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var reminderSync: ReminderSync

    @Inject lateinit var widgetUpdater: WidgetUpdater

    override fun onCreate() {
        super.onCreate()
        IndexWorker.schedule(this)
        reminderSync.start()
        widgetUpdater.start()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
