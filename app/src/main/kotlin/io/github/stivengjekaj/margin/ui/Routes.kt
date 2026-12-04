package io.github.stivengjekaj.margin.ui

import kotlinx.serialization.Serializable

/** The destinations of the app. Each one is a type-safe route. */
object Routes {
    @Serializable data object Dashboard

    @Serializable data object Notes

    @Serializable data object Calendar

    @Serializable data object Settings
}
