package io.github.stivengjekaj.margin.core.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.stivengjekaj.margin.core.data.mentions.MentionSync
import io.github.stivengjekaj.margin.core.data.notes.IndexListener

@Module
@InstallIn(SingletonComponent::class)
abstract class MentionModule {
    @Binds
    @IntoSet
    abstract fun mentionListener(sync: MentionSync): IndexListener
}
