package io.github.stivengjekaj.margin.core.data.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import io.github.stivengjekaj.margin.core.data.notes.IndexListener

@Module
@InstallIn(SingletonComponent::class)
abstract class ListenerModule {
    /** The set can be empty. Other modules add listeners with @IntoSet. */
    @Multibinds
    abstract fun indexListeners(): Set<IndexListener>
}
