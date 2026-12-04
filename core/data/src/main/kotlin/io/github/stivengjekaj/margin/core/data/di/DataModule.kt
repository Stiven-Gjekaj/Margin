package io.github.stivengjekaj.margin.core.data.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.stivengjekaj.margin.core.data.db.MarginDatabase
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): MarginDatabase =
        Room.databaseBuilder(context, MarginDatabase::class.java, MarginDatabase.NAME)
            .addMigrations(*MarginDatabase.ALL_MIGRATIONS)
            .build()

    @Provides
    fun noteDao(db: MarginDatabase) = db.notes()

    @Provides
    fun mentionDao(db: MarginDatabase) = db.mentions()

    @Provides
    fun reminderDao(db: MarginDatabase) = db.reminders()

    /** A scope for work that must finish even when a screen closes, such as a save. */
    @Provides
    @Singleton
    @AppScope
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
