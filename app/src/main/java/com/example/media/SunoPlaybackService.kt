package com.example.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.SunoTrackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.random.Random

private const val TAG = "SunoPlaybackService"

/**
 * Pure parser & resolver for Suno song share links, batch multi-link text blocks, and direct audio URLs.
 */
object SunoLinkParser {
    private val sunoUuidRegex = Regex(
        pattern = "(?:suno\\.(?:com|ai)/(?:song|track|embed)/|cdn[0-9]*\\.suno\\.ai/)([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})"
    )
    private val rawUuidRegex = Regex(
        pattern = "^([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})$"
    )
    private val urlSplitRegex = Regex("[\\r\\n,;\\s]+")

    data class ParsedSunoLink(
        val originalInput: String,
        val resolvedStreamUrl: String,
        val defaultTitle: String,
        val sunoSongId: String?
    )

    fun parseBatchInput(batchText: String, customTitlePrefix: String = ""): List<ParsedSunoLink> {
        val tokens = batchText.split(urlSplitRegex).map { it.trim() }.filter { it.isNotBlank() }
        return tokens.mapIndexedNotNull { idx, token ->
            parseSingleToken(token, index = idx + 1, customTitlePrefix = customTitlePrefix)
        }
    }

    fun parseSingleToken(token: String, index: Int = 1, customTitlePrefix: String = ""): ParsedSunoLink? {
        val clean = token.trim()
        if (clean.isBlank()) return null

        val matchedUuid = sunoUuidRegex.find(clean)?.groupValues?.getOrNull(1)
            ?: rawUuidRegex.find(clean)?.groupValues?.getOrNull(1)

        if (matchedUuid != null) {
            val streamUrl = if (clean.endsWith(".mp3", ignoreCase = true) || clean.endsWith(".wav", ignoreCase = true)) {
                clean
            } else {
                "https://cdn1.suno.ai/$matchedUuid.mp3"
            }
            val label = if (customTitlePrefix.isNotBlank()) {
                if (index > 1) "$customTitlePrefix #$index" else customTitlePrefix
            } else {
                "Suno Track ${matchedUuid.take(8)}"
            }
            return ParsedSunoLink(
                originalInput = clean,
                resolvedStreamUrl = streamUrl,
                defaultTitle = label,
                sunoSongId = matchedUuid
            )
        }

        if (clean.startsWith("http://") || clean.startsWith("https://") || clean.startsWith("content://") || clean.startsWith("/")) {
            val fallbackName = clean.substringAfterLast('/').substringBefore('?').take(36).ifBlank { "Stream #$index" }
            val label = if (customTitlePrefix.isNotBlank()) {
                if (index > 1) "$customTitlePrefix #$index" else customTitlePrefix
            } else {
                fallbackName
            }
            return ParsedSunoLink(
                originalInput = clean,
                resolvedStreamUrl = clean,
                defaultTitle = label,
                sunoSongId = null
            )
        }
        return null
    }

    /**
     * Resolves short Suno share links (e.g. https://suno.com/s/xyz) or fetches HTML <title> metadata on IO thread.
     */
    suspend fun enrichSunoLinkOnline(parsed: ParsedSunoLink): ParsedSunoLink = withContext(Dispatchers.IO) {
        try {
            if (!parsed.originalInput.startsWith("http")) return@withContext parsed
            // Follow redirect if it's a suno.com/s/ short link without UUID yet
            if (parsed.sunoSongId == null && parsed.originalInput.contains("suno.", ignoreCase = true)) {
                val conn = (URL(parsed.originalInput).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                conn.connect()
                val finalUrl = conn.url?.toString().orEmpty()
                val redirectedUuid = sunoUuidRegex.find(finalUrl)?.groupValues?.getOrNull(1)
                val htmlSnippet = try {
                    BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                        val buf = CharArray(4096)
                        val count = reader.read(buf)
                        if (count > 0) String(buf, 0, count) else ""
                    }
                } catch (_: Exception) {
                    ""
                }
                val pageTitle = Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE)
                    .find(htmlSnippet)?.groupValues?.getOrNull(1)
                    ?.replace("| Suno", "")
                    ?.trim()
                    .orEmpty()
                val bodyUuid = redirectedUuid ?: sunoUuidRegex.find(htmlSnippet)?.groupValues?.getOrNull(1)
                if (bodyUuid != null) {
                    return@withContext parsed.copy(
                        resolvedStreamUrl = "https://cdn1.suno.ai/$bodyUuid.mp3",
                        defaultTitle = pageTitle.ifBlank { "Suno Song ${bodyUuid.take(8)}" },
                        sunoSongId = bodyUuid
                    )
                }
            }
            parsed
        } catch (_: Exception) {
            parsed
        }
    }

    fun pickNextTrackIndex(
        queueSize: Int,
        currentIndex: Int,
        shuffleEnabled: Boolean,
        random: Random = Random.Default
    ): Int {
        if (queueSize <= 0) return -1
        if (queueSize == 1) return 0
        return if (shuffleEnabled) {
            val candidates = (0 until queueSize).filter { it != currentIndex }
            candidates.random(random)
        } else {
            (currentIndex + 1) % queueSize
        }
    }
}

/**
 * Process-wide reactive controller shared by SunoMusicPlayerPane, StudioViewModel, and SunoPlaybackService
 * so Suno music plays continuously in the background while switching tabs or locking the screen.
 */
object SunoPlayerController {
    private val _queue = MutableStateFlow<List<SunoTrackItem>>(emptyList())
    val queue: StateFlow<List<SunoTrackItem>> = _queue.asStateFlow()

    private val _currentTrackId = MutableStateFlow<String?>(null)
    val currentTrackId: StateFlow<String?> = _currentTrackId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(true)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _isBackgroundPlayEnabled = MutableStateFlow(true)
    val isBackgroundPlayEnabled: StateFlow<Boolean> = _isBackgroundPlayEnabled.asStateFlow()

    private val _galleryBackdropUris = MutableStateFlow<List<String>>(emptyList())
    val galleryBackdropUris: StateFlow<List<String>> = _galleryBackdropUris.asStateFlow()

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError.asStateFlow()

    fun addTracksToTop(tracks: List<SunoTrackItem>) {
        if (tracks.isEmpty()) return
        _queue.update { existing ->
            val newIds = tracks.map { it.id }.toSet()
            tracks + existing.filterNot { it.id in newIds }
        }
    }

    fun removeTrack(context: Context, trackId: String) {
        val wasCurrent = _currentTrackId.value == trackId
        _queue.update { list -> list.filterNot { it.id == trackId } }
        if (wasCurrent) {
            stop(context)
        }
    }

    fun attachGalleryVisuals(uris: List<String>) {
        if (uris.isEmpty()) return
        _galleryBackdropUris.update { current -> (uris + current).distinct().take(16) }
    }

    fun setShuffleEnabled(enabled: Boolean) {
        _isShuffleEnabled.value = enabled
    }

    fun toggleShuffle(): Boolean {
        val next = !_isShuffleEnabled.value
        _isShuffleEnabled.value = next
        return next
    }

    fun setBackgroundPlayEnabled(context: Context, enabled: Boolean) {
        _isBackgroundPlayEnabled.value = enabled
        if (!enabled && !_isPlaying.value) {
            SunoPlaybackService.sendAction(context, SunoPlaybackService.ACTION_STOP)
        }
    }

    fun playTrack(context: Context, trackId: String) {
        val list = _queue.value
        if (list.none { it.id == trackId }) return
        _playerError.value = null
        _currentTrackId.value = trackId
        SunoPlaybackService.startTrack(context, trackId)
    }

    fun togglePlayPause(context: Context, trackId: String? = null) {
        val list = _queue.value
        if (list.isEmpty()) return
        val targetId = trackId ?: _currentTrackId.value ?: list.first().id
        if (_currentTrackId.value == targetId && _isPlaying.value) {
            SunoPlaybackService.sendAction(context, SunoPlaybackService.ACTION_PAUSE)
        } else if (_currentTrackId.value == targetId && !_isPlaying.value && trackId == null) {
            SunoPlaybackService.sendAction(context, SunoPlaybackService.ACTION_RESUME)
        } else {
            playTrack(context, targetId)
        }
    }

    fun shufflePlayAll(context: Context) {
        val list = _queue.value
        if (list.isEmpty()) return
        _isShuffleEnabled.value = true
        val picked = list.random()
        playTrack(context, picked.id)
    }

    fun skipNext(context: Context) {
        SunoPlaybackService.sendAction(context, SunoPlaybackService.ACTION_NEXT)
    }

    fun skipPrevious(context: Context) {
        SunoPlaybackService.sendAction(context, SunoPlaybackService.ACTION_PREV)
    }

    fun stop(context: Context) {
        SunoPlaybackService.sendAction(context, SunoPlaybackService.ACTION_STOP)
    }

    internal fun onServicePlaybackStateChanged(trackId: String?, playing: Boolean, error: String? = null) {
        _currentTrackId.value = trackId
        _isPlaying.value = playing
        if (error != null) {
            _playerError.value = error
        }
    }

    fun currentTrack(): SunoTrackItem? {
        val id = _currentTrackId.value ?: return null
        return _queue.value.firstOrNull { it.id == id }
    }
}

class SunoPlaybackService : Service() {

    private var mediaPlayer: MediaPlayer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY
        when (action) {
            ACTION_PLAY_TRACK -> {
                val trackId = intent.getStringExtra(EXTRA_TRACK_ID)
                val track = SunoPlayerController.queue.value.firstOrNull { it.id == trackId }
                    ?: SunoPlayerController.queue.value.firstOrNull()
                if (track != null) {
                    startTrackInternal(track)
                }
            }
            ACTION_PAUSE -> pauseInternal()
            ACTION_RESUME -> resumeInternal()
            ACTION_NEXT -> advanceTrack(forward = true)
            ACTION_PREV -> advanceTrack(forward = false)
            ACTION_TOGGLE_SHUFFLE -> {
                SunoPlayerController.toggleShuffle()
                SunoPlayerController.currentTrack()?.let { updateForegroundNotification(it, SunoPlayerController.isPlaying.value) }
            }
            ACTION_STOP -> {
                releaseMediaPlayer()
                SunoPlayerController.onServicePlaybackStateChanged(null, false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return if (SunoPlayerController.isBackgroundPlayEnabled.value) START_STICKY else START_NOT_STICKY
    }

    private fun startTrackInternal(track: SunoTrackItem) {
        releaseMediaPlayer()
        if (SunoPlayerController.isBackgroundPlayEnabled.value) {
            promoteToForeground(track, isPlaying = true)
        }

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val src = track.audioSourcePathOrUrl
                if (track.isLocalFile && src.startsWith("content://")) {
                    setDataSource(applicationContext, Uri.parse(src))
                } else {
                    setDataSource(src)
                }
                isLooping = false
                setOnPreparedListener { player ->
                    player.start()
                    SunoPlayerController.onServicePlaybackStateChanged(track.id, true, null)
                    updateForegroundNotification(track, isPlaying = true)
                }
                setOnCompletionListener {
                    val queue = SunoPlayerController.queue.value
                    if (queue.size <= 1) {
                        // Single track loops seamlessly
                        try {
                            seekTo(0)
                            start()
                        } catch (_: Exception) {
                            advanceTrack(forward = true)
                        }
                    } else {
                        advanceTrack(forward = true)
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "MediaPlayer error what=$what extra=$extra for ${track.audioSourcePathOrUrl}")
                    SunoPlayerController.onServicePlaybackStateChanged(
                        track.id,
                        false,
                        "Could not stream '${track.title}'. Check that the link is a playable Suno song or direct audio file."
                    )
                    updateForegroundNotification(track, isPlaying = false)
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
            SunoPlayerController.onServicePlaybackStateChanged(track.id, true, null)
        } catch (e: Exception) {
            Log.e(TAG, "Failed starting Suno track", e)
            SunoPlayerController.onServicePlaybackStateChanged(
                track.id,
                false,
                e.localizedMessage ?: "Playback failed for '${track.title}'."
            )
        }
    }

    private fun pauseInternal() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
            val current = SunoPlayerController.currentTrack()
            SunoPlayerController.onServicePlaybackStateChanged(current?.id, false)
            if (current != null) updateForegroundNotification(current, isPlaying = false)
        } catch (_: Exception) {
        }
    }

    private fun resumeInternal() {
        val current = SunoPlayerController.currentTrack()
        if (mediaPlayer != null && current != null) {
            try {
                mediaPlayer?.start()
                SunoPlayerController.onServicePlaybackStateChanged(current.id, true)
                updateForegroundNotification(current, isPlaying = true)
                return
            } catch (_: Exception) {
            }
        }
        val fallback = current ?: SunoPlayerController.queue.value.firstOrNull()
        if (fallback != null) startTrackInternal(fallback)
    }

    private fun advanceTrack(forward: Boolean) {
        val queue = SunoPlayerController.queue.value
        if (queue.isEmpty()) return
        val currentIdx = queue.indexOfFirst { it.id == SunoPlayerController.currentTrackId.value }
        val nextIdx = if (forward) {
            SunoLinkParser.pickNextTrackIndex(
                queueSize = queue.size,
                currentIndex = currentIdx,
                shuffleEnabled = SunoPlayerController.isShuffleEnabled.value
            )
        } else {
            if (currentIdx <= 0) queue.lastIndex else currentIdx - 1
        }
        val nextTrack = queue.getOrNull(nextIdx) ?: return
        startTrackInternal(nextTrack)
    }

    private fun promoteToForeground(track: SunoTrackItem, isPlaying: Boolean) {
        val notification = buildMediaNotification(track, isPlaying)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Foreground promotion fallback", e)
        }
    }

    private fun updateForegroundNotification(track: SunoTrackItem, isPlaying: Boolean) {
        if (!SunoPlayerController.isBackgroundPlayEnabled.value) return
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildMediaNotification(track, isPlaying))
        } catch (_: Exception) {
        }
    }

    private fun buildMediaNotification(track: SunoTrackItem, isPlaying: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = servicePendingIntent(ACTION_PREV, 1)
        val playPausePending = servicePendingIntent(if (isPlaying) ACTION_PAUSE else ACTION_RESUME, 2)
        val nextPending = servicePendingIntent(ACTION_NEXT, 3)
        val stopPending = servicePendingIntent(ACTION_STOP, 4)

        val shuffleBadge = if (SunoPlayerController.isShuffleEnabled.value) "Shuffle ON" else "Sequential"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track.title)
            .setContentText("${track.styleTags} • $shuffleBadge")
            .setSubText("FlowStack Suno Background Jam")
            .setContentIntent(openAppIntent)
            .setDeleteIntent(stopPending)
            .setOngoing(isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPending)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                playPausePending
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextPending)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun servicePendingIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, SunoPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Suno Background Music Player",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background playback & shuffle controls for FlowStack Suno jam sessions"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    override fun onDestroy() {
        releaseMediaPlayer()
        SunoPlayerController.onServicePlaybackStateChanged(null, false)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "suno_playback_channel"
        private const val NOTIFICATION_ID = 4409
        const val ACTION_PLAY_TRACK = "com.example.media.action.PLAY_TRACK"
        const val ACTION_PAUSE = "com.example.media.action.PAUSE"
        const val ACTION_RESUME = "com.example.media.action.RESUME"
        const val ACTION_NEXT = "com.example.media.action.NEXT"
        const val ACTION_PREV = "com.example.media.action.PREV"
        const val ACTION_TOGGLE_SHUFFLE = "com.example.media.action.TOGGLE_SHUFFLE"
        const val ACTION_STOP = "com.example.media.action.STOP"
        private const val EXTRA_TRACK_ID = "extra_track_id"

        fun startTrack(context: Context, trackId: String) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, SunoPlaybackService::class.java).apply {
                action = ACTION_PLAY_TRACK
                putExtra(EXTRA_TRACK_ID, trackId)
            }
            if (SunoPlayerController.isBackgroundPlayEnabled.value) {
                ContextCompat.startForegroundService(appCtx, intent)
            } else {
                appCtx.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, SunoPlaybackService::class.java).apply {
                this.action = action
            }
            appCtx.startService(intent)
        }
    }
}
