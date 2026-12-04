package io.github.stivengjekaj.margin.extraction.mlkit

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.entityextraction.DateTimeEntity
import com.google.mlkit.nl.entityextraction.Entity
import com.google.mlkit.nl.entityextraction.EntityExtraction
import com.google.mlkit.nl.entityextraction.EntityExtractionParams
import com.google.mlkit.nl.entityextraction.EntityExtractionRemoteModel
import com.google.mlkit.nl.entityextraction.EntityExtractor
import com.google.mlkit.nl.entityextraction.EntityExtractorOptions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.stivengjekaj.margin.core.model.Granularity
import io.github.stivengjekaj.margin.core.model.Source
import io.github.stivengjekaj.margin.extraction.Candidate
import io.github.stivengjekaj.margin.extraction.ExtractionContext
import io.github.stivengjekaj.margin.extraction.ModelBackedExtractor
import io.github.stivengjekaj.margin.extraction.ModelStatus
import java.time.Instant
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Google ML Kit entity extraction and language identification.
 * Every call fails softly: on any error it returns no result, and the rule parser carries on alone.
 */
@Singleton
class MlKitExtractor @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ModelBackedExtractor {
    private val _status = MutableStateFlow<ModelStatus>(ModelStatus.Unknown)
    override val status: StateFlow<ModelStatus> = _status.asStateFlow()

    private val clients = ConcurrentHashMap<String, EntityExtractor>()
    private val ready = ConcurrentHashMap<String, Boolean>()
    private val identifier by lazy {
        LanguageIdentification.getClient(LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.5f).build())
    }

    private val models = mapOf(
        "en" to EntityExtractorOptions.ENGLISH,
        "de" to EntityExtractorOptions.GERMAN,
        "fr" to EntityExtractorOptions.FRENCH,
        "es" to EntityExtractorOptions.SPANISH,
        "it" to EntityExtractorOptions.ITALIAN,
        "pt" to EntityExtractorOptions.PORTUGUESE,
        "nl" to EntityExtractorOptions.DUTCH,
        "pl" to EntityExtractorOptions.POLISH,
        "ru" to EntityExtractorOptions.RUSSIAN,
        "tr" to EntityExtractorOptions.TURKISH,
        "ar" to EntityExtractorOptions.ARABIC,
        "ja" to EntityExtractorOptions.JAPANESE,
        "ko" to EntityExtractorOptions.KOREAN,
        "zh" to EntityExtractorOptions.CHINESE,
        "th" to EntityExtractorOptions.THAI
    )

    private fun base(tag: String) = tag.substringBefore('-').lowercase()

    override fun supports(languageTag: String) = base(languageTag) in models

    private fun client(lang: String): EntityExtractor = clients.getOrPut(lang) {
        EntityExtraction.getClient(EntityExtractorOptions.Builder(models.getValue(lang)).build())
    }

    override suspend fun refreshStatus() {
        val result = runCatching {
            val manager = RemoteModelManager.getInstance()
            val model = EntityExtractionRemoteModel.Builder(EntityExtractorOptions.ENGLISH).build()
            withTimeoutOrNull(5_000) { manager.isModelDownloaded(model).await() }
        }
        _status.value = when {
            result.isFailure -> ModelStatus.Unavailable
            result.getOrNull() == true -> ModelStatus.Ready.also { ready["en"] = true }
            result.getOrNull() == false -> ModelStatus.NotDownloaded
            else -> ModelStatus.Unavailable
        }
    }

    override suspend fun download(languageTag: String): Boolean {
        val lang = base(languageTag)
        if (lang !in models) return false
        _status.value = ModelStatus.Downloading(lang)
        val ok = runCatching {
            withTimeoutOrNull(120_000) {
                client(lang).downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                true
            } ?: false
        }
        return if (ok.getOrDefault(false)) {
            ready[lang] = true
            _status.value = ModelStatus.Ready
            true
        } else {
            _status.value = ModelStatus.Failed(ok.exceptionOrNull()?.message ?: "The download did not finish.")
            false
        }
    }

    override suspend fun identify(text: String): String? = runCatching {
        withTimeoutOrNull(2_000) { identifier.identifyLanguage(text).await() }?.takeIf { it != "und" }
    }.getOrNull()

    override suspend fun extract(text: String, context: ExtractionContext): List<Candidate> {
        val lang = context.languageTag?.let(::base) ?: return emptyList()
        if (lang !in models || ready[lang] != true) return emptyList()
        return runCatching {
            val params = EntityExtractionParams.Builder(text)
                .setEntityTypesFilter(setOf(Entity.TYPE_DATE_TIME))
                .setReferenceTime(context.referenceTime.toInstant().toEpochMilli())
                .setReferenceTimeZone(TimeZone.getTimeZone(context.referenceTime.zone))
                .setPreferredLocale(context.locale)
                .build()
            val annotations = withTimeoutOrNull(3_000) { client(lang).annotate(params).await() } ?: return emptyList()
            annotations.flatMap { a ->
                a.entities.filter { it.type == Entity.TYPE_DATE_TIME }.map { e ->
                    val dt = e.asDateTimeEntity()!!
                    val start = Instant.ofEpochMilli(dt.timestampMillis).atZone(context.referenceTime.zone)
                    val g = when (dt.dateTimeGranularity) {
                        DateTimeEntity.GRANULARITY_HOUR, DateTimeEntity.GRANULARITY_MINUTE, DateTimeEntity.GRANULARITY_SECOND -> Granularity.TIME
                        DateTimeEntity.GRANULARITY_WEEK -> Granularity.WEEK
                        DateTimeEntity.GRANULARITY_MONTH, DateTimeEntity.GRANULARITY_YEAR -> Granularity.MONTH
                        else -> Granularity.DAY
                    }
                    Candidate(
                        span = a.start until a.end,
                        start = if (g == Granularity.DAY) start.toLocalDate().atStartOfDay(start.zone) else start,
                        end = null,
                        granularity = g,
                        confidence = 0.6f,
                        source = Source.MLKIT,
                        text = a.annotatedText
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
