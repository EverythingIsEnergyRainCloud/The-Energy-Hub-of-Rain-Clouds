package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ExplorerDialogueLine
import com.example.data.model.ExplorerPortalStop
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeuralViolet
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
    "Midnight Neon Tech" to "Size S cropped midnight-cyan utility jacket, size 0 tailored cargo trousers, size 9 holographic runners"
)

private val ZEUS_GEAR_PRESETS = listOf(
    "LG Cyan Explorer Harness" to "LG electric-cyan & amber tactical explorer harness, silver bone collar tag, med-lg trail paws",
    "LG Sky Bandana & Vest" to "LG sky-blue studio bandana with padded charcoal producer vest, silver bone tag, med-lg grippy paw pads",
    "LG Acoustic Hoodie" to "LG cozy heather-slate dog hoodie with glowing waveform patch, translating collar badge, med-lg paws"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VirtualExplorerScreen(
    viewModel: StudioViewModel,
    onJumpToPlatformTab: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeStop by viewModel.activeExplorerStop.collectAsStateWithLifecycle()
    val rainOutfit by viewModel.rainOutfit.collectAsStateWithLifecycle()
    val zeusGear by viewModel.zeusGear.collectAsStateWithLifecycle()
    val dialogue by viewModel.explorerDialogue.collectAsStateWithLifecycle()
    val taskState by viewModel.explorerTaskState.collectAsStateWithLifecycle()
    val postcardBitmap by viewModel.explorerPostcardBitmap.collectAsStateWithLifecycle()

    var showWardrobeSheet by rememberSaveable { mutableStateOf(false) }
    var customUrlInput by rememberSaveable { mutableStateOf("https://developer.android.com/ai") }
    var livePageTitle by remember { mutableStateOf(activeStop.title) }
    var livePageExtract by remember { mutableStateOf("") }
    var webLoadingProgress by remember { mutableIntStateOf(100) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    var userPromptToDuo by rememberSaveable { mutableStateOf("") }
    var speakingLineId by remember { mutableStateOf<String?>(null) }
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
        speakingLineId = line.id
        if (line.isZeus) {
            tts.setPitch(0.79f)
            tts.setSpeechRate(0.99f)
        } else {
            tts.setPitch(1.09f)
            tts.setSpeechRate(1.03f)
        }
        tts.speak(line.text, TextToSpeech.QUEUE_FLUSH, null, line.id)
    }

    fun playFullConversationAloud() {
        if (!ttsReady || dialogue.isEmpty()) return
        scope.launch {
            for (line in dialogue) {
                speakingLineId = line.id
                if (line.isZeus) {
                    tts.setPitch(0.79f)
                    tts.setSpeechRate(0.99f)
                } else {
                    tts.setPitch(1.09f)
                    tts.setSpeechRate(1.03f)
                }
                tts.speak(line.text, TextToSpeech.QUEUE_FLUSH, null, line.id)
                val estDurationMs = (line.text.length * 58L).coerceIn(2200L, 9500L)
                delay(estDurationMs)
            }
            speakingLineId = null
        }
    }

    val portalIndex = remember(activeStop.id) {
        viewModel.explorerPortals.indexOfFirst { it.id == activeStop.id }.coerceAtLeast(0)
    }
    val stageShiftFraction by animateFloatAsState(
        targetValue = (portalIndex % 4) / 3f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "explorer_stage_walk"
    )
    val infiniteAnim = rememberInfiniteTransition(label = "duo_idle_bob")
    val bobOffset by infiniteAnim.animateFloat(
        initialValue = -3f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob_offset"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("virtual_explorer_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Animated Virtual Stage: Rain Cloud & Zeus
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_explorers_duo_portal_1794349924328),
                            contentDescription = "Rain Cloud and Zeus virtual exploration portal",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0x550B0F1A),
                                            Color(0xCC0B0F1A),
                                            Color(0xF50B0F1A)
                                        )
                                    )
                                )
                        )

                        // Top Status Badge
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xCC0B0F1A))
                                    .border(1.dp, ElectricCyan.copy(alpha = 0.6f), RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "NOW SCOUTING: ${activeStop.title.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }

                            FilledTonalButton(
                                onClick = { showWardrobeSheet = !showWardrobeSheet },
                                modifier = Modifier.testTag("toggle_wardrobe_button")
                            ) {
                                Icon(Icons.Default.Checkroom, contentDescription = "Character fit and gear", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (showWardrobeSheet) "Hide Fit" else "Specs & Gear")
                            }
                        }

                        // Animated Character Avatars Walking & Talking on Stage
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .offset(x = ((stageShiftFraction - 0.5f) * 26f).dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            val rainSpeaking = dialogue.firstOrNull { it.id == speakingLineId }?.isZeus == false ||
                                taskState is TaskUiState.Running
                            CharacterStageAvatarCard(
                                name = "Rain Cloud",
                                subtitle = "5'7\" • 100 lbs • Long Legs",
                                drawableRes = R.drawable.img_char_rain_cloud_1794349920532,
                                accentColor = ElectricCyan,
                                isHighlighted = rainSpeaking,
                                verticalBob = bobOffset
                            )

                            val zeusSpeaking = dialogue.firstOrNull { it.id == speakingLineId }?.isZeus == true ||
                                taskState is TaskUiState.Running
                            CharacterStageAvatarCard(
                                name = "Zeus",
                                subtitle = "60 lbs • LG Harness • Med-LG Paws",
                                drawableRes = R.drawable.img_char_zeus_1794349924237,
                                accentColor = SignalAmber,
                                isHighlighted = zeusSpeaking,
                                verticalBob = -bobOffset
                            )
                        }
                    }

                    // Expandable Character Physical Specs & Wardrobe Customizer
                    AnimatedVisibility(visible = showWardrobeSheet) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "RAIN CLOUD PROFILE • 5'7\" • Small Frame • 100 lbs • Long Legs • Shirt S • Pants 0 • Shoe 9",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RAIN_OUTFIT_PRESETS.forEach { (label, fullDesc) ->
                                    FilterChip(
                                        selected = rainOutfit == fullDesc,
                                        onClick = { viewModel.updateExplorerWardrobe(fullDesc, zeusGear) },
                                        label = { Text(label) }
                                    )
                                }
                            }

                            Text(
                                text = "ZEUS PROFILE • 60 lbs • Spotted Hound-Pointer • LG Clothes & Harnesses • Med-LG Paws",
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalAmber
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ZEUS_GEAR_PRESETS.forEach { (label, fullDesc) ->
                                    FilterChip(
                                        selected = zeusGear == fullDesc,
                                        onClick = { viewModel.updateExplorerWardrobe(rainOutfit, fullDesc) },
                                        label = { Text(label) },
                                        leadingIcon = { Icon(Icons.Default.Pets, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Portal Selector: Websites & FlowStack Workspaces
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SEND RAIN CLOUD & ZEUS TO ANY WEBSITE OR PLATFORM RESOURCE",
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

                // Custom Website URL Navigator Bar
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
                                description = "User-entered website explored live by Rain Cloud & Zeus: $normalized"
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

        // 3. Interactive Viewport (Real Embedded WebView for Websites OR Live Workspace Inspector)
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
                                    Text("Discuss Page")
                                }
                            }
                        }

                        if (webLoadingProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { webLoadingProgress / 100f },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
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
                        // Internal Platform Resource Inspector Card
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
                            Text("Refresh Rain Cloud & Zeus Commentary on Workspace")
                        }
                    }
                }
            }
        }

        // 4. Rain Cloud & Zeus Conversation Controls & Live Banter Feed
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RAIN CLOUD & ZEUS LIVE COMMENTARY",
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
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak conversation aloud", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play Voices")
                    }
                    IconButton(
                        onClick = {
                            tts.stop()
                            speakingLineId = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop speaking")
                    }
                }
            }
        }

        items(dialogue, key = { it.id }) { line ->
            ExplorerDialogueCard(
                line = line,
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
                        text = "JOIN THEIR EXPLORATION OR SNAP A SCENE",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    OutlinedTextField(
                        value = userPromptToDuo,
                        onValueChange = { userPromptToDuo = it },
                        label = { Text("Ask Rain Cloud & Zeus about what they're seeing...") },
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
                                val question = userPromptToDuo.trim()
                                userPromptToDuo = ""
                                val currentContext = if (activeStop.isExternalWebsite && livePageExtract.isNotBlank()) {
                                    "Page: $livePageTitle\n$livePageExtract"
                                } else null
                                viewModel.sendExplorersToPortal(
                                    stop = activeStop,
                                    liveObservedText = currentContext,
                                    userQuestion = question
                                )
                            },
                            enabled = taskState !is TaskUiState.Running && userPromptToDuo.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("explorer_ask_duo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ask Duo")
                        }

                        FilledTonalButton(
                            onClick = { viewModel.snapRainAndZeusScene(userPromptToDuo) },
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
private fun CharacterStageAvatarCard(
    name: String,
    subtitle: String,
    drawableRes: Int,
    accentColor: Color,
    isHighlighted: Boolean,
    verticalBob: Float
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(142.dp)
            .graphicsLayer { translationY = verticalBob }
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xD9121829))
            .border(
                width = if (isHighlighted) 2.2.dp else 1.dp,
                color = if (isHighlighted) accentColor else Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(8.dp)
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = "$name virtual avatar",
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = accentColor,
            maxLines = 1
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ExplorerDialogueCard(
    line: ExplorerDialogueLine,
    isSpeakingNow: Boolean,
    onReplayLine: () -> Unit
) {
    val avatarRes = if (line.isZeus) {
        R.drawable.img_char_zeus_1794349924237
    } else {
        R.drawable.img_char_rain_cloud_1794349920532
    }
    val accent = if (line.isZeus) SignalAmber else ElectricCyan
    val borderCol = if (isSpeakingNow) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (line.isZeus) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.surface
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
            Image(
                painter = painterResource(id = avatarRes),
                contentDescription = "${line.speaker} portrait",
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, accent, CircleShape),
                contentScale = ContentScale.Crop
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (line.isZeus) "Zeus • 60lb Co-Explorer" else "Rain Cloud • 5'7\" Creator",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    IconButton(
                        onClick = onReplayLine,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Play ${line.speaker} voice line",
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
            text = "NANOBANANA SNAPSHOT: RAIN CLOUD & ZEUS AT ${title.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = SignalAmber
        )
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Generated scene of Rain Cloud and Zeus exploring $title",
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
