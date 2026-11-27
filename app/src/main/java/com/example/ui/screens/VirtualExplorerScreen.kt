package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.data.model.ExplorerDialogueLine
import com.example.ui.characters.CharacterAvatarMedallion
import com.example.ui.characters.CharacterHoverTooltipBox
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.InteractiveCharacterStageDock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val RAIN_OUTFIT_PRESETS = listOf(
    "Botanical Explorer Hat" to "Indigo tie-dye wide-brim hat, size S teal & amber botanical jacket, size 0 dark slate pants, size 9 cyan high-tops",
    "Cozy Patchwork Studio" to "Size S earth-toned & plum patchwork velvet hoodie, size 0 slim black studio pants, size 9 low-top kicks",
    "Ouachita Trail Utility" to "Size S cropped pine-and-cyan trail jacket, size 0 tailored cargo trousers, size 9 trail runners"
)

private val ZEUS_GEAR_PRESETS = listOf(
    "LG Cyan Explorer Harness" to "LG electric-cyan & amber tactical explorer harness, silver bone collar tag, med-lg trail paws",
    "LG Quartz & Pine Vest" to "LG forest-pine bandana with padded charcoal producer vest, silver bone tag, med-lg grippy paw pads",
    "LG Porch Hoodie" to "LG cozy heather-slate dog hoodie with glowing waveform patch, translating collar badge, med-lg paws"
)

private val CHARZ_OUTFIT_PRESETS = listOf(
    "Plaid Flannel (Shirt M, Pants 34)" to "Shirt M navy-blue & rust-red plaid button-up flannel, Size 34 dark indigo jeans, sunglasses on head",
    "Burnt-Orange Crewneck (Shirt M, Pants 34)" to "Shirt M burnt-orange fleece crewneck sweater, Size 34 dark indigo jeans, sunglasses perched on wavy hair",
    "Garage & Trail Fit (Shirt M, Pants 34)" to "Shirt M rolled-sleeve mechanic plaid flannel, Size 34 rugged trail jeans, 9/16\" wrench, sunglasses on head"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VirtualExplorerScreen(
    viewModel: StudioViewModel,
    onJumpToPlatformTab: (Int) -> Unit = {},
    onOpenAccountsSheet: () -> Unit = {},
    onOpenResearchVault: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeMode by viewModel.activeCharacterTaskMode.collectAsStateWithLifecycle()
    val rainOutfit by viewModel.rainOutfit.collectAsStateWithLifecycle()
    val zeusGear by viewModel.zeusGear.collectAsStateWithLifecycle()
    val charzOutfit by viewModel.charzOutfit.collectAsStateWithLifecycle()
    val dialogue by viewModel.explorerDialogue.collectAsStateWithLifecycle()
    val stageCast by viewModel.stageCast.collectAsStateWithLifecycle()
    val djGrooveActive by viewModel.djGrooveActive.collectAsStateWithLifecycle()

    var showCrewAndWardrobeSheet by rememberSaveable { mutableStateOf(false) }
    var speakingLineId by remember { mutableStateOf<String?>(null) }
    var speakingCharacterId by remember { mutableStateOf<String?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
                ttsReady = true
            }
        }
        engine
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    fun speakSingleLine(line: ExplorerDialogueLine) {
        if (!ttsReady) return
        val profile = HotSpringsTownCast.findProfile(line.characterId.ifBlank { line.speaker })
        speakingLineId = line.id
        speakingCharacterId = profile.id
        tts.setPitch(profile.ttsPitch)
        tts.setSpeechRate(profile.ttsRate)
        tts.speak(line.text, TextToSpeech.QUEUE_FLUSH, null, line.id)
    }

    fun playFullConversationAloud() {
        if (!ttsReady || dialogue.isEmpty()) return
        scope.launch {
            for (line in dialogue) {
                val profile = HotSpringsTownCast.findProfile(line.characterId.ifBlank { line.speaker })
                speakingLineId = line.id
                speakingCharacterId = profile.id
                tts.setPitch(profile.ttsPitch)
                tts.setSpeechRate(profile.ttsRate)
                tts.speak(line.text, TextToSpeech.QUEUE_FLUSH, null, line.id)
                val estDurationMs = (line.text.length * 58L).coerceIn(2200L, 9500L)
                delay(estDurationMs)
            }
            speakingLineId = null
            speakingCharacterId = null
        }
    }

    val latestLine = dialogue.lastOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("virtual_explorer_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Character Stage + Cast & Wardrobe Fit
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InteractiveCharacterStageDock(
                    cast = stageCast,
                    djGrooveActive = djGrooveActive,
                    speakingCharacterId = speakingCharacterId ?: latestLine?.characterId,
                    activeUiZoneTitle = activeMode.displayLabel,
                    latestDialogueSpeaker = latestLine?.speaker ?: "Rain Cloud & Zeus",
                    latestDialogueSnippet = latestLine?.text ?: "Add Suno songs, create custom photos, or self-generate our sovereign regenerative community!",
                    isHeroMode = true,
                    onTapCharacter = { id -> viewModel.tapCharacterOnStage(id) },
                    onDragCharacter = { id, delta -> viewModel.dragCharacterOnStage(id, delta) },
                    onShuffleTownCrew = { viewModel.shuffleHotSpringsTownCrew() },
                    onToggleDjGroove = { viewModel.toggleDjPorchGroove() },
                    onInspectCurrentUiWithCrew = {
                        viewModel.selectCharacterTaskMode(CharacterTaskType.REGENERATIVE_COMMUNITY_BUILDER)
                        viewModel.selfGenerateNextCommunityModule()
                    },
                    onSelectMoodOverride = { selectedMood ->
                        viewModel.setExplorerMood(selectedMood)
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { showCrewAndWardrobeSheet = !showCrewAndWardrobeSheet },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_wardrobe_button")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (showCrewAndWardrobeSheet) "Hide Homestead Cast & Fit" else "Homestead Cast & Fit (${stageCast.size})")
                    }

                    OutlinedButton(
                        onClick = { viewModel.shuffleHotSpringsTownCrew() },
                        modifier = Modifier.testTag("explorer_randomize_neighbors_button")
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = "Randomize neighbors", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rotate Crew")
                    }
                }

                AnimatedVisibility(visible = showCrewAndWardrobeSheet) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "OUACHITA HOMESTEAD NEIGHBORS (TAP TO INVITE ONTO PORCH)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MintSuccess
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HotSpringsTownCast.communityPool.forEach { neighbor ->
                                    val stageMember = stageCast.firstOrNull { it.profile.id == neighbor.id }
                                    val onStage = stageMember != null
                                    CharacterHoverTooltipBox(
                                        profile = neighbor,
                                        mood = stageMember?.mood,
                                        moodReason = stageMember?.moodReason.orEmpty()
                                    ) { isHovered ->
                                        FilterChip(
                                            selected = onStage,
                                            onClick = { viewModel.toggleTownNeighborGuest(neighbor.id) },
                                            label = { Text("${neighbor.displayName} • ${neighbor.shortBadge}") },
                                            leadingIcon = {
                                                CharacterAvatarMedallion(
                                                    profile = neighbor,
                                                    size = 20.dp,
                                                    mood = stageMember?.mood ?: CharacterMood.CURIOUS,
                                                    isHighlighted = onStage || isHovered
                                                )
                                            },
                                            modifier = Modifier.testTag("neighbor_chip_${neighbor.id}")
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Checkroom, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "RAIN CLOUD • 5'7\" • Small Frame • 100 lbs • Shirt S • Pants 0 • Shoe 9",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RAIN_OUTFIT_PRESETS.forEach { (label, fullDesc) ->
                                    FilterChip(
                                        selected = rainOutfit == fullDesc,
                                        onClick = { viewModel.updateExplorerWardrobe(fullDesc, zeusGear) },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Pets, contentDescription = null, tint = SignalAmber, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "ZEUS • 60 lbs • 1 Flopped / 1 Perked Ear • LG Gear • Med-LG Paws",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SignalAmber
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ZEUS_GEAR_PRESETS.forEach { (label, fullDesc) ->
                                    FilterChip(
                                        selected = zeusGear == fullDesc,
                                        onClick = { viewModel.updateExplorerWardrobe(rainOutfit, fullDesc) },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Build, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "CHARZ • Sovereign Steward • Shirt M • Pants 34 • Sunglasses on Head",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MintSuccess
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CHARZ_OUTFIT_PRESETS.forEach { (label, fullDesc) ->
                                    FilterChip(
                                        selected = charzOutfit == fullDesc,
                                        onClick = { viewModel.updateCharzOutfit(fullDesc) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("charz_outfit_chip_${label.take(8).lowercase().replace(" ", "_")}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Streamlined 3-Function Character Studio (ONLY Suno Player, Custom Photos, and Regenerative & Sovereign Community)
        item {
            CharacterTaskBoardCard(
                viewModel = viewModel,
                onSpeakCharacterText = { profile, text ->
                    if (ttsReady && text.isNotBlank()) {
                        speakingCharacterId = profile.id
                        tts.setPitch(profile.ttsPitch)
                        tts.setSpeechRate(profile.ttsRate)
                        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "task_${profile.id}")
                    }
                }
            )
        }

        // 3. Porch Live Activity Log & Multi-Voice Playback
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUARTZ & PINE PORCH UPDATES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MintSuccess,
                    modifier = Modifier.weight(1f)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { playFullConversationAloud() },
                        modifier = Modifier.testTag("play_duo_banter_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak porch updates aloud", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play Voices")
                    }
                    IconButton(
                        onClick = {
                            tts.stop()
                            speakingLineId = null
                            speakingCharacterId = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop speaking")
                    }
                }
            }
        }

        items(dialogue, key = { it.id }) { line ->
            val stageMember = stageCast.firstOrNull {
                it.profile.id == HotSpringsTownCast.findProfile(line.characterId.ifBlank { line.speaker }).id
            }
            ExplorerDialogueCard(
                line = line,
                currentMood = stageMember?.mood ?: CharacterMood.CURIOUS,
                moodReason = stageMember?.moodReason.orEmpty(),
                isSpeakingNow = speakingLineId == line.id,
                onReplayLine = { speakSingleLine(line) }
            )
        }
    }
}

@Composable
private fun ExplorerDialogueCard(
    line: ExplorerDialogueLine,
    currentMood: CharacterMood,
    moodReason: String,
    isSpeakingNow: Boolean,
    onReplayLine: () -> Unit
) {
    val profile = HotSpringsTownCast.findProfile(line.characterId.ifBlank { line.speaker })
    val accent = Color(profile.primaryAccentArgb)
    val borderCol = if (isSpeakingNow) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (profile.isCoreExplorer) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(if (isSpeakingNow) 2.dp else 1.dp, borderCol, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            CharacterHoverTooltipBox(
                profile = profile,
                mood = currentMood,
                moodReason = moodReason
            ) { isHovered ->
                CharacterAvatarMedallion(
                    profile = profile,
                    size = 52.dp,
                    mood = currentMood,
                    isHighlighted = isSpeakingNow || isHovered
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${profile.displayName} • ${profile.hometownRole}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onReplayLine,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Play ${profile.displayName} voice line",
                            tint = accent
                        )
                    }
                }
                if (line.gestureCue.isNotBlank()) {
                    Text(
                        text = "*${line.gestureCue}*",
                        style = MaterialTheme.typography.labelSmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
