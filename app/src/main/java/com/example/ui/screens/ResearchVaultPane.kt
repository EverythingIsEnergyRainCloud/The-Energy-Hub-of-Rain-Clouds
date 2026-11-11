package com.example.ui.screens

import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ResearchItem
import com.example.ui.characters.CharacterAvatarMedallion
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResearchVaultPane(
    viewModel: StudioViewModel,
    onOpenAccountsSheet: () -> Unit = {}
) {
    val context = LocalContext.current
    val researchState by viewModel.researchItems.collectAsStateWithLifecycle()
    val taskState by viewModel.researchTaskState.collectAsStateWithLifecycle()
    val compilation by viewModel.latestCrewCompilation.collectAsStateWithLifecycle()
    val youtubeVideos by viewModel.youtubeVideos.collectAsStateWithLifecycle()

    var linkInput by rememberSaveable { mutableStateOf("") }
    var customTitleInput by rememberSaveable { mutableStateOf("") }
    var notesInput by rememberSaveable { mutableStateOf("") }
    var tagsInput by rememberSaveable { mutableStateOf("video, research") }

    var selectedVaultIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCrewIds by remember {
        mutableStateOf(setOf("rain_cloud", "zeus", "charz_learner", "maeve_herbalist"))
    }
    var compilationTitle by rememberSaveable { mutableStateOf("Hot Springs Crew Research Compilation") }
    var compilationAngle by rememberSaveable { mutableStateOf("") }

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
            }
        }
        ttsEngine = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    // Zero-permission Photo & Video Picker (Google Photos & Device Gallery)
    val photoVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(6)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val tagList = tagsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
            viewModel.savePickedFilesOrVideosToVault(
                context = context,
                uris = uris,
                isFromPhotoVideoPicker = true,
                extraNotes = notesInput,
                tags = tagList
            )
            notesInput = ""
        }
    }

    // System Document Picker for Transcripts, Markdown, Notes, PDFs, Audio, or Video Files
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val tagList = tagsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
            viewModel.savePickedFilesOrVideosToVault(
                context = context,
                uris = uris,
                isFromPhotoVideoPicker = false,
                extraNotes = notesInput,
                tags = tagList
            )
            notesInput = ""
        }
    }

    val vaultItems: List<ResearchItem> = (researchState as? DataState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("research_vault_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Save Video Links, YouTube Videos, Google Photos/Videos & Local Files Card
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
                            Text(
                                text = "RESEARCH VAULT • SAVE VIDEO LINKS & FILES",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                            Text(
                                text = "Stash YouTube links, videos & files for the crew to compile",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenAccountsSheet,
                            modifier = Modifier.testTag("vault_link_youtube_button")
                        ) {
                            Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("YouTube")
                        }
                    }

                    // Linked YouTube Quick-Import Strip
                    if (youtubeVideos.isNotEmpty()) {
                        Text(
                            text = "FROM YOUR LINKED YOUTUBE ACCOUNT (TAP TO SAVE)",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalAmber
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(youtubeVideos, key = { it.videoId }) { yt ->
                                AssistChip(
                                    onClick = {
                                        viewModel.saveItemToResearchVault(
                                            title = yt.title,
                                            sourceType = "YOUTUBE_VIDEO",
                                            urlOrUri = yt.watchUrl,
                                            notesOrTranscript = "Channel: ${yt.channelTitle}\n${yt.description}",
                                            tags = listOf("youtube", "video")
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(yt.title.take(30)) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = linkInput,
                        onValueChange = { linkInput = it },
                        label = { Text("Video Link, YouTube URL, or Web Resource URL") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_link_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customTitleInput,
                            onValueChange = { customTitleInput = it },
                            label = { Text("Title (Optional for YouTube)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("vault_title_input")
                        )
                        OutlinedTextField(
                            value = tagsInput,
                            onValueChange = { tagsInput = it },
                            label = { Text("Tags (comma)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }

                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text("Key Timestamps, Transcript Excerpts, or Notes for Characters") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_notes_input")
                    )

                    Button(
                        onClick = {
                            val tagList = tagsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            if (linkInput.isNotBlank() && customTitleInput.isBlank() &&
                                (linkInput.contains("youtube.com", ignoreCase = true) || linkInput.contains("youtu.be", ignoreCase = true))
                            ) {
                                viewModel.saveYouTubeUrlToVault(
                                    rawUrl = linkInput,
                                    customNotes = notesInput,
                                    tags = tagList
                                )
                            } else {
                                val detectedType = when {
                                    linkInput.contains("youtube.com", true) || linkInput.contains("youtu.be", true) -> "YOUTUBE_VIDEO"
                                    linkInput.contains("suno.", true) -> "SUNO_TRACK"
                                    linkInput.isNotBlank() -> "VIDEO_LINK"
                                    else -> "FILE_OR_NOTE"
                                }
                                viewModel.saveItemToResearchVault(
                                    title = customTitleInput.ifBlank { linkInput.take(64).ifBlank { "Research Note" } },
                                    sourceType = detectedType,
                                    urlOrUri = linkInput.ifBlank { "note://studio" },
                                    notesOrTranscript = notesInput,
                                    tags = tagList
                                )
                            }
                            linkInput = ""
                            customTitleInput = ""
                            notesInput = ""
                        },
                        enabled = taskState !is TaskUiState.Running && (linkInput.isNotBlank() || notesInput.isNotBlank() || customTitleInput.isNotBlank()),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_research_link_button")
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Video Link / Note to Research Vault")
                    }

                    // Pick Videos / Google Photos & Local Research Files Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                photoVideoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_google_photos_video_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Photos / Videos")
                        }

                        OutlinedButton(
                            onClick = {
                                documentPickerLauncher.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_research_files_button")
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Files / Docs")
                        }
                    }

                    if (taskState is TaskUiState.Running) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text((taskState as TaskUiState.Running).stepMessage, style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                        }
                    } else if (taskState is TaskUiState.Error) {
                        Text((taskState as TaskUiState.Error).message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    } else if (taskState is TaskUiState.Success) {
                        Text((taskState as TaskUiState.Success).summary, style = MaterialTheme.typography.bodySmall, color = MintSuccess)
                    }
                }
            }
        }

        // 2. Crew Research Compilation Card (Characters Compile Saved Video Links & Files!)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "CREW RESEARCH COMPILATION • CHARACTERS SYNTHESIZE SAVED SOURCES",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalAmber
                    )
                    Text(
                        text = "Pick which characters compile your saved video links & files (${if (selectedVaultIds.isEmpty()) "All ${vaultItems.size.coerceAtMost(6)} recent" else "${selectedVaultIds.size} selected"} sources):",
                        style = MaterialTheme.typography.bodySmall
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HotSpringsTownCast.allCharacters.forEach { profile ->
                            val chosen = profile.id in selectedCrewIds
                            FilterChip(
                                selected = chosen,
                                onClick = {
                                    selectedCrewIds = if (chosen && selectedCrewIds.size > 1) {
                                        selectedCrewIds - profile.id
                                    } else {
                                        selectedCrewIds + profile.id
                                    }
                                },
                                leadingIcon = {
                                    CharacterAvatarMedallion(
                                        profile = profile,
                                        size = 20.dp,
                                        mood = CharacterMood.CURIOUS,
                                        isHighlighted = chosen
                                    )
                                },
                                label = { Text(profile.displayName) },
                                modifier = Modifier.testTag("compile_crew_chip_${profile.id}")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = compilationTitle,
                            onValueChange = { compilationTitle = it },
                            label = { Text("Compilation Brief Title") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = compilationAngle,
                            onValueChange = { compilationAngle = it },
                            label = { Text("Focus Angle (Optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = {
                            viewModel.compileResearchWithCharacters(
                                context = context,
                                compilationTitle = compilationTitle,
                                selectedItemIds = selectedVaultIds,
                                participatingCharacterIds = selectedCrewIds.toList(),
                                customAngle = compilationAngle
                            )
                        },
                        enabled = taskState !is TaskUiState.Running && vaultItems.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("compile_research_vault_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (vaultItems.isEmpty()) "Save Video Links or Files Above First"
                            else "Compile Saved Video Links & Files with Crew"
                        )
                    }

                    // Display Compiled Research Result + Character Banter!
                    compilation?.let { res ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${res.title} (${res.sourceCount} Sources)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ElectricCyan,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilledTonalButton(
                                        onClick = { viewModel.saveCrewCompilationToNotebook() },
                                        modifier = Modifier.testTag("save_compilation_to_notebook_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("To Notebook")
                                    }
                                }

                                Text(res.executiveSynthesis, style = MaterialTheme.typography.bodyMedium)

                                if (res.crossSourceConnections.isNotEmpty()) {
                                    Text("CROSS-VIDEO & FILE CONNECTIONS", style = MaterialTheme.typography.labelSmall, color = SignalAmber)
                                    res.crossSourceConnections.forEach { pt ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(16.dp))
                                            Text(pt, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }

                                if (res.actionableNextSteps.isNotEmpty()) {
                                    Text("NEXT PRODUCTION STEPS", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                    res.actionableNextSteps.forEach { step ->
                                        Text("• $step", style = MaterialTheme.typography.bodySmall)
                                    }
                                }

                                if (res.crewDialogue.isNotEmpty()) {
                                    Text("CREW COMPILATION ROUNDTABLE", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                                    res.crewDialogue.forEach { turn ->
                                        val prof = HotSpringsTownCast.findProfile(turn.characterId.ifBlank { turn.speaker })
                                        val accent = Color(prof.primaryAccentArgb)
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                CharacterAvatarMedallion(profile = prof, size = 34.dp)
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text("${prof.displayName} • ${prof.shortBadge}", style = MaterialTheme.typography.labelMedium, color = accent)
                                                    if (turn.gestureCue.isNotBlank()) {
                                                        Text("*${turn.gestureCue}*", style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic)
                                                    }
                                                    Text(turn.text, style = MaterialTheme.typography.bodySmall)
                                                }
                                                IconButton(
                                                    onClick = {
                                                        ttsEngine?.setPitch(prof.ttsPitch)
                                                        ttsEngine?.setSpeechRate(prof.ttsRate)
                                                        ttsEngine?.speak(turn.text, TextToSpeech.QUEUE_FLUSH, null, turn.id)
                                                    },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak ${prof.displayName} research note", tint = accent)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Saved Video Links & Files List Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SAVED VIDEO LINKS & RESEARCH FILES (${vaultItems.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                if (vaultItems.isNotEmpty()) {
                    AssistChip(
                        onClick = {
                            selectedVaultIds = if (selectedVaultIds.size == vaultItems.size) {
                                emptySet()
                            } else {
                                vaultItems.map { it.id }.toSet()
                            }
                        },
                        label = {
                            Text(if (selectedVaultIds.size == vaultItems.size) "Clear Selection" else "Select All (${vaultItems.size})")
                        }
                    )
                }
            }
        }

        items(vaultItems, key = { it.id }) { item ->
            val checked = item.id in selectedVaultIds
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (checked) 1.6.dp else 0.8.dp,
                        color = if (checked) ElectricCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .testTag("vault_item_${item.id}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            selectedVaultIds = if (isChecked) selectedVaultIds + item.id else selectedVaultIds - item.id
                        }
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${item.sourceType} • ${item.urlOrUri.take(72)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalAmber
                        )
                        if (item.notesOrTranscript.isNotBlank()) {
                            Text(
                                text = item.notesOrTranscript.take(240),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.tags.isNotEmpty()) {
                            Text(
                                text = item.tags.joinToString(" • ") { "#$it" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MintSuccess
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.deleteResearchVaultItem(item.id) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete saved research item")
                    }
                }
            }
        }
    }
}
