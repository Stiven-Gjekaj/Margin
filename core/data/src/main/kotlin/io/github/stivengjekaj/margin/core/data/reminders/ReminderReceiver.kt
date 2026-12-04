package io.github.stivengjekaj.margin.core.data.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.stivengjekaj.margin.core.data.R
import io.github.stivengjekaj.margin.core.data.di.AppScope
import io.github.stivengjekaj.margin.core.data.mentions.MentionRepository
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Shows a reminder or the morning digest when an alarm fires. */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var reminders: ReminderRepository

    @Inject lateinit var mentions: MentionRepository

    @Inject
    @AppScope
    lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    ReminderScheduler.ACTION_REMIND -> remind(context, intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1))
                    ReminderScheduler.ACTION_DIGEST -> digest(context)
                    ReminderScheduler.ACTION_DONE -> done(context, intent.getLongExtra(ReminderScheduler.EXTRA_MENTION_ID, -1))
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun canNotify(context: Context) =
        android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openIntent(context: Context, path: String?, offset: Int, code: Int): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        launch.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (path != null) {
            launch.putExtra(EXTRA_OPEN_PATH, path)
            launch.putExtra(EXTRA_OPEN_OFFSET, offset)
        }
        return PendingIntent.getActivity(context, code, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private suspend fun remind(context: Context, id: Long) {
        val r = reminders.get(id) ?: return
        reminders.markFired(id)
        val e = mentions.get(r.mentionId) ?: return
        if (!canNotify(context)) return
        val m = e.mention
        val doneIntent = Intent(
            context,
            ReminderReceiver::class.java
        ).setAction(ReminderScheduler.ACTION_DONE).putExtra(ReminderScheduler.EXTRA_MENTION_ID, m.id)
        val done = PendingIntent.getBroadcast(context, (m.id * 7 + 3).toInt(), doneIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(e.title)
            .setContentText(m.sentence)
            .setStyle(NotificationCompat.BigTextStyle().bigText(m.sentence))
            .setWhen(m.effectiveStart)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, m.notePath, m.spanStart, m.id.toInt()))
            .addAction(0, context.getString(R.string.reminder_done), done)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(m.id.toInt(), n)
        } catch (_: SecurityException) {
            // The user took the notification permission away after canNotify() ran.
        }
    }

    private suspend fun digest(context: Context) {
        reminders.rescheduleAll()
        if (!canNotify(context)) return
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val list = mentions.upcoming(from, 50).filter { it.mention.effectiveStart < to && (it.mention.isPlan || it.mention.status.name != "AUTO") }
        val body = if (list.isEmpty()) context.getString(R.string.digest_empty) else list.joinToString("\n") { it.title }
        val n = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_DIGEST)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.digest_title, list.size))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, null, 0, 0))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(DIGEST_NOTIFICATION, n)
        } catch (_: SecurityException) {
            // The user took the notification permission away after canNotify() ran.
        }
    }

    private suspend fun done(context: Context, mentionId: Long) {
        if (mentionId < 0) return
        mentions.confirm(mentionId)
        NotificationManagerCompat.from(context).cancel(mentionId.toInt())
    }

    companion object {
        const val EXTRA_OPEN_PATH = "margin.openPath"
        const val EXTRA_OPEN_OFFSET = "margin.openOffset"
        private const val DIGEST_NOTIFICATION = -1
    }
}

/** Sets the alarms again after a boot, a change of time or zone, and an app update. */
@AndroidEntryPoint
class RescheduleReceiver : BroadcastReceiver() {
    @Inject lateinit var reminders: ReminderRepository

    @Inject
    @AppScope
    lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                reminders.rescheduleAll()
            } finally {
                pending.finish()
            }
        }
    }
}
