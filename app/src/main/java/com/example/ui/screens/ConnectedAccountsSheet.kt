package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.accounts.AccountConnectionsManager
import com.example.data.accounts.YouTubeAuthOutcome
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConnectedAccountsSheet(
    viewModel: StudioViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(context) {
        AccountConnectionsManager.ensureInitialized(context)
    }

    val accountsState by AccountConnectionsManager.state.collectAsStateWithLifecycle()
    val youtubeVideos by viewModel.youtubeVideos.collectAsStateWithLifecycle()
    val youtubeFetchState by viewModel.youtubeFetchState.collectAsStateWithLifecycle()

    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isVerifyingClaude by remember { mutableStateOf(false) }
    var isAuthorizingYouTube by remember { mutableStateOf(false) }

    var claudeLabel by rememberSaveable { mutableStateOf(accountsState.claudeAccountLabel.ifBlank { "My Claude Pro / API" }) }
    var claudeKeyInput by rememberSaveable { mutableStateOf("") }

    var sesameHandleInput by rememberSaveable { mutableStateOf(accountsState.sesameHandle) }
    var sesameKeyInput by rememberSaveable { mutableStateOf("") }

    var sunoHandleInput by rememberSaveable { mutableStateOf(accountsState.sunoCreatorHandle) }
    var geminiLabelInput by rememberSaveable { mutableStateOf(accountsState.geminiWorkspaceLabel) }

    var customProviderInput by rememberSaveable { mutableStateOf("OpenAI") }
    var customHandleInput by rememberSaveable { mutableStateOf("") }
    var customTokenInput by rememberSaveable { mutableStateOf("") }
    var quickYouTubeUrl by rememberSaveable { mutableStateOf("") }

    val youtubeConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        isAuthorizingYouTube = false
        if (result.resultCode == Activity.RESULT_OK && activity != null) {
            AccountConnectionsManager.extractTokenFromResolutionIntent(activity, result.data).fold(
                onSuccess = { token ->
                    AccountConnectionsManager.saveYouTubeConnection(context, token, "Linked YouTube Account")
                    statusBanner = "YouTube authorized! Loading your channel & liked videos..."
                    viewModel.refreshLinkedYouTubeVideos(context, overrideAccessToken = token)
                },
                onFailure = { err ->
                    statusBanner = err.localizedMessage ?: "YouTube authorization was cancelled."
                }
            )
        } else {
            statusBanner = "YouTube consent cancelled. You can retry anytime or paste YouTube URLs directly."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("connected_accounts_sheet")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "CONNECTED ACCOUNTS & INTEGRATIONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = "Link YouTube, Claude, Sesame, Gemini, Suno & Custom Accounts",
                        style = MaterialTheme.typography.titleLarge
                    )
                    statusBanner?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MintSuccess)
                    }
                }
            }

            // 1. YouTube Account Linking & Video Picker
            item {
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = SignalAmber)
                                Column {
                                    Text("YouTube Account", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (accountsState.youtubeLinked) {
                                            "Linked: ${accountsState.youtubeChannelTitle.ifBlank { "YouTube Channel" }}"
                                        } else {
                                            "Link Google OAuth (youtube.readonly) to choose videos from your account"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (accountsState.youtubeLinked) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (accountsState.youtubeLinked) {
                                IconButton(
                                    onClick = {
                                        AccountConnectionsManager.disconnectYouTube(context)
                                        statusBanner = "Disconnected YouTube account."
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.LinkOff, contentDescription = "Disconnect YouTube")
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (activity == null) {
                                        statusBanner = "Activity context unavailable for OAuth prompt."
                                        return@Button
                                    }
                                    isAuthorizingYouTube = true
                                    scope.launch {
                                        when (val out = AccountConnectionsManager.requestYouTubeAuthorization(activity)) {
                                            is YouTubeAuthOutcome.Authorized -> {
                                                isAuthorizingYouTube = false
                                                AccountConnectionsManager.saveYouTubeConnection(context, out.accessToken, "Linked YouTube Account")
                                                viewModel.refreshLinkedYouTubeVideos(context, out.accessToken)
                                            }
                                            is YouTubeAuthOutcome.NeedsConsentResolution -> {
                                                youtubeConsentLauncher.launch(
                                                    IntentSenderRequest.Builder(out.intentSender).build()
                                                )
                                            }
                                            is YouTubeAuthOutcome.Failed -> {
                                                isAuthorizingYouTube = false
                                                statusBanner = out.message
                                            }
                                        }
                                    }
                                },
                                enabled = !isAuthorizingYouTube,
                                modifier = Modifier.weight(1f).testTag("link_youtube_oauth_button")
                            ) {
                                if (isAuthorizingYouTube || youtubeFetchState is TaskUiState.Running) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(if (accountsState.youtubeLinked) "Refresh My Videos" else "Link YouTube Account")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = quickYouTubeUrl,
                                onValueChange = { quickYouTubeUrl = it },
                                label = { Text("Or paste YouTube video URL to import & save") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("youtube_quick_url_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    if (quickYouTubeUrl.isNotBlank()) {
                                        val urlToResolve = quickYouTubeUrl.trim()
                                        quickYouTubeUrl = ""
                                        viewModel.resolveSingleYouTubeUrl(urlToResolve) { resolved ->
                                            viewModel.saveItemToResearchVault(
                                                title = resolved.title,
                                                sourceType = "YOUTUBE_VIDEO",
                                                urlOrUri = resolved.watchUrl,
                                                notesOrTranscript = "Channel: ${resolved.channelTitle}\n${resolved.description}",
                                                tags = listOf("youtube", "video")
                                            )
                                            statusBanner = "Saved '${resolved.title}' to Research Vault!"
                                        }
                                    }
                                },
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("Save Link")
                            }
                        }

                        if (youtubeFetchState is TaskUiState.Error) {
                            Text(
                                text = (youtubeFetchState as TaskUiState.Error).message,
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalAmber
                            )
                        }

                        if (youtubeVideos.isNotEmpty()) {
                            Text(
                                text = "YOUR YOUTUBE VIDEOS (TAP TO SAVE TO RESEARCH VAULT)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(youtubeVideos, key = { it.videoId }) { yt ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.width(230.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(yt.title, style = MaterialTheme.typography.labelMedium, maxLines = 2)
                                            Text(yt.channelTitle, style = MaterialTheme.typography.labelSmall, color = SignalAmber, maxLines = 1)
                                            FilledTonalButton(
                                                onClick = {
                                                    viewModel.saveItemToResearchVault(
                                                        title = yt.title,
                                                        sourceType = "YOUTUBE_VIDEO",
                                                        urlOrUri = yt.watchUrl,
                                                        notesOrTranscript = "Channel: ${yt.channelTitle}\n${yt.description}",
                                                        tags = listOf("youtube", "account-video")
                                                    )
                                                    statusBanner = "Saved '${yt.title.take(28)}' to Research Vault!"
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Save to Vault")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Claude Account Connection
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = ElectricCyan)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Claude (Anthropic)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (accountsState.claudeConnected) "Connected (${accountsState.claudeAccountLabel.ifBlank { "Active Key" }})"
                                    else "Connect your Anthropic API key for Claude Sonnet 4 in Stacker & Code Workbench",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (accountsState.claudeConnected) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (accountsState.claudeConnected) {
                                IconButton(
                                    onClick = { AccountConnectionsManager.disconnectClaude(context) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.LinkOff, contentDescription = "Disconnect Claude")
                                }
                            }
                        }
                        OutlinedTextField(
                            value = claudeLabel,
                            onValueChange = { claudeLabel = it },
                            label = { Text("Account Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = claudeKeyInput,
                            onValueChange = { claudeKeyInput = it },
                            label = { Text("Anthropic API Key (sk-ant-...)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth().testTag("claude_api_key_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (claudeKeyInput.isNotBlank()) {
                                        AccountConnectionsManager.saveClaudeConnection(context, claudeLabel, claudeKeyInput)
                                        claudeKeyInput = ""
                                        statusBanner = "Claude account saved!"
                                    }
                                },
                                enabled = claudeKeyInput.isNotBlank(),
                                modifier = Modifier.weight(1f).testTag("save_claude_account_button")
                            ) {
                                Text("Connect Claude")
                            }
                            OutlinedButton(
                                onClick = {
                                    val keyToTest = claudeKeyInput.ifBlank { AccountConnectionsManager.getActiveAnthropicKey() }
                                    isVerifyingClaude = true
                                    scope.launch {
                                        val res = AccountConnectionsManager.verifyClaudeApiKey(keyToTest)
                                        isVerifyingClaude = false
                                        statusBanner = res.fold(
                                            onSuccess = {
                                                if (claudeKeyInput.isNotBlank()) {
                                                    AccountConnectionsManager.saveClaudeConnection(context, claudeLabel, claudeKeyInput)
                                                    claudeKeyInput = ""
                                                }
                                                it
                                            },
                                            onFailure = { it.localizedMessage ?: "Claude verification failed." }
                                        )
                                    }
                                },
                                enabled = !isVerifyingClaude && (claudeKeyInput.isNotBlank() || accountsState.claudeConnected),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isVerifyingClaude) "Verifying..." else "Verify Key")
                            }
                        }
                    }
                }
            }

            // 3. Gemini, Sesame & Suno Accounts
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MintSuccess)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Gemini Account & Workspace", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Signed in as ${accountsState.googleAccountEmail.ifBlank { "Google Account" }} • ${accountsState.geminiWorkspaceLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MintSuccess
                                )
                            }
                            Icon(Icons.Default.CheckCircle, contentDescription = "Gemini Active", tint = MintSuccess)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = geminiLabelInput,
                                onValueChange = { geminiLabelInput = it },
                                label = { Text("Gemini Workspace Label") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(onClick = {
                                AccountConnectionsManager.saveGeminiLabel(context, geminiLabelInput)
                                statusBanner = "Updated Gemini workspace label."
                            }) {
                                Text("Update")
                            }
                        }

                        // Sesame Account
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = ElectricCyan)
                            Text(
                                text = if (accountsState.sesameConnected) "Sesame Connected (${accountsState.sesameHandle})" else "Sesame Voice Account",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (accountsState.sesameConnected) MintSuccess else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sesameHandleInput,
                                onValueChange = { sesameHandleInput = it },
                                label = { Text("Sesame Handle / Studio ID") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = sesameKeyInput,
                                onValueChange = { sesameKeyInput = it },
                                label = { Text("Endpoint or Token (Optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                AccountConnectionsManager.saveSesameConnection(context, sesameHandleInput, sesameKeyInput)
                                sesameKeyInput = ""
                                statusBanner = "Connected Sesame profile!"
                            },
                            enabled = sesameHandleInput.isNotBlank() || sesameKeyInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("save_sesame_account_button")
                        ) {
                            Text("Connect Sesame Account")
                        }

                        // Suno Account
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = SignalAmber)
                            Text(
                                text = if (accountsState.sunoConnected) "Suno Creator Linked (@${accountsState.sunoCreatorHandle.removePrefix("@")})" else "Suno Creator Profile",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (accountsState.sunoConnected) MintSuccess else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = sunoHandleInput,
                                onValueChange = { sunoHandleInput = it },
                                label = { Text("Suno @handle") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    AccountConnectionsManager.saveSunoConnection(context, sunoHandleInput)
                                    statusBanner = "Linked Suno creator handle!"
                                },
                                enabled = sunoHandleInput.isNotBlank(),
                                modifier = Modifier.testTag("save_suno_account_button")
                            ) {
                                Text("Link Suno")
                            }
                        }
                    }
                }
            }

            // 4. Other Custom Accounts (OpenAI, Hugging Face, ElevenLabs, GitHub, etc.)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AddLink, contentDescription = null, tint = ElectricCyan)
                            Text("Connect Other Accounts & APIs", style = MaterialTheme.typography.titleMedium)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("OpenAI", "Hugging Face", "ElevenLabs", "GitHub", "Discord", "Perplexity").forEach { preset ->
                                AssistChip(
                                    onClick = { customProviderInput = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customProviderInput,
                                onValueChange = { customProviderInput = it },
                                label = { Text("Provider Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customHandleInput,
                                onValueChange = { customHandleInput = it },
                                label = { Text("Username / Endpoint") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = customTokenInput,
                            onValueChange = { customTokenInput = it },
                            label = { Text("API Key / Token (Optional)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                AccountConnectionsManager.addOrUpdateCustomAccount(
                                    context = context,
                                    providerName = customProviderInput,
                                    handleOrEndpoint = customHandleInput,
                                    tokenOrKey = customTokenInput
                                )
                                customHandleInput = ""
                                customTokenInput = ""
                                statusBanner = "Connected $customProviderInput!"
                            },
                            enabled = customProviderInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("add_custom_account_button")
                        ) {
                            Text("Connect $customProviderInput Account")
                        }

                        accountsState.otherAccounts.forEach { acct ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(acct.providerName, style = MaterialTheme.typography.labelLarge, color = MintSuccess)
                                        Text(
                                            text = "${acct.handleOrEndpoint.ifBlank { "Account" }} • ${acct.maskedCredentialPreview}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    IconButton(
                                        onClick = { AccountConnectionsManager.removeCustomAccount(context, acct.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove ${acct.providerName}")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
