package io.github.stivengjekaj.margin.core.data.mentions

import io.github.stivengjekaj.margin.core.data.db.MentionDao
import io.github.stivengjekaj.margin.core.data.db.MentionEntity
import io.github.stivengjekaj.margin.core.data.db.PhraseFeedbackEntity
import io.github.stivengjekaj.margin.core.model.Granularity
import io.github.stivengjekaj.margin.core.model.Mention
import io.github.stivengjekaj.margin.core.model.MentionStatus
import io.github.stivengjekaj.margin.extraction.TextTools
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A mention as the calendar shows it: with a title and the note name. */
data class CalendarEntry(val mention: Mention, val title: String, val noteName: String)

/** Read and change date mentions. The calendar shows them. They are never copies of the note text. */
@Singleton
class MentionRepository @Inject constructor(
    private val dao: MentionDao,
    private val sync: MentionSync
) {
    private val tools = TextTools()

    /** Emits the path of a note whose mentions changed. */
    val changes = sync.changes

    fun range(fromMs: Long, toMs: Long): Flow<List<CalendarEntry>> = dao.observeRange(fromMs, toMs).map { l -> l.map(::entry) }

    val inbox: Flow<List<CalendarEntry>> = dao.observeInbox().map { l -> l.map(::entry) }

    val inboxCount: Flow<Int> = dao.observeInboxCount()

    fun forNote(path: String): Flow<List<Mention>> = dao.observeForNote(path).map { l -> l.map { it.toModel() } }

    fun observe(id: Long): Flow<CalendarEntry?> = dao.observe(id).map { it?.let(::entry) }

    suspend fun get(id: Long): CalendarEntry? = dao.get(id)?.let(::entry)

    suspend fun upcoming(fromMs: Long, limit: Int): List<CalendarEntry> = dao.upcoming(fromMs, limit).map(::entry)

    suspend fun confirm(id: Long) = change(id) { it.copy(status = if (it.status == MentionStatus.EDITED.name) it.status else MentionStatus.CONFIRMED.name) }
        .also { learn(id, confirmed = true) }

    suspend fun dismiss(id: Long) = change(id) { it.copy(status = MentionStatus.DISMISSED.name) }.also { learn(id, confirmed = false) }

    /** Sets the date and the title that the user chose. The note text does not change. */
    suspend fun edit(id: Long, startMs: Long?, endMs: Long?, title: String?, granularity: Granularity? = null) = change(id) { m ->
        m.copy(
            status = MentionStatus.EDITED.name,
            userStart = startMs ?: m.userStart,
            userEnd = if (startMs != null) endMs else m.userEnd,
            userTitle = title?.takeIf { it.isNotBlank() } ?: m.userTitle,
            effectiveStart = startMs ?: m.effectiveStart,
            granularity = granularity?.name ?: m.granularity
        )
    }

    /** Takes back a user date, so that the parsed date shows again. */
    suspend fun resetDate(id: Long) = change(id) { m ->
        m.copy(status = MentionStatus.CONFIRMED.name, userStart = null, userEnd = null, effectiveStart = m.resolvedStart)
    }

    private suspend fun change(id: Long, f: (MentionEntity) -> MentionEntity) {
        val m = dao.get(id) ?: return
        dao.upsert(f(m).copy(updatedAt = System.currentTimeMillis()))
        sync.notifyChanged(m.notePath)
    }

    private suspend fun learn(id: Long, confirmed: Boolean) {
        val m = dao.get(id) ?: return
        val key = m.normalizedText
        val old = dao.feedback(key)
        dao.upsertFeedback(
            PhraseFeedbackEntity(
                phraseKey = key,
                confirms = (old?.confirms ?: 0) + if (confirmed) 1 else 0,
                dismisses = (old?.dismisses ?: 0) + if (confirmed) 0 else 1,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private fun entry(e: MentionEntity): CalendarEntry {
        val m = e.toModel()
        return CalendarEntry(m, e.userTitle ?: tools.title(e.sentence, e.originalText), e.notePath.substringAfterLast('/').removeSuffix(".md"))
    }
}

fun MentionEntity.toModel() = Mention(
    id = id,
    notePath = notePath,
    blockId = blockId,
    spanStart = spanStart,
    spanEnd = spanEnd,
    spanTextHash = spanTextHash,
    originalText = originalText,
    sentence = sentence,
    resolvedStart = resolvedStart,
    resolvedEnd = resolvedEnd,
    granularity = runCatching { Granularity.valueOf(granularity) }.getOrDefault(Granularity.DAY),
    confidence = confidence,
    isPlan = isPlan,
    status = runCatching { MentionStatus.valueOf(status) }.getOrDefault(MentionStatus.AUTO),
    userTitle = userTitle,
    userStart = userStart,
    userEnd = userEnd,
    zoneId = zoneId,
    createdAt = createdAt,
    updatedAt = updatedAt
)
