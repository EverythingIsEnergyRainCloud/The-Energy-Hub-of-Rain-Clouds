package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ExplorerDialogueLine
import com.example.data.model.ExplorerPortalStop
import com.example.ui.characters.CharacterAvatarMedallion
import com.example.ui.characters.CharacterHoverTooltipBox
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.InteractiveCharacterStageDock
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONTokener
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
    onJumpToPlatformTab: (Int) -> Unit,
    onOpenAccountsSheet: () -> Unit = {},
    onOpenResearchVault: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeStop by viewModel.activeExplorerStop.collectAsStateWithLifecycle()
    val rainOutfit by viewModel.rainOutfit.collectAsStateWithLifecycle()
    val zeusGear by viewModel.zeusGear.collectAsStateWithLifecycle()
    val charzOutfit by viewModel.charzOutfit.collectAsStateWithLifecycle()
    val dialogue by viewModel.explorerDialogue.collectAsStateWithLifecycle()
    val taskState by viewModel.explorerTaskState.collectAsStateWithLifecycle()
    val postcardBitmap by viewModel.explorerPostcardBitmap.collectAsStateWithLifecycle()
    val stageCast by viewModel.stageCast.collectAsStateWithLifecycle()
    val djGrooveActive by viewModel.djGrooveActive.collectAsStateWithLifecycle()

    var showCrewAndWardrobeSheet by rememberSaveable { mutableStateOf(false) }
    var customUrlInput by rememberSaveable { mutableStateOf("https://developer.android.com/ai") }
    var livePageTitle by remember { mutableStateOf(activeStop.title) }
    var livePageExtract by remember { mutableStateOf("") }
    var webLoadingProgress by remember { mutableIntStateOf(100) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    var userPromptToCrew by rememberSaveable { mutableStateOf("") }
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
        // 1. Hero Compose Character Rendering Stage: Rain Cloud, Zeus, DJ Shortleaf & Hot Springs Crew
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InteractiveCharacterStageDock(
                    cast = stageCast,
                    djGrooveActive = djGrooveActive,
                    speakingCharacterId = speakingCharacterId ?: latestLine?.characterId,
                    activeUiZoneTitle = activeStop.title,
                    latestDialogueSpeaker = latestLine?.speaker ?: "Rain Cloud & Zeus",
                    latestDialogueSnippet = latestLine?.text ?: "Tap any character or explore a website together!",
                    isHeroMode = true,
                    onTapCharacter = { id -> viewModel.tapCharacterOnStage(id) },
                    onDragCharacter = { id, delta -> viewModel.dragCharacterOnStage(id, delta) },
                    onShuffleTownCrew = { viewModel.shuffleHotSpringsTownCrew() },
                    onToggleDjGroove = { viewModel.toggleDjPorchGroove() },
                    onInspectCurrentUiWithCrew = {
                        val observed = if (activeStop.isExternalWebsite && livePageExtract.isNotBlank()) {
                            "Page Title: $livePageTitle\nVisible Webpage Content:\n$livePageExtract"
                        } else null
                        viewModel.sendExplorersToPortal(
                            stop = activeStop.copy(title = livePageTitle.ifBlank { activeStop.title }),
                            liveObservedText = observed
                        )
                    },
                    onSelectMoodOverride = { selectedMood ->
                        viewModel.setExplorerMood(selectedMood)
                    }
                )

                // Hot Springs Crew Roster & Physical Proportions / Wardrobe Toggle Row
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
                        Text(if (showCrewAndWardrobeSheet) "Hide Hot Springs Cast & Fit" else "Hot Springs Cast & Character Fit (${stageCast.size})")
                    }

                    OutlinedButton(
                        onClick = { viewModel.shuffleHotSpringsTownCrew() },
                        modifier = Modifier.testTag("explorer_randomize_neighbors_button")
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = "Randomize Hot Springs neighbors", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Random Crew")
                    }
                }

                // Expandable Hot Springs Forest-Town Cast Picker + Rain Cloud & Zeus Proportions/Gear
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
                                text = "HOT SPRINGS, AR • SMALL FOREST TOWN NEIGHBORS (TAP TO INVITE / STEP OFF PORCH)",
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
                                    text = "RAIN CLOUD • 5'7\" • Small Frame • 100 lbs • Long Legs • Shirt S • Pants 0 • Shoe 9",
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
                                    text = "ZEUS • 60 lbs • 1 Flopped / 1 Perked Ear • LG Clothes & Harnesses • Med-LG Paws",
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
                                    text = "CHARZ • New Learner • Shirt M • Pants 34 • Full Beard & Sunglasses on Head",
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

        // 1B. Multi-Character Independent Video & Content Task Assignment Board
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

        // 2. Portal Selector: Websites & FlowStack Workspaces
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SEND RAIN CLOUD, ZEUS & THE TOWN CREW TO ANY WEBSITE OR WORKSPACE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(viewModel.explorerPortals, key = { it.id }) { portal ->
                        val selected = portal.id == activeStop.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (portal.isExternalWebsite) {
                                    customUrlInput = portal.urlOrWorkspaceKey
                                }
                                viewModel.sendExplorersToPortal(portal)
                            },
                            label = { Text(portal.title) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (portal.isExternalWebsite) Icons.Default.Language else Icons.Default.Explore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("portal_chip_${portal.id}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customUrlInput,
                        onValueChange = { customUrlInput = it },
                        label = { Text("Explore any website URL together (https://...)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("explorer_custom_url_input")
                    )
                    Button(
                        onClick = {
                            val normalized = customUrlInput.trim().let {
                                if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                            }
                            customUrlInput = normalized
                            val customStop = ExplorerPortalStop(
                                id = "custom_web",
                                title = normalized.removePrefix("https://").removePrefix("http://").take(32),
                                category = "Live Website",
                                urlOrWorkspaceKey = normalized,
                                isExternalWebsite = true,
                                description = "User-entered website explored live by Rain Cloud, Zeus & Hot Springs neighbors: $normalized"
                            )
                            viewModel.sendExplorersToPortal(customStop)
                        },
                        enabled = customUrlInput.isNotBlank(),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("explorer_go_url_button")
                    ) {
                        Text("Visit")
                    }
                }
            }
        }

        // 3. Interactive Viewport (Embedded WebView for Websites OR Live Workspace Inspector)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (activeStop.isExternalWebsite) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LIVE BROWSER VIEWPORT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = livePageTitle.ifBlank { activeStop.title },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = { webViewRef?.reload() },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reload webpage")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        val observed = if (livePageExtract.isNotBlank()) {
                                            "Page Title: $livePageTitle\nVisible Webpage Content:\n$livePageExtract"
                                        } else {
                                            "Website URL: ${activeStop.urlOrWorkspaceKey} ($livePageTitle)"
                                        }
                                        viewModel.sendExplorersToPortal(
                                            stop = activeStop.copy(title = livePageTitle.ifBlank { activeStop.title }),
                                            liveObservedText = observed
                                        )
                                    },
                                    enabled = taskState !is TaskUiState.Running,
                                    modifier = Modifier.testTag("discuss_live_webpage_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Porch Chat")
                                }
                            }
                        }

                        if (webLoadingProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { webLoadingProgress / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = ElectricCyan
                            )
                        }

                        EmbeddedExplorerWebView(
                            url = activeStop.urlOrWorkspaceKey,
                            onWebViewCreated = { webViewRef = it },
                            onProgressChanged = { webLoadingProgress = it },
                            onPageContentObserved = { title, snippet ->
                                if (title.isNotBlank()) livePageTitle = title
                                livePageExtract = snippet
                            }
                        )
                    } else {
                        val snapshotText = viewModel.buildPlatformWorkspaceSnapshot(activeStop.urlOrWorkspaceKey)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "FLOWSTACK INTERNAL WORKSPACE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalAmber
                                )
                                Text(text = activeStop.title, style = MaterialTheme.typography.titleMedium)
                            }
                            FilledTonalButton(
                                onClick = {
                                    val tabIdx = when (activeStop.urlOrWorkspaceKey) {
                                        "WORKSPACE_STACKER" -> 0
                                        "WORKSPACE_OVERLOAD" -> 1
                                        "WORKSPACE_MEDIALAB" -> 2
                                        else -> 4
                                    }
                                    onJumpToPlatformTab(tabIdx)
                                },
                                modifier = Modifier.testTag("jump_to_workspace_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Workspace")
                            }
                        }
                        Text(
                            text = snapshotText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { viewModel.sendExplorersToPortal(activeStop, snapshotText) },
                            enabled = taskState !is TaskUiState.Running,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Have Rain Cloud, Zeus & Town Crew Discuss Workspace")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val title = livePageTitle.ifBlank { activeStop.title }
                                val notes = if (activeStop.isExternalWebsite) {
                                    livePageExtract.ifBlank { activeStop.description }
                                } else {
                                    viewModel.buildPlatformWorkspaceSnapshot(activeStop.urlOrWorkspaceKey)
                                }
                                viewModel.saveItemToResearchVault(
                                    title = title,
                                    sourceType = "VIDEO_LINK",
                                    urlOrUri = activeStop.urlOrWorkspaceKey,
                                    notesOrTranscript = notes,
                                    tags = listOf("explorer", "portal")
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("explorer_save_portal_to_vault_button")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save to Research Vault")
                        }
                        FilledTonalButton(
                            onClick = onOpenResearchVault,
                            modifier = Modifier.testTag("explorer_open_vault_button")
                        ) {
                            Icon(Icons.Default.Bookmarks, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Research Vault")
                        }
                    }
                }
            }
        }

        // 4. Multi-Character Porch Banter Header & Multi-Voice Playback
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "QUARTZ & PINE PORCH LIVE COMMENTARY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintSuccess
                    )
                    if (taskState is TaskUiState.Running) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Text(
                                text = (taskState as TaskUiState.Running).stepMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricCyan
                            )
                        }
                    } else if (taskState is TaskUiState.Error) {
                        Text(
                            text = (taskState as TaskUiState.Error).message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { playFullConversationAloud() },
                        modifier = Modifier.testTag("play_duo_banter_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak porch conversation aloud", modifier = Modifier.size(18.dp))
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

        // 5. Steer Conversation + Snap NanoBanana Scene Postcard
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "ASK THE PORCH CREW OR SNAP A NANOBANANA SCENE",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    OutlinedTextField(
                        value = userPromptToCrew,
                        onValueChange = { userPromptToCrew = it },
                        label = { Text("Ask Rain Cloud, Zeus, DJ Shortleaf & the town crew...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explorer_ask_duo_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val question = userPromptToCrew.trim()
                                userPromptToCrew = ""
                                val currentContext = if (activeStop.isExternalWebsite && livePageExtract.isNotBlank()) {
                                    "Page: $livePageTitle\n$livePageExtract"
                                } else null
                                viewModel.sendExplorersToPortal(
                                    stop = activeStop,
                                    liveObservedText = currentContext,
                                    userQuestion = question
                                )
                            },
                            enabled = taskState !is TaskUiState.Running && userPromptToCrew.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("explorer_ask_duo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ask Crew")
                        }

                        FilledTonalButton(
                            onClick = { viewModel.snapRainAndZeusScene(userPromptToCrew) },
                            enabled = taskState !is TaskUiState.Running,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("snap_explorer_postcard_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Generate scene snapshot", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Snap Scene")
                        }
                    }

                    postcardBitmap?.let { bmp ->
                        ExplorerPostcardPreview(bmp = bmp, title = activeStop.title)
                    }
                }
            }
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

@Composable
private fun ExplorerPostcardPreview(bmp: Bitmap, title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "NANOBANANA SNAPSHOT: HOT SPRINGS CREW AT ${title.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = SignalAmber
        )
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Generated scene of Rain Cloud, Zeus, and Hot Springs crew exploring $title",
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Crop
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedExplorerWebView(
    url: String,
    onWebViewCreated: (WebView) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onPageContentObserved: (title: String, snippet: String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(310.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadsImagesAutomatically = true
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            onProgressChanged(newProgress)
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            super.onPageFinished(view, finishedUrl)
                            val pageTitle = view?.title.orEmpty()
                            view?.evaluateJavascript(
                                "(function(){ return document.body ? document.body.innerText.substring(0, 2200) : ''; })();"
                            ) { rawJsString ->
                                val decoded = try {
                                    if (!rawJsString.isNullOrBlank() && rawJsString != "null") {
                                        JSONTokener(rawJsString).nextValue()?.toString().orEmpty()
                                    } else ""
                                } catch (_: Exception) {
                                    rawJsString.orEmpty().trim('"')
                                }
                                onPageContentObserved(pageTitle, decoded)
                            }
                        }
                    }
                    onWebViewCreated(this)
                    loadUrl(url)
                }
            },
            update = { webView ->
                if (webView.url != url && webView.originalUrl != url) {
                    webView.loadUrl(url)
                }
            }
        )
    }
}
