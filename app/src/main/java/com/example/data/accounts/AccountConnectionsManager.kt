package com.example.data.accounts

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import com.example.BuildConfig
import com.example.data.model.ServiceConnectionSyncDoc
import com.example.data.model.ServiceSubscriptionQuota
import com.example.data.model.YouTubeVideoItem
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CustomConnectedAccount(
    val id: String,
    val providerName: String,
    val handleOrEndpoint: String,
    val maskedCredentialPreview: String,
    val rawToken: String,
    val subscriptionTier: String = "Connected API",
    val quotaSummary: String = "Ready"
)

data class ConnectedAccountsState(
    val googleAccountEmail: String = "",
    val geminiConnected: Boolean = true,
    val geminiWorkspaceLabel: String = "Firebase AI Logic (Active)",
    val geminiTier: String = "Spark / Blaze Active",
    val geminiUsed: Int = 0,
    val geminiLimit: Int = 1500,
    val youtubeLinked: Boolean = false,
    val youtubeChannelTitle: String = "",
    val youtubeAccessToken: String = "",
    val youtubeTier: String = "YouTube Data v3 (10k/day)",
    val youtubeUsed: Int = 0,
    val youtubeLimit: Int = 10000,
    val youtubeChannelStatsNote: String = "",
    val claudeConnected: Boolean = false,
    val claudeAccountLabel: String = "",
    val claudeApiKey: String = "",
    val claudeTier: String = "Anthropic API / Claude Pro",
    val claudeUsed: Int = 0,
    val claudeLimit: Int = 1000,
    val claudeRateLimitNote: String = "",
    val sesameConnected: Boolean = false,
    val sesameHandle: String = "",
    val sesameEndpointOrKey: String = "",
    val sesameTier: String = "Sesame Voice Studio",
    val sesameUsed: Int = 0,
    val sesameLimit: Int = 500,
    val sunoConnected: Boolean = false,
    val sunoCreatorHandle: String = "",
    val sunoTier: String = "Suno Pro (2,500 Credits)",
    val sunoUsed: Int = 0,
    val sunoLimit: Int = 2500,
    val otherAccounts: List<CustomConnectedAccount> = emptyList(),
    val lastQuotaSyncLabel: String = "Local & Cloud Sync Ready"
) {
    val connectedServiceCount: Int
        get() = listOf(
            geminiConnected,
            youtubeLinked,
            claudeConnected,
            sesameConnected,
            sunoConnected
        ).count { it } + otherAccounts.size

    fun buildQuotaList(): List<ServiceSubscriptionQuota> = listOf(
        ServiceSubscriptionQuota(
            serviceKey = "gemini",
            serviceName = "Gemini AI Logic",
            tierName = geminiTier,
            usedUnits = geminiUsed,
            limitUnits = geminiLimit.coerceAtLeast(1),
            unitLabel = "req / day",
            resetWindowLabel = "Daily Pacific Midnight",
            isConnected = geminiConnected,
            liveTelemetryNote = geminiWorkspaceLabel
        ),
        ServiceSubscriptionQuota(
            serviceKey = "youtube",
            serviceName = "YouTube Data API v3",
            tierName = youtubeTier,
            usedUnits = youtubeUsed,
            limitUnits = youtubeLimit.coerceAtLeast(1),
            unitLabel = "units / day",
            resetWindowLabel = "Daily 10k Quota Reset",
            isConnected = youtubeLinked,
            liveTelemetryNote = youtubeChannelStatsNote.ifBlank {
                if (youtubeLinked) "Channel: $youtubeChannelTitle" else "Link Google OAuth for channel & liked videos"
            }
        ),
        ServiceSubscriptionQuota(
            serviceKey = "claude",
            serviceName = "Claude (Anthropic)",
            tierName = claudeTier,
            usedUnits = claudeUsed,
            limitUnits = claudeLimit.coerceAtLeast(1),
            unitLabel = "req / window",
            resetWindowLabel = "Rolling API Rate Window",
            isConnected = claudeConnected,
            liveTelemetryNote = claudeRateLimitNote.ifBlank {
                if (claudeConnected) claudeAccountLabel else "Paste sk-ant-... key or verify live headers"
            }
        ),
        ServiceSubscriptionQuota(
            serviceKey = "suno",
            serviceName = "Suno Music & Stems",
            tierName = sunoTier,
            usedUnits = sunoUsed,
            limitUnits = sunoLimit.coerceAtLeast(1),
            unitLabel = "credits / mo",
            resetWindowLabel = "Monthly Plan Renewal",
            isConnected = sunoConnected,
            liveTelemetryNote = if (sunoConnected) "@${sunoCreatorHandle.removePrefix("@")} • Background & Shuffle Ready" else "Link @handle + plan credits"
        ),
        ServiceSubscriptionQuota(
            serviceKey = "sesame",
            serviceName = "Sesame Voice Co-Host",
            tierName = sesameTier,
            usedUnits = sesameUsed,
            limitUnits = sesameLimit.coerceAtLeast(1),
            unitLabel = "turns / mo",
            resetWindowLabel = "Monthly Voice Session Cap",
            isConnected = sesameConnected,
            liveTelemetryNote = if (sesameConnected) "Handle: $sesameHandle" else "Built-in Maya/Miles/Nova active"
        )
    )
}

sealed interface YouTubeAuthOutcome {
    data class Authorized(val accessToken: String) : YouTubeAuthOutcome
    data class NeedsConsentResolution(val intentSender: IntentSender) : YouTubeAuthOutcome
    data class Failed(val message: String) : YouTubeAuthOutcome
}

object AccountConnectionsManager {
    private const val PREFS_NAME = "flowstack_connected_accounts"
    const val YOUTUBE_READONLY_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"

    private val _state = MutableStateFlow(ConnectedAccountsState())
    val state: StateFlow<ConnectedAccountsState> = _state.asStateFlow()

    fun ensureInitialized(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val firebaseEmail = try {
            Firebase.auth.currentUser?.email.orEmpty()
        } catch (_: Exception) {
            ""
        }
        val storedClaudeKey = prefs.getString("claude_api_key", "").orEmpty()
        val envClaudeKey = BuildConfig.ANTHROPIC_API_KEY.takeIf {
            it.isNotBlank() && it != "YOUR_ANTHROPIC_API_KEY"
        }.orEmpty()
        val effectiveClaudeKey = storedClaudeKey.ifBlank { envClaudeKey }
        val claudeLabel = prefs.getString("claude_label", "").orEmpty().ifBlank {
            if (envClaudeKey.isNotBlank()) "AI Studio Secret Key" else ""
        }

        val geminiLabel = prefs.getString("gemini_label", "Firebase AI Logic • App Check Verified").orEmpty()
        val geminiTier = prefs.getString("gemini_tier", "Spark / Blaze Active").orEmpty()
        val geminiUsed = prefs.getInt("gemini_used", 0)
        val geminiLimit = prefs.getInt("gemini_limit", 1500).coerceAtLeast(1)

        val ytToken = prefs.getString("youtube_access_token", "").orEmpty()
        val ytTitle = prefs.getString("youtube_channel_title", "").orEmpty()
        val ytTier = prefs.getString("youtube_tier", "YouTube Data v3 (10k/day)").orEmpty()
        val ytUsed = prefs.getInt("youtube_used", 0)
        val ytLimit = prefs.getInt("youtube_limit", 10000).coerceAtLeast(1)
        val ytStats = prefs.getString("youtube_stats_note", "").orEmpty()

        val claudeTier = prefs.getString("claude_tier", "Anthropic API / Claude Pro").orEmpty()
        val claudeUsed = prefs.getInt("claude_used", 0)
        val claudeLimit = prefs.getInt("claude_limit", 1000).coerceAtLeast(1)
        val claudeNote = prefs.getString("claude_rate_note", "").orEmpty()

        val sesameHandle = prefs.getString("sesame_handle", "").orEmpty()
        val sesameKey = prefs.getString("sesame_key", "").orEmpty()
        val sesameTier = prefs.getString("sesame_tier", "Sesame Voice Studio").orEmpty()
        val sesameUsed = prefs.getInt("sesame_used", 0)
        val sesameLimit = prefs.getInt("sesame_limit", 500).coerceAtLeast(1)

        val sunoHandle = prefs.getString("suno_handle", "").orEmpty()
        val sunoTier = prefs.getString("suno_tier", "Suno Pro (2,500 Credits)").orEmpty()
        val sunoUsed = prefs.getInt("suno_used", 0)
        val sunoLimit = prefs.getInt("suno_limit", 2500).coerceAtLeast(1)

        val syncStamp = prefs.getString("last_quota_sync_label", "Local & Cloud Sync Ready").orEmpty()

        val customJson = prefs.getString("other_accounts_json", "[]").orEmpty()
        val parsedOthers = parseCustomAccounts(customJson)

        _state.value = ConnectedAccountsState(
            googleAccountEmail = firebaseEmail,
            geminiConnected = true,
            geminiWorkspaceLabel = geminiLabel,
            geminiTier = geminiTier,
            geminiUsed = geminiUsed,
            geminiLimit = geminiLimit,
            youtubeLinked = ytToken.isNotBlank() || ytTitle.isNotBlank(),
            youtubeChannelTitle = ytTitle,
            youtubeAccessToken = ytToken,
            youtubeTier = ytTier,
            youtubeUsed = ytUsed,
            youtubeLimit = ytLimit,
            youtubeChannelStatsNote = ytStats,
            claudeConnected = effectiveClaudeKey.isNotBlank() || claudeLabel.isNotBlank(),
            claudeAccountLabel = claudeLabel,
            claudeApiKey = effectiveClaudeKey,
            claudeTier = claudeTier,
            claudeUsed = claudeUsed,
            claudeLimit = claudeLimit,
            claudeRateLimitNote = claudeNote,
            sesameConnected = sesameHandle.isNotBlank() || sesameKey.isNotBlank(),
            sesameHandle = sesameHandle,
            sesameEndpointOrKey = sesameKey,
            sesameTier = sesameTier,
            sesameUsed = sesameUsed,
            sesameLimit = sesameLimit,
            sunoConnected = sunoHandle.isNotBlank(),
            sunoCreatorHandle = sunoHandle,
            sunoTier = sunoTier,
            sunoUsed = sunoUsed,
            sunoLimit = sunoLimit,
            otherAccounts = parsedOthers,
            lastQuotaSyncLabel = syncStamp
        )
    }

    fun getActiveAnthropicKey(): String {
        val fromState = _state.value.claudeApiKey
        if (fromState.isNotBlank()) return fromState
        val envKey = BuildConfig.ANTHROPIC_API_KEY
        return if (envKey.isNotBlank() && envKey != "YOUR_ANTHROPIC_API_KEY") envKey else ""
    }

    fun readClipboardText(context: Context): String {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * One-tap Smart Connect from Clipboard: detects Anthropic keys (sk-ant-), OpenAI keys (sk-),
     * Hugging Face tokens (hf_), GitHub PATs (ghp_ / github_pat_), Suno URLs/handles, or YouTube URLs!
     */
    fun smartConnectFromClipboard(context: Context): Result<String> {
        val clip = readClipboardText(context)
        if (clip.isBlank()) {
            return Result.failure(IllegalArgumentException("Clipboard is empty. Copy an API key, @handle, or profile URL first."))
        }
        return when {
            clip.startsWith("sk-ant-", ignoreCase = true) -> {
                saveClaudeConnection(context, "Claude API (Clipboard)", clip)
                Result.success("Auto-detected & linked Anthropic Claude key from clipboard!")
            }
            clip.startsWith("hf_", ignoreCase = true) -> {
                addOrUpdateCustomAccount(context, "Hugging Face", "HF Hub Token", clip, "HF Pro / Inference")
                Result.success("Auto-detected & linked Hugging Face token from clipboard!")
            }
            clip.startsWith("ghp_", ignoreCase = true) || clip.startsWith("github_pat_", ignoreCase = true) -> {
                addOrUpdateCustomAccount(context, "GitHub", "GitHub Developer", clip, "GitHub REST v3")
                Result.success("Auto-detected & linked GitHub token from clipboard!")
            }
            clip.startsWith("pplx-", ignoreCase = true) -> {
                addOrUpdateCustomAccount(context, "Perplexity", "Sonar API", clip, "Perplexity Sonar")
                Result.success("Auto-detected & linked Perplexity API key from clipboard!")
            }
            clip.startsWith("sk-", ignoreCase = true) -> {
                addOrUpdateCustomAccount(context, "OpenAI", "OpenAI Platform", clip, "OpenAI API Tier")
                Result.success("Auto-detected & linked OpenAI / API key from clipboard!")
            }
            clip.contains("suno.com", ignoreCase = true) || clip.startsWith("@") -> {
                val handle = clip.substringAfterLast("/").removePrefix("@").ifBlank { clip }
                saveSunoConnection(context, "@$handle")
                Result.success("Linked Suno creator handle @$handle from clipboard!")
            }
            extractYouTubeVideoId(clip) != null -> {
                Result.success("Detected YouTube video URL in clipboard ($clip)—ready to import!")
            }
            else -> {
                Result.failure(IllegalArgumentException("Clipboard text didn't match a known key prefix (sk-ant-, sk-, hf_, ghp_, @handle). Select a provider card below to paste."))
            }
        }
    }

    fun openProviderLoginPortal(context: Context, providerKey: String) {
        val url = when (providerKey.lowercase(Locale.US)) {
            "claude", "anthropic" -> "https://console.anthropic.com/settings/keys"
            "suno" -> "https://suno.com/me"
            "sesame" -> "https://www.sesame.com"
            "youtube" -> "https://studio.youtube.com"
            "gemini" -> "https://aistudio.google.com"
            "openai" -> "https://platform.openai.com/api-keys"
            "hugging face", "huggingface" -> "https://huggingface.co/settings/tokens"
            "elevenlabs" -> "https://elevenlabs.io/app/settings/api-keys"
            "github" -> "https://github.com/settings/tokens"
            "perplexity" -> "https://www.perplexity.ai/settings/api"
            else -> "https://accounts.google.com"
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun recordServiceUsage(context: Context, serviceKey: String, unitsDelta: Int = 1) {
        if (unitsDelta <= 0) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prefKey = when (serviceKey.lowercase(Locale.US)) {
            "gemini" -> "gemini_used"
            "youtube" -> "youtube_used"
            "claude" -> "claude_used"
            "suno" -> "suno_used"
            "sesame" -> "sesame_used"
            else -> return
        }
        val next = (prefs.getInt(prefKey, 0) + unitsDelta).coerceAtLeast(0)
        prefs.edit()
            .putInt(prefKey, next)
            .putString("last_quota_sync_label", "Updated ${currentShortTime()}")
            .apply()
        ensureInitialized(context)
    }

    fun updateServiceSubscriptionPlan(
        context: Context,
        serviceKey: String,
        tierName: String,
        limitUnits: Int,
        resetUsedCounter: Boolean = false
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val safeLimit = limitUnits.coerceAtLeast(1)
        val editor = prefs.edit()
        when (serviceKey.lowercase(Locale.US)) {
            "gemini" -> {
                editor.putString("gemini_tier", tierName.trim())
                editor.putInt("gemini_limit", safeLimit)
                if (resetUsedCounter) editor.putInt("gemini_used", 0)
            }
            "youtube" -> {
                editor.putString("youtube_tier", tierName.trim())
                editor.putInt("youtube_limit", safeLimit)
                if (resetUsedCounter) editor.putInt("youtube_used", 0)
            }
            "claude" -> {
                editor.putString("claude_tier", tierName.trim())
                editor.putInt("claude_limit", safeLimit)
                if (resetUsedCounter) editor.putInt("claude_used", 0)
            }
            "suno" -> {
                editor.putString("suno_tier", tierName.trim())
                editor.putInt("suno_limit", safeLimit)
                if (resetUsedCounter) editor.putInt("suno_used", 0)
            }
            "sesame" -> {
                editor.putString("sesame_tier", tierName.trim())
                editor.putInt("sesame_limit", safeLimit)
                if (resetUsedCounter) editor.putInt("sesame_used", 0)
            }
        }
        editor.putString("last_quota_sync_label", "Plan synced ${currentShortTime()}")
        editor.apply()
        ensureInitialized(context)
    }

    /**
     * Merges Cloud Firestore `/service_connections/{uid}` subscription tiers, handles, and quota counters
     * without overwriting local secret tokens.
     */
    fun applyCloudSyncSnapshot(context: Context, cloudDoc: ServiceConnectionSyncDoc) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val localGeminiUsed = prefs.getInt("gemini_used", 0)
        val localYtUsed = prefs.getInt("youtube_used", 0)
        val localClaudeUsed = prefs.getInt("claude_used", 0)
        val localSunoUsed = prefs.getInt("suno_used", 0)
        val localSesameUsed = prefs.getInt("sesame_used", 0)

        prefs.edit().apply {
            if (cloudDoc.geminiTier.isNotBlank()) putString("gemini_tier", cloudDoc.geminiTier)
            putInt("gemini_used", maxOf(localGeminiUsed, cloudDoc.geminiUsed.toInt()))
            putInt("gemini_limit", cloudDoc.geminiLimit.toInt().coerceAtLeast(1))

            if (cloudDoc.youtubeChannelTitle.isNotBlank() && prefs.getString("youtube_channel_title", "").isNullOrBlank()) {
                putString("youtube_channel_title", cloudDoc.youtubeChannelTitle)
            }
            if (cloudDoc.youtubeTier.isNotBlank()) putString("youtube_tier", cloudDoc.youtubeTier)
            putInt("youtube_used", maxOf(localYtUsed, cloudDoc.youtubeUsed.toInt()))
            putInt("youtube_limit", cloudDoc.youtubeLimit.toInt().coerceAtLeast(1))

            if (cloudDoc.claudeLabel.isNotBlank() && prefs.getString("claude_label", "").isNullOrBlank()) {
                putString("claude_label", cloudDoc.claudeLabel)
            }
            if (cloudDoc.claudeTier.isNotBlank()) putString("claude_tier", cloudDoc.claudeTier)
            putInt("claude_used", maxOf(localClaudeUsed, cloudDoc.claudeUsed.toInt()))
            putInt("claude_limit", cloudDoc.claudeLimit.toInt().coerceAtLeast(1))

            if (cloudDoc.sunoHandle.isNotBlank() && prefs.getString("suno_handle", "").isNullOrBlank()) {
                putString("suno_handle", cloudDoc.sunoHandle)
            }
            if (cloudDoc.sunoTier.isNotBlank()) putString("suno_tier", cloudDoc.sunoTier)
            putInt("suno_used", maxOf(localSunoUsed, cloudDoc.sunoUsed.toInt()))
            putInt("suno_limit", cloudDoc.sunoLimit.toInt().coerceAtLeast(1))

            if (cloudDoc.sesameHandle.isNotBlank() && prefs.getString("sesame_handle", "").isNullOrBlank()) {
                putString("sesame_handle", cloudDoc.sesameHandle)
            }
            if (cloudDoc.sesameTier.isNotBlank()) putString("sesame_tier", cloudDoc.sesameTier)
            putInt("sesame_used", maxOf(localSesameUsed, cloudDoc.sesameUsed.toInt()))
            putInt("sesame_limit", cloudDoc.sesameLimit.toInt().coerceAtLeast(1))

            putString("last_quota_sync_label", "Cloud synced ${currentShortTime()}")
        }.apply()
        ensureInitialized(context)
    }

    fun toCloudSyncPayload(): Map<String, Any> {
        val s = _state.value
        val providers = buildList {
            if (s.geminiConnected) add("Gemini")
            if (s.youtubeLinked) add("YouTube")
            if (s.claudeConnected) add("Claude")
            if (s.sunoConnected) add("Suno")
            if (s.sesameConnected) add("Sesame")
            s.otherAccounts.forEach { add(it.providerName.take(50)) }
        }.distinct().take(12)

        return mapOf(
            "geminiTier" to s.geminiTier.take(80),
            "geminiUsed" to s.geminiUsed.toLong(),
            "geminiLimit" to s.geminiLimit.coerceAtLeast(1).toLong(),
            "youtubeChannelTitle" to s.youtubeChannelTitle.take(120),
            "youtubeTier" to s.youtubeTier.take(80),
            "youtubeUsed" to s.youtubeUsed.toLong(),
            "youtubeLimit" to s.youtubeLimit.coerceAtLeast(1).toLong(),
            "claudeLabel" to s.claudeAccountLabel.take(100),
            "claudeTier" to s.claudeTier.take(80),
            "claudeUsed" to s.claudeUsed.toLong(),
            "claudeLimit" to s.claudeLimit.coerceAtLeast(1).toLong(),
            "sunoHandle" to s.sunoCreatorHandle.take(100),
            "sunoTier" to s.sunoTier.take(80),
            "sunoUsed" to s.sunoUsed.toLong(),
            "sunoLimit" to s.sunoLimit.coerceAtLeast(1).toLong(),
            "sesameHandle" to s.sesameHandle.take(100),
            "sesameTier" to s.sesameTier.take(80),
            "sesameUsed" to s.sesameUsed.toLong(),
            "sesameLimit" to s.sesameLimit.coerceAtLeast(1).toLong(),
            "connectedProviders" to providers
        )
    }

    fun saveClaudeConnection(context: Context, label: String, apiKey: String, tierOverride: String? = null) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("claude_label", label.trim().ifBlank { "Claude Account" })
            putString("claude_api_key", apiKey.trim())
            if (!tierOverride.isNullOrBlank()) putString("claude_tier", tierOverride.trim())
            putString("last_quota_sync_label", "Claude linked ${currentShortTime()}")
        }.apply()
        ensureInitialized(context)
    }

    fun disconnectClaude(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove("claude_label")
            .remove("claude_api_key")
            .remove("claude_rate_note")
            .apply()
        ensureInitialized(context)
    }

    fun saveSesameConnection(context: Context, handle: String, endpointOrKey: String, tierOverride: String? = null) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("sesame_handle", handle.trim())
            putString("sesame_key", endpointOrKey.trim())
            if (!tierOverride.isNullOrBlank()) putString("sesame_tier", tierOverride.trim())
        }.apply()
        ensureInitialized(context)
    }

    fun disconnectSesame(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("sesame_handle").remove("sesame_key").apply()
        ensureInitialized(context)
    }

    fun saveGeminiLabel(context: Context, workspaceLabel: String, tierOverride: String? = null) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("gemini_label", workspaceLabel.trim().ifBlank { "Firebase AI Logic • App Check Verified" })
            if (!tierOverride.isNullOrBlank()) putString("gemini_tier", tierOverride.trim())
        }.apply()
        ensureInitialized(context)
    }

    fun saveSunoConnection(context: Context, creatorHandle: String, tierOverride: String? = null, creditLimit: Int? = null) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("suno_handle", creatorHandle.trim())
            if (!tierOverride.isNullOrBlank()) putString("suno_tier", tierOverride.trim())
            if (creditLimit != null && creditLimit > 0) putInt("suno_limit", creditLimit)
        }.apply()
        ensureInitialized(context)
    }

    fun disconnectSuno(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("suno_handle").apply()
        ensureInitialized(context)
    }

    fun saveYouTubeConnection(context: Context, accessToken: String, channelTitle: String, statsNote: String = "") {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("youtube_access_token", accessToken)
            putString("youtube_channel_title", channelTitle)
            if (statsNote.isNotBlank()) putString("youtube_stats_note", statsNote)
        }.apply()
        ensureInitialized(context)
    }

    fun disconnectYouTube(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove("youtube_access_token")
            .remove("youtube_channel_title")
            .remove("youtube_stats_note")
            .apply()
        ensureInitialized(context)
    }

    fun addOrUpdateCustomAccount(
        context: Context,
        providerName: String,
        handleOrEndpoint: String,
        tokenOrKey: String,
        subscriptionTier: String = "Connected API",
        quotaSummary: String = "Ready"
    ) {
        if (providerName.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parseCustomAccounts(prefs.getString("other_accounts_json", "[]").orEmpty()).toMutableList()
        current.removeAll { it.providerName.equals(providerName.trim(), ignoreCase = true) }
        val cleanToken = tokenOrKey.trim()
        val masked = when {
            cleanToken.length > 8 -> "${cleanToken.take(4)}••••${cleanToken.takeLast(4)}"
            cleanToken.isNotEmpty() -> "••••Connected"
            else -> "Handle Linked"
        }
        current.add(
            0,
            CustomConnectedAccount(
                id = UUID.randomUUID().toString(),
                providerName = providerName.trim(),
                handleOrEndpoint = handleOrEndpoint.trim(),
                maskedCredentialPreview = masked,
                rawToken = cleanToken,
                subscriptionTier = subscriptionTier,
                quotaSummary = quotaSummary
            )
        )
        prefs.edit().putString("other_accounts_json", serializeCustomAccounts(current)).apply()
        ensureInitialized(context)
    }

    fun removeCustomAccount(context: Context, accountId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parseCustomAccounts(prefs.getString("other_accounts_json", "[]").orEmpty())
            .filterNot { it.id == accountId }
        prefs.edit().putString("other_accounts_json", serializeCustomAccounts(current)).apply()
        ensureInitialized(context)
    }

    /**
     * Verifies Anthropic Claude API key AND extracts live HTTP rate-limit & token quota headers
     * (`anthropic-ratelimit-requests-limit`, `anthropic-ratelimit-requests-remaining`, `anthropic-ratelimit-tokens-remaining`).
     */
    suspend fun verifyClaudeApiKeyAndSyncQuota(context: Context, apiKey: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val clean = apiKey.trim()
                if (clean.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Enter or paste an Anthropic API key (sk-ant-...) first."))
                }
                val conn = (URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-api-key", clean)
                    setRequestProperty("anthropic-version", "2023-06-01")
                }
                val payload = JSONObject().apply {
                    put("model", "claude-sonnet-4-20250514")
                    put("max_tokens", 10)
                    put(
                        "messages",
                        JSONArray().put(
                            JSONObject().apply {
                                put("role", "user")
                                put("content", "Reply OK")
                            }
                        )
                    )
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
                val code = conn.responseCode
                val reqLimit = conn.getHeaderField("anthropic-ratelimit-requests-limit")?.toIntOrNull()
                val reqRem = conn.getHeaderField("anthropic-ratelimit-requests-remaining")?.toIntOrNull()
                val tokLimit = conn.getHeaderField("anthropic-ratelimit-tokens-limit")?.toIntOrNull()
                val tokRem = conn.getHeaderField("anthropic-ratelimit-tokens-remaining")?.toIntOrNull()

                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
                if (code in 200..299) {
                    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val note = buildString {
                        append("Claude Sonnet 4 Live")
                        if (reqLimit != null && reqRem != null) {
                            append(" • Req: $reqRem/$reqLimit left")
                        }
                        if (tokLimit != null && tokRem != null) {
                            append(" • Tokens: ${tokRem / 1000}k/${tokLimit / 1000}k")
                        }
                    }
                    prefs.edit().apply {
                        if (reqLimit != null && reqLimit > 0) {
                            putInt("claude_limit", reqLimit)
                            if (reqRem != null) putInt("claude_used", (reqLimit - reqRem).coerceAtLeast(0))
                        } else {
                            putInt("claude_used", prefs.getInt("claude_used", 0) + 1)
                        }
                        putString("claude_rate_note", note)
                        putString("last_quota_sync_label", "Claude quota synced ${currentShortTime()}")
                    }.apply()
                    ensureInitialized(context)
                    Result.success(note)
                } else {
                    Result.failure(IllegalStateException("Anthropic HTTP $code: ${body.take(180)}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun verifyClaudeApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val clean = apiKey.trim()
            if (clean.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Enter an Anthropic API key (sk-ant-...) first."))
            }
            val conn = (URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-api-key", clean)
                setRequestProperty("anthropic-version", "2023-06-01")
            }
            val payload = JSONObject().apply {
                put("model", "claude-sonnet-4-20250514")
                put("max_tokens", 10)
                put(
                    "messages",
                    JSONArray().put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", "Reply with OK.")
                        }
                    )
                )
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            if (code in 200..299) {
                Result.success("Claude Sonnet 4 verified and ready!")
            } else {
                Result.failure(IllegalStateException("Anthropic HTTP $code: ${body.take(180)}"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Live subscription & quota probe for custom accounts (ElevenLabs character quota, GitHub rate limits,
     * Hugging Face whoami tier, OpenAI models & rate-limit headers).
     */
    suspend fun syncCustomAccountSubscription(context: Context, account: CustomConnectedAccount): Result<String> =
        withContext(Dispatchers.IO) {
            if (account.rawToken.isBlank()) {
                return@withContext Result.success("${account.providerName}: Handle linked (add API token to query live quota).")
            }
            try {
                val pLower = account.providerName.lowercase(Locale.US)
                when {
                    pLower.contains("eleven") -> {
                        val conn = (URL("https://api.elevenlabs.io/v1/user/subscription").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 12_000
                            readTimeout = 12_000
                            setRequestProperty("xi-api-key", account.rawToken)
                        }
                        val code = conn.responseCode
                        if (code in 200..299) {
                            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                            val tier = json.optString("tier", "Standard")
                            val used = json.optInt("character_count", 0)
                            val limit = json.optInt("character_limit", 10000)
                            val summary = "$used / $limit chars"
                            addOrUpdateCustomAccount(context, account.providerName, account.handleOrEndpoint, account.rawToken, "ElevenLabs $tier", summary)
                            Result.success("ElevenLabs ($tier): $summary used.")
                        } else {
                            Result.failure(IllegalStateException("ElevenLabs HTTP $code"))
                        }
                    }
                    pLower.contains("github") -> {
                        val conn = (URL("https://api.github.com/rate_limit").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 12_000
                            readTimeout = 12_000
                            setRequestProperty("Authorization", "Bearer ${account.rawToken}")
                            setRequestProperty("Accept", "application/vnd.github+json")
                        }
                        val code = conn.responseCode
                        if (code in 200..299) {
                            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                            val core = json.optJSONObject("resources")?.optJSONObject("core")
                            val limit = core?.optInt("limit", 5000) ?: 5000
                            val rem = core?.optInt("remaining", limit) ?: limit
                            val summary = "$rem / $limit req left"
                            addOrUpdateCustomAccount(context, account.providerName, account.handleOrEndpoint, account.rawToken, "GitHub Auth Tier", summary)
                            Result.success("GitHub API: $summary")
                        } else {
                            Result.failure(IllegalStateException("GitHub HTTP $code"))
                        }
                    }
                    pLower.contains("hugging") -> {
                        val conn = (URL("https://huggingface.co/api/whoami-v2").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 12_000
                            readTimeout = 12_000
                            setRequestProperty("Authorization", "Bearer ${account.rawToken}")
                        }
                        val code = conn.responseCode
                        if (code in 200..299) {
                            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                            val name = json.optString("name", account.handleOrEndpoint)
                            val isPro = json.optBoolean("isPro", false)
                            val tier = if (isPro) "HF PRO Subscriber" else "HF Free Hub"
                            addOrUpdateCustomAccount(context, account.providerName, "@$name", account.rawToken, tier, "Token Verified")
                            Result.success("Hugging Face @$name ($tier) synced!")
                        } else {
                            Result.failure(IllegalStateException("Hugging Face HTTP $code"))
                        }
                    }
                    pLower.contains("openai") -> {
                        val conn = (URL("https://api.openai.com/v1/models").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 12_000
                            readTimeout = 12_000
                            setRequestProperty("Authorization", "Bearer ${account.rawToken}")
                        }
                        val code = conn.responseCode
                        if (code in 200..299) {
                            addOrUpdateCustomAccount(context, account.providerName, account.handleOrEndpoint, account.rawToken, "OpenAI Active API", "Verified Models Access")
                            Result.success("OpenAI API key verified & active!")
                        } else {
                            Result.failure(IllegalStateException("OpenAI HTTP $code"))
                        }
                    }
                    else -> Result.success("${account.providerName} credentials stored & ready.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // --- GOOGLE OAUTH2 AUTHORIZATION & YOUTUBE DATA API V3 ---
    suspend fun requestYouTubeAuthorization(activity: Activity): YouTubeAuthOutcome {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(YOUTUBE_READONLY_SCOPE)))
                .build()
            val result = Identity.getAuthorizationClient(activity).authorize(request).await()
            if (result.hasResolution()) {
                val pi = result.pendingIntent
                if (pi != null) {
                    YouTubeAuthOutcome.NeedsConsentResolution(pi.intentSender)
                } else {
                    YouTubeAuthOutcome.Failed("Google Authorization required consent but returned no PendingIntent.")
                }
            } else {
                val token = result.accessToken.orEmpty()
                if (token.isNotBlank()) {
                    YouTubeAuthOutcome.Authorized(token)
                } else {
                    YouTubeAuthOutcome.Failed("Google Authorization completed without an access token.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YouTubeAuthOutcome.Failed(e.localizedMessage ?: "Failed to authorize YouTube account.")
        }
    }

    fun extractTokenFromResolutionIntent(activity: Activity, data: Intent?): Result<String> {
        return try {
            val result = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
            val token = result.accessToken.orEmpty()
            if (token.isNotBlank()) {
                Result.success(token)
            } else {
                Result.failure(IllegalStateException("YouTube consent finished without granting an access token."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetches the authenticated user's YouTube channel title, subscriber/video counts, and uploaded + liked videos
     * via YouTube Data API v3 while tracking quota unit consumption.
     */
    suspend fun fetchMyYouTubeAccountVideos(
        accessToken: String,
        contextForQuota: Context? = null
    ): Result<Pair<String, List<YouTubeVideoItem>>> =
        withContext(Dispatchers.IO) {
            try {
                var unitsConsumed = 1 // channels.list = 1 unit
                val channelUrl = "https://www.googleapis.com/youtube/v3/channels?part=snippet,contentDetails,statistics&mine=true"
                val (chCode, chBody) = executeBearerGet(channelUrl, accessToken)
                if (chCode !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException(parseGoogleApiError(chCode, chBody))
                    )
                }

                val chJson = JSONObject(chBody)
                val channelItems = chJson.optJSONArray("items") ?: JSONArray()
                var channelTitle = "Linked YouTube Account"
                var statsNote = ""
                val collectedVideos = mutableListOf<YouTubeVideoItem>()

                if (channelItems.length() > 0) {
                    val firstChannel = channelItems.getJSONObject(0)
                    channelTitle = firstChannel.optJSONObject("snippet")?.optString("title").orEmpty()
                        .ifBlank { "My YouTube Channel" }
                    val statsObj = firstChannel.optJSONObject("statistics")
                    if (statsObj != null) {
                        val subs = statsObj.optString("subscriberCount", "0")
                        val vids = statsObj.optString("videoCount", "0")
                        statsNote = "$channelTitle • $subs subs • $vids videos"
                    }
                    val uploadsPlaylistId = firstChannel
                        .optJSONObject("contentDetails")
                        ?.optJSONObject("relatedPlaylists")
                        ?.optString("uploads")
                        .orEmpty()

                    if (uploadsPlaylistId.isNotBlank()) {
                        unitsConsumed += 1 // playlistItems.list = 1 unit
                        val plEnc = URLEncoder.encode(uploadsPlaylistId, "UTF-8")
                        val plUrl = "https://www.googleapis.com/youtube/v3/playlistItems?part=snippet,contentDetails&maxResults=20&playlistId=$plEnc"
                        val (plCode, plBody) = executeBearerGet(plUrl, accessToken)
                        if (plCode in 200..299) {
                            collectedVideos.addAll(parsePlaylistVideoItems(plBody, channelTitle))
                        }
                    }
                }

                if (collectedVideos.size < 10) {
                    unitsConsumed += 1 // videos.list = 1 unit
                    val likedUrl = "https://www.googleapis.com/youtube/v3/videos?part=snippet&myRating=like&maxResults=15"
                    val (lkCode, lkBody) = executeBearerGet(likedUrl, accessToken)
                    if (lkCode in 200..299) {
                        val liked = parseDirectVideoItems(lkBody)
                        val existingIds = collectedVideos.map { it.videoId }.toSet()
                        collectedVideos.addAll(liked.filterNot { it.videoId in existingIds })
                    }
                }

                if (contextForQuota != null) {
                    saveYouTubeConnection(contextForQuota, accessToken, channelTitle, statsNote)
                    recordServiceUsage(contextForQuota, "youtube", unitsConsumed)
                }

                Result.success(channelTitle to collectedVideos)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchYouTubeVideoByUrl(rawUrl: String): Result<YouTubeVideoItem> = withContext(Dispatchers.IO) {
        try {
            val videoId = extractYouTubeVideoId(rawUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Could not find a valid YouTube video ID in URL."))
            val canonicalWatchUrl = "https://www.youtube.com/watch?v=$videoId"
            val encoded = URLEncoder.encode(canonicalWatchUrl, "UTF-8")
            val oembedUrl = URL("https://www.youtube.com/oembed?url=$encoded&format=json")
            val conn = (oembedUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 12_000
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                val json = JSONObject(body)
                val title = json.optString("title", "YouTube Video ($videoId)")
                val author = json.optString("author_name", "YouTube Creator")
                val thumb = json.optString("thumbnail_url", "https://i.ytimg.com/vi/$videoId/hqdefault.jpg")
                Result.success(
                    YouTubeVideoItem(
                        videoId = videoId,
                        title = title,
                        channelTitle = author,
                        description = "YouTube Video by $author ($canonicalWatchUrl)",
                        publishedAt = "",
                        thumbnailUrl = thumb
                    )
                )
            } else {
                Result.success(
                    YouTubeVideoItem(
                        videoId = videoId,
                        title = "YouTube Video ($videoId)",
                        channelTitle = "YouTube",
                        description = canonicalWatchUrl,
                        publishedAt = "",
                        thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun extractYouTubeVideoId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null
        val patterns = listOf(
            Regex("(?:v=|/videos/|embed/|youtu\\.be/|/shorts/|/live/)([A-Za-z0-9_-]{11})"),
            Regex("^([A-Za-z0-9_-]{11})$")
        )
        for (regex in patterns) {
            val match = regex.find(trimmed)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    private fun executeBearerGet(urlStr: String, accessToken: String): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
        return code to body
    }

    private fun parseGoogleApiError(code: Int, rawBody: String): String {
        val reason = try {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return if (reason.isNotBlank()) {
            "YouTube API ($code): $reason"
        } else {
            "YouTube API HTTP $code. You can also paste any YouTube video URL directly below."
        }
    }

    private fun parsePlaylistVideoItems(rawBody: String, fallbackChannel: String): List<YouTubeVideoItem> {
        val items = JSONObject(rawBody).optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val obj = items.optJSONObject(idx) ?: return@mapNotNull null
            val snippet = obj.optJSONObject("snippet") ?: return@mapNotNull null
            val videoId = obj.optJSONObject("contentDetails")?.optString("videoId").orEmpty()
                .ifBlank { snippet.optJSONObject("resourceId")?.optString("videoId").orEmpty() }
            if (videoId.isBlank()) return@mapNotNull null
            val thumb = snippet.optJSONObject("thumbnails")
                ?.let { t -> t.optJSONObject("medium")?.optString("url") ?: t.optJSONObject("default")?.optString("url") }
                .orEmpty()
            YouTubeVideoItem(
                videoId = videoId,
                title = snippet.optString("title", "Untitled Video"),
                channelTitle = snippet.optString("videoOwnerChannelTitle").ifBlank { fallbackChannel },
                description = snippet.optString("description", ""),
                publishedAt = snippet.optString("publishedAt", "").take(10),
                thumbnailUrl = thumb
            )
        }
    }

    private fun parseDirectVideoItems(rawBody: String): List<YouTubeVideoItem> {
        val items = JSONObject(rawBody).optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { idx ->
            val obj = items.optJSONObject(idx) ?: return@mapNotNull null
            val videoId = obj.optString("id")
            val snippet = obj.optJSONObject("snippet") ?: return@mapNotNull null
            if (videoId.isBlank()) return@mapNotNull null
            val thumb = snippet.optJSONObject("thumbnails")
                ?.let { t -> t.optJSONObject("medium")?.optString("url") ?: t.optJSONObject("default")?.optString("url") }
                .orEmpty()
            YouTubeVideoItem(
                videoId = videoId,
                title = snippet.optString("title", "Liked Video"),
                channelTitle = snippet.optString("channelTitle", "YouTube"),
                description = snippet.optString("description", ""),
                publishedAt = snippet.optString("publishedAt", "").take(10),
                thumbnailUrl = thumb
            )
        }
    }

    private fun parseCustomAccounts(jsonStr: String): List<CustomConnectedAccount> {
        return try {
            val arr = JSONArray(jsonStr)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                CustomConnectedAccount(
                    id = o.optString("id"),
                    providerName = o.optString("providerName"),
                    handleOrEndpoint = o.optString("handleOrEndpoint"),
                    maskedCredentialPreview = o.optString("maskedCredentialPreview"),
                    rawToken = o.optString("rawToken"),
                    subscriptionTier = o.optString("subscriptionTier", "Connected API"),
                    quotaSummary = o.optString("quotaSummary", "Ready")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeCustomAccounts(list: List<CustomConnectedAccount>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("providerName", item.providerName)
                    put("handleOrEndpoint", item.handleOrEndpoint)
                    put("maskedCredentialPreview", item.maskedCredentialPreview)
                    put("rawToken", item.rawToken)
                    put("subscriptionTier", item.subscriptionTier)
                    put("quotaSummary", item.quotaSummary)
                }
            )
        }
        return arr.toString()
    }

    private fun currentShortTime(): String =
        SimpleDateFormat("h:mm a", Locale.US).format(Date())
}
