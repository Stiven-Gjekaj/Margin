package io.github.stivengjekaj.margin.extraction

import kotlinx.coroutines.flow.StateFlow

/** The state of a downloadable model. */
sealed interface ModelStatus {
    data object Unknown : ModelStatus

    data object NotDownloaded : ModelStatus

    data class Downloading(val language: String) : ModelStatus

    data object Ready : ModelStatus

    data class Failed(val message: String) : ModelStatus

    /** The device cannot use the model, for example with no Google Play services. */
    data object Unavailable : ModelStatus
}

/**
 * An extractor that needs a model download, such as ML Kit.
 * The app works without it: the rule parser always runs.
 */
interface ModelBackedExtractor :
    DateExtractor,
    LanguageIdentifier {
    val status: StateFlow<ModelStatus>

    /** True when the extractor has a model for this language. */
    fun supports(languageTag: String): Boolean

    /** Updates [status] from the files on the device. It does not use the network. */
    suspend fun refreshStatus()

    /** Downloads the model for [languageTag]. Returns true on success. */
    suspend fun download(languageTag: String): Boolean
}
