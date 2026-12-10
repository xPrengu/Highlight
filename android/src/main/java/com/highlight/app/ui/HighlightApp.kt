package com.highlight.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.ui.text.style.TextAlign
import com.highlight.app.data.HighlightEntity
import com.highlight.app.data.ProjectEntity
import com.highlight.app.data.TranscriptSegmentEntity
import com.highlight.app.domain.ExportFormat
import com.highlight.app.domain.TranscriptExporters
import java.util.Locale

private enum class Destination { Home, Projects, Settings, Project }
private data class PendingExport(val format: ExportFormat, val highlight: HighlightEntity?)

@Composable
fun HighlightApp(viewModel: HighlightViewModel, onOpenYouTube: (String) -> Unit) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsState()
    val project by viewModel.selectedProject.collectAsState()
    val segments by viewModel.segments.collectAsState()
    val highlights by viewModel.highlights.collectAsState()
    val message by viewModel.message.collectAsState()
    val modelReady by viewModel.modelReady.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val snackbars = remember { SnackbarHostState() }
    var destination by rememberSaveable { mutableStateOf(Destination.Home) }
    var pendingExport by remember { mutableStateOf<PendingExport?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            viewModel.importVideo(uri)
            destination = Destination.Project
        }
    }
    fun completeExport(uri: Uri?) {
        val request = pendingExport
        val selected = viewModel.selectedProject.value
        if (uri != null && request != null && selected != null) viewModel.writeExport(uri, request.format, selected, request.highlight)
        pendingExport = null
    }
    val saveTxtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain"), ::completeExport)
    val saveSrtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip"), ::completeExport)
    val saveCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), ::completeExport)
    val saveJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), ::completeExport)

    LaunchedEffect(message) {
        message?.let { snackbars.showSnackbar(it, duration = SnackbarDuration.Short); viewModel.dismissMessage() }
    }

    fun openExport(format: ExportFormat, highlight: HighlightEntity? = null) {
        val current = project ?: return
        pendingExport = PendingExport(format, highlight)
        val safeName = (highlight?.title ?: current.name.substringBeforeLast('.')).replace(Regex("[^A-Za-z0-9._ -]"), "_").take(48)
        val fileName = "${safeName}_${format.name.lowercase(Locale.ROOT)}.${format.extension}"
        when (format) {
            ExportFormat.TXT -> saveTxtLauncher.launch(fileName)
            ExportFormat.SRT -> saveSrtLauncher.launch(fileName)
            ExportFormat.CSV -> saveCsvLauncher.launch(fileName)
            ExportFormat.JSON -> saveJsonLauncher.launch(fileName)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.systemBars,
        snackbarHost = { SnackbarHost(snackbars) },
        bottomBar = {
            if (destination != Destination.Project) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf(
                        Triple(Destination.Home, "Home", Icons.Filled.Home),
                        Triple(Destination.Projects, "Projects", Icons.Filled.VideoLibrary),
                        Triple(Destination.Settings, "Settings", Icons.Filled.Settings)
                    ).forEach { (item, label, icon) ->
                        NavigationBarItem(
                            selected = destination == item,
                            onClick = { destination = item },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        when (destination) {
            Destination.Home -> HomeScreen(
                projects = projects,
                modelReady = modelReady,
                onImport = { importLauncher.launch(arrayOf("video/*")) },
                onOpenProject = { viewModel.selectProject(it.id); destination = Destination.Project },
                onSettings = { destination = Destination.Settings },
                onOpenYouTube = onOpenYouTube,
                modifier = Modifier.padding(padding)
            )
            Destination.Projects -> ProjectsScreen(
                projects = projects,
                onImport = { importLauncher.launch(arrayOf("video/*")) },
                onOpenProject = { viewModel.selectProject(it.id); destination = Destination.Project },
                modifier = Modifier.padding(padding)
            )
            Destination.Settings -> SettingsScreen(viewModel, downloadProgress, Modifier.padding(padding))
            Destination.Project -> if (project == null) {
                EmptyProjectScreen(onBack = { destination = Destination.Home }, modifier = Modifier.padding(padding))
            } else {
                ProjectScreen(
                    project = project!!,
                    segments = segments,
                    highlights = highlights,
                    modelReady = modelReady,
                    onBack = { destination = Destination.Home },
                    onStart = { viewModel.startTranscription(project!!) },
                    onRetry = { viewModel.startTranscription(project!!, replaceExisting = true) },
                    onCancel = { viewModel.cancelTranscription(project!!) },
                    onOpenSettings = { destination = Destination.Settings },
                    onRerank = { viewModel.rerank(project!!, segments) },
                    onAddManual = { ids -> viewModel.addManualHighlight(project!!, ids) },
                    onSaveHighlight = viewModel::saveHighlight,
                    onReject = viewModel::rejectHighlight,
                    onForget = { viewModel.forgetProject(project!!.id); destination = Destination.Projects },
                    onExport = ::openExport,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    projects: List<ProjectEntity>,
    modelReady: Boolean,
    onImport: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onSettings: () -> Unit,
    onOpenYouTube: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showLink by rememberSaveable { mutableStateOf(false) }
    var link by rememberSaveable { mutableStateOf("") }
    var linkError by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primary), Alignment.Center) {
                Text("H", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Black, fontSize = 21.sp)
            }
            Column(Modifier.weight(1f)) {
                Text("HIGHLIGHT", style = MaterialTheme.typography.labelLarge, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Text("PRIVATE · ON DEVICE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
            }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
        }
        Spacer(Modifier.height(26.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surface)))
                    .padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = .16f), shape = CircleShape) {
                    Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        Text("LOCAL TRANSCRIPT ANALYSIS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.sp)
                    }
                }
                Text("Find the moment.\nMake the clip.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
                Text("Turn a long video into timestamped moments. Your media and transcript stay on this phone.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onImport, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Filled.FolderOpen, null); Spacer(Modifier.width(9.dp)); Text("Import a video", fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                    Text(if (modelReady) "Whisper model ready · works offline" else "On-device transcription · no cloud AI", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!modelReady) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().clickable(onClick = onSettings).padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Download, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text("One-time model setup", fontWeight = FontWeight.SemiBold)
                        Text("Download the tiny Whisper model in Settings (about 75 MB).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("SET UP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recent projects", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${projects.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        if (projects.isEmpty()) EmptyRecentCard(onImport) else projects.take(4).forEach { project ->
            ProjectTile(project, onClick = { onOpenProject(project) })
            Spacer(Modifier.height(9.dp))
        }
        Spacer(Modifier.height(22.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Link, null, tint = MaterialTheme.colorScheme.secondary)
                    Text("YouTube link", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text("Open a link on this phone. Highlight doesn't download YouTube media; import a local copy only when you have permission to use it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AnimatedVisibility(showLink) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = link, onValueChange = { link = it; linkError = null }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("YouTube URL") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                        linkError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        OutlinedButton(onClick = {
                            if (isYouTubeUrl(link)) onOpenYouTube(link.trim()) else linkError = "Enter a valid youtube.com or youtu.be link."
                        }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Open on this phone") }
                    }
                }
                if (!showLink) TextButton(onClick = { showLink = true }) { Text("Paste a link") }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun EmptyRecentCard(onImport: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Movie, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
            Text("Your next find starts here", fontWeight = FontWeight.SemiBold)
            Text("Choose a video to create your first project.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onImport) { Text("Choose a video") }
        }
    }
}

@Composable
private fun ProjectsScreen(projects: List<ProjectEntity>, onImport: () -> Unit, onOpenProject: (ProjectEntity) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text("Projects", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Videos and analysis saved on this phone", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Import a video") }
        Spacer(Modifier.height(12.dp))
        if (projects.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VideoLibrary, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(38.dp))
                Text("No projects yet", style = MaterialTheme.typography.titleMedium)
            }
        } else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(projects, key = { it.id }) { project -> ProjectTile(project, onClick = { onOpenProject(project) }) }
        }
    }
}

@Composable
private fun ProjectTile(project: ProjectEntity, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = .15f)), Alignment.Center) {
                Icon(Icons.Filled.Movie, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(project.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text("${TranscriptExporters.clock(project.durationMs)} · ${project.width}×${project.height} · ${formatBytes(project.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(project.stage, style = MaterialTheme.typography.labelSmall, color = if (project.status == "Failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
            if (project.status in setOf("Pending", "Preparing", "Transcribing", "Analyzing")) {
                CircularProgressIndicator(progress = { project.progress.coerceIn(0f, 1f) }, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun SettingsScreen(viewModel: HighlightViewModel, progress: Float?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val language by viewModel.language.collectAsState()
    val modelExists by viewModel.modelReady.collectAsState()
    var languageMenu by remember { mutableStateOf(false) }
    var showNotices by remember { mutableStateOf(false) }
    val noticeText = remember { context.assets.open("third_party_notices.txt").bufferedReader().use { it.readText() } }
    val languageNames = listOf("auto" to "Automatic language detection", "en" to "English", "es" to "Spanish", "fr" to "French", "de" to "German", "ja" to "Japanese", "zh" to "Chinese")
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("On-device processing", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Download, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Whisper tiny · CPU", fontWeight = FontWeight.SemiBold)
                        Text(if (modelExists) "Ready in private app storage" else "About 75 MB · downloaded once", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (modelExists) Text("READY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                if (progress != null) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Downloading ${(progress * 100).toInt()}%", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = viewModel::cancelModelDownload) { Text("Cancel") }
                    }
                } else if (!modelExists) {
                    Button(onClick = viewModel::downloadTinyModel, modifier = Modifier.fillMaxWidth()) { Text("Download model") }
                }
                Text("Model weights come from the upstream whisper.cpp project. Video and transcript content are not uploaded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Transcription language", fontWeight = FontWeight.SemiBold)
                Box {
                    OutlinedButton(onClick = { languageMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(languageNames.firstOrNull { it.first == language }?.second ?: "Automatic language detection")
                    }
                    DropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) {
                        languageNames.forEach { (code, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { viewModel.setLanguage(code); languageMenu = false }) }
                    }
                }
                Text("Applies to the next transcription job. Existing transcript data is kept.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Your data stays here", fontWeight = FontWeight.SemiBold)
                Text("Projects, local audio cache, and transcripts stay on this device. Highlight has no processing host or cloud AI. YouTube links open externally; media is never extracted by Highlight.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = { showNotices = true }, modifier = Modifier.align(Alignment.Start)) { Text("Open-source notices") }
    }
    if (showNotices) {
        AlertDialog(
            onDismissRequest = { showNotices = false },
            title = { Text("Open-source notices") },
            text = { Text(noticeText, modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { showNotices = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun EmptyProjectScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Project is no longer available.", style = MaterialTheme.typography.titleLarge)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ProjectScreen(
    project: ProjectEntity,
    segments: List<TranscriptSegmentEntity>,
    highlights: List<HighlightEntity>,
    modelReady: Boolean,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onOpenSettings: () -> Unit,
    onRerank: () -> Unit,
    onAddManual: (Set<Long>) -> Unit,
    onSaveHighlight: (HighlightEntity) -> Unit,
    onReject: (String) -> Unit,
    onForget: () -> Unit,
    onExport: (ExportFormat, HighlightEntity?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val player = remember(project.id) {
        ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(Uri.parse(project.sourceUri))); prepare() }
    }
    androidx.compose.runtime.DisposableEffect(player) { onDispose { player.release() } }
    var tab by rememberSaveable(project.id) { mutableStateOf(0) }
    var query by rememberSaveable(project.id) { mutableStateOf("") }
    var sort by rememberSaveable(project.id) { mutableStateOf("Recommended") }
    var sortMenu by remember { mutableStateOf(false) }
    var category by rememberSaveable(project.id) { mutableStateOf("All") }
    val selectedSegments = remember(project.id) { mutableStateListOf<Long>() }
    var editTarget by remember { mutableStateOf<HighlightEntity?>(null) }
    var confirmForget by remember { mutableStateOf(false) }

    val shownHighlights = highlights.filterNot { it.dismissed }
    val categories = listOf("All") + shownHighlights.map { it.category }.distinct().sorted()
    val visibleHighlights = shownHighlights
        .filter { category == "All" || it.category == category }
        .let { list -> when (sort) {
            "Earliest" -> list.sortedBy { it.startMs }
            "Latest" -> list.sortedByDescending { it.startMs }
            "Shortest" -> list.sortedBy { it.endMs - it.startMs }
            "Longest" -> list.sortedByDescending { it.endMs - it.startMs }
            else -> list.sortedWith(compareByDescending<HighlightEntity> { it.favorite }.thenByDescending { it.score }.thenBy { it.startMs })
        } }
    val visibleSegments = segments.filter { query.isBlank() || it.text.contains(query, ignoreCase = true) }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 18.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹  Projects") }
            Text(project.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove project") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Remove project data") }, onClick = { menu = false; confirmForget = true })
                }
            }
        }
        if (project.status in setOf("Pending", "Preparing", "Transcribing", "Analyzing")) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(project.stage, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Text("${(project.progress * 100).toInt()}%", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = onCancel) { Text("Cancel") }
                }
                LinearProgressIndicator(progress = { project.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
        } else if (!project.transcriptReady || project.status == "Failed") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    project.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    if (!modelReady) {
                        Text("A one-time model download is needed to transcribe on this phone.", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) { Text("Set up local transcription") }
                    } else {
                        Button(onClick = if (project.status == "Failed") onRetry else onStart, modifier = Modifier.fillMaxWidth()) {
                            Text(if (project.status == "Failed") "Retry transcription" else "Transcribe on this phone")
                        }
                    }
                }
            }
        } else {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                val fpsLabel = if (project.frameRate > 0) " · ${project.frameRate.toInt()} fps" else ""
                Text("${TranscriptExporters.clock(project.durationMs)} · ${project.width}×${project.height}$fpsLabel · ${formatBytes(project.sizeBytes)} · ${project.stage}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = onRerank) { Text("Re-rank") }
                TextButton(onClick = onRetry) { Text("Transcribe again") }
            }
        }
        if (project.transcriptReady) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                AndroidView(
                    factory = { viewContext -> PlayerView(viewContext).apply { this.player = player; useController = true; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT } },
                    modifier = Modifier.fillMaxWidth().height(196.dp),
                    update = { it.player = player }
                )
            }
            TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                listOf("Highlights", "Transcript").forEachIndexed { index, label -> Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) }) }
            }
            if (tab == 0) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    categories.forEach { item -> FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) }, modifier = Modifier.padding(end = 6.dp)) }
                    Box {
                        TextButton(onClick = { sortMenu = true }) { Text(sort) }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            listOf("Recommended", "Earliest", "Latest", "Shortest", "Longest").forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; sortMenu = false }) }
                        }
                    }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 15.dp, end = 15.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (visibleHighlights.isEmpty()) item { EmptyHighlights(onRerank, segments.isEmpty()) }
                    items(visibleHighlights, key = { it.id }) { item ->
                        HighlightCard(
                            item = item,
                            onSeek = { player.seekTo(it) },
                            onCopy = { clipboard.setText(AnnotatedString(it)) },
                            onFavorite = { onSaveHighlight(item.copy(favorite = !item.favorite)) },
                            onKeep = { onSaveHighlight(item.copy(accepted = !item.accepted)) },
                            onEdit = { editTarget = item },
                            onReject = { onReject(item.id) },
                            onExport = { format -> onExport(format, item) }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ExportFormat.entries.forEach { format -> TextButton(onClick = { onExport(format, null) }) { Text("${format.name} all") } }
                }
            } else {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp),
                    placeholder = { Text("Search transcript") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Clear") } },
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp)
                )
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(visibleSegments, key = { it.id }) { segment ->
                        TranscriptRow(segment, segment.id in selectedSegments, onClick = { player.seekTo(segment.startMs) }, onSelect = { checked ->
                            if (checked && segment.id !in selectedSegments) selectedSegments.add(segment.id)
                            if (!checked) selectedSegments.remove(segment.id)
                        })
                    }
                }
            }
            AnimatedVisibility(tab == 1 && selectedSegments.isNotEmpty()) {
                Button(
                    onClick = { onAddManual(selectedSegments.toSet()); selectedSegments.clear() },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(14.dp)
                ) { Text("Create manual highlight · ${selectedSegments.size} segments") }
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = .14f)), Alignment.Center) {
                    Icon(Icons.Filled.Movie, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text("Ready to find the good part?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("Audio is decoded and transcribed on this phone. Your original video stays where it is.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 15.dp))
                TextButton(onClick = { onExport(ExportFormat.CSV, null) }) { Text("Export available after analysis") }
            }
        }
    }

    editTarget?.let { item ->
        EditHighlightDialog(item, project.durationMs, onDismiss = { editTarget = null }, onSave = { updated -> onSaveHighlight(updated); editTarget = null })
    }
    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text("Remove project data?") },
            text = { Text("The transcript and highlights will be removed from Highlight. The original video file will stay where it is.") },
            confirmButton = { TextButton(onClick = { confirmForget = false; onForget() }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmForget = false }) { Text("Keep") } }
        )
    }
}

@Composable
private fun HighlightCard(
    item: HighlightEntity,
    onSeek: (Long) -> Unit,
    onCopy: (String) -> Unit,
    onFavorite: () -> Unit,
    onKeep: () -> Unit,
    onEdit: () -> Unit,
    onReject: () -> Unit,
    onExport: (ExportFormat) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tag(item.category)
                        if (!item.manual) Tag("${item.score} relevance", accent = true)
                        else Tag("Manual")
                        if (item.accepted) Tag("Kept", accent = true)
                    }
                }
                IconButton(onClick = onFavorite) { Icon(if (item.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = if (item.favorite) "Remove favorite" else "Favorite", tint = if (item.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimestampChip("START", TranscriptExporters.clock(item.startMs)) { onSeek(item.startMs) }
                Text("→", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TimestampChip("END", TranscriptExporters.clock(item.endMs)) { onSeek(item.endMs) }
                Spacer(Modifier.weight(1f))
                Text(TranscriptExporters.clock(item.endMs - item.startMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(item.transcript, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .92f))
            Text(item.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onSeek(item.startMs) }) { Icon(Icons.Filled.PlayArrow, null); Text("Preview") }
                TextButton(onClick = { onCopy("Start ${TranscriptExporters.clock(item.startMs)}\nEnd ${TranscriptExporters.clock(item.endMs)}\nDuration ${TranscriptExporters.clock(item.endMs - item.startMs)}") }) { Icon(Icons.Filled.ContentCopy, null); Text("Times") }
                if (!item.manual) TextButton(onClick = onKeep) { Text(if (item.accepted) "Kept" else "Keep") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit highlight") }
                if (!item.manual) IconButton(onClick = onReject) { Icon(Icons.Filled.DeleteOutline, contentDescription = "Reject suggestion") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onCopy(item.transcript) }) { Icon(Icons.Filled.ContentCopy, null); Text("Copy text") }
                TextButton(onClick = { onExport(ExportFormat.TXT) }) { Text("Export TXT") }
                TextButton(onClick = { onExport(ExportFormat.SRT) }) { Text("Export SRT") }
            }
        }
    }
}

@Composable
private fun TimestampChip(label: String, value: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Tag(text: String, accent: Boolean = false) {
    Surface(color = if (accent) MaterialTheme.colorScheme.primary.copy(alpha = .15f) else MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(99.dp)) {
        Text(text, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun TranscriptRow(segment: TranscriptSegmentEntity, selected: Boolean, onClick: () -> Unit, onSelect: (Boolean) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .12f) else MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 8.dp, end = 5.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = selected, onCheckedChange = onSelect)
            Column(Modifier.weight(1f).padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(TranscriptExporters.clock(segment.startMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(segment.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun EmptyHighlights(onRerank: () -> Unit, noTranscript: Boolean) {
    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        Text(if (noTranscript) "No transcript yet" else "No strong moments found", fontWeight = FontWeight.SemiBold)
        Text(if (noTranscript) "Transcribe this video to see moments." else "Try searching the transcript and make a manual highlight.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (!noTranscript) TextButton(onClick = onRerank) { Text("Rank again") }
    }
}

@Composable
private fun EditHighlightDialog(item: HighlightEntity, maxDurationMs: Long, onDismiss: () -> Unit, onSave: (HighlightEntity) -> Unit) {
    var title by remember(item.id) { mutableStateOf(item.title) }
    var start by remember(item.id) { mutableStateOf(TranscriptExporters.clock(item.startMs)) }
    var end by remember(item.id) { mutableStateOf(TranscriptExporters.clock(item.endMs)) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust highlight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(start, { start = it; error = null }, label = { Text("Start · HH:MM:SS") }, singleLine = true)
                OutlinedTextField(end, { end = it; error = null }, label = { Text("End · HH:MM:SS") }, singleLine = true)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = {
            val startMs = parseTimestamp(start)
            val endMs = parseTimestamp(end)
            if (startMs == null || endMs == null || endMs <= startMs || endMs > maxDurationMs) error = "Enter a valid range inside the video duration."
            else onSave(item.copy(title = title.trim().ifBlank { "Untitled highlight" }, startMs = startMs, endMs = endMs))
        }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun parseTimestamp(value: String): Long? {
    val parts = value.trim().split(":")
    if (parts.isEmpty() || parts.size > 3) return null
    val nums = parts.map { it.toLongOrNull() ?: return null }
    if (nums.any { it < 0 }) return null
    val seconds = when (nums.size) {
        1 -> nums[0]
        2 -> {
            if (nums[1] > 59) return null
            nums[0] * 60 + nums[1]
        }
        else -> {
            if (nums[1] > 59 || nums[2] > 59) return null
            nums[0] * 3600 + nums[1] * 60 + nums[2]
        }
    }
    return seconds * 1000
}

private fun isYouTubeUrl(value: String): Boolean {
    val uri = runCatching { Uri.parse(value.trim()) }.getOrNull() ?: return false
    return uri.scheme == "https" && uri.host?.lowercase(Locale.ROOT) in setOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be", "www.youtu.be")
}

private fun formatBytes(size: Long): String = when {
    size >= 1024L * 1024 * 1024 -> "%.1f GB".format(size / (1024.0 * 1024 * 1024))
    size >= 1024L * 1024 -> "%.0f MB".format(size / (1024.0 * 1024))
    size >= 1024 -> "%.0f KB".format(size / 1024.0)
    else -> "$size B"
}

