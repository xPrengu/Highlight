package com.highlight.app.data

import android.content.ContentResolver
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaMetadataRetriever
import android.provider.OpenableColumns
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import java.security.MessageDigest

class ProjectRepository(context: Context) {
    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val db = HighlightDatabase.get(appContext)
    val projects: Flow<List<ProjectEntity>> = db.projectDao().observeAll()

    fun observeProject(id: String): Flow<ProjectEntity?> = db.projectDao().observeOne(id)
    fun observeSegments(id: String): Flow<List<TranscriptSegmentEntity>> = db.segmentDao().observeForProject(id)
    fun observeHighlights(id: String): Flow<List<HighlightEntity>> = db.highlightDao().observeForProject(id)

    suspend fun importVideo(uri: Uri): ProjectEntity = withContext(Dispatchers.IO) {
        require(uri.scheme == "content" || uri.scheme == "file") { "Choose a local video from this device." }
        val metadata = readMetadata(uri)
        val id = sha256("${uri}|${metadata.sizeBytes}|${metadata.name}")
        db.projectDao().find(id)?.let { return@withContext it }
        ProjectEntity(
            id = id,
            name = metadata.name,
            sourceUri = uri.toString(),
            mimeType = metadata.mimeType,
            sizeBytes = metadata.sizeBytes,
            durationMs = metadata.durationMs,
            width = metadata.width,
            height = metadata.height,
            frameRate = metadata.frameRate,
            importedAt = System.currentTimeMillis()
        ).also { db.projectDao().upsert(it) }
    }

    suspend fun findProject(id: String) = db.projectDao().find(id)

    suspend fun updateProject(project: ProjectEntity) = db.projectDao().update(project)

    suspend fun replaceTranscript(projectId: String, segments: List<TranscriptSegmentEntity>) {
        db.withTransaction {
            db.segmentDao().deleteForProject(projectId)
            db.segmentDao().insertAll(segments)
            db.projectDao().find(projectId)?.let {
                db.projectDao().update(it.copy(transcriptReady = true, status = "Completed", stage = "Transcript ready", progress = 1f, errorMessage = null))
            }
        }
    }

    suspend fun replaceSuggestedHighlights(projectId: String, highlights: List<HighlightEntity>) {
        db.withTransaction {
            val prior = db.highlightDao().suggestionsForProject(projectId).associateBy { it.id }
            db.highlightDao().deleteSuggestionsForProject(projectId)
            highlights.forEach { suggestion ->
                val existing = prior[suggestion.id]
                db.highlightDao().upsert(
                    if (existing == null) suggestion else suggestion.copy(
                        favorite = existing.favorite,
                        accepted = existing.accepted,
                        dismissed = existing.dismissed
                    )
                )
            }
        }
    }

    suspend fun addHighlight(highlight: HighlightEntity) = db.highlightDao().upsert(highlight)
    suspend fun updateHighlight(highlight: HighlightEntity) = db.highlightDao().upsert(highlight)
    suspend fun findHighlight(id: String) = db.highlightDao().find(id)
    suspend fun deleteHighlight(id: String) = db.highlightDao().delete(id)
    suspend fun deleteProject(id: String) = db.projectDao().delete(id)

    private data class VideoMetadata(
        val name: String,
        val mimeType: String,
        val sizeBytes: Long,
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val frameRate: Float
    )

    private fun readMetadata(uri: Uri): VideoMetadata {
        var name = "Video"
        var size = 0L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = cursor.getString(it) ?: name }
                cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { size = cursor.getLong(it) }
            }
        }
        val retriever = MediaMetadataRetriever()
        val (duration, width, height) = try {
            retriever.setDataSource(appContext, uri)
            Triple(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0,
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            )
        } finally {
            retriever.release()
        }
        require(duration > 0) { "Android could not read this video's duration. Choose another local video format." }
        var fps = 0f
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(appContext, uri, null)
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                if (format.containsKey(android.media.MediaFormat.KEY_MIME) && format.getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                    if (format.containsKey(android.media.MediaFormat.KEY_FRAME_RATE)) fps = format.getInteger(android.media.MediaFormat.KEY_FRAME_RATE).toFloat()
                    break
                }
            }
        } catch (_: Exception) {
            // Metadata playback can work even when the container does not report a frame rate.
        } finally {
            extractor.release()
        }
        return VideoMetadata(name, resolver.getType(uri) ?: "video/*", size, duration, width, height, fps)
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}

