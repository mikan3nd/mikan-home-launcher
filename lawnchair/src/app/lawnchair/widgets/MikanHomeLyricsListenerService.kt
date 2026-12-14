// SPDX-License-Identifier: Apache-2.0
// Modified by Mikan Home contributors on 2026-12-15: process media-session callbacks off the launcher UI thread.
package app.lawnchair.widgets

import android.app.Notification
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.android.launcher3.R

class MikanHomeLyricsListenerService : NotificationListenerService() {
    private data class SessionEntry(
        val controller: MediaController,
        val notification: StatusBarNotification,
        var lastChangedAt: Long,
        val callback: MediaController.Callback,
    )

    private lateinit var workerThread: HandlerThread
    private lateinit var worker: Handler
    private val sessions = linkedMapOf<String, SessionEntry>()
    private var currentKey: String = ""

    private val lyricTick = object : Runnable {
        override fun run() {
            publishCurrentTrack()
        }
    }

    override fun onCreate() {
        super.onCreate()
        workerThread = HandlerThread("MikanHomeLyricsListener").apply { start() }
        worker = Handler(workerThread.looper)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        worker.post {
            if (!hasLyricsWidgets()) return@post
            activeNotifications.orEmpty().forEach(::trackNotification)
            publishCurrentTrack()
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        worker.post { clearSessions() }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        worker.post {
            trackNotification(sbn)
            publishCurrentTrack()
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        worker.post {
            sessions.remove(sbn.key)?.let { it.controller.unregisterCallback(it.callback) }
            publishCurrentTrack()
        }
    }

    override fun onDestroy() {
        worker.post { clearSessions() }
        workerThread.quitSafely()
        super.onDestroy()
    }

    private fun clearSessions() {
        worker.removeCallbacks(lyricTick)
        sessions.values.forEach { it.controller.unregisterCallback(it.callback) }
        sessions.clear()
        currentKey = ""
        MikanHomeLyricsState.clear(this)
        MikanHomeLyricsWidget.refreshAll(this)
    }

    private fun trackNotification(sbn: StatusBarNotification) {
        if (!isSupportedPlayer(sbn.packageName) || !hasLyricsWidgets()) return
        val token = mediaToken(sbn.notification.extras) ?: return
        val old = sessions.remove(sbn.key)
        old?.controller?.unregisterCallback(old.callback)

        val controller = runCatching { MediaController(this, token) }.getOrNull() ?: return
        val callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) {
                publishCurrentTrack()
            }

            override fun onPlaybackStateChanged(state: PlaybackState?) {
                publishCurrentTrack()
            }

            override fun onSessionDestroyed() {
                sessions.remove(sbn.key)?.controller?.unregisterCallback(this)
                publishCurrentTrack()
            }
        }
        val entry = SessionEntry(controller, sbn, SystemClock.elapsedRealtime(), callback)
        sessions[sbn.key] = entry
        controller.registerCallback(callback, worker)
    }

    private fun publishCurrentTrack() {
        if (!hasLyricsWidgets()) {
            worker.removeCallbacks(lyricTick)
            return
        }
        val selected = sessions.values
            .filter { it.controller.playbackState?.state in activePlaybackStates }
            .maxWithOrNull(
                compareBy<SessionEntry> { playbackPriority(it.controller.playbackState?.state) }
                    .thenBy { it.lastChangedAt },
            )
        if (selected == null) {
            worker.removeCallbacks(lyricTick)
            if (currentKey.isNotEmpty()) {
                currentKey = ""
                MikanHomeLyricsState.clear(this)
                MikanHomeLyricsWidget.refreshAll(this)
            }
            return
        }

        val metadata = selected.controller.metadata
        val extras = selected.notification.notification.extras
        val title = metadata?.getText(MediaMetadata.METADATA_KEY_TITLE)?.toString()
            ?.takeIf(String::isNotBlank)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val artist = metadata?.getText(MediaMetadata.METADATA_KEY_ARTIST)?.toString()
            ?.takeIf(String::isNotBlank)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val album = metadata?.getText(MediaMetadata.METADATA_KEY_ALBUM)?.toString().orEmpty()
        if (title.isBlank() || artist.isBlank()) return

        val state = selected.controller.playbackState
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        val position = state?.position?.coerceAtLeast(0L) ?: 0L
        val positionTime = state?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
        val speed = state?.playbackSpeed?.takeIf { it > 0f } ?: 1f
        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val playerPackage = selected.controller.packageName
        val trackKey = MikanHomeLyricsState.trackKey(playerPackage, title, artist, album)
        currentKey = trackKey
        val changed = MikanHomeLyricsState.updateTrack(
            this,
            trackKey,
            title,
            artist,
            album,
            playerPackage,
            duration,
            position,
            positionTime,
            speed,
            isPlaying,
        )

        if (changed || !MikanHomeLyricsState.wasAttempted(this, trackKey)) {
            MikanHomeLyricsWidget.fetchLyrics(this, trackKey, title, artist, album, duration)
        } else {
            MikanHomeLyricsWidget.refreshAll(this)
        }

        worker.removeCallbacks(lyricTick)
        val lyricState = MikanHomeLyricsState.read(this)
        if (isPlaying && (lyricState.syncedLyrics.isNotBlank() || lyricState.lyricsLoading)) {
            worker.postDelayed(lyricTick, LYRIC_REFRESH_MS)
        }
        selected.lastChangedAt = SystemClock.elapsedRealtime()
    }

    private fun hasLyricsWidgets(): Boolean {
        val manager = AppWidgetManager.getInstance(this)
        val lyricWidgets = manager.getAppWidgetIds(
            ComponentName(this, MikanHomeLyricsWidget::class.java),
        )
        val stackedWidgets = manager.getAppWidgetIds(
            ComponentName(this, MikanHomeWidgetStackWidget::class.java),
        )
        return lyricWidgets.isNotEmpty() || stackedWidgets.isNotEmpty()
    }

    private fun isSupportedPlayer(packageName: String): Boolean = packageName in SUPPORTED_PLAYERS

    @Suppress("DEPRECATION")
    private fun mediaToken(extras: Bundle?): MediaSession.Token? = extras?.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token

    companion object {
        private const val LYRIC_REFRESH_MS = 2000L
        private val SUPPORTED_PLAYERS = setOf("com.spotify.music", "com.apple.android.music")
        private val activePlaybackStates = setOf(
            PlaybackState.STATE_PLAYING,
            PlaybackState.STATE_PAUSED,
            PlaybackState.STATE_BUFFERING,
            PlaybackState.STATE_CONNECTING,
        )

        private fun playbackPriority(state: Int?): Int = when (state) {
            PlaybackState.STATE_PLAYING -> 3
            PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING -> 2
            PlaybackState.STATE_PAUSED -> 1
            else -> 0
        }

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            ).orEmpty()
            val expected = ComponentName(context, MikanHomeLyricsListenerService::class.java).flattenToString()
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        fun requestRebind(context: Context) {
            val component = ComponentName(context, MikanHomeLyricsListenerService::class.java)
            runCatching { NotificationListenerService.requestRebind(component) }
                .onFailure { Log.w("MikanHomeLyrics", "Could not request media listener rebind", it) }
        }
    }
}
