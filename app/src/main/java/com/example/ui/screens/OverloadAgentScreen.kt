package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import com.example.R
import com.example.data.accounts.AccountConnectionsManager
import com.example.media.VideoFrameExtractor
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverloadAgentScreen(
    viewModel: StudioViewModel,
    onNavigateToCommunity: () -> Unit,
    onOpenAccountsSheet: () -> Unit = {},
    onOpenResearchVault: () -> Unit = {},
    onJumpToTaskChain: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val overloadState by viewModel.overloadState.collectAsStateWithLifecycle()
    val analysisResult by viewModel.latestOverloadResult.collectAsStateWithLifecycle()
    val youtubeVideos by viewModel.youtubeVideos.collectAsStateWithLifecycle()
    val accountsState by AccountConnectionsManager.state.collectAsStateWithLifecycle()

    var sourceTitle by rememberSaveable { mutableStateOf("AI Creator Workflows & Post-Live-Stream Era") }
    var durationLabel by rememberSaveable { mutableStateOf("54m 20s") }
    var videoUrlInput by rememberSaveable { mutableStateOf("") }
    var pickedVideoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var vaultStatusHint by remember { mutableStateOf<String?>(null) }
    var videoTranscriptOrNotes by rememberSaveable {
        mutableStateOf(
            """
            [00:00] Why creators face severe burnout trying to watch hours of industry videos while live-streaming daily.
            [14:30] Stacking modular AI agents: separating raw video ingestion, theme extraction, and emerging trend radar.
            [29:15] Off-screen studio recordings + polished voiceovers outperform unscripted live streams by 3.2x in audience retention and eliminate live-camera anxiety.
            [42:10] Turning passive viewers into active community contributors through digest-linked Q&A, discussion forums, and instant topic polls.
            """.trimIndent()
        )
    }
    var extractedKeyframes by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var editedVoiceover by rememberSaveable { mutableStateOf("") }
    var publishPublicly by rememberSaveable { mutableStateOf(true) }
    var seedPoll by rememberSaveable { mutableStateOf(true) }

    // Off-Screen TTS & Mic Recording State
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var speechRate by rememberSaveable { mutableFloatStateOf(1.0f) }

    var isRecordingAudio by remember { mutableStateOf(false) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedVoiceFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var micPermissionMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(analysisResult) {
        analysisResult?.let {
            editedVoiceover = it.voiceoverScript
        }
    }

    DisposableEffect(context) {
        var engineRef: TextToSpeech? = null
        engineRef = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engineRef?.language = Locale.US
                ttsReady = true
            }
        }
        ttsEngine = engineRef
        onDispose {
            try {
                engineRef?.stop()
                engineRef?.shutdown()
            } catch (_: Exception) {
            }
            try {
                activeRecorder?.release()
            } catch (_: Exception) {
            }
            try {
                activePlayer?.release()
            } catch (_: Exception) {
            }
        }
    }

    // Zero-permission Android Photo Picker for Google Photos & long videos
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedVideoUriString = uri.toString()
            scope.launch {
                val payload = VideoFrameExtractor.extractVideoKeyframes(context, uri)
                durationLabel = "${payload.durationLabel} (${payload.resolutionLabel})"
                extractedKeyframes = payload.keyframes
            }
        }
    }

    fun startOffScreenRecording() {
        try {
            val outDir = File(context.cacheDir, "media").apply { mkdirs() }
            val outFile = File(outDir, "offscreen_voiceover_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            activeRecorder = recorder
            recordedVoiceFilePath = outFile.absolutePath
            isRecordingAudio = true
            micPermissionMessage = null
        } catch (e: Exception) {
            micPermissionMessage = "Microphone recording unavailable on this device: ${e.localizedMessage}"
            isRecordingAudio = false
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startOffScreenRecording()
        } else {
            micPermissionMessage = "Microphone permission declined. You can still use AI Studio TTS Voiceover below!"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("overload_agent_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Banner Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_overload_agent_banner_1794348399533),
                    contentDescription = "AI Content Overload Agent Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "CONTENT OVERLOAD AI AGENT",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = "Watch Long Videos • Extract Trends • Record Off-Screen",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Video Input Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("1. YOUTUBE ACCOUNT, GOOGLE PHOTOS/VIDEOS & TRANSCRIPT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (accountsState.youtubeLinked) {
                                    "YouTube Linked: ${accountsState.youtubeChannelTitle} • ${accountsState.youtubeUsed}/${accountsState.youtubeLimit} API units"
                                } else {
                                    "Link YouTube to choose videos from your account, or pick from Google Photos"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (accountsState.youtubeLinked) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                onClick = onOpenAccountsSheet,
                                label = { Text(if (accountsState.youtubeLinked) "YouTube (${youtubeVideos.size})" else "Link YouTube") },
                                modifier = Modifier.testTag("overload_link_youtube_button")
                            )
                            FilledTonalButton(
                                onClick = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                modifier = Modifier.testTag("pick_video_button")
                            ) {
                                Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Videos")
                            }
                        }
                    }

                    if (youtubeVideos.isNotEmpty()) {
                        Text(
                            text = "CHOOSE VIDEO FROM LINKED YOUTUBE ACCOUNT",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(youtubeVideos, key = { it.videoId }) { yt ->
                                AssistChip(
                                    onClick = {
                                        sourceTitle = yt.title
                                        videoUrlInput = yt.watchUrl
                                        videoTranscriptOrNotes = buildString {
                                            append("YouTube Video: ${yt.title} (${yt.channelTitle})\n")
                                            append("URL: ${yt.watchUrl}\n")
                                            if (yt.description.isNotBlank()) append("\nDescription / Chapters:\n${yt.description}")
                                        }
                                    },
                                    label = { Text(yt.title.take(30)) },
                                    leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = videoUrlInput,
                            onValueChange = { videoUrlInput = it },
                            label = { Text("YouTube or Video Link (optional)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("overload_video_url_input")
                        )
                        OutlinedButton(
                            onClick = {
                                if (videoUrlInput.isNotBlank()) {
                                    scope.launch {
                                        val resolved = AccountConnectionsManager.fetchYouTubeVideoByUrl(videoUrlInput.trim()).getOrNull()
                                        if (resolved != null) {
                                            sourceTitle = resolved.title
                                            videoTranscriptOrNotes = "YouTube Video: ${resolved.title} by ${resolved.channelTitle}\nURL: ${resolved.watchUrl}\n\n${videoTranscriptOrNotes}"
                                            vaultStatusHint = "Loaded metadata for '${resolved.title}'."
                                        } else {
                                            vaultStatusHint = "Attached video URL: ${videoUrlInput.trim()}"
                                        }
                                    }
                                }
                            },
                            enabled = videoUrlInput.isNotBlank()
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Load")
                        }
                    }

                    if (extractedKeyframes.isNotEmpty()) {
                        Text(
                            text = "Extracted ${extractedKeyframes.size} timeline keyframes • $durationLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintSuccess
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(extractedKeyframes) { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Extracted video keyframe",
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(68.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = sourceTitle,
                            onValueChange = { sourceTitle = it },
                            label = { Text("Video / Stream Title") },
                            singleLine = true,
                            modifier = Modifier.weight(1.6f).testTag("video_title_input")
                        )
                        OutlinedTextField(
                            value = durationLabel,
                            onValueChange = { durationLabel = it },
                            label = { Text("Duration") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = videoTranscriptOrNotes,
                        onValueChange = { videoTranscriptOrNotes = it },
                        label = { Text("Long Video Chapters, Transcript, or Raw Notes") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_transcript_input")
                    )

                    Button(
                        onClick = {
                            viewModel.runVideoOverloadAgent(
                                sourceTitle = sourceTitle,
                                durationLabel = durationLabel,
                                transcriptOrNotes = videoTranscriptOrNotes,
                                keyframes = extractedKeyframes
                            )
                        },
                        enabled = overloadState !is TaskUiState.Running && videoTranscriptOrNotes.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("analyze_video_button")
                    ) {
                        if (overloadState is TaskUiState.Running) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text("Analyzing Video & Detecting Trends...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Run Overload Agent (Summary + Trends + Voiceover)")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val targetUrl = videoUrlInput.trim().ifBlank { pickedVideoUriString.orEmpty() }
                                if (videoUrlInput.isNotBlank()) {
                                    viewModel.saveYouTubeUrlToVault(
                                        rawUrl = videoUrlInput.trim(),
                                        customNotes = videoTranscriptOrNotes
                                    )
                                } else {
                                    viewModel.saveItemToResearchVault(
                                        title = sourceTitle.ifBlank { "Overload Video Notes" },
                                        sourceType = if (pickedVideoUriString != null) "GOOGLE_PHOTO_VIDEO" else "VIDEO_LINK",
                                        urlOrUri = targetUrl.ifBlank { "overload://notes" },
                                        notesOrTranscript = videoTranscriptOrNotes,
                                        tags = listOf("overload", "video-research")
                                    )
                                }
                                vaultStatusHint = "Saved '$sourceTitle' into Research Vault for character compilation!"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("overload_save_to_vault_button")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save to Vault")
                        }

                        FilledTonalButton(
                            onClick = onOpenResearchVault,
                            modifier = Modifier.testTag("overload_open_vault_button")
                        ) {
                            Icon(Icons.Default.Bookmarks, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Vault")
                        }
                    }

                    vaultStatusHint?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MintSuccess)
                    }

                    if (overloadState is TaskUiState.Error) {
                        Text(
                            text = (overloadState as TaskUiState.Error).message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Extracted Insights, Themes, and Emerging Trends Radar
        analysisResult?.let { result ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("2. EXECUTIVE SUMMARY", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        Text(result.executiveSummary, style = MaterialTheme.typography.bodyLarge)

                        Text("CRUCIAL THEMES", style = MaterialTheme.typography.labelMedium, color = SignalAmber)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            result.themes.forEach { theme ->
                                AssistChip(onClick = {}, label = { Text(theme) })
                            }
                        }

                        Text("KEY TALKING POINTS", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        result.talkingPoints.forEach { pt ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(18.dp))
                                Text(pt, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        // Emerging Trends Radar
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = SignalAmber)
                                        Spacer(Modifier.width(6.dp))
                                        Text("EMERGING TRENDS RADAR", style = MaterialTheme.typography.labelMedium, color = SignalAmber)
                                    }
                                    Text(
                                        text = "Momentum ${result.trendMomentumScore}/100",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MintSuccess
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { result.trendMomentumScore / 100f },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                    color = SignalAmber
                                )
                                result.emergingTrends.forEach { trend ->
                                    Text("• $trend", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    viewModel.sendContentIntoWorkflowChain(
                                        sourceLabel = "Video Overload Digest ($sourceTitle)",
                                        contentBody = "${result.executiveSummary}\nEmerging Trends: ${result.emergingTrends.joinToString()}\nTalking Points:\n${result.talkingPoints.joinToString("\n- ")}"
                                    )
                                    onJumpToTaskChain()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("overload_pipe_to_chain_button")
                            ) {
                                Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pipe Digest to Task Chain")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.saveItemToResearchVault(
                                        title = "Digest: $sourceTitle",
                                        sourceType = "VIDEO_LINK",
                                        urlOrUri = videoUrlInput.ifBlank { "overload://digest" },
                                        notesOrTranscript = "${result.executiveSummary}\nTrends: ${result.emergingTrends.joinToString()}\nVoiceover:\n${result.voiceoverScript}",
                                        tags = listOf("digest", "trends")
                                    )
                                    vaultStatusHint = "Saved analyzed digest into Research Vault!"
                                }
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Vault")
                            }
                        }
                    }
                }
            }

            // Off-Screen Voiceover Studio (Bypass Live-Streaming Anxiety)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ElectricCyan)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("3. OFF-SCREEN VOICEOVER STUDIO", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                Text(
                                    "Bypass live-streaming anxiety with polished scripts, TTS narration, or calm off-camera audio takes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = editedVoiceover,
                            onValueChange = { editedVoiceover = it },
                            label = { Text("Polished Off-Screen Voiceover Script") },
                            minLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("TTS Pacing: ${"%.2f".format(speechRate)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = speechRate,
                            onValueChange = { speechRate = it },
                            valueRange = 0.75f..1.35f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    ttsEngine?.setSpeechRate(speechRate)
                                    ttsEngine?.speak(editedVoiceover, TextToSpeech.QUEUE_FLUSH, null, "vo_preview")
                                },
                                enabled = ttsReady && editedVoiceover.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play AI Voice")
                            }

                            OutlinedButton(
                                onClick = {
                                    if (isRecordingAudio) {
                                        try {
                                            activeRecorder?.stop()
                                            activeRecorder?.release()
                                        } catch (_: Exception) {
                                        }
                                        activeRecorder = null
                                        isRecordingAudio = false
                                    } else {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            startOffScreenRecording()
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isRecordingAudio) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = if (isRecordingAudio) MaterialTheme.colorScheme.error else ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isRecordingAudio) "Stop Mic" else "Record Off-Cam")
                            }
                        }

                        if (recordedVoiceFilePath != null && !isRecordingAudio) {
                            OutlinedButton(
                                onClick = {
                                    try {
                                        activePlayer?.release()
                                        val mp = MediaPlayer().apply {
                                            setDataSource(recordedVoiceFilePath)
                                            prepare()
                                            start()
                                        }
                                        activePlayer = mp
                                    } catch (_: Exception) {
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Play Recorded Off-Screen Voice Take")
                            }
                        }

                        micPermissionMessage?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = SignalAmber)
                        }

                        // Publish to Community Hub
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = publishPublicly, onCheckedChange = { publishPublicly = it })
                            Text("Share summary to Community Hub (enables Q&A, Forum & Polls)", style = MaterialTheme.typography.bodySmall)
                        }
                        if (publishPublicly) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = seedPoll, onCheckedChange = { seedPoll = it })
                                Text("Auto-create AI-suggested Audience Poll: \"${result.suggestedPollQuestion}\"", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.publishOverloadDigest(
                                    sourceTitle = sourceTitle,
                                    durationLabel = durationLabel,
                                    editedVoiceover = editedVoiceover,
                                    publishToCommunity = publishPublicly,
                                    seedSuggestedPoll = seedPoll,
                                    onPublished = {
                                        if (publishPublicly) onNavigateToCommunity()
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("publish_digest_button")
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (publishPublicly) "Publish Digest & Open Community Hub" else "Save Private Digest")
                        }
                    }
                }
            }
        }
    }
}
