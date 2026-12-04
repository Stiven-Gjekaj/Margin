package io.github.stivengjekaj.margin.core.data.di

import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.stivengjekaj.margin.extraction.ModelBackedExtractor

@Module
@InstallIn(SingletonComponent::class)
abstract class ExtractionModule {
    /** ML Kit is optional. A build without the ML Kit module still works. */
    @BindsOptionalOf
    abstract fun modelBacked(): ModelBackedExtractor
}
