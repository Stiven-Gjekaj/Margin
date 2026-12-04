package io.github.stivengjekaj.margin.extraction.mlkit

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.stivengjekaj.margin.extraction.ModelBackedExtractor

@Module
@InstallIn(SingletonComponent::class)
abstract class MlKitModule {
    @Binds
    abstract fun bind(impl: MlKitExtractor): ModelBackedExtractor
}
