package io.github.stivengjekaj.margin.core.data.backup

import io.github.stivengjekaj.margin.core.data.db.MentionDao
import io.github.stivengjekaj.margin.core.data.db.MentionEntity
import io.github.stivengjekaj.margin.core.data.db.PhraseFeedbackEntity
import io.github.stivengjekaj.margin.core.data.db.ReminderDao
import io.github.stivengjekaj.margin.core.data.db.ReminderEntity
import io.github.stivengjekaj.margin.core.data.notes.NotesRepository
import io.github.stivengjekaj.margin.core.data.reminders.ReminderRepository
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.data.theme.ThemeRepository
import io.github.stivengjekaj.margin.core.model.MentionStatus
import io.github.stivengjekaj.margin.core.theme.ThemeCodec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A user correction of a date mention, without database ids, so that it can move to another device. */
@Serializable
data class CorrectionBackup(
    val notePath: String,
    val normalizedText: String,
    val originalText: String,
    val blockOffset: Int,
    val status: String,
    val userTitle: String?,
    val userStart: Long?,
    val userEnd: Long?,
    val granularity: String = "DAY",
    val reminders: List<ReminderBackup> = emptyList()
)

@Serializable
data class ReminderBackup(val minutesBefore: Int?, val digest: Boolean)

@Serializable
data class FeedbackBackup(val phraseKey: String, val confirms: Int, val dismisses: Int)

/** One backup file. Notes are plain files already, so they are not in it. */
@Serializable
data class Backup(
    val format: Int = FORMAT,
    val createdAt: Long,
    /** The settings as JSON. The dashboard layout is part of the settings. */
    val settings: String,
    /** Each theme of the user as JSON. */
    val themes: List<String>,
    val corrections: List<CorrectionBackup>,
    val feedback: List<FeedbackBackup>
) {
    companion object {
        const val FORMAT = 1
    }
}

data class RestoreReport(val themes: Int, val corrections: Int, val feedback: Int)

/** Writes and reads the backup file: settings, themes, mention corrections, reminders and dashboard layout. */
@Singleton
class BackupRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val themes: ThemeRepository,
    private val mentions: MentionDao,
    private val reminderDao: ReminderDao,
    private val reminders: ReminderRepository,
    private val notes: NotesRepository
) {
    /** Runs after a restore. A test replaces it, because the test has no notes folder in the settings. */
    internal var afterRestore: suspend () -> Unit = {
        runCatching { notes.reextractAll() }
        runCatching { reminders.rescheduleAll() }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    suspend fun export(now: Long = System.currentTimeMillis()): String {
        themes.load()
        val byMention = reminderDao.all().groupBy { it.mentionId }
        val corrections = mentions.corrections().map { m ->
            CorrectionBackup(
                notePath = m.notePath,
                normalizedText = m.normalizedText,
                originalText = m.originalText,
                blockOffset = m.blockOffset,
                status = m.status,
                userTitle = m.userTitle,
                userStart = m.userStart,
                userEnd = m.userEnd,
                granularity = m.granularity,
                reminders = byMention[m.id].orEmpty().filter { !it.fired }.map { ReminderBackup(it.minutesBefore, it.digest) }
            )
        }
        val backup = Backup(
            createdAt = now,
            settings = settings.exportJson(),
            themes = themes.exportAllJson(),
            corrections = corrections,
            feedback = mentions.allFeedback().map { FeedbackBackup(it.phraseKey, it.confirms, it.dismisses) }
        )
        return json.encodeToString(Backup.serializer(), backup)
    }

    /**
     * Restores a backup. A correction goes onto the mention with the same date words in the same note.
     * If the note is not indexed yet, the correction waits as a mention that is "not present".
     */
    suspend fun restore(text: String, now: Long = System.currentTimeMillis()): RestoreReport {
        val b = json.decodeFromString(Backup.serializer(), text)
        require(b.format <= Backup.FORMAT) { "The backup is from a newer version of the app." }
        settings.importJson(b.settings)
        var themeCount = 0
        b.themes.forEach { t ->
            runCatching { themes.save(ThemeCodec.decode(t)) }.onSuccess { themeCount++ }
        }
        val done = mentions.corrections().map { it.notePath to it.normalizedText }.toSet()
        val zone = java.time.ZoneId.systemDefault().id
        var restored = 0
        for (c in b.corrections) {
            if ((c.notePath to c.normalizedText) in done) continue
            val status = runCatching { MentionStatus.valueOf(c.status) }.getOrDefault(MentionStatus.CONFIRMED).name
            // The same date words in the same note, found by the index of this install. The nearest one wins.
            val match = mentions.forNote(c.notePath)
                .filter { it.status == MentionStatus.AUTO.name && it.normalizedText == c.normalizedText }
                .minByOrNull { kotlin.math.abs(it.blockOffset - c.blockOffset) }
            val id = if (match != null) {
                mentions.upsert(
                    match.copy(
                        status = status,
                        userTitle = c.userTitle,
                        userStart = c.userStart,
                        userEnd = c.userEnd,
                        granularity = if (c.userStart != null) c.granularity else match.granularity,
                        effectiveStart = c.userStart ?: match.resolvedStart,
                        updatedAt = now
                    )
                )
                match.id
            } else {
                // The note is not indexed yet. The mention waits as "not present" until a scan finds its words.
                mentions.insert(
                    MentionEntity(
                        notePath = c.notePath,
                        blockId = "restored",
                        blockOffset = c.blockOffset,
                        spanStart = 0,
                        spanEnd = 0,
                        spanTextHash = "",
                        originalText = c.originalText,
                        normalizedText = c.normalizedText,
                        sentence = c.originalText,
                        resolvedStart = c.userStart ?: 0,
                        resolvedEnd = c.userEnd,
                        granularity = c.granularity,
                        confidence = 1f,
                        isPlan = true,
                        status = status,
                        userTitle = c.userTitle,
                        userStart = c.userStart,
                        userEnd = c.userEnd,
                        effectiveStart = c.userStart ?: 0,
                        zoneId = zone,
                        source = "RULES",
                        present = false,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            c.reminders.forEach { r -> reminderDao.insert(ReminderEntity(mentionId = id, minutesBefore = r.minutesBefore, digest = r.digest, triggerAt = 0)) }
            restored++
        }
        b.feedback.forEach { f -> mentions.upsertFeedback(PhraseFeedbackEntity(f.phraseKey, f.confirms, f.dismisses, now)) }
        afterRestore()
        return RestoreReport(themeCount, restored, b.feedback.size)
    }
}
