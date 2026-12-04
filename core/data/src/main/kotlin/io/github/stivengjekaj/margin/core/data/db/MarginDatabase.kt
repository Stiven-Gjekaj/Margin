package io.github.stivengjekaj.margin.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NoteEntity::class,
        NoteFtsEntity::class,
        TagEntity::class,
        LinkEntity::class,
        BlockEntity::class,
        MentionEntity::class,
        ReminderEntity::class,
        PhraseFeedbackEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class MarginDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao

    abstract fun mentions(): MentionDao

    abstract fun reminders(): ReminderDao

    companion object {
        const val NAME = "margin.db"

        /** Version 2 adds the offset of a mention inside its block. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mention ADD COLUMN blockOffset INTEGER NOT NULL DEFAULT 0")
            }
        }

        val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)
    }
}
