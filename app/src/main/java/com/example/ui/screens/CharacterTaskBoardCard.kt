package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CharacterTaskType
import com.example.media.SunoPlayerController
import com.example.ui.characters.CharacterAvatarMedallion
import com.example.ui.characters.CharacterHoverTooltipBox
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.VirtualCharacterProfile
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterTaskBoardCard(
    viewModel: StudioViewModel,
    onSpeakCharacterText: (VirtualCharacterProfile, String) -> Unit
) {
    val context = LocalContext.current

    val stageCast by viewModel.stageCast.collectAsStateWithLifecycle()
    val activeMode by viewModel.activeCharacterTaskMode.collectAsStateWithLifecycle()

    // Function 1: Suno Player State
    val sunoTracks by viewModel.sunoTracks.collectAsStateWithLifecycle()
    val sunoCurrentId by viewModel.sunoCurrentTrackId.collectAsStateWithLifecycle()
    val sunoIsPlaying by viewModel.sunoIsPlaying.collectAsStateWithLifecycle()
    val sunoShuffle by viewModel.sunoIsShuffleEnabled.collectAsStateWithLifecycle()
    val sunoBgPlay by viewModel.sunoIsBackgroundPlayEnabled.collectAsStateWithLifecycle()
    val sunoTaskState by viewModel.sunoTaskState.collectAsStateWithLifecycle()
    val sunoPlayerError by viewModel.sunoPlayerError.collectAsStateWithLifecycle()

    // Function 2: Custom Photos State
    val customPhotos by viewModel.characterCustomPhotos.collectAsStateWithLifecycle()
    val photoTaskState by viewModel.characterPhotoTaskState.collectAsStateWithLifecycle()

    // Function 3: Self-Generative Regenerative & Sovereign Community State
    val communityModules by viewModel.communityModules.collectAsStateWithLifecycle()
    val communityBuildState by viewModel.communityBuildState.collectAsStateWithLifecycle()
    val isAutoEvolving by viewModel.isAutoEvolvingCommunity.collectAsStateWithLifecycle()

    var selectedCharacterId by rememberSaveable { mutableStateOf(HotSpringsTownCast.rainCloud.id) }
    val selectedProfile = remember(selectedCharacterId) {
        HotSpringsTownCast.findProfile(selectedCharacterId)
    }
    val selectedAccent = Color(selectedProfile.primaryAccentArgb)

    // Inputs for each of the 3 streamlined modes
    var sunoLinksInput by rememberSaveable { mutableStateOf("") }
    var sunoComposeVibe by rememberSaveable { mutableStateOf("") }

    var customPhotoPrompt by rememberSaveable { mutableStateOf("") }
    var includeCharacterInPhoto by rememberSaveable { mutableStateOf(true) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var communitySeedIdea by rememberSaveable { mutableStateOf("") }
    var autoRenderCommunityPhoto by rememberSaveable { mutableStateOf(false) }

    val pickReferencePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val decoded = BitmapFactory.decodeStream(input)
                    if (decoded != null) {
                        val maxSide = maxOf(decoded.width, decoded.height)
                        referenceBitmap = if (maxSide > 1280) {
                            val scale = 1280f / maxSide
                            Bitmap.createScaledBitmap(
                                decoded,
                                (decoded.width * scale).toInt().coerceAtLeast(1),
                                (decoded.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else {
                            decoded
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, selectedAccent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .testTag("character_task_board_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "CHARACTER STUDIO • 3 CORE FUNCTIONS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MintSuccess
                )
                Text(
                    text = "Suno Player • Custom Photos • Sovereign Regenerative Community",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Character Picker Strip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HotSpringsTownCast.allCharacters, key = { it.id }) { character ->
                    val isSelected = character.id == selectedCharacterId
                    val stageMember = stageCast.firstOrNull { it.profile.id == character.id }
                    CharacterHoverTooltipBox(
                        profile = character,
                        mood = stageMember?.mood,
                        moodReason = stageMember?.moodReason.orEmpty()
                    ) { isHovered ->
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCharacterId = character.id },
                            label = { Text("${character.displayName} • ${character.shortBadge}") },
                            leadingIcon = {
                                CharacterAvatarMedallion(
                                    profile = character,
                                    size = 22.dp,
                                    mood = stageMember?.mood ?: CharacterMood.CURIOUS,
                                    isHighlighted = isSelected || isHovered
                                )
                            },
                            modifier = Modifier.testTag("task_char_chip_${character.id}")
                        )
                    }
                }
            }

            // 3 Exclusive Character Function Tabs
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CharacterTaskType.entries.forEach { mode ->
                    val icon = when (mode) {
                        CharacterTaskType.ADD_SUNO_SONGS -> Icons.Default.LibraryMusic
                        CharacterTaskType.CREATE_CUSTOM_PHOTOS -> Icons.Default.CameraAlt
                        CharacterTaskType.REGENERATIVE_COMMUNITY_BUILDER -> Icons.Default.Eco
                    }
                    FilterChip(
                        selected = activeMode == mode,
                        onClick = { viewModel.selectCharacterTaskMode(mode) },
                        label = { Text(mode.shortBadge) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("character_mode_${mode.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            when (activeMode) {
                // =========================================================================
                // FUNCTION 1: ADDING SONGS TO A SUNO PLAYER
                // =========================================================================
                CharacterTaskType.ADD_SUNO_SONGS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${selectedProfile.displayName.uppercase()} • ADD SONGS TO SUNO PLAYER",
                            style = MaterialTheme.typography.labelMedium,
                            color = selectedAccent
                        )

                        OutlinedTextField(
                            value = sunoLinksInput,
                            onValueChange = { sunoLinksInput = it },
                            label = { Text("Paste Suno song links (suno.com/song/...) or MP3 URLs") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("character_suno_links_input")
                        )

                        Button(
                            onClick = {
                                viewModel.characterAddSunoSongsFromLinks(
                                    context = context,
                                    characterId = selectedProfile.id,
                                    batchLinksInput = sunoLinksInput,
                                    autoShufflePlay = true
                                )
                                sunoLinksInput = ""
                            },
                            enabled = sunoLinksInput.isNotBlank() && sunoTaskState !is TaskUiState.Running,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("character_add_suno_links_button")
                        ) {
                            Icon(Icons.Default.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add Suno Links via ${selectedProfile.displayName}")
                        }

                        OutlinedTextField(
                            value = sunoComposeVibe,
                            onValueChange = { sunoComposeVibe = it },
                            label = { Text("Or describe a porch / harvest song vibe for ${selectedProfile.displayName} to compose") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("character_suno_vibe_input")
                        )

                        FilledTonalButton(
                            onClick = {
                                viewModel.characterComposeAndAddSunoSong(
                                    context = context,
                                    characterId = selectedProfile.id,
                                    vibeOrTopic = sunoComposeVibe,
                                    autoPlay = true
                                )
                                sunoComposeVibe = ""
                            },
                            enabled = sunoTaskState !is TaskUiState.Running,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("character_compose_suno_button")
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Have ${selectedProfile.displayName} Compose & Add Song")
                        }

                        TaskFeedbackBanner(state = sunoTaskState, extraError = sunoPlayerError)

                        // Inline Suno Player Controls & Queue
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "SUNO PLAYER (${sunoTracks.size} SONGS)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricCyan
                                        )
                                        val activeTrack = sunoTracks.firstOrNull { it.id == sunoCurrentId }
                                        Text(
                                            text = activeTrack?.title ?: "Queue a song above to start jamming",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { SunoPlayerController.toggleShuffle() },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("character_suno_shuffle_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Shuffle,
                                                contentDescription = "Toggle shuffle",
                                                tint = if (sunoShuffle) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { SunoPlayerController.togglePlayPause(context) },
                                            enabled = sunoTracks.isNotEmpty(),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("character_suno_play_pause_button")
                                        ) {
                                            Icon(
                                                imageVector = if (sunoIsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = if (sunoIsPlaying) "Pause Suno player" else "Play Suno player",
                                                tint = ElectricCyan
                                            )
                                        }
                                        IconButton(
                                            onClick = { SunoPlayerController.skipNext(context) },
                                            enabled = sunoTracks.size > 1,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("character_suno_next_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SkipNext,
                                                contentDescription = "Next Suno song"
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Background Play",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Switch(
                                        checked = sunoBgPlay,
                                        onCheckedChange = { SunoPlayerController.setBackgroundPlayEnabled(context, it) },
                                        modifier = Modifier.testTag("character_suno_bg_switch")
                                    )
                                }

                                sunoTracks.take(6).forEach { track ->
                                    val isCurrent = track.id == sunoCurrentId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { SunoPlayerController.playTrack(context, track.id) }
                                            .padding(vertical = 6.dp, horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isCurrent) MintSuccess else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${track.bpm} BPM • ${track.styleTags}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(
                                            onClick = { SunoPlayerController.removeTrack(context, track.id) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Remove ${track.title}"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // FUNCTION 2: CREATING AND DISPLAYING CUSTOM PHOTOS
                // =========================================================================
                CharacterTaskType.CREATE_CUSTOM_PHOTOS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${selectedProfile.displayName.uppercase()} • CREATE & DISPLAY CUSTOM PHOTOS",
                            style = MaterialTheme.typography.labelMedium,
                            color = selectedAccent
                        )

                        OutlinedTextField(
                            value = customPhotoPrompt,
                            onValueChange = { customPhotoPrompt = it },
                            label = { Text("Describe the custom photo for ${selectedProfile.displayName} to create...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("character_photo_prompt_input")
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = includeCharacterInPhoto,
                                onClick = { includeCharacterInPhoto = !includeCharacterInPhoto },
                                label = { Text("Include ${selectedProfile.displayName} in Photo") },
                                modifier = Modifier.testTag("character_include_in_photo_chip")
                            )

                            OutlinedButton(
                                onClick = {
                                    pickReferencePhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("character_pick_ref_photo_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (referenceBitmap != null) "Change Ref Photo" else "Reference Photo")
                            }
                        }

                        referenceBitmap?.let { refBmp ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    bitmap = refBmp.asImageBitmap(),
                                    contentDescription = "Selected reference photo",
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    text = "Reference photo attached for styling",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { referenceBitmap = null },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear reference photo")
                                }
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.characterCreateCustomPhoto(
                                    characterId = selectedProfile.id,
                                    prompt = customPhotoPrompt,
                                    includeCharacterInScene = includeCharacterInPhoto,
                                    referenceBitmap = referenceBitmap
                                )
                            },
                            enabled = photoTaskState !is TaskUiState.Running,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("character_create_photo_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Create & Display Custom Photo")
                        }

                        TaskFeedbackBanner(state = photoTaskState)

                        CharacterCustomPhotoGallerySection(
                            photos = customPhotos,
                            isGeneratingPhoto = photoTaskState is TaskUiState.Running,
                            onSpeakPhotoCaption = onSpeakCharacterText
                        )
                    }
                }

                // =========================================================================
                // FUNCTION 3: SELF-GENERATIVE REGENERATIVE FARMING & SOVEREIGN LIVING COMMUNITY
                // =========================================================================
                CharacterTaskType.REGENERATIVE_COMMUNITY_BUILDER -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "FREE-THINKING SOVEREIGN RESEARCH • ELECTROCULTURE, COPPER & FREQUENCIES",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MintSuccess
                                )
                                Text(
                                    text = "Testing old & lost knowledge with new ideas: electroculture spirals, copper coils, ambient energy, and 432Hz/528Hz frequencies—broadcasting floating community messages at every milestone.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Auto-Evolve Hands-Free Switch Row
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isAutoEvolving) "Auto-Evolve Active • Crew Self-Generating" else "Auto-Evolve Community (Hands-Free)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isAutoEvolving) MintSuccess else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Rotates Rain Cloud, Charz, Maeve, Boone, Silas & crew to build successive modules",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = isAutoEvolving,
                                    onCheckedChange = { enabled ->
                                        viewModel.setAutoEvolveCommunity(
                                            enabled = enabled,
                                            autoCreatePhotos = autoRenderCommunityPhoto
                                        )
                                    },
                                    modifier = Modifier.testTag("character_auto_evolve_switch")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = communitySeedIdea,
                            onValueChange = { communitySeedIdea = it },
                            label = {
                                Text("Optional experiment seed (copper coil, 528Hz cymatics, vortex water, earth cell...)")
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("character_community_seed_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = autoRenderCommunityPhoto,
                                onClick = { autoRenderCommunityPhoto = !autoRenderCommunityPhoto },
                                label = { Text("Auto-Photo") },
                                leadingIcon = {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("character_auto_photo_chip")
                            )

                            Button(
                                onClick = {
                                    val seed = communitySeedIdea.trim()
                                    communitySeedIdea = ""
                                    viewModel.selfGenerateNextCommunityModule(
                                        preferredCharacterId = selectedProfile.id,
                                        optionalSeedDirection = seed,
                                        alsoCreateCustomPhoto = autoRenderCommunityPhoto
                                    )
                                },
                                enabled = communityBuildState !is TaskUiState.Running,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("character_self_generate_community_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Self-Generate Next (${selectedProfile.displayName})")
                            }
                        }

                        TaskFeedbackBanner(state = communityBuildState)
                        if (photoTaskState is TaskUiState.Running || photoTaskState is TaskUiState.Error) {
                            TaskFeedbackBanner(state = photoTaskState)
                        }

                        RegenerativeCommunityFeedSection(
                            modules = communityModules,
                            isGeneratingPhoto = photoTaskState is TaskUiState.Running || communityBuildState is TaskUiState.Running,
                            onCreateModulePhoto = { moduleId -> viewModel.createPhotoForCommunityModule(moduleId) },
                            onBroadcastMilestone = { moduleId -> viewModel.broadcastModuleMilestoneNotification(moduleId) },
                            onSpeakModuleBlueprint = onSpeakCharacterText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskFeedbackBanner(
    state: TaskUiState,
    extraError: String? = null
) {
    when (state) {
        is TaskUiState.Running -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 2.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ElectricCyan)
                Text(
                    text = state.stepMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan
                )
            }
        }
        is TaskUiState.Error -> {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        is TaskUiState.Success -> {
            Text(
                text = state.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MintSuccess
            )
        }
        TaskUiState.Idle -> {
            if (!extraError.isNullOrBlank()) {
                Text(
                    text = extraError,
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalAmber
                )
            }
        }
    }
}
