package com.highlight.app.processing

import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.highlight.app.HighlightApplication
import com.highlight.app.R
import com.highlight.app.data.HighlightEntity
import com.highlight.app.data.ProjectEntity
import com.highlight.app.data.TranscriptSegmentEntity
import com.highlight.app.domain.LocalHighlightRanker
import com.highlight.app.domain.TimedText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class TranscriptionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val repository = (applicationContext as HighlightApplication).repository
    private val models = WhisperModelManager(applicationContext)

    override suspend fun doWork(): Result = PROCESSING_MUTEX.withLock {
        val projectId = inputData.getString(KEY_PROJECT_ID) ?: return@withLock Result.failure()
        val project = repository.findProject(projectId) ?: return@withLock Result.failure()
        try {
            require(models.tinyModelReady) { "Download the Whisper tiny model in Settings before starting transcription." }
            update(project, "Preparing audio", "Preparing video audio", 0.01f)
            val audioFile = File(applicationContext.cacheDir, "highlight-audio/$projectId.f32")
            if (!audioFile.isFile || audioFile.length() < 4) {
                PcmAudioPreparer.extractToFloatFile(
                    applicationContext,
                    Uri.parse(project.sourceUri),
                    audioFile,
                    project.durationMs
                ) { progress ->
                    setProgress(workDataOf("progress" to (progress * 100).toInt(), "stage" to "Preparing audio"))
                    updateForeground(project, "Preparing audio", progress * 0.35f)
                }
            }
            update(project, "Transcribing", "Transcribing on this phone", 0.35f)
            val language = inputData.getString(KEY_LANGUAGE) ?: "auto"
            val transcribed = WhisperTranscriber().transcribe(models.tinyModel, audioFile, language) { progress ->
                val total = 0.35f + progress * 0.55f
                setProgress(workDataOf("progress" to (total * 100).toInt(), "stage" to "Transcribing"))
                updateForeground(project, "Transcribing offline", total)
            }
            val validSegments = transcribed.mapNotNull { segment ->
                val start = segment.startMs.coerceIn(0, project.durationMs)
                val end = segment.endMs.coerceIn(start + 1, project.durationMs.coerceAtLeast(start + 1))
                segment.copy(startMs = start, endMs = end).takeIf { it.text.isNotBlank() && it.endMs > it.startMs }
            }
            repository.replaceTranscript(projectId, validSegments.mapIndexed { index, segment ->
                TranscriptSegmentEntity(projectId = projectId, ordinal = index, startMs = segment.startMs, endMs = segment.endMs, text = segment.text)
            })
            update(project, "Analyzing", "Finding transcript moments", 0.91f)
            val moments = LocalHighlightRanker.rank(projectId, validSegments)
            repository.replaceSuggestedHighlights(projectId, moments.map { moment ->
                HighlightEntity(
                    id = moment.id,
                    projectId = projectId,
                    startMs = moment.startMs,
                    endMs = moment.endMs,
                    title = moment.title,
                    category = moment.category,
                    score = moment.score,
                    explanation = moment.explanation,
                    transcript = moment.transcript,
                    manual = false
                )
            })
            audioFile.delete()
            val completed = repository.findProject(projectId) ?: project
            repository.updateProject(completed.copy(status = "Completed", stage = "Transcript ready", progress = 1f, errorMessage = null))
            setProgress(workDataOf("progress" to 100, "stage" to "Completed"))
            Result.success()
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                repository.findProject(projectId)?.let { repository.updateProject(it.copy(status = "Cancelled", stage = "Cancelled", errorMessage = null)) }
            }
            throw cancelled
        } catch (error: Throwable) {
            val message = error.message?.take(240) ?: "Transcription failed."
            repository.findProject(projectId)?.let {
                repository.updateProject(it.copy(status = "Failed", stage = "Failed", errorMessage = message))
            }
            Result.failure(workDataOf("error" to message))
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo("Queued for on-device transcription", 0f)

    private suspend fun update(original: ProjectEntity, status: String, stage: String, progress: Float) {
        repository.findProject(original.id)?.let {
            repository.updateProject(it.copy(status = status, stage = stage, progress = progress.coerceIn(0f, 1f), errorMessage = null))
        }
        setForeground(foregroundInfo(stage, progress))
        setProgress(workDataOf("progress" to (progress * 100).toInt(), "stage" to stage))
    }

    private suspend fun updateForeground(project: ProjectEntity, stage: String, progress: Float) {
        repository.findProject(project.id)?.let {
            repository.updateProject(it.copy(status = stage.substringBefore(' '), stage = stage, progress = progress.coerceIn(0f, 1f)))
        }
        setForeground(foregroundInfo(stage, progress))
    }

    private fun foregroundInfo(stage: String, progress: Float): ForegroundInfo {
        val notification: Notification = NotificationCompat.Builder(applicationContext, HighlightApplication.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("Highlight is working on this phone")
            .setContentText(stage)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, (progress.coerceIn(0f, 1f) * 100).toInt(), false)
            .build()
        if (Build.VERSION.SDK_INT >= 35) {
            return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
        }
        return ForegroundInfo(NOTIFICATION_ID, notification)
    }

    companion object {
        const val KEY_PROJECT_ID = "project_id"
        const val KEY_LANGUAGE = "language"
        private const val NOTIFICATION_ID = 7341
        private val PROCESSING_MUTEX = Mutex()
    }
}

