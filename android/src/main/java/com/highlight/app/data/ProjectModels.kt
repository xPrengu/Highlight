package com.highlight.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sourceUri: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Float,
    val importedAt: Long,
    val status: String = "Ready",
    val stage: String = "Ready",
    val progress: Float = 0f,
    val errorMessage: String? = null,
    val transcriptReady: Boolean = false
)

@Entity(
    tableName = "transcript_segments",
    indices = [Index(value = ["projectId", "ordinal"], unique = true)],
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class TranscriptSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val ordinal: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String
)

@Entity(
    tableName = "highlights",
    indices = [Index(value = ["projectId"]), Index(value = ["startMs"])],
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class HighlightEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val category: String,
    val score: Int,
    val explanation: String,
    val transcript: String,
    val manual: Boolean,
    val favorite: Boolean = false,
    val accepted: Boolean = false,
    val dismissed: Boolean = false
)

