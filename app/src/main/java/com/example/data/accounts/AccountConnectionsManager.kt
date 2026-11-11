package com.example.data.accounts

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.example.BuildConfig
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
import java.util.UUID

data class CustomConnectedAccount(
    val id: String,
    val providerName: String,
    val handleOrEndpoint: String,
    val maskedCredentialPreview: String,
    val rawToken: String
)

data class ConnectedAccountsState(
    val googleAccountEmail: String = "",
    val geminiConnected: Boolean = true,
    val geminiWorkspaceLabel: String = "Firebase AI Logic (Active)",
    val youtubeLinked: Boolean = false,
    val youtubeChannelTitle: String = "",
    val youtubeAccessToken: String = "",
    val claudeConnected: Boolean = false,
    val claudeAccountLabel: String = "",
    val claudeApiKey: String = "",
    val sesameConnected: Boolean = false,
    val sesameHandle: String = "",
    val sesameEndpointOrKey: String = "",
    val sunoConnected: Boolean = false,
    val sunoCreatorHandle: String = "",
    val otherAccounts: List<CustomConnectedAccount> = emptyList()
)

sealed interface YouTubeAuthOutcome {
    data class Authorized(val accessToken: String) : YouTubeAuthOutcome
    data class NeedsConsentResolution(val intentSender: IntentSender) : YouTubeAuthOutcome
    data class Failed(val message: String) : YouTubeAuthOutcome
}

object AccountConnectionsManager {
    private const val PREFS_NAME = "flowstack_connected_accounts"
    const val YOUTUBE_READONLY_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"

    @Volatile
    private var initialized = false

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
        val ytToken = prefs.getString("youtube_access_token", "").orEmpty()
        val ytTitle = prefs.getString("youtube_channel_title", "").orEmpty()

        val sesameHandle = prefs.getString("sesame_handle", "").orEmpty()
        val sesameKey = prefs.getString("sesame_key", "").orEmpty()

        val sunoHandle = prefs.getString("suno_handle", "").orEmpty()

        val customJson = prefs.getString("other_accounts_json", "[]").orEmpty()
        val parsedOthers = parseCustomAccounts(customJson)

        _state.value = ConnectedAccountsState(
            googleAccountEmail = firebaseEmail,
            geminiConnected = true,
            geminiWorkspaceLabel = geminiLabel,
            youtubeLinked = ytToken.isNotBlank() || ytTitle.isNotBlank(),
            youtubeChannelTitle = ytTitle,
            youtubeAccessToken = ytToken,
            claudeConnected = effectiveClaudeKey.isNotBlank(),
            claudeAccountLabel = claudeLabel,
            claudeApiKey = effectiveClaudeKey,
            sesameConnected = sesameHandle.isNotBlank() || sesameKey.isNotBlank(),
            sesameHandle = sesameHandle,
            sesameEndpointOrKey = sesameKey,
            sunoConnected = sunoHandle.isNotBlank(),
            sunoCreatorHandle = sunoHandle,
            otherAccounts = parsedOthers
        )
        initialized = true
    }

    fun getActiveAnthropicKey(): String {
        val fromState = _state.value.claudeApiKey
        if (fromState.isNotBlank()) return fromState
        val envKey = BuildConfig.ANTHROPIC_API_KEY
        return if (envKey.isNotBlank() && envKey != "YOUR_ANTHROPIC_API_KEY") envKey else ""
    }

    fun saveClaudeConnection(context: Context, label: String, apiKey: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("claude_label", label.trim())
            .putString("claude_api_key", apiKey.trim())
            .apply()
        ensureInitialized(context)
    }

    fun disconnectClaude(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove("claude_label")
            .remove("claude_api_key")
            .apply()
        ensureInitialized(context)
    }

    fun saveSesameConnection(context: Context, handle: String, endpointOrKey: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("sesame_handle", handle.trim())
            .putString("sesame_key", endpointOrKey.trim())
            .apply()
        ensureInitialized(context)
    }

    fun disconnectSesame(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("sesame_handle").remove("sesame_key").apply()
        ensureInitialized(context)
    }

    fun saveGeminiLabel(context: Context, workspaceLabel: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("gemini_label", workspaceLabel.trim().ifBlank { "Firebase AI Logic • App Check Verified" })
            .apply()
        ensureInitialized(context)
    }

    fun saveSunoConnection(context: Context, creatorHandle: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("suno_handle", creatorHandle.trim()).apply()
        ensureInitialized(context)
    }

    fun disconnectSuno(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("suno_handle").apply()
        ensureInitialized(context)
    }

    fun saveYouTubeConnection(context: Context, accessToken: String, channelTitle: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("youtube_access_token", accessToken)
            .putString("youtube_channel_title", channelTitle)
            .apply()
        ensureInitialized(context)
    }

    fun disconnectYouTube(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove("youtube_access_token")
            .remove("youtube_channel_title")
            .apply()
        ensureInitialized(context)
    }

    fun addOrUpdateCustomAccount(
        context: Context,
        providerName: String,
        handleOrEndpoint: String,
        tokenOrKey: String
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
                rawToken = cleanToken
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
                put("max_tokens", 12)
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
     * Fetches the authenticated user's YouTube channel title + uploaded videos (and liked videos fallback)
     * via the official YouTube Data API v3.
     */
    suspend fun fetchMyYouTubeAccountVideos(accessToken: String): Result<Pair<String, List<YouTubeVideoItem>>> =
        withContext(Dispatchers.IO) {
            try {
                // 1. Fetch user's YouTube channel & uploads playlist
                val channelUrl = "https://www.googleapis.com/youtube/v3/channels?part=snippet,contentDetails&mine=true"
                val (chCode, chBody) = executeBearerGet(channelUrl, accessToken)
                if (chCode !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException(parseGoogleApiError(chCode, chBody))
                    )
                }

                val chJson = JSONObject(chBody)
                val channelItems = chJson.optJSONArray("items") ?: JSONArray()
                var channelTitle = "Linked YouTube Account"
                val collectedVideos = mutableListOf<YouTubeVideoItem>()

                if (channelItems.length() > 0) {
                    val firstChannel = channelItems.getJSONObject(0)
                    channelTitle = firstChannel.optJSONObject("snippet")?.optString("title").orEmpty()
                        .ifBlank { "My YouTube Channel" }
                    val uploadsPlaylistId = firstChannel
                        .optJSONObject("contentDetails")
                        ?.optJSONObject("relatedPlaylists")
                        ?.optString("uploads")
                        .orEmpty()

                    if (uploadsPlaylistId.isNotBlank()) {
                        val plEnc = URLEncoder.encode(uploadsPlaylistId, "UTF-8")
                        val plUrl = "https://www.googleapis.com/youtube/v3/playlistItems?part=snippet,contentDetails&maxResults=20&playlistId=$plEnc"
                        val (plCode, plBody) = executeBearerGet(plUrl, accessToken)
                        if (plCode in 200..299) {
                            collectedVideos.addAll(parsePlaylistVideoItems(plBody, channelTitle))
                        }
                    }
                }

                // 2. Also include Liked YouTube videos if uploads are empty or sparse so creators can pick saved/liked research videos!
                if (collectedVideos.size < 10) {
                    val likedUrl = "https://www.googleapis.com/youtube/v3/videos?part=snippet&myRating=like&maxResults=15"
                    val (lkCode, lkBody) = executeBearerGet(likedUrl, accessToken)
                    if (lkCode in 200..299) {
                        val liked = parseDirectVideoItems(lkBody)
                        val existingIds = collectedVideos.map { it.videoId }.toSet()
                        collectedVideos.addAll(liked.filterNot { it.videoId in existingIds })
                    }
                }

                Result.success(channelTitle to collectedVideos)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Resolves any pasted YouTube video URL (youtube.com/watch?v=..., youtu.be/..., shorts/..., live/...)
     * via YouTube's official oEmbed JSON endpoint so title, channel author, and thumbnail populate immediately.
     */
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
                    rawToken = o.optString("rawToken")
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
                }
            )
        }
        return arr.toString()
    }
}
