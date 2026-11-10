package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.VideoStoryboardScene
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
fun MediaAndToolsScreen(viewModel: StudioViewModel) {
    var selectedToolTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().testTag("media_tools_screen")) {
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
        }

        when (selectedToolTab) {
            0 -> NanoBananaAndVideoPane(viewModel)
            1 -> GeminiNotebookPane(viewModel)
            2 -> ClaudeCodeWorkbenchPane(viewModel)
            3 -> SunoMusicPlayerPane(viewModel)
            4 -> SesameAgentsPane(viewModel)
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
        mutableStateOf("Turn our product launch post into a punchy 3-scene video clip: FlowStack lets solo creators stack AI workflows, summarize 2-hour streams in seconds, and record calm off-screen voiceovers.")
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
        // Section A: NanoBanana 2.1 Photo Generation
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
                            Text("Generate thumbnails, B-roll art, or remix photos", style = MaterialTheme.typography.titleMedium)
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
                        modifier = Modifier.fillMaxWidth().testTag("nanobanana_prompt_input")
                    )

                    Button(
                        onClick = { viewModel.generateNanoBananaPhoto(photoPrompt, pickedSeedBitmap) },
                        enabled = nanoState !is TaskUiState.Running && photoPrompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("generate_nanobanana_button")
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

        // Section B: Text-to-Video & Animate Image-to-Video with Gemini Omni Flash + MP4 Encoder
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
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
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
                        modifier = Modifier.fillMaxWidth().testTag("video_script_input")
                    )

                    Button(
                        onClick = { viewModel.generateShortVideoClip(context, videoScriptPrompt, pickedSeedBitmap) },
                        enabled = videoState !is TaskUiState.Running && videoScriptPrompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_video_clip_button")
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
private fun GeminiNotebookPane(viewModel: StudioViewModel) {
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
                    Button(
                        onClick = { viewModel.synthesizeAndSaveNotebook(activeId, nbTitle, nbSources) },
                        enabled = taskState !is TaskUiState.Running && nbSources.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("synthesize_notebook_button")
                    ) {
                        Text(if (taskState is TaskUiState.Running) "Synthesizing Study Guide & Audio Overview..." else "Generate Study Guide & Audio Overview")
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
                        if (entry.audioOverviewScript.isNotBlank()) {
                            FilledTonalButton(
                                onClick = {
                                    tts?.speak(entry.audioOverviewScript, TextToSpeech.QUEUE_FLUSH, null, "nb_audio")
                                }
                            ) {
                                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Listen to Audio Overview")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClaudeCodeWorkbenchPane(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val taskState by viewModel.codeTaskState.collectAsStateWithLifecycle()
    val codeOutput by viewModel.codeOutput.collectAsStateWithLifecycle()
    val anthropicReady = remember { viewModel.isAnthropicKeyConfigured() }

    var preferClaudeApi by rememberSaveable { mutableStateOf(anthropicReady) }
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
                    Text("CLAUDE CODE & WORKFLOW AUTOMATION ARCHITECT", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    if (!anthropicReady) {
                        Text(
                            text = "Tip: Configure ANTHROPIC_API_KEY in the AI Studio Secrets panel to call Anthropic Claude Sonnet directly, or run immediately using Gemini Code Architect.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalAmber
                        )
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
                            onCheckedChange = { if (anthropicReady) preferClaudeApi = it }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Kotlin / Compose", "Python / Webhook Automation", "TypeScript / Edge Worker").forEach { target ->
                            FilterChip(
                                selected = stackTarget == target,
                                onClick = { stackTarget = target },
                                label = { Text(target.take(14)) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = codePrompt,
                        onValueChange = { codePrompt = it },
                        label = { Text("Describe automation script, parser, or integration code") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("claude_code_input")
                    )

                    Button(
                        onClick = { viewModel.executeCodeWorkbench(codePrompt, stackTarget, preferClaudeApi) },
                        enabled = taskState !is TaskUiState.Running && codePrompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("generate_code_button")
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
                                    IconButton(onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("code", codeOutput))
                                    }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy code", tint = ElectricCyan)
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

@Composable
private fun SunoMusicPlayerPane(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val taskState by viewModel.sunoTaskState.collectAsStateWithLifecycle()
    val tracks by viewModel.sunoTracks.collectAsStateWithLifecycle()

    var moodPrompt by rememberSaveable {
        mutableStateOf("Warm midnight lofi chillhop beat for an off-screen creator tech commentary video, relaxed groove")
    }
    var moodPreset by rememberSaveable { mutableIntStateOf(0) }
    var streamUrlInput by rememberSaveable { mutableStateOf("") }
    var customTrackTitle by rememberSaveable { mutableStateOf("") }

    var playingTrackId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
        }
    }

    val audioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addExternalSunoStreamTrack("Imported Suno Audio", uri.toString(), isLocalUri = true)
        }
    }

    fun togglePlayTrack(id: String, pathOrUrl: String, isLocal: Boolean) {
        if (playingTrackId == id) {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
            mediaPlayer = null
            playingTrackId = null
            return
        }
        try {
            mediaPlayer?.release()
            val mp = MediaPlayer().apply {
                if (isLocal && pathOrUrl.startsWith("content://")) {
                    setDataSource(context, Uri.parse(pathOrUrl))
                } else {
                    setDataSource(pathOrUrl)
                }
                isLooping = true
                setOnPreparedListener { start() }
                prepareAsync()
            }
            mediaPlayer = mp
            playingTrackId = id
        } catch (_: Exception) {
            playingTrackId = null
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
                    Text("SUNO MUSIC PLAYER & CREATOR STEM COMPOSER", style = MaterialTheme.typography.labelMedium, color = SignalAmber)
                    Text(
                        "Compose Suno prompts + playable studio backing stems, or import your Suno audio URLs / MP3s for voiceover scoring.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Lo-Fi Chill", 1 to "Synthwave", 2 to "Creator Pop").forEach { (idx, name) ->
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
                        label = { Text("Soundtrack Mood & Video Vibe") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("suno_prompt_input")
                    )

                    Button(
                        onClick = { viewModel.composeAndSynthesizeSunoTrack(context, moodPrompt, moodPreset) },
                        enabled = taskState !is TaskUiState.Running && moodPrompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("compose_suno_button")
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (taskState is TaskUiState.Running) "Composing Prompt & Audio Stem..." else "Compose Suno Prompt & Playable Stem")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customTrackTitle,
                            onValueChange = { customTrackTitle = it },
                            label = { Text("Track Title") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                        OutlinedTextField(
                            value = streamUrlInput,
                            onValueChange = { streamUrlInput = it },
                            label = { Text("Suno MP3 / Stream URL") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                if (streamUrlInput.isNotBlank()) {
                                    viewModel.addExternalSunoStreamTrack(customTrackTitle, streamUrlInput.trim(), isLocalUri = false)
                                    streamUrlInput = ""
                                    customTrackTitle = ""
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Add Stream URL")
                        }
                        OutlinedButton(
                            onClick = { audioFilePicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Audio File")
                        }
                    }
                }
            }
        }

        items(tracks, key = { it.id }) { track ->
            val isPlaying = playingTrackId == track.id
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isPlaying) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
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
                        FilledTonalButton(
                            onClick = { togglePlayTrack(track.id, track.audioSourcePathOrUrl, track.isLocalFile) }
                        ) {
                            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play or pause")
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPlaying) "Playing" else "Play")
                        }
                    }
                    if (track.lyricsOrNotes.isNotBlank()) {
                        Text(track.lyricsOrNotes, style = MaterialTheme.typography.bodySmall)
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
