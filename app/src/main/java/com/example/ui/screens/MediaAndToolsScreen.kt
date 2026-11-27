package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.accounts.AccountConnectionsManager
import com.example.data.model.VideoStoryboardScene
import com.example.media.SunoPlayerController
import com.example.media.VideoFrameExtractor
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun MediaAndToolsScreen(
    viewModel: StudioViewModel,
    initialSubTab: Int = -1,
    onConsumedInitialSubTab: () -> Unit = {},
    onOpenAccountsSheet: () -> Unit = {},
    onJumpToTaskChain: () -> Unit = {}
) {
    var selectedToolTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(initialSubTab) {
        if (initialSubTab in 0..5) {
            selectedToolTab = initialSubTab
            onConsumedInitialSubTab()
        }
    }

    val latestCompilation by viewModel.latestCrewCompilation.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("media_tools_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedToolTab == 0,
                onClick = { selectedToolTab = 0 },
                label = { Text("NanoBanana & Video") },
                leadingIcon = { Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_nanobanana_video")
            )
            FilterChip(
                selected = selectedToolTab == 1,
                onClick = { selectedToolTab = 1 },
                label = { Text("Gemini Notebook") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_gemini_notebook")
            )
            FilterChip(
                selected = selectedToolTab == 2,
                onClick = { selectedToolTab = 2 },
                label = { Text("Claude Code") },
                leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_claude_code")
            )
            FilterChip(
                selected = selectedToolTab == 3,
                onClick = { selectedToolTab = 3 },
                label = { Text("Suno Music") },
                leadingIcon = { Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_suno_music")
            )
            FilterChip(
                selected = selectedToolTab == 4,
                onClick = { selectedToolTab = 4 },
                label = { Text("Sesame Agents") },
                leadingIcon = { Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_sesame_agents")
            )
            FilterChip(
                selected = selectedToolTab == 5,
                onClick = { selectedToolTab = 5 },
                label = { Text("Research Vault") },
                leadingIcon = { Icon(Icons.Default.Bookmarks, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("tab_research_vault")
            )
        }

        when (selectedToolTab) {
            0 -> NanoBananaAndVideoPane(viewModel = viewModel)
            1 -> GeminiNotebookPane(
                viewModel = viewModel,
                onJumpToTaskChain = onJumpToTaskChain
            )
            2 -> ClaudeCodeWorkbenchPane(
                viewModel = viewModel,
                onOpenAccountsSheet = onOpenAccountsSheet,
                onJumpToTaskChain = onJumpToTaskChain
            )
            3 -> SunoMusicPlayerPane(
                viewModel = viewModel,
                onOpenAccountsSheet = onOpenAccountsSheet,
                onJumpToTaskChain = onJumpToTaskChain
            )
            4 -> SesameAgentsPane(
                viewModel = viewModel,
                onOpenAccountsSheet = onOpenAccountsSheet,
                onJumpToTaskChain = onJumpToTaskChain
            )
            5 -> Column(modifier = Modifier.fillMaxSize()) {
                latestCompilation?.let { compiled ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Crew Compilation Ready: ${compiled.title}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MintSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    viewModel.sendContentIntoWorkflowChain(
                                        sourceLabel = "Research Vault (${compiled.title})",
                                        contentBody = "${compiled.executiveSynthesis}\nConnections:\n${compiled.crossSourceConnections.joinToString("\n- ")}"
                                    )
                                    onJumpToTaskChain()
                                },
                                modifier = Modifier.testTag("vault_pipe_compilation_to_chain")
                            ) {
                                Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pipe to Task Chain")
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    ResearchVaultPane(
                        viewModel = viewModel,
                        onOpenAccountsSheet = onOpenAccountsSheet
                    )
                }
            }
        }
    }
}

@Composable
private fun NanoBananaAndVideoPane(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val nanoState by viewModel.nanoBananaState.collectAsStateWithLifecycle()
    val generatedPhoto by viewModel.generatedPhoto.collectAsStateWithLifecycle()
    val videoState by viewModel.videoGenState.collectAsStateWithLifecycle()
    val scenes by viewModel.storyboardScenes.collectAsStateWithLifecycle()
    val mp4File by viewModel.encodedMp4File.collectAsStateWithLifecycle()

    var photoPrompt by rememberSaveable {
        mutableStateOf("Futuristic cozy creator desk with glowing holographic timeline waveforms, warm rim lighting, 35mm cinema lens")
    }
    var videoScriptPrompt by rememberSaveable {
        mutableStateOf("Turn our product launch post into a punchy 3-scene video clip: Gathering Energy in the Rainy Clouds lets creators chain AI workflows, summarize long streams in seconds, and record calm off-screen voiceovers.")
    }
    var pickedSeedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                pickedSeedBitmap = VideoFrameExtractor.decodeBitmapFromUri(context, uri)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("NANOBANANA 2.1 PHOTO STUDIO", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            Text("Generate thumbnails, B-roll art, or remix Google Photos", style = MaterialTheme.typography.titleMedium)
                        }
                        FilledTonalButton(
                            onClick = {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (pickedSeedBitmap != null) "Photo Attached" else "Pick Photo")
                        }
                    }

                    OutlinedTextField(
                        value = photoPrompt,
                        onValueChange = { photoPrompt = it },
                        label = { Text("NanoBanana Image Prompt (or Edit Instruction)") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nanobanana_prompt_input")
                    )

                    Button(
                        onClick = { viewModel.generateNanoBananaPhoto(photoPrompt, pickedSeedBitmap) },
                        enabled = nanoState !is TaskUiState.Running && photoPrompt.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_nanobanana_button")
                    ) {
                        if (nanoState is TaskUiState.Running) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Synthesizing (30-60s)...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (pickedSeedBitmap != null) "Remix Photo with NanoBanana" else "Generate NanoBanana Photo")
                        }
                    }

                    if (nanoState is TaskUiState.Error) {
                        Text((nanoState as TaskUiState.Error).message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    generatedPhoto?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "NanoBanana generated photo",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                        OutlinedButton(
                            onClick = { pickedSeedBitmap = bmp },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Use This Photo to Animate into Video Below")
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ANIMATE IMAGES & BLOG/SCRIPT TO VIDEO", style = MaterialTheme.typography.labelMedium, color = SignalAmber)
                    Text(
                        text = if (pickedSeedBitmap != null) {
                            "Mode: Animate Attached Image into Motion Video Clip"
                        } else {
                            "Mode: Generate Short Video Clip from Blog Post, Script, or Product Copy"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )

                    pickedSeedBitmap?.let { seed ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Image(
                                bitmap = seed.asImageBitmap(),
                                contentDescription = "Seed image to animate",
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Text("Reference image ready to animate!", style = MaterialTheme.typography.bodySmall, color = MintSuccess, modifier = Modifier.weight(1f))
                            AssistChip(onClick = { pickedSeedBitmap = null }, label = { Text("Clear Image") })
                        }
                    }

                    OutlinedTextField(
                        value = videoScriptPrompt,
                        onValueChange = { videoScriptPrompt = it },
                        label = { Text("Blog post, script, product description, or motion direction") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_script_input")
                    )

                    Button(
                        onClick = { viewModel.generateShortVideoClip(context, videoScriptPrompt, pickedSeedBitmap) },
                        enabled = videoState !is TaskUiState.Running && videoScriptPrompt.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_video_clip_button")
                    ) {
                        if (videoState is TaskUiState.Running) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text((videoState as TaskUiState.Running).stepMessage.take(36))
                        } else {
                            Icon(Icons.Default.MovieCreation, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (pickedSeedBitmap != null) "Animate Image into MP4 Video" else "Generate MP4 Video Clip")
                        }
                    }

                    if (videoState is TaskUiState.Error) {
                        Text((videoState as TaskUiState.Error).message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    if (scenes.isNotEmpty()) {
                        AnimatedReelPreviewPlayer(scenes = scenes, mp4File = mp4File)
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedReelPreviewPlayer(scenes: List<VideoStoryboardScene>, mp4File: File?) {
    val context = LocalContext.current
    var activeSceneIdx by remember { mutableIntStateOf(0) }
    val validScenes = scenes.filter { it.bitmap != null }
    if (validScenes.isEmpty()) return

    LaunchedEffect(validScenes.size) {
        while (true) {
            delay(3000L)
            activeSceneIdx = (activeSceneIdx + 1) % validScenes.size
        }
    }

    val transition = rememberInfiniteTransition(label = "ken_burns")
    val zoomAnim by transition.animateFloat(
        initialValue = 1.02f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Reverse),
        label = "zoom"
    )

    val currentScene = validScenes[activeSceneIdx.coerceIn(validScenes.indices)]

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black)
        ) {
            currentScene.bitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = currentScene.caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomAnim
                            scaleY = zoomAnim
                        }
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "SCENE ${activeSceneIdx + 1}/${validScenes.size} • ${currentScene.motionType}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Text(currentScene.caption, style = MaterialTheme.typography.titleSmall, color = Color.White)
                }
            }
        }

        mp4File?.let { file ->
            FilledTonalButton(
                onClick = { shareMediaFile(context, file, "video/mp4") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Export / Share Encoded MP4 Clip (${file.length() / 1024} KB)")
            }
        }
    }
}

@Composable
private fun GeminiNotebookPane(
    viewModel: StudioViewModel,
    onJumpToTaskChain: () -> Unit = {}
) {
    val context = LocalContext.current
    val notebooksState by viewModel.notebooks.collectAsStateWithLifecycle()
    val taskState by viewModel.notebookTaskState.collectAsStateWithLifecycle()
    val groundedAnswer by viewModel.notebookAnswer.collectAsStateWithLifecycle()

    var activeId by rememberSaveable { mutableStateOf<String?>(null) }
    var nbTitle by rememberSaveable { mutableStateOf("Creator Strategy & AI Research Notebook") }
    var nbSources by rememberSaveable {
        mutableStateOf(
            """
            Source 1 (Creator Retention Report): Channels publishing structured 8-minute voiceover essays saw 44% higher completion than 3-hour unedited VODs.
            Source 2 (Workflow Notes): Chaining a Trend Detector node directly into Community Polls increases comment velocity within the first 2 hours of upload.
            """.trimIndent()
        )
    }
    var nbQuestion by rememberSaveable { mutableStateOf("What drives higher completion and comment velocity across these sources?") }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) engine?.language = Locale.US
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("GEMINI NOTEBOOK • SOURCE-GROUNDED WORKSPACE", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    OutlinedTextField(
                        value = nbTitle,
                        onValueChange = { nbTitle = it },
                        label = { Text("Notebook Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nbSources,
                        onValueChange = { nbSources = it },
                        label = { Text("Paste Multi-Source Excerpts, Transcripts, or Research Notes") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.synthesizeAndSaveNotebook(activeId, nbTitle, nbSources) },
                            enabled = taskState !is TaskUiState.Running && nbSources.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("synthesize_notebook_button")
                        ) {
                            Text(if (taskState is TaskUiState.Running) "Synthesizing..." else "Generate Study Guide")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.saveItemToResearchVault(
                                    title = nbTitle.ifBlank { "Gemini Notebook Sources" },
                                    sourceType = "FILE_OR_NOTE",
                                    urlOrUri = "notebook://local",
                                    notesOrTranscript = nbSources,
                                    tags = listOf("notebook", "sources")
                                )
                            },
                            enabled = nbSources.isNotBlank()
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Vault")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = nbQuestion,
                            onValueChange = { nbQuestion = it },
                            label = { Text("Ask Grounded Question on Sources") },
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { viewModel.askNotebookGroundedQuestion(nbSources, nbQuestion) }) {
                            Text("Ask")
                        }
                    }

                    groundedAnswer?.let { ans ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text(ans, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }

        if (notebooksState is DataState.Success) {
            val entries = (notebooksState as DataState.Success).data
            items(entries, key = { it.id }) { entry ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium, color = ElectricCyan, modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.deleteNotebook(entry.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete notebook")
                            }
                        }
                        if (entry.studyGuide.isNotBlank()) {
                            Text("STUDY GUIDE", style = MaterialTheme.typography.labelSmall, color = SignalAmber)
                            Text(entry.studyGuide, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (entry.audioOverviewScript.isNotBlank()) {
                                FilledTonalButton(
                                    onClick = {
                                        tts?.speak(entry.audioOverviewScript, TextToSpeech.QUEUE_FLUSH, null, "nb_audio")
                                    }
                                ) {
                                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Listen")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.sendContentIntoWorkflowChain(
                                        sourceLabel = "Gemini Notebook (${entry.title})",
                                        contentBody = "${entry.studyGuide}\n\nAudio Overview:\n${entry.audioOverviewScript}"
                                    )
                                    onJumpToTaskChain()
                                }
                            ) {
                                Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pipe to Task Chain")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClaudeCodeWorkbenchPane(
    viewModel: StudioViewModel,
    onOpenAccountsSheet: () -> Unit = {},
    onJumpToTaskChain: () -> Unit = {}
) {
    val context = LocalContext.current
    val taskState by viewModel.codeTaskState.collectAsStateWithLifecycle()
    val codeOutput by viewModel.codeOutput.collectAsStateWithLifecycle()
    val accountsState by AccountConnectionsManager.state.collectAsStateWithLifecycle()
    val anthropicReady = accountsState.claudeConnected || viewModel.isAnthropicKeyConfigured()

    var preferClaudeApi by rememberSaveable(anthropicReady) { mutableStateOf(anthropicReady) }
    var stackTarget by rememberSaveable { mutableStateOf("Python / Webhook Automation") }
    var codePrompt by rememberSaveable {
        mutableStateOf("Write a clean webhook orchestrator script that listens for new video digest events, formats key talking points into Markdown, and posts a community poll payload.")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CLAUDE CODE & WORKFLOW AUTOMATION ARCHITECT", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            Text(
                                text = if (anthropicReady) {
                                    "Connected: ${accountsState.claudeTier} • ${accountsState.claudeUsed}/${accountsState.claudeLimit} req ${accountsState.claudeRateLimitNote}"
                                } else {
                                    "Gemini Code Architect Active • Connect Claude for direct Sonnet API"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (anthropicReady) MintSuccess else SignalAmber
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenAccountsSheet,
                            modifier = Modifier.testTag("claude_connect_account_button")
                        ) {
                            Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (anthropicReady) "Quota" else "Connect")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (preferClaudeApi && anthropicReady) "Engine: Anthropic Claude Direct API" else "Engine: Gemini Code Architect",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Switch(
                            checked = preferClaudeApi && anthropicReady,
                            onCheckedChange = { if (anthropicReady) preferClaudeApi = it else onOpenAccountsSheet() }
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Kotlin / Compose", "Python / Webhook Automation", "TypeScript / Edge Worker").forEach { target ->
                            FilterChip(
                                selected = stackTarget == target,
                                onClick = { stackTarget = target },
                                label = { Text(target.take(18)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = codePrompt,
                        onValueChange = { codePrompt = it },
                        label = { Text("Describe automation script, parser, or integration code") },
                        minLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("claude_code_input")
                    )

                    Button(
                        onClick = { viewModel.executeCodeWorkbench(codePrompt, stackTarget, preferClaudeApi) },
                        enabled = taskState !is TaskUiState.Running && codePrompt.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_code_button")
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (taskState is TaskUiState.Running) "Synthesizing Code..." else "Generate Automation Code")
                    }

                    if (taskState is TaskUiState.Error) {
                        Text((taskState as TaskUiState.Error).message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    if (codeOutput.isNotBlank()) {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF090D16))) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("GENERATED CODE", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        AssistChip(
                                            onClick = {
                                                viewModel.sendContentIntoWorkflowChain(
                                                    sourceLabel = "Claude Code ($stackTarget)",
                                                    contentBody = codeOutput
                                                )
                                                onJumpToTaskChain()
                                            },
                                            label = { Text("Pipe to Chain") }
                                        )
                                        IconButton(onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("code", codeOutput))
                                        }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy code", tint = ElectricCyan)
                                        }
                                    }
                                }
                                Text(codeOutput, style = MaterialTheme.typography.labelMedium, color = Color(0xFFE5ECFF))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SunoMusicPlayerPane(
    viewModel: StudioViewModel,
    onOpenAccountsSheet: () -> Unit = {},
    onJumpToTaskChain: () -> Unit = {}
) {
    val context = LocalContext.current
    val taskState by viewModel.sunoTaskState.collectAsStateWithLifecycle()
    val tracks by viewModel.sunoTracks.collectAsStateWithLifecycle()
    val currentTrackId by viewModel.sunoCurrentTrackId.collectAsStateWithLifecycle()
    val isPlaying by viewModel.sunoIsPlaying.collectAsStateWithLifecycle()
    val isShuffleEnabled by viewModel.sunoIsShuffleEnabled.collectAsStateWithLifecycle()
    val isBackgroundPlayEnabled by viewModel.sunoIsBackgroundPlayEnabled.collectAsStateWithLifecycle()
    val galleryVisuals by viewModel.sunoGalleryVisualUris.collectAsStateWithLifecycle()
    val playerError by viewModel.sunoPlayerError.collectAsStateWithLifecycle()
    val accountsState by AccountConnectionsManager.state.collectAsStateWithLifecycle()

    var moodPrompt by rememberSaveable {
        mutableStateOf("Warm midnight lofi chillhop beat for an off-screen creator tech commentary video, relaxed groove")
    }
    var moodPreset by rememberSaveable { mutableIntStateOf(0) }
    var batchSunoLinksInput by rememberSaveable { mutableStateOf("") }
    var customTrackTitle by rememberSaveable { mutableStateOf("") }
    var notifHint by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        SunoPlayerController.setBackgroundPlayEnabled(context, true)
        if (!granted) {
            notifHint = "Background audio enabled (media notification hidden while notification permission is off)."
        } else {
            notifHint = null
        }
    }

    val googlePhotosAndVideosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            SunoPlayerController.attachGalleryVisuals(uris.map { it.toString() })
            viewModel.savePickedFilesOrVideosToVault(
                context = context,
                uris = uris,
                isFromPhotoVideoPicker = true,
                extraNotes = "Selected from Google Photos / Videos for Suno visual backdrop & research.",
                tags = listOf("suno-visual", "google-photos")
            )
        }
    }

    val audioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            viewModel.addExternalSunoStreamTrack(
                title = customTrackTitle.ifBlank { "Imported Suno Audio" },
                streamUrlOrUri = uri.toString(),
                isLocalUri = true
            )
            customTrackTitle = ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Background Play, Shuffle Transport & Google Photos/Videos Backdrop Deck
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SUNO BACKGROUND JAM & SHUFFLE DECK", style = MaterialTheme.typography.labelMedium, color = SignalAmber)
                            Text(
                                text = if (accountsState.sunoConnected) {
                                    "${accountsState.sunoCreatorHandle} • ${accountsState.sunoTier} (${accountsState.sunoUsed}/${accountsState.sunoLimit} credits)"
                                } else {
                                    "Background Play + Shuffle Ready • ${tracks.size} track(s) in queue"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (accountsState.sunoConnected) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AssistChip(
                            onClick = onOpenAccountsSheet,
                            label = { Text(if (accountsState.sunoConnected) "Suno Quota" else "Link Suno") },
                            modifier = Modifier.testTag("suno_connect_account_chip")
                        )
                    }

                    if (galleryVisuals.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(galleryVisuals, key = { it }) { uriStr ->
                                AsyncImage(
                                    model = Uri.parse(uriStr),
                                    contentDescription = "Selected Google Photos or video visual",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(74.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }

                    // Transport Controls + Shuffle + Background Play Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { SunoPlayerController.skipPrevious(context) },
                                enabled = tracks.isNotEmpty(),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track")
                            }
                            Button(
                                onClick = { SunoPlayerController.togglePlayPause(context) },
                                enabled = tracks.isNotEmpty(),
                                modifier = Modifier.testTag("suno_master_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause Suno playback" else "Play Suno queue"
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPlaying) "Pause" else "Play")
                            }
                            IconButton(
                                onClick = { SunoPlayerController.skipNext(context) },
                                enabled = tracks.isNotEmpty(),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next track")
                            }
                        }

                        FilterChip(
                            selected = isShuffleEnabled,
                            onClick = { SunoPlayerController.toggleShuffle() },
                            label = { Text(if (isShuffleEnabled) "Shuffle ON" else "Shuffle OFF") },
                            leadingIcon = { Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("suno_shuffle_toggle")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Background Play (Foreground Media Service)", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "Keeps Suno shuffling while browsing other tabs or locking screen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isBackgroundPlayEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!hasPerm) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        SunoPlayerController.setBackgroundPlayEnabled(context, true)
                                    }
                                } else {
                                    SunoPlayerController.setBackgroundPlayEnabled(context, enabled)
                                }
                            },
                            modifier = Modifier.testTag("suno_background_play_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                googlePhotosAndVideosPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("suno_pick_photos_videos_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Google Photos / Videos")
                        }
                        OutlinedButton(
                            onClick = { SunoPlayerController.shufflePlayAll(context) },
                            enabled = tracks.isNotEmpty(),
                            modifier = Modifier.testTag("suno_shuffle_all_button")
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle Jam")
                        }
                    }

                    notifHint?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = SignalAmber)
                    }
                    playerError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // 2. Input Suno Links to Shuffle + AI Stem Composer
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("INPUT SUNO LINKS TO SHUFFLE OR COMPOSE NEW STEMS", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)

                    OutlinedTextField(
                        value = customTrackTitle,
                        onValueChange = { customTrackTitle = it },
                        label = { Text("Optional Playlist / Track Title Prefix") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = batchSunoLinksInput,
                        onValueChange = { batchSunoLinksInput = it },
                        label = { Text("Paste Suno Links (suno.com/song/..., suno.com/s/..., or MP3 URLs — 1 per line)") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("suno_links_batch_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.addBatchSunoLinks(
                                    context = context,
                                    batchLinksInput = batchSunoLinksInput,
                                    customTitlePrefix = customTrackTitle.trim(),
                                    autoShufflePlay = true
                                )
                                batchSunoLinksInput = ""
                                customTrackTitle = ""
                            },
                            enabled = batchSunoLinksInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("suno_add_and_shuffle_links_button")
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Queue & Shuffle")
                        }
                        OutlinedButton(
                            onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("suno_pick_audio_file_button")
                        ) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Audio File")
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Lo-Fi Chill", 1 to "Synthwave", 2 to "Porch Jam").forEach { (idx, name) ->
                            FilterChip(
                                selected = moodPreset == idx,
                                onClick = { moodPreset = idx },
                                label = { Text(name) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = moodPrompt,
                        onValueChange = { moodPrompt = it },
                        label = { Text("AI Soundtrack Mood & Porch Jam Vibe") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("suno_prompt_input")
                    )

                    FilledTonalButton(
                        onClick = { viewModel.composeAndSynthesizeSunoTrack(context, moodPrompt, moodPreset) },
                        enabled = taskState !is TaskUiState.Running && moodPrompt.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compose_suno_button")
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (taskState is TaskUiState.Running) "Composing Prompt & Audio Stem..." else "Compose Suno Prompt & Playable Stem")
                    }

                    if (taskState is TaskUiState.Error) {
                        Text((taskState as TaskUiState.Error).message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // 3. Active Suno Queue Cards
        items(tracks, key = { it.id }) { track ->
            val isCurrent = currentTrackId == track.id
            val trackPlaying = isCurrent && isPlaying
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleMedium)
                            Text("${track.bpm} BPM • ${track.styleTags}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalButton(
                                onClick = { SunoPlayerController.togglePlayPause(context, track.id) }
                            ) {
                                Icon(if (trackPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play or pause track")
                                Spacer(Modifier.width(4.dp))
                                Text(if (trackPlaying) "Playing" else "Play")
                            }
                            IconButton(
                                onClick = { SunoPlayerController.removeTrack(context, track.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove track from queue")
                            }
                        }
                    }
                    if (track.lyricsOrNotes.isNotBlank()) {
                        Text(track.lyricsOrNotes, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = {
                                viewModel.saveItemToResearchVault(
                                    title = track.title,
                                    sourceType = "SUNO_TRACK",
                                    urlOrUri = track.audioSourcePathOrUrl,
                                    notesOrTranscript = "${track.styleTags} (${track.bpm} BPM)\n${track.lyricsOrNotes}",
                                    tags = listOf("suno", "music")
                                )
                            },
                            label = { Text("Save to Vault") },
                            leadingIcon = { Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        AssistChip(
                            onClick = {
                                viewModel.sendContentIntoWorkflowChain(
                                    sourceLabel = "Suno Track (${track.title})",
                                    contentBody = "Track: ${track.title} (${track.bpm} BPM, ${track.styleTags})\nNotes: ${track.lyricsOrNotes}"
                                )
                                onJumpToTaskChain()
                            },
                            label = { Text("Pipe to Chain") },
                            leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }
    }
}

private fun shareMediaFile(context: Context, file: File, mimeType: String) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Generated Media"))
    } catch (_: Exception) {
    }
}
