package com.highlight.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.highlight.app.HighlightApplication
import com.highlight.app.data.HighlightEntity
import com.highlight.app.data.ProjectEntity
import com.highlight.app.data.ProjectRepository
import com.highlight.app.data.TranscriptSegmentEntity
import com.highlight.app.domain.ExportFormat
import com.highlight.app.domain.ExportHighlight
import com.highlight.app.domain.LocalHighlightRanker
import com.highlight.app.domain.TimedText
import com.highlight.app.domain.TranscriptExporters
import com.highlight.app.processing.TranscriptionWorker
import com.highlight.app.processing.WhisperModelManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStreamWriter
import java.util.UUID

class HighlightViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: ProjectRepository = (application as HighlightApplication).repository
    private val models = WhisperModelManager(application)
    private val selection = MutableStateFlow<String?>(null)
    val selectedId: StateFlow<String?> = selection.asStateFlow()
    val projects = repository.projects.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedProject = selection.flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeProject(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val segments = selection.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeSegments(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val highlights = selection.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeHighlights(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _modelReady = MutableStateFlow(models.tinyModelReady)
    val modelReady = _modelReady.asStateFlow()
    private val _downloadProgress = MutableStateFlow<Float?>(null)
    val downloadProgress = _downloadProgress.asStateFlow()
    private var modelDownloadJob: Job? = null
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val preferences = application.getSharedPreferences("highlight-settings", Application.MODE_PRIVATE)
    private val _language = MutableStateFlow(preferences.getString(KEY_LANGUAGE, "auto") ?: "auto")
    val language = _language.asStateFlow()

    fun selectProject(id: String?) { selection.value = id }

    fun dismissMessage() { _message.value = null }

    fun importVideo(uri: Uri, nameHint: String? = null) {
        viewModelScope.launch {
            runCatching {
                val project = repository.importVideo(uri)
                selection.value = project.id
                _message.value = nameHint?.let { "Imported $it" } ?: "Video added to this phone"
            }.onFailure { _message.value = it.message ?: "This video could not be opened." }
        }
    }

    fun downloadTinyModel() {
        if (_downloadProgress.value != null) return
        modelDownloadJob = viewModelScope.launch {
            _downloadProgress.value = 0f
            try {
                models.downloadTiny { progress -> _downloadProgress.value = progress }
                _modelReady.value = true
                _message.value = "Whisper tiny model is ready. Transcription can run offline."
            } catch (error: Throwable) {
                if (error !is CancellationException) _message.value = error.message ?: "Model download failed."
            } finally {
                _downloadProgress.value = null
            }
        }
    }

    fun cancelModelDownload() { modelDownloadJob?.cancel(); modelDownloadJob = null }

    fun setLanguage(language: String) {
        _language.value = language
        preferences.edit().putString(KEY_LANGUAGE, language).apply()
    }

    fun startTranscription(project: ProjectEntity, replaceExisting: Boolean = false) {
        if (!models.tinyModelReady) {
            _message.value = "Download the Whisper tiny model in Settings first."
            return
        }
        if (project.transcriptReady && !replaceExisting) {
            _message.value = "This video is already transcribed. Re-rank its transcript without transcribing again."
            return
        }
        val request = OneTimeWorkRequestBuilder<TranscriptionWorker>()
            .setInputData(workDataOf(TranscriptionWorker.KEY_PROJECT_ID to project.id, TranscriptionWorker.KEY_LANGUAGE to _language.value))
            .addTag("project-${project.id}")
            .build()
        WorkManager.getInstance(getApplication()).enqueueUniqueWork(
            "highlight-transcription-${project.id}",
            ExistingWorkPolicy.KEEP,
            request
        )
        viewModelScope.launch {
            repository.findProject(project.id)?.let {
                repository.updateProject(it.copy(status = "Pending", stage = "Waiting for device", progress = 0f, errorMessage = null))
            }
            _message.value = "Queued for on-device processing"
        }
    }

    fun cancelTranscription(project: ProjectEntity) {
        WorkManager.getInstance(getApplication()).cancelUniqueWork("highlight-transcription-${project.id}")
    }

    fun rerank(project: ProjectEntity, segments: List<TranscriptSegmentEntity>) {
        if (segments.isEmpty()) return
        viewModelScope.launch {
            val moments = LocalHighlightRanker.rank(
                project.id,
                segments.map { TimedText(it.startMs, it.endMs, it.text) }
            )
            repository.replaceSuggestedHighlights(project.id, moments.map { moment ->
                HighlightEntity(
                    id = moment.id,
                    projectId = project.id,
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
            _message.value = "Suggestions refreshed from the saved transcript"
        }
    }

    fun addManualHighlight(project: ProjectEntity, selectedSegmentIds: Set<Long>) {
        val chosen = segments.value.filter { it.id in selectedSegmentIds }.sortedBy { it.startMs }
        if (chosen.isEmpty()) return
        val text = chosen.joinToString(" ") { it.text.trim() }
        val title = text.split(Regex("\\s+")).take(8).joinToString(" ").take(72).ifBlank { "Manual highlight" }
        viewModelScope.launch {
            repository.addHighlight(
                HighlightEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = project.id,
                    startMs = chosen.first().startMs,
                    endMs = chosen.last().endMs,
                    title = title,
                    category = "Manual",
                    score = 0,
                    explanation = "Created from the transcript selection.",
                    transcript = text,
                    manual = true
                )
            )
            _message.value = "Manual highlight saved"
        }
    }

    fun saveHighlight(highlight: HighlightEntity) {
        viewModelScope.launch { repository.updateHighlight(highlight) }
    }

    fun rejectHighlight(id: String) {
        viewModelScope.launch { repository.findHighlight(id)?.let { repository.updateHighlight(it.copy(dismissed = true)) } }
    }

    fun forgetProject(id: String) {
        WorkManager.getInstance(getApplication()).cancelUniqueWork("highlight-transcription-$id")
        viewModelScope.launch(Dispatchers.IO) {
            File(getApplication<Application>().cacheDir, "highlight-audio/$id.f32").delete()
            repository.deleteProject(id)
            withContext(Dispatchers.Main) {
                if (selection.value == id) selection.value = null
                _message.value = "Project removed from Highlight. The original video stays in its current location."
            }
        }
    }

    fun writeExport(uri: Uri, format: ExportFormat, project: ProjectEntity, highlight: HighlightEntity? = null) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val timed = segments.value.map { TimedText(it.startMs, it.endMs, it.text) }
                    val allHighlights = highlights.value.map(::exportRow)
                    val content = when (format) {
                        ExportFormat.TXT -> if (highlight == null) TranscriptExporters.transcriptTxt(timed)
                            else TranscriptExporters.transcriptTxt(timed, highlight.startMs, highlight.endMs)
                        ExportFormat.SRT -> if (highlight == null) TranscriptExporters.srt(timed)
                            else TranscriptExporters.srt(timed, highlight.startMs, highlight.endMs, clipRelative = true)
                        ExportFormat.CSV -> TranscriptExporters.highlightsCsv(allHighlights)
                        ExportFormat.JSON -> TranscriptExporters.highlightsJson(allHighlights)
                    }
                    val output = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: error("Android could not open the selected export location.")
                    OutputStreamWriter(output, Charsets.UTF_8).use { it.write(content) }
                }
                _message.value = when (format) {
                    ExportFormat.TXT -> if (highlight == null) "Transcript TXT exported" else "Selected highlight TXT exported"
                    ExportFormat.SRT -> if (highlight == null) "Transcript SRT exported" else "Selected highlight SRT exported with clip-relative times"
                    ExportFormat.CSV -> "Highlight CSV exported"
                    ExportFormat.JSON -> "Highlight JSON exported"
                }
            }.onFailure { _message.value = it.message ?: "Export failed." }
        }
    }

    private fun exportRow(item: HighlightEntity) = ExportHighlight(
        title = item.title,
        startMs = item.startMs,
        endMs = item.endMs,
        category = item.category,
        score = item.score,
        explanation = item.explanation,
        manual = item.manual,
        favorite = item.favorite,
        accepted = item.accepted,
        dismissed = item.dismissed,
        transcript = item.transcript
    )

    companion object { private const val KEY_LANGUAGE = "language" }
}

