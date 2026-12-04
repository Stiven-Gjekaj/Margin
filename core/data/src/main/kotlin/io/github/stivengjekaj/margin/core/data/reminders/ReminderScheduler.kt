package io.github.stivengjekaj.margin.core.data.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.stivengjekaj.margin.core.data.R
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sets alarms with AlarmManager. It uses exact alarms when the system allows them,
 * and inexact alarms when it does not. [exactAllowed] tells the UI which one is in use.
 */
@Singleton
class ReminderScheduler @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    /** True when the app can set exact alarms. Android 12 and newer can refuse them. */
    fun exactAllowed(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    fun createChannels() {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_reminders_desc)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DIGEST, context.getString(R.string.channel_digest), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_digest_desc)
            }
        )
    }

    private fun intent(requestCode: Int, action: String, extras: Intent.() -> Unit): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java).setAction(action).apply(extras)
        return PendingIntent.getBroadcast(context, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(requestCode: Int, triggerAt: Long, action: String, extras: Intent.() -> Unit = {}) {
        val pi = intent(requestCode, action, extras)
        if (exactAllowed()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancel(requestCode: Int, action: String) {
        alarms.cancel(intent(requestCode, action) {})
    }

    companion object {
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_DIGEST = "digest"
        const val ACTION_REMIND = "io.github.stivengjekaj.margin.REMIND"
        const val ACTION_DIGEST = "io.github.stivengjekaj.margin.DIGEST"
        const val ACTION_DONE = "io.github.stivengjekaj.margin.REMINDER_DONE"
        const val EXTRA_REMINDER_ID = "reminderId"
        const val EXTRA_MENTION_ID = "mentionId"
        const val DIGEST_REQUEST = 1
    }
}
