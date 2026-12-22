package app.lawnchair.dynamicisland

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.net.toUri
import app.lawnchair.NotificationManager
import app.lawnchair.getAppName
import com.android.launcher3.notification.NotificationListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MediaIslandCollector(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val sessionManager = context.getSystemService(MediaSessionManager::class.java)
    private val listenerComponent = ComponentName(context, NotificationListener::class.java)

    private val _mediaItem = MutableStateFlow<DynamicIslandItem.MediaItem?>(null)
    val mediaItem: StateFlow<DynamicIslandItem.MediaItem?> = _mediaItem.asStateFlow()

    private val registeredCallbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private var latestNotifications: List<StatusBarNotification> = emptyList()
    private var notifCollectJob: Job? = null
    private var isStarted = false
    private var isScreenInteractive = true
    private var lastArtworkCacheKey: String? = null
    private var lastArtworkCacheBitmap: Bitmap? = null

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        refreshFromControllers(controllers.orEmpty())
    }

    fun start() {
        if (isStarted) return
        isStarted = true

        runCatching {
            sessionManager?.addOnActiveSessionsChangedListener(activeSessionsListener, listenerComponent)
        }.onFailure {
            Log.d(TAG, "MediaSessionManager listener waiting for NotificationListener permission")
        }

        notifCollectJob?.cancel()
        notifCollectJob = scope.launch {
            NotificationManager.INSTANCE.get(context).notifications.collect { sbns ->
                latestNotifications = sbns
                if (isScreenInteractive) {
                    refreshSessions()
                }
            }
        }

        if (isScreenInteractive) {
            refreshSessions()
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        notifCollectJob?.cancel()
        notifCollectJob = null
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
        }
        clearRegisteredCallbacks()
        lastArtworkCacheKey = null
        lastArtworkCacheBitmap = null
        _mediaItem.value = null
    }

    fun setScreenInteractive(interactive: Boolean) {
        if (isScreenInteractive == interactive) return
        isScreenInteractive = interactive
        if (!isStarted) return
        if (interactive) {
            refreshSessions()
        } else {
            clearRegisteredCallbacks()
        }
    }

    fun refreshSessions() {
        val controllers = runCatching {
            sessionManager?.getActiveSessions(listenerComponent)
        }.getOrNull()

        if (!controllers.isNullOrEmpty()) {
            refreshFromControllers(controllers)
            return
        }

        // Fallback to media tokens embedded in active notifications
        val fallbackControllers = latestNotifications.mapNotNull { sbn ->
            val token = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sbn.notification.extras.getParcelable(
                    Notification.EXTRA_MEDIA_SESSION,
                    MediaSession.Token::class.java,
                )
            } else {
                @Suppress("DEPRECATION")
                sbn.notification.extras.getParcelable<MediaSession.Token>(Notification.EXTRA_MEDIA_SESSION)
            }
            token?.let { MediaController(context, it) }
        }
        refreshFromControllers(fallbackControllers)
    }

    private fun refreshFromControllers(controllers: List<MediaController>) {
        clearRegisteredCallbacks()

        controllers.forEach { controller ->
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    publishBestController(controllers)
                }

                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    publishBestController(controllers)
                }

                override fun onSessionDestroyed() {
                    refreshSessions()
                }
            }
            registeredCallbacks[controller] = cb
            runCatching { controller.registerCallback(cb) }
        }

        publishBestController(controllers)
    }

    private fun clearRegisteredCallbacks() {
        registeredCallbacks.forEach { (controller, cb) ->
            runCatching { controller.unregisterCallback(cb) }
        }
        registeredCallbacks.clear()
    }

    private fun publishBestController(controllers: List<MediaController>) {
        if (!isScreenInteractive) return
        if (controllers.isEmpty()) {
            _mediaItem.value = null
            return
        }

        val prioritized = controllers.firstOrNull { isPlayingState(it.playbackState) }
            ?: controllers.firstOrNull { isPausedOrBufferingState(it.playbackState) }
            ?: controllers.firstOrNull { it.metadata != null }

        if (prioritized == null) {
            _mediaItem.value = null
            return
        }

        val item = buildMediaItem(prioritized)
        _mediaItem.value = item
    }

    private fun buildMediaItem(controller: MediaController): DynamicIslandItem.MediaItem? {
        val metadata = controller.metadata
        val playbackState = controller.playbackState
        val pkg = controller.packageName ?: return null
        val matchingSbn = latestNotifications.firstOrNull {
            it.packageName == pkg && it.notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
        }

        val title = metadata?.getText(MediaMetadata.METADATA_KEY_TITLE)?.toString()
            ?: matchingSbn?.notification?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: return null

        val artist = metadata?.getText(MediaMetadata.METADATA_KEY_ARTIST)?.toString()
            ?: metadata?.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.toString()
            ?: matchingSbn?.notification?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: context.getAppName(pkg).toString()

        val album = metadata?.getText(MediaMetadata.METADATA_KEY_ALBUM)?.toString().orEmpty()
        val durationMs = (metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val rawPosition = playbackState?.position ?: 0L
        val isPlaying = isPlayingState(playbackState)
        val computedPosition = if (isPlaying && playbackState != null && playbackState.lastPositionUpdateTime > 0L) {
            val elapsed = (SystemClock.elapsedRealtime() - playbackState.lastPositionUpdateTime).coerceAtLeast(0L)
            (rawPosition + (elapsed * playbackState.playbackSpeed).toLong()).coerceAtLeast(0L)
        } else {
            rawPosition.coerceAtLeast(0L)
        }

        val artwork = extractArtwork(metadata, matchingSbn)
        val sessionActivity: PendingIntent? = controller.sessionActivity
            ?: matchingSbn?.notification?.contentIntent

        return DynamicIslandItem.MediaItem(
            id = "media:$pkg",
            packageName = pkg,
            timestampMs = System.currentTimeMillis(),
            contentIntent = sessionActivity,
            title = title,
            artist = artist,
            album = album,
            appName = context.getAppName(pkg).toString(),
            isPlaying = isPlaying,
            durationMs = durationMs,
            positionMs = if (durationMs > 0L) computedPosition.coerceAtMost(durationMs) else computedPosition,
            artwork = artwork,
            appIcon = matchingSbn?.notification?.smallIcon,
            controller = controller,
        )
    }

    private fun extractArtwork(metadata: MediaMetadata?, sbn: StatusBarNotification?): Bitmap? {
        val directBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (directBitmap != null && !directBitmap.isRecycled) {
            return directBitmap
        }

        val uriStr = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
        if (!uriStr.isNullOrBlank()) {
            val cacheKey = "${sbn?.packageName.orEmpty()}:$uriStr"
            if (cacheKey == lastArtworkCacheKey && lastArtworkCacheBitmap?.isRecycled == false) {
                return lastArtworkCacheBitmap
            }
            val uriBitmap = runCatching {
                context.contentResolver.openInputStream(uriStr.toUri())?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
            if (uriBitmap != null) {
                lastArtworkCacheKey = cacheKey
                lastArtworkCacheBitmap = uriBitmap
                return uriBitmap
            }
        }

        val largeIcon = sbn?.notification?.getLargeIcon()
        if (largeIcon != null) {
            val drawable = runCatching { largeIcon.loadDrawable(context) }.getOrNull()
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                return drawable.bitmap
            }
        }
        return null
    }

    fun togglePlayPause(item: DynamicIslandItem.MediaItem) {
        val controller = item.controller ?: return
        runCatching {
            if (item.isPlaying) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }
    }

    fun skipNext(item: DynamicIslandItem.MediaItem) {
        runCatching { item.controller?.transportControls?.skipToNext() }
    }

    fun skipPrevious(item: DynamicIslandItem.MediaItem) {
        runCatching { item.controller?.transportControls?.skipToPrevious() }
    }

    fun seekTo(item: DynamicIslandItem.MediaItem, positionMs: Long) {
        runCatching { item.controller?.transportControls?.seekTo(positionMs) }
    }

    fun openSourceApp(item: DynamicIslandItem.MediaItem) {
        val pendingIntent = item.contentIntent
        if (pendingIntent != null) {
            val sent = runCatching { pendingIntent.send() }.isSuccess
            if (sent) return
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(item.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launchIntent) }
        }
    }

    private fun isPlayingState(state: PlaybackState?): Boolean {
        val code = state?.state ?: return false
        return code == PlaybackState.STATE_PLAYING || code == PlaybackState.STATE_BUFFERING
    }

    private fun isPausedOrBufferingState(state: PlaybackState?): Boolean {
        val code = state?.state ?: return false
        return code == PlaybackState.STATE_PAUSED ||
            code == PlaybackState.STATE_FAST_FORWARDING ||
            code == PlaybackState.STATE_REWINDING
    }

    companion object {
        private const val TAG = "MediaIslandCollector"
    }
}
