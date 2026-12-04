package io.github.stivengjekaj.margin.core.data.reminders

import io.github.stivengjekaj.margin.core.data.db.MentionDao
import io.github.stivengjekaj.margin.core.data.db.ReminderDao
import io.github.stivengjekaj.margin.core.data.db.ReminderEntity
import io.github.stivengjekaj.margin.core.data.mentions.toModel
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.model.MentionStatus
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The reminders of entries. The rows are user data. The alarms are set again from them after a boot. */
@Singleton
class ReminderRepository @Inject constructor(
    private val reminders: ReminderDao,
    private val mentions: MentionDao,
    private val settings: SettingsRepository,
    private val scheduler: ReminderScheduler
) {
    private val lock = Mutex()
    var clock: () -> Long = System::currentTimeMillis
    var zone: () -> ZoneId = { ZoneId.systemDefault() }

    fun observe(mentionId: Long): Flow<List<ReminderEntity>> = reminders.observeFor(mentionId)

    fun exactAllowed() = scheduler.exactAllowed()

    suspend fun add(mentionId: Long, kind: ReminderKind) {
        val m = mentions.get(mentionId)?.toModel() ?: return
        val s = settings.current()
        val trigger = ReminderMath.trigger(m.effectiveStart, m.hasTime, kind, zone(), ALL_DAY_HOUR, s.reminders.digestHour)
        val entity = ReminderEntity(
            mentionId = mentionId,
            minutesBefore = (kind as? ReminderKind.Before)?.minutes,
            digest = kind is ReminderKind.MorningOf,
            triggerAt = trigger
        )
        val id = reminders.insert(entity)
        if (trigger > clock()) scheduler.schedule(id.toInt(), trigger, ReminderScheduler.ACTION_REMIND) { putExtra(ReminderScheduler.EXTRA_REMINDER_ID, id) }
    }

    suspend fun remove(reminderId: Long) {
        scheduler.cancel(reminderId.toInt(), ReminderScheduler.ACTION_REMIND)
        reminders.delete(reminderId)
    }

    /**
     * Sets all alarms again. The app calls it after a boot, a time change, a zone change, an update,
     * and after the dates of entries change.
     */
    suspend fun rescheduleAll() = lock.withLock {
        val s = settings.current()
        val now = clock()
        for (r in reminders.pending()) {
            val m = mentions.get(r.mentionId)?.toModel()
            if (m == null || m.status == MentionStatus.DISMISSED) {
                scheduler.cancel(r.id.toInt(), ReminderScheduler.ACTION_REMIND)
                reminders.delete(r.id)
                continue
            }
            val kind = if (r.digest) ReminderKind.MorningOf else ReminderKind.Before(r.minutesBefore ?: 0)
            val trigger = ReminderMath.trigger(m.effectiveStart, m.hasTime, kind, zone(), ALL_DAY_HOUR, s.reminders.digestHour)
            if (trigger != r.triggerAt) reminders.upsert(r.copy(triggerAt = trigger))
            if (trigger > now) {
                scheduler.schedule(r.id.toInt(), trigger, ReminderScheduler.ACTION_REMIND) { putExtra(ReminderScheduler.EXTRA_REMINDER_ID, r.id) }
            } else {
                scheduler.cancel(r.id.toInt(), ReminderScheduler.ACTION_REMIND)
            }
        }
        if (s.reminders.morningDigest) {
            scheduler.schedule(ReminderScheduler.DIGEST_REQUEST, ReminderMath.nextDigest(now, s.reminders.digestHour, zone()), ReminderScheduler.ACTION_DIGEST)
        } else {
            scheduler.cancel(ReminderScheduler.DIGEST_REQUEST, ReminderScheduler.ACTION_DIGEST)
        }
    }

    suspend fun get(id: Long) = reminders.get(id)

    suspend fun markFired(id: Long) = reminders.markFired(id)

    /** All reminders, for backup. */
    suspend fun all() = reminders.all()

    companion object {
        /** A "before" reminder of an all-day entry counts from this hour. */
        const val ALL_DAY_HOUR = 9
    }
}
