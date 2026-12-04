package io.github.stivengjekaj.margin.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "note", indices = [Index("modifiedAt"), Index("title")])
data class NoteEntity(
    @PrimaryKey val path: String,
    val title: String,
    val modifiedAt: Long,
    val sizeBytes: Long,
    val contentHash: String,
    val pinned: Boolean = false,
    val createdAt: Long,
    val indexedAt: Long
)

/** Full-text search over title and body. It holds a copy of the text only for search. */
@Fts4
@Entity(tableName = "note_fts")
data class NoteFtsEntity(
    val path: String,
    val title: String,
    val body: String
)

@Entity(tableName = "tag", primaryKeys = ["path", "tag"], indices = [Index("tag")])
data class TagEntity(val path: String, val tag: String)

@Entity(tableName = "link", primaryKeys = ["fromPath", "target"], indices = [Index("target")])
data class LinkEntity(val fromPath: String, val target: String)

@Entity(tableName = "block", primaryKeys = ["path", "blockId"])
data class BlockEntity(
    val path: String,
    val blockId: String,
    val idx: Int,
    val hash: String,
    val spanStart: Int,
    val spanEnd: Int,
    val kind: String,
    val editedAt: Long
)

/** A date mention. User values (status, title, dates) are user data. A re-index never deletes them. */
@Entity(
    tableName = "mention",
    indices = [Index("notePath"), Index("effectiveStart"), Index("status"), Index(value = ["notePath", "blockId"])]
)
data class MentionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notePath: String,
    val blockId: String,
    /** The start of the span, counted from the start of its block. It does not change when other blocks change. */
    val blockOffset: Int,
    val spanStart: Int,
    val spanEnd: Int,
    val spanTextHash: String,
    val originalText: String,
    /** The normalized text, for matching across edits. */
    val normalizedText: String,
    val sentence: String,
    val resolvedStart: Long,
    val resolvedEnd: Long?,
    val granularity: String,
    val confidence: Float,
    val isPlan: Boolean,
    val status: String,
    val userTitle: String?,
    val userStart: Long?,
    val userEnd: Long?,
    /** userStart, or resolvedStart. Kept as a column for fast range queries. */
    val effectiveStart: Long,
    val zoneId: String,
    val source: String,
    /** False when the text is gone from the note. A DISMISSED mention stays as a tombstone. */
    val present: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "reminder", indices = [Index("mentionId"), Index("triggerAt")])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mentionId: Long,
    /** Minutes before the start. 0 is at the time. Null with [digest] true means the morning digest. */
    val minutesBefore: Int?,
    val digest: Boolean = false,
    val triggerAt: Long,
    val fired: Boolean = false
)

/** What the user did with a phrase in the past. The plan classifier reads it. */
@Entity(tableName = "phrase_feedback")
data class PhraseFeedbackEntity(
    @PrimaryKey val phraseKey: String,
    val confirms: Int,
    val dismisses: Int,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long
)
