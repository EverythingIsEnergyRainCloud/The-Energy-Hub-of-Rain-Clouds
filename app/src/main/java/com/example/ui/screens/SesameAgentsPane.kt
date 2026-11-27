package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.accounts.AccountConnectionsManager
import com.example.data.model.SesameChatTurn
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState
import java.util.Locale

private data class SesamePersona(
    val name: String,
    val badge: String,
    val stylePrompt: String,
    val pitch: Float,
    val speechRate: Float
)

private val SESAME_PERSONAS = listOf(
    SesamePersona(
        name = "Maya",
        badge = "Maya • Warm & Curious",
        stylePrompt = "warm, empathetic, curious conversational presence co-host with effortless human cadence and gentle humor",
        pitch = 1.06f,
        speechRate = 1.02f
    ),
    SesamePersona(
        name = "Miles",
        badge = "Miles • Sharp Tech Co-Host",
        stylePrompt = "witty, analytical podcast co-host who unpacks AI workflows, creator strategy, and tech trends with crisp clarity",
        pitch = 0.92f,
        speechRate = 1.05f
    ),
    SesamePersona(
        name = "Nova",
        badge = "Nova • Calm Studio Producer",
        stylePrompt = "grounded, reassuring off-camera voiceover director who helps creators shape engaging hooks without live-stream pressure",
        pitch = 1.0f,
        speechRate = 0.96f
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SesameAgentsPane(
    viewModel: StudioViewModel,
    onOpenAccountsSheet: () -> Unit = {},
    onJumpToTaskChain: () -> Unit = {}
) {
    val context = LocalContext.current
    val turns by viewModel.sesameTurns.collectAsStateWithLifecycle()
    val taskState by viewModel.sesameTaskState.collectAsStateWithLifecycle()
    val latestOverload by viewModel.latestOverloadResult.collectAsStateWithLifecycle()
    val accountsState by AccountConnectionsManager.state.collectAsStateWithLifecycle()

    var selectedPersonaIndex by rememberSaveable { mutableIntStateOf(0) }
    val activePersona = SESAME_PERSONAS[selectedPersonaIndex]

    var messageDraft by rememberSaveable { mutableStateOf("") }
    var autoSpeakReplies by rememberSaveable { mutableStateOf(true) }
    var speechError by remember { mutableStateOf<String?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    val ttsEngine = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
                ttsReady = true
            }
        }
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            ttsEngine.stop()
            ttsEngine.shutdown()
        }
    }

    fun speakUtterance(text: String, persona: SesamePersona) {
        if (!ttsReady) return
        ttsEngine.setPitch(persona.pitch)
        ttsEngine.setSpeechRate(persona.speechRate)
        ttsEngine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sesame_${System.currentTimeMillis()}")
    }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenList = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val recognized = spokenList?.firstOrNull()?.trim().orEmpty()
            if (recognized.isNotBlank()) {
                speechError = null
                viewModel.sendSesameVoiceTurn(
                    personaName = "${activePersona.name} (Sesame Co-Host)",
                    personaStyle = activePersona.stylePrompt,
                    userText = recognized,
                    onAgentSpokenReply = { reply ->
                        if (autoSpeakReplies) speakUtterance(reply, activePersona)
                    }
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sesame_agents_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(NeuralViolet.copy(alpha = 0.24f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = "Sesame Conversational Presence",
                                    tint = ElectricCyan
                                )
                            }
                            Column {
                                Text(
                                    text = "SESAME VOICE AGENTS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "Conversational Studio Co-Hosts",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                ttsEngine.stop()
                                viewModel.resetSesameConversation("${activePersona.name} (Sesame Co-Host)")
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sesame_reset_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset Sesame session")
                        }
                    }

                    Text(
                        text = "Rehearse off-screen podcast banter, unpack long-video takeaways aloud, or co-develop scripts with expressive multi-turn voice presence.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (accountsState.sesameConnected) {
                                "Sesame Linked: ${accountsState.sesameHandle.ifBlank { "Studio Voice" }} • ${accountsState.sesameUsed}/${accountsState.sesameLimit} turns"
                            } else {
                                "Sesame Voice Quota: ${accountsState.sesameUsed}/${accountsState.sesameLimit} studio turns"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (accountsState.sesameConnected) MintSuccess else SignalAmber,
                            modifier = Modifier.weight(1f)
                        )
                        AssistChip(
                            onClick = onOpenAccountsSheet,
                            label = { Text(if (accountsState.sesameConnected) "Sync / Manage" else "Connect Sesame") },
                            modifier = Modifier.testTag("sesame_connect_account_chip")
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SESAME_PERSONAS.forEachIndexed { idx, persona ->
                            FilterChip(
                                selected = selectedPersonaIndex == idx,
                                onClick = { selectedPersonaIndex = idx },
                                label = { Text(persona.badge) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.RecordVoiceOver,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("sesame_persona_${persona.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(
                                checked = autoSpeakReplies,
                                onCheckedChange = { enabled ->
                                    autoSpeakReplies = enabled
                                    if (!enabled) ttsEngine.stop()
                                },
                                modifier = Modifier.testTag("sesame_autospeak_switch")
                            )
                            Text("Auto-speak ${activePersona.name}'s voice replies", style = MaterialTheme.typography.bodySmall)
                        }

                        FilledTonalButton(
                            onClick = { ttsEngine.stop() },
                            modifier = Modifier.testTag("sesame_stop_voice_button")
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop speaking", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mute")
                        }
                    }

                    // Quick starter prompts (including grounding on latest Overload Digest if available)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = {
                                val starter = latestOverload?.let {
                                    "Let's co-host a 60-second intro unpacking these trends: ${it.emergingTrends.joinToString()}."
                                } ?: "Help me turn my messy video notes into a calm, punchy off-camera opening hook."
                                messageDraft = starter
                            },
                            label = { Text("Co-Host Video Hook") }
                        )
                        AssistChip(
                            onClick = {
                                messageDraft = "Ask me 2 sharp interview questions as my podcast co-host so I can record natural answers."
                            },
                            label = { Text("Interview Me Off-Camera") }
                        )
                        val latestAgentTurn = turns.lastOrNull { !it.isUser }
                        if (latestAgentTurn != null) {
                            AssistChip(
                                onClick = {
                                    viewModel.sendContentIntoWorkflowChain(
                                        sourceLabel = "Sesame Voice (${latestAgentTurn.speaker})",
                                        contentBody = latestAgentTurn.message
                                    )
                                    onJumpToTaskChain()
                                },
                                label = { Text("Send Reply to Task Chain") },
                                modifier = Modifier.testTag("sesame_send_to_chain_chip")
                            )
                        }
                    }
                }
            }
        }

        // Conversation Turns
        items(turns, key = { it.id }) { turn ->
            SesameTurnBubble(
                turn = turn,
                onReplayVoice = { speakUtterance(turn.message, activePersona) }
            )
        }

        // Voice & Text Composer Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (taskState is TaskUiState.Running) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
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

                    speechError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalAmber
                        )
                    }

                    OutlinedTextField(
                        value = messageDraft,
                        onValueChange = { messageDraft = it },
                        label = { Text("Talk or type to ${activePersona.name}...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sesame_message_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak naturally to ${activePersona.name}...")
                                }
                                try {
                                    speechRecognizerLauncher.launch(intent)
                                } catch (_: ActivityNotFoundException) {
                                    speechError = "Voice input isn't available on this device; type your turn above."
                                }
                            },
                            enabled = taskState !is TaskUiState.Running,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("sesame_push_to_talk_button")
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Push to talk")
                            Spacer(Modifier.width(6.dp))
                            Text("Speak")
                        }

                        Button(
                            onClick = {
                                val textToSend = messageDraft.trim()
                                if (textToSend.isNotBlank()) {
                                    messageDraft = ""
                                    viewModel.sendSesameVoiceTurn(
                                        personaName = "${activePersona.name} (Sesame Co-Host)",
                                        personaStyle = activePersona.stylePrompt,
                                        userText = textToSend,
                                        onAgentSpokenReply = { reply ->
                                            if (autoSpeakReplies) speakUtterance(reply, activePersona)
                                        }
                                    )
                                }
                            },
                            enabled = taskState !is TaskUiState.Running && messageDraft.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("sesame_send_turn_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Sesame agent")
                            Spacer(Modifier.width(8.dp))
                            Text("Send Turn")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SesameTurnBubble(
    turn: SesameChatTurn,
    onReplayVoice: () -> Unit
) {
    val containerColor = if (turn.isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val labelColor = if (turn.isUser) SignalAmber else MintSuccess

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = turn.speaker,
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor
                )
                if (!turn.isUser) {
                    IconButton(
                        onClick = onReplayVoice,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Speak ${turn.speaker} reply aloud",
                            tint = ElectricCyan
                        )
                    }
                }
            }
            Text(
                text = turn.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
