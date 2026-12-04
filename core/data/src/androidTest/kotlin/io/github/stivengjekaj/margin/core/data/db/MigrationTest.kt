package io.github.stivengjekaj.margin.core.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), MarginDatabase::class.java)

    @Test
    fun migrateOneToTwoKeepsUserCorrections() {
        helper.createDatabase("m.db", 1).use { db ->
            db.execSQL(
                "INSERT INTO mention (id, notePath, blockId, spanStart, spanEnd, spanTextHash, originalText, normalizedText, sentence, " +
                    "resolvedStart, resolvedEnd, granularity, confidence, isPlan, status, userTitle, userStart, userEnd, effectiveStart, " +
                    "zoneId, source, present, createdAt, updatedAt) VALUES (7, 'a.md', 'b1', 4, 12, 'h', 'tomorrow', 'tomorrow', " +
                    "'Call tomorrow', 1000, NULL, 'DAY', 0.9, 1, 'EDITED', 'My title', 2000, NULL, 2000, 'UTC', 'RULES', 1, 1, 1)"
            )
        }
        val db = helper.runMigrationsAndValidate("m.db", 2, true, MarginDatabase.MIGRATION_1_2)
        db.query("SELECT status, userTitle, userStart, blockOffset FROM mention WHERE id = 7").use { c ->
            c.moveToFirst()
            assertEquals("EDITED", c.getString(0))
            assertEquals("My title", c.getString(1))
            assertEquals(2000L, c.getLong(2))
            assertEquals(0, c.getInt(3))
        }
    }
}
