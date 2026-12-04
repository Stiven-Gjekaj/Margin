package io.github.stivengjekaj.margin.core.data.mentions

import io.github.stivengjekaj.margin.core.data.db.MentionDao
import io.github.stivengjekaj.margin.core.data.db.NoteDao
import io.github.stivengjekaj.margin.core.data.notes.IndexListener
import io.github.stivengjekaj.margin.core.data.notes.TrackedBlock
import io.github.stivengjekaj.margin.core.data.settings.SettingsRepository
import io.github.stivengjekaj.margin.core.model.DateOrder
import io.github.stivengjekaj.margin.core.model.ExtractionPrefs
import io.github.stivengjekaj.margin.core.model.MentionStatus
import io.github.stivengjekaj.margin.extraction.BlockInput
import io.github.stivengjekaj.margin.extraction.ExtractionOptions
import io.github.stivengjekaj.margin.extraction.ExtractionPipeline
import io.github.stivengjekaj.margin.extraction.MergingExtractor
import io.github.stivengjekaj.margin.extraction.ModelBackedExtractor
import io.github.stivengjekaj.margin.extraction.PhraseFeedback
import io.github.stivengjekaj.margin.extraction.PlanClassifier
import io.github.stivengjekaj.margin.extraction.TextTools
import io.github.stivengjekaj.margin.extraction.rules.RuleDateExtractor
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Runs the date pipeline after each index of a note, and keeps the mention table in step. */
@Singleton
class MentionSync @Inject constructor(
    private val mentions: MentionDao,
    private val notes: NoteDao,
    private val settings: SettingsRepository,
    private val mlKit: Optional<ModelBackedExtractor>
) : IndexListener {
    private val rules = RuleDateExtractor()
    private val classifier = PlanClassifier()
    private val tools = TextTools()

    /** Zone and locale come from the device. Tests can set them. */
    var zone: () -> ZoneId = { ZoneId.systemDefault() }
    var locale: () -> Locale = { Locale.getDefault() }
    var clock: () -> Long = System::currentTimeMillis

    private val _changes = MutableSharedFlow<String>(extraBufferCapacity = 64)

    /** Emits the path of each note whose mentions changed. Reminders and widgets listen. */
    val changes: SharedFlow<String> = _changes.asSharedFlow()

    override suspend fun onNoteIndexed(path: String, text: String, blocks: List<TrackedBlock>) {
        val prefs = settings.current().extraction
        sync(path, blocks, blocks.filter { it.changed }.map { it.id }.toSet(), prefs)
    }

    /** Scans all blocks of a note again, for example after the user changed the date order. */
    suspend fun resync(path: String, blocks: List<TrackedBlock>) = sync(path, blocks, blocks.map { it.id }.toSet(), settings.current().extraction)

    private suspend fun sync(path: String, blocks: List<TrackedBlock>, changed: Set<String>, prefs: ExtractionPrefs) {
        val z = zone()
        val ml = mlKit.orElse(null)?.takeIf { prefs.useMlKit }
        val pipeline = ExtractionPipeline(MergingExtractor(rules, ml), classifier, ml)
        val inputs = blocks.filter { it.id in changed }.map { BlockInput(it.id, it.text, it.kind, Instant.ofEpochMilli(it.editedAt).atZone(z)) }
        val found = if (inputs.isEmpty()) {
            emptyList()
        } else {
            pipeline.run(inputs, locale(), options(prefs), prefs.planThreshold) { key ->
                mentions.feedback(key)?.let { PhraseFeedback(it.confirms, it.dismisses) }
            }
        }
        val byId = blocks.associateBy { it.id }
        val findings = found.map { f ->
            val block = byId.getValue(f.blockId)
            val c = f.candidate
            Finding(
                blockId = f.blockId,
                relStart = c.span.first,
                relEnd = c.span.last + 1,
                text = c.text,
                normalized = ExtractionPipeline.normalize(c.text),
                sentence = tools.sentence(block.text, c.span),
                start = c.start.toInstant().toEpochMilli(),
                end = c.end?.toInstant()?.toEpochMilli(),
                granularity = c.granularity.name,
                confidence = c.confidence,
                isPlan = f.isPlan,
                source = c.source.name,
                zoneId = z.id
            )
        }
        val existing = mentions.forNote(path)
        val plan = MentionReconciler.reconcile(path, existing, blocks.map { BlockPosition(it.id, it.start) }, changed, findings, clock())
        if (plan.inserts.isEmpty() && plan.updates.isEmpty() && plan.deletes.isEmpty()) return
        mentions.apply(plan.inserts, plan.updates, plan.deletes)
        _changes.tryEmit(path)
    }

    /** Tells the listeners that the mentions of [path] changed, for example after a user action. */
    fun notifyChanged(path: String) {
        _changes.tryEmit(path)
    }

    override suspend fun onNoteRemoved(path: String) {
        val list = mentions.forNote(path)
        val autos = list.filter { it.status == MentionStatus.AUTO.name }.map { it.id }
        val keep = list.filter { it.status != MentionStatus.AUTO.name && it.present }.map { it.copy(present = false, updatedAt = clock()) }
        mentions.apply(emptyList(), keep, autos)
        _changes.tryEmit(path)
    }

    override suspend fun onNoteMoved(from: String, to: String) {
        _changes.tryEmit(to)
    }

    companion object {
        fun options(p: ExtractionPrefs) = ExtractionOptions(
            dayFirst = when (p.dateOrder) {
                DateOrder.LOCALE -> null
                DateOrder.DAY_FIRST -> true
                DateOrder.MONTH_FIRST -> false
            },
            morningHour = p.dayParts.morning,
            noonHour = p.dayParts.noon,
            afternoonHour = p.dayParts.afternoon,
            eveningHour = p.dayParts.evening,
            nightHour = p.dayParts.night
        )
    }
}
