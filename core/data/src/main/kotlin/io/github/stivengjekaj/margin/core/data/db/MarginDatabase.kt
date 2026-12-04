package io.github.stivengjekaj.margin.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        NoteEntity::class,
        NoteFtsEntity::class,
        TagEntity::class,
        LinkEntity::class,
        BlockEntity::class,
        MentionEntity::class,
        ReminderEntity::class,
        PhraseFeedbackEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class MarginDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao

    abstract fun mentions(): MentionDao

    abstract fun reminders(): ReminderDao

    companion object {
        const val NAME = "margin.db"
    }
}
