package io.github.stivengjekaj.margin.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class SearchRow(val path: String, val title: String, val snippet: String)

data class TagCount(val tag: String, val count: Int)

@Dao
interface NoteDao {
    @Query("SELECT * FROM note ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note")
    suspend fun all(): List<NoteEntity>

    @Query("SELECT * FROM note WHERE path = :path")
    suspend fun get(path: String): NoteEntity?

    @Query("SELECT * FROM note WHERE path = :path")
    fun observe(path: String): Flow<NoteEntity?>

    @Query("SELECT * FROM note WHERE pinned = 1 ORDER BY title COLLATE NOCASE")
    fun observePinned(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note ORDER BY modifiedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<NoteEntity>>

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Query("UPDATE note SET pinned = :pinned WHERE path = :path")
    suspend fun setPinned(path: String, pinned: Boolean)

    @Query("DELETE FROM note WHERE path = :path")
    suspend fun delete(path: String)

    @Query("SELECT COUNT(*) FROM note")
    fun observeCount(): Flow<Int>

    // Full-text search.
    @Query("DELETE FROM note_fts WHERE path = :path")
    suspend fun deleteFts(path: String)

    @Insert
    suspend fun insertFts(row: NoteFtsEntity)

    @Query(
        """
        SELECT path, title, snippet(note_fts, '[[[', ']]]', '…', -1, 12) AS snippet
        FROM note_fts WHERE note_fts MATCH :query LIMIT :limit
        """
    )
    suspend fun search(query: String, limit: Int): List<SearchRow>

    // Tags.
    @Query("DELETE FROM tag WHERE path = :path")
    suspend fun deleteTags(path: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(tags: List<TagEntity>)

    @Query("SELECT tag, COUNT(*) AS count FROM tag GROUP BY tag ORDER BY count DESC, tag")
    fun observeTagCounts(): Flow<List<TagCount>>

    @Query("SELECT * FROM tag")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT DISTINCT tag FROM tag ORDER BY tag")
    suspend fun allTags(): List<String>

    // Links.
    @Query("DELETE FROM link WHERE fromPath = :path")
    suspend fun deleteLinks(path: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLinks(links: List<LinkEntity>)

    @Query("SELECT * FROM link WHERE fromPath = :path")
    suspend fun linksFrom(path: String): List<LinkEntity>

    @Query("SELECT * FROM link WHERE lower(target) IN (:targets)")
    fun observeLinksTo(targets: List<String>): Flow<List<LinkEntity>>

    // Blocks.
    @Query("SELECT * FROM block WHERE path = :path ORDER BY idx")
    suspend fun blocks(path: String): List<BlockEntity>

    @Query("DELETE FROM block WHERE path = :path")
    suspend fun deleteBlocks(path: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlocks(blocks: List<BlockEntity>)

    @Transaction
    suspend fun replaceIndex(
        note: NoteEntity,
        body: String,
        tags: List<String>,
        links: List<String>,
        blocks: List<BlockEntity>
    ) {
        upsert(note)
        deleteFts(note.path)
        insertFts(NoteFtsEntity(note.path, note.title, body))
        deleteTags(note.path)
        insertTags(tags.map { TagEntity(note.path, it) })
        deleteLinks(note.path)
        insertLinks(links.map { LinkEntity(note.path, it) })
        deleteBlocks(note.path)
        insertBlocks(blocks)
    }

    @Transaction
    suspend fun removeAll(path: String) {
        delete(path)
        deleteFts(path)
        deleteTags(path)
        deleteLinks(path)
        deleteBlocks(path)
    }

    @Query("UPDATE block SET path = :to WHERE path = :from")
    suspend fun moveBlocks(from: String, to: String)
}

@Dao
interface MentionDao {
    @Query("SELECT * FROM mention WHERE notePath = :path")
    suspend fun forNote(path: String): List<MentionEntity>

    @Query("SELECT * FROM mention WHERE notePath = :path AND present = 1 AND status != 'DISMISSED' ORDER BY spanStart")
    fun observeForNote(path: String): Flow<List<MentionEntity>>

    @Query(
        """
        SELECT * FROM mention WHERE present = 1 AND status != 'DISMISSED'
        AND (isPlan = 1 OR status IN ('CONFIRMED','EDITED'))
        AND effectiveStart < :to AND COALESCE(CASE WHEN userStart IS NOT NULL THEN userEnd ELSE resolvedEnd END, effectiveStart) >= :from
        ORDER BY effectiveStart
        """
    )
    fun observeRange(from: Long, to: Long): Flow<List<MentionEntity>>

    @Query(
        """
        SELECT * FROM mention WHERE present = 1 AND status = 'AUTO'
        ORDER BY isPlan ASC, confidence ASC, effectiveStart
        """
    )
    fun observeInbox(): Flow<List<MentionEntity>>

    @Query("SELECT COUNT(*) FROM mention WHERE present = 1 AND status = 'AUTO'")
    fun observeInboxCount(): Flow<Int>

    @Query("SELECT * FROM mention WHERE id = :id")
    suspend fun get(id: Long): MentionEntity?

    @Query("SELECT * FROM mention WHERE id = :id")
    fun observe(id: Long): Flow<MentionEntity?>

    @Insert
    suspend fun insert(m: MentionEntity): Long

    @Upsert
    suspend fun upsert(m: MentionEntity)

    @Query("DELETE FROM mention WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Insert
    suspend fun insertAll(list: List<MentionEntity>): List<Long>

    @Upsert
    suspend fun upsertAll(list: List<MentionEntity>)

    @Transaction
    suspend fun apply(inserts: List<MentionEntity>, updates: List<MentionEntity>, deletes: List<Long>) {
        if (deletes.isNotEmpty()) delete(deletes)
        if (updates.isNotEmpty()) upsertAll(updates)
        if (inserts.isNotEmpty()) insertAll(inserts)
    }

    @Query("UPDATE mention SET notePath = :to WHERE notePath = :from")
    suspend fun moveNote(from: String, to: String)

    /** User-changed mentions, for backup. */
    @Query("SELECT * FROM mention WHERE status != 'AUTO'")
    suspend fun corrections(): List<MentionEntity>

    @Query(
        "SELECT * FROM mention WHERE present = 1 AND status != 'DISMISSED' AND effectiveStart >= :from ORDER BY effectiveStart LIMIT :limit"
    )
    suspend fun upcoming(from: Long, limit: Int): List<MentionEntity>

    // Phrase feedback.
    @Query("SELECT * FROM phrase_feedback WHERE phraseKey = :key")
    suspend fun feedback(key: String): PhraseFeedbackEntity?

    @Query("SELECT * FROM phrase_feedback")
    suspend fun allFeedback(): List<PhraseFeedbackEntity>

    @Upsert
    suspend fun upsertFeedback(f: PhraseFeedbackEntity)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminder WHERE mentionId = :mentionId")
    fun observeFor(mentionId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminder WHERE mentionId = :mentionId")
    suspend fun forMention(mentionId: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminder WHERE fired = 0 ORDER BY triggerAt")
    suspend fun pending(): List<ReminderEntity>

    @Query("SELECT * FROM reminder WHERE id = :id")
    suspend fun get(id: Long): ReminderEntity?

    @Insert
    suspend fun insert(r: ReminderEntity): Long

    @Upsert
    suspend fun upsert(r: ReminderEntity)

    @Query("DELETE FROM reminder WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM reminder WHERE mentionId = :mentionId")
    suspend fun deleteFor(mentionId: Long)

    @Query("UPDATE reminder SET fired = 1 WHERE id = :id")
    suspend fun markFired(id: Long)

    @Query("SELECT * FROM reminder")
    suspend fun all(): List<ReminderEntity>
}
