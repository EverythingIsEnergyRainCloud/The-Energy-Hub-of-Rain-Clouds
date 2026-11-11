package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.model.CharacterTaskType
import com.example.media.VideoFrameExtractor
import com.example.ui.characters.CharacterAvatarMedallion
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.VirtualCharacterProfile
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterTaskBoardCard(
    viewModel: StudioViewModel,
    onSpeakCharacterText: (VirtualCharacterProfile, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val assignments by viewModel.characterAssignments.collectAsStateWithLifecycle()
    val researchState by viewModel.researchItems.collectAsStateWithLifecycle()
    val youtubeVideos by viewModel.youtubeVideos.collectAsStateWithLifecycle()
    val vaultItems = (researchState as? DataState.Success)?.data.orEmpty()

    var selectedCharId by rememberSaveable { mutableStateOf(HotSpringsTownCast.charz.id) }
    val activeProfile = HotSpringsTownCast.findProfile(selectedCharId)
    val existingAssignment = assignments[activeProfile.id]

    var selectedTaskType by remember(activeProfile.id) {
        mutableStateOf(
            existingAssignment?.taskType ?: when (activeProfile.id) {
                "charz_learner" -> CharacterTaskType.MECHANICS_AND_FREEDOM_CHECK
                "dj_shortleaf" -> CharacterTaskType.JAM_SESSION_CURATOR
                "zeus" -> CharacterTaskType.SCOUT_TRENDS_AND_HOOKS
                "silas_tinkerer" -> CharacterTaskType.WORKFLOW_CODE_TINKER
                else -> CharacterTaskType.ANALYZE_VIDEO
            }
        )
    }
    var contentTitle by remember(activeProfile.id) {
        mutableStateOf(existingAssignment?.contentTitle ?: "Assigned Creator Video")
    }
    var contentUrl by remember(activeProfile.id) {
        mutableStateOf(existingAssignment?.contentUrlOrUri ?: "")
    }
    var contentSourceType by remember(activeProfile.id) {
        mutableStateOf(existingAssignment?.contentSourceType ?: "YOUTUBE_VIDEO")
    }
    var contentNotes by remember(activeProfile.id) {
        mutableStateOf(existingAssignment?.contentNotes ?: "")
    }
    var attachedVaultIds by remember(activeProfile.id) {
        mutableStateOf(existingAssignment?.attachedVaultItemIds?.toSet() ?: emptySet())
    }
    var extractedVideoFrames by remember(activeProfile.id) {
        mutableStateOf<List<Bitmap>>(emptyList())
    }

    LaunchedEffect(existingAssignment?.id) {
        existingAssignment?.let {
            selectedTaskType = it.taskType
            contentTitle = it.contentTitle
            contentUrl = it.contentUrlOrUri
            contentSourceType = it.contentSourceType
            contentNotes = it.contentNotes
            attachedVaultIds = it.attachedVaultItemIds.toSet()
        }
    }

    val charVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val info = VideoFrameExtractor.inspectPickedDocumentOrMediaUri(context, uri)
                val frames = try {
                    VideoFrameExtractor.extractVideoKeyframes(context, uri).keyframes
                } catch (_: Exception) {
                    emptyList()
                }
                extractedVideoFrames = frames
                contentTitle = info.displayName
                contentUrl = uri.toString()
                contentSourceType = "GOOGLE_PHOTO_VIDEO"
                contentNotes = info.extractedTextOrSummary
            }
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("character_task_board_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CHARACTER TASK & VIDEO ASSIGNMENT BOARD",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalAmber
                    )
                    Text(
                        text = "Give each character their own task, video, or saved Research Vault files",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                FilledTonalButton(
                    onClick = { viewModel.runAllCharacterAssignments(context) },
                    modifier = Modifier.testTag("run_all_character_tasks_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run All (${assignments.size})")
                }
            }

            // 1. Character Selector Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HotSpringsTownCast.allCharacters, key = { it.id }) { prof ->
                    val hasTask = assignments.containsKey(prof.id)
                    val isSelected = prof.id == activeProfile.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCharId = prof.id },
                        leadingIcon = {
                            CharacterAvatarMedallion(
                                profile = prof,
                                size = 22.dp,
                                mood = CharacterMood.CURIOUS,
                                isHighlighted = isSelected
                            )
                        },
                        label = {
                            Text(if (hasTask) "${prof.displayName} ✓" else prof.displayName)
                        },
                        modifier = Modifier.testTag("task_char_chip_${prof.id}")
                    )
                }
            }

            Text(
                text = "Assigning ${activeProfile.displayName} (${activeProfile.hometownRole})",
                style = MaterialTheme.typography.labelMedium,
                color = Color(activeProfile.primaryAccentArgb)
            )

            // 2. Task Type Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CharacterTaskType.entries.forEach { task ->
                    FilterChip(
                        selected = selectedTaskType == task,
                        onClick = { selectedTaskType = task },
                        label = { Text(task.shortBadge) }
                    )
                }
            }

            // 3. Quick Video / Saved Research Vault Picker for This Character
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        charVideoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("assign_pick_video_button")
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Google/Device Video")
                }

                if (contentUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveItemToResearchVault(
                                title = contentTitle,
                                sourceType = contentSourceType,
                                urlOrUri = contentUrl,
                                notesOrTranscript = contentNotes,
                                tags = listOf(activeProfile.displayName.lowercase(), "character-source")
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Source to Vault")
                    }
                }
            }

            if (youtubeVideos.isNotEmpty()) {
                Text("Assign from Linked YouTube Videos:", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(youtubeVideos, key = { it.videoId }) { yt ->
                        AssistChip(
                            onClick = {
                                contentTitle = yt.title
                                contentUrl = yt.watchUrl
                                contentSourceType = "YOUTUBE_VIDEO"
                                contentNotes = "Channel: ${yt.channelTitle}\n${yt.description}"
                            },
                            label = { Text(yt.title.take(28)) }
                        )
                    }
                }
            }

            if (vaultItems.isNotEmpty()) {
                Text(
                    text = "Attach Saved Research Vault Links & Files (${attachedVaultIds.size} attached):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MintSuccess
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(vaultItems, key = { it.id }) { item ->
                        val attached = item.id in attachedVaultIds
                        FilterChip(
                            selected = attached,
                            onClick = {
                                attachedVaultIds = if (attached) attachedVaultIds - item.id else attachedVaultIds + item.id
                                if (!attached && contentTitle == "Assigned Creator Video") {
                                    contentTitle = item.title
                                    contentUrl = item.urlOrUri
                                    contentSourceType = "RESEARCH_VAULT"
                                }
                            },
                            label = { Text(item.title.take(26)) }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = contentTitle,
                    onValueChange = { contentTitle = it },
                    label = { Text("Video / Content Title") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("char_task_title_input")
                )
                OutlinedTextField(
                    value = contentUrl,
                    onValueChange = { contentUrl = it },
                    label = { Text("YouTube / Video / Resource Link") },
                    singleLine = true,
                    modifier = Modifier.weight(1.1f).testTag("char_task_url_input")
                )
            }

            OutlinedTextField(
                value = contentNotes,
                onValueChange = { contentNotes = it },
                label = { Text("Specific instructions, timestamps, or video notes for ${activeProfile.displayName}") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("char_task_notes_input")
            )

            Button(
                onClick = {
                    viewModel.assignTaskToCharacter(
                        characterId = activeProfile.id,
                        taskType = selectedTaskType,
                        contentTitle = contentTitle,
                        contentSourceType = contentSourceType,
                        contentUrlOrUri = contentUrl,
                        contentNotes = contentNotes,
                        attachedVaultItemIds = attachedVaultIds.toList()
                    )
                    viewModel.runSingleCharacterAssignment(
                        context = context,
                        characterId = activeProfile.id,
                        explicitKeyframes = extractedVideoFrames
                    )
                },
                enabled = existingAssignment?.isRunning != true && (contentTitle.isNotBlank() || contentUrl.isNotBlank() || attachedVaultIds.isNotEmpty()),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("assign_and_run_character_button")
            ) {
                if (existingAssignment?.isRunning == true) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("${activeProfile.displayName} is Analyzing...")
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Assign & Run ${activeProfile.displayName} on This Content")
                }
            }

            // 4. Active Results Across Assigned Characters
            assignments.values.filter { it.resultSummary.isNotBlank() || it.isRunning || it.errorMessage != null }
                .forEach { item ->
                    val charProf = HotSpringsTownCast.findProfile(item.characterId)
                    val accent = Color(charProf.primaryAccentArgb)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    CharacterAvatarMedallion(profile = charProf, size = 34.dp)
                                    Column {
                                        Text("${charProf.displayName} • ${item.taskType.shortBadge}", style = MaterialTheme.typography.labelLarge, color = accent)
                                        Text(item.contentTitle, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (item.resultSummary.isNotBlank()) {
                                    Row {
                                        IconButton(
                                            onClick = { onSpeakCharacterText(charProf, item.resultSummary) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak ${charProf.displayName} report", tint = accent)
                                        }
                                        IconButton(
                                            onClick = {
                                                viewModel.saveItemToResearchVault(
                                                    title = "${charProf.displayName}: ${item.contentTitle}",
                                                    sourceType = "FILE_OR_NOTE",
                                                    urlOrUri = item.contentUrlOrUri.ifBlank { "note://character-task" },
                                                    notesOrTranscript = item.resultSummary,
                                                    tags = listOf("crew-analysis", charProf.displayName.lowercase())
                                                )
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save ${charProf.displayName} analysis to Research Vault", tint = MintSuccess)
                                        }
                                    }
                                }
                            }
                            if (item.isRunning) {
                                Text("Analyzing assigned video/content...", style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                            }
                            item.errorMessage?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            if (item.gestureHeadline.isNotBlank()) {
                                Text("*${item.gestureHeadline}*", style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic)
                            }
                            if (item.resultSummary.isNotBlank()) {
                                Text(item.resultSummary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
        }
    }
}
