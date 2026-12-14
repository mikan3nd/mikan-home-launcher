// SPDX-License-Identifier: Apache-2.0
// Added by Mikan Home contributors on 2026-12-14: beta LRCLIB lyrics widget for Spotify and Apple Music metadata.
// Modified by Mikan Home contributors on 2026-12-15: finish lyrics lookup and widget refresh off the UI thread.
package app.lawnchair.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import com.android.launcher3.R
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import kotlin.concurrent.thread
import org.json.JSONArray
import org.json.JSONObject

class MikanHomeLyricsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, manager, it) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val manager = AppWidgetManager.getInstance(context)
        val remainingIds = manager.getAppWidgetIds(
            ComponentName(context, MikanHomeLyricsWidget::class.java),
        )
        val remainingStackIds = manager.getAppWidgetIds(
            ComponentName(context, MikanHomeWidgetStackWidget::class.java),
        )
        if (remainingIds.isEmpty() && remainingStackIds.isEmpty()) {
            MikanHomeLyricsState.clear(context)
        }
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MikanHomeLyricsWidget::class.java))
            ids.forEach { updateWidget(context, manager, it) }
            MikanHomeWidgetStackWidget.refreshAll(context)
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_mikanhome_lyrics)
            val snapshot = MikanHomeLyricsState.read(context)
            val hasTrack = snapshot.title.isNotBlank()
            views.setTextViewText(
                R.id.mikanhome_lyrics_title,
                if (hasTrack) snapshot.title else context.getString(R.string.mikanhome_lyrics_waiting),
            )
            views.setTextViewText(R.id.mikanhome_lyrics_artist, snapshot.artist)

            val lines = snapshot.visibleLines()
            views.setTextViewText(R.id.mikanhome_lyrics_previous, lines.first)
            views.setTextViewText(R.id.mikanhome_lyrics_current, lines.second)
            views.setTextViewText(R.id.mikanhome_lyrics_next, lines.third)

            val status = when {
                !hasTrack -> context.getString(R.string.mikanhome_lyrics_status_idle)
                snapshot.errorText.isNotBlank() -> snapshot.errorText
                snapshot.lyricsLoading -> context.getString(R.string.mikanhome_lyrics_status_loading)
                snapshot.syncedLyrics.isNotBlank() -> context.getString(R.string.mikanhome_lyrics_status_synced)
                snapshot.plainLyrics.isNotBlank() -> context.getString(R.string.mikanhome_lyrics_status_plain)
                else -> context.getString(R.string.mikanhome_lyrics_status_not_found)
            }
            views.setTextViewText(R.id.mikanhome_lyrics_status, status)

            val configIntent = Intent(context, MikanHomeLyricsConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pendingIntent = PendingIntent.getActivity(
                context,
                widgetId + 42000,
                configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.mikanhome_lyrics_root, pendingIntent)
            manager.updateAppWidget(widgetId, views)
        }

        internal fun fetchLyrics(context: Context, trackKey: String, title: String, artist: String, album: String, durationMs: Long) {
            MikanHomeLyricsState.setLoading(context, trackKey)
            refreshAll(context)
            thread(name = "MikanHomeLyricsLookup") {
                val result = runCatching {
                    lookupLyrics(title, artist, album, durationMs)
                }.getOrElse { LookupResult(error = context.getString(R.string.mikanhome_lyrics_error_unavailable)) }
                if (!MikanHomeLyricsState.isCurrent(context, trackKey)) return@thread
                MikanHomeLyricsState.saveLyrics(context, trackKey, result.syncedLyrics, result.plainLyrics, result.error)
                refreshAll(context)
            }
        }

        private data class LookupResult(
            val syncedLyrics: String = "",
            val plainLyrics: String = "",
            val error: String = "",
        )

        private data class HttpResult(val code: Int, val body: String, val retryAfterSeconds: Long)

        private fun lookupLyrics(title: String, artist: String, album: String, durationMs: Long): LookupResult {
            val durationSeconds = (durationMs / 1000L).takeIf { it in 1L..3600L }
            val common = "?track_name=${encode(title)}&artist_name=${encode(artist)}"
            val albumQuery = if (album.isBlank()) "" else "&album_name=${encode(album)}"
            val durationQuery = durationSeconds?.let { "&duration=$it" }.orEmpty()
            val exactResponse = request("https://lrclib.net/api/get$common$albumQuery$durationQuery")
            if (exactResponse.code == 200) {
                return parseRecord(JSONObject(exactResponse.body))
            }
            if (exactResponse.code == 429) {
                return LookupResult(error = "LRCLIB rate limit · ${exactResponse.retryAfterSeconds}s")
            }
            if (exactResponse.code !in setOf(404, 400)) {
                return LookupResult(error = "LRCLIB unavailable · HTTP ${exactResponse.code}")
            }

            Thread.sleep(300)
            val searchResponse = request("https://lrclib.net/api/search$common$albumQuery")
            if (searchResponse.code == 429) {
                return LookupResult(error = "LRCLIB rate limit · ${searchResponse.retryAfterSeconds}s")
            }
            if (searchResponse.code !in 200..299) return LookupResult()
            val records = JSONArray(searchResponse.body)
            for (index in 0 until records.length()) {
                val record = records.optJSONObject(index) ?: continue
                if (normalize(record.optString("trackName")) != normalize(title)) continue
                if (normalize(record.optString("artistName")) != normalize(artist)) continue
                if (durationSeconds != null && kotlin.math.abs(record.optDouble("duration", -1.0) - durationSeconds) > 2.0) continue
                return parseRecord(record)
            }
            return LookupResult()
        }

        private fun parseRecord(record: JSONObject): LookupResult {
            if (record.optBoolean("instrumental")) return LookupResult()
            return LookupResult(
                syncedLyrics = record.optString("syncedLyrics").takeUnless { it == "null" }.orEmpty(),
                plainLyrics = record.optString("plainLyrics").takeUnless { it == "null" }.orEmpty(),
            )
        }

        private fun request(address: String): HttpResult {
            val connection = URL(address).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 7000
                connection.readTimeout = 7000
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", "Mikan Home/2.0.0-beta (https://github.com/mikan3nd/mikan-home-launcher)")
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                val retryAfter = connection.getHeaderField("Retry-After")?.toLongOrNull()?.coerceAtLeast(1L) ?: 60L
                return HttpResult(code, body, retryAfter)
            } finally {
                connection.disconnect()
            }
        }

        private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

        private fun normalize(value: String): String = value.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
    }
}

internal object MikanHomeLyricsState {
    private const val PREFS = "mikan_home_lyrics_widget"
    private const val KEY_TRACK = "track_key"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_ALBUM = "album"
    private const val KEY_PACKAGE = "player_package"
    private const val KEY_DURATION = "duration_ms"
    private const val KEY_POSITION = "position_ms"
    private const val KEY_POSITION_TIME = "position_time"
    private const val KEY_SPEED = "playback_speed"
    private const val KEY_PLAYING = "playing"
    private const val KEY_SYNCED = "synced_lyrics"
    private const val KEY_PLAIN = "plain_lyrics"
    private const val KEY_ERROR = "error_text"
    private const val KEY_LOADING = "lyrics_loading"
    private const val KEY_ATTEMPTED = "attempted_track_key"

    data class Snapshot(
        val trackKey: String,
        val title: String,
        val artist: String,
        val album: String,
        val playerPackage: String,
        val durationMs: Long,
        val positionMs: Long,
        val positionTime: Long,
        val speed: Float,
        val playing: Boolean,
        val syncedLyrics: String,
        val plainLyrics: String,
        val errorText: String,
        val lyricsLoading: Boolean,
    ) {
        fun visibleLines(): Triple<String, String, String> {
            val synced = parseLrc(syncedLyrics)
            if (synced.isNotEmpty()) {
                val currentPosition = if (playing) {
                    positionMs + ((SystemClock.elapsedRealtime() - positionTime).coerceAtLeast(0L) * speed).toLong()
                } else {
                    positionMs
                }
                val current = synced.indexOfLast { it.first <= currentPosition }.coerceAtLeast(0)
                return Triple(
                    synced.getOrNull(current - 1)?.second.orEmpty(),
                    synced.getOrNull(current)?.second.orEmpty(),
                    synced.getOrNull(current + 1)?.second.orEmpty(),
                )
            }
            val plain = plainLyrics.lineSequence().map(String::trim).filter(String::isNotEmpty).take(3).toList()
            return Triple(plain.getOrElse(0) { "" }, plain.getOrElse(1) { "" }, plain.getOrElse(2) { "" })
        }
    }

    fun trackKey(playerPackage: String, title: String, artist: String, album: String): String {
        val raw = listOf(playerPackage, title.trim(), artist.trim(), album.trim()).joinToString("\u001f")
        return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    fun read(context: Context): Snapshot {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Snapshot(
            trackKey = prefs.getString(KEY_TRACK, "").orEmpty(),
            title = prefs.getString(KEY_TITLE, "").orEmpty(),
            artist = prefs.getString(KEY_ARTIST, "").orEmpty(),
            album = prefs.getString(KEY_ALBUM, "").orEmpty(),
            playerPackage = prefs.getString(KEY_PACKAGE, "").orEmpty(),
            durationMs = prefs.getLong(KEY_DURATION, 0L),
            positionMs = prefs.getLong(KEY_POSITION, 0L),
            positionTime = prefs.getLong(KEY_POSITION_TIME, 0L),
            speed = prefs.getFloat(KEY_SPEED, 1f),
            playing = prefs.getBoolean(KEY_PLAYING, false),
            syncedLyrics = prefs.getString(KEY_SYNCED, "").orEmpty(),
            plainLyrics = prefs.getString(KEY_PLAIN, "").orEmpty(),
            errorText = prefs.getString(KEY_ERROR, "").orEmpty(),
            lyricsLoading = prefs.getBoolean(KEY_LOADING, false),
        )
    }

    fun updateTrack(
        context: Context,
        key: String,
        title: String,
        artist: String,
        album: String,
        playerPackage: String,
        durationMs: Long,
        positionMs: Long,
        positionTime: Long,
        speed: Float,
        playing: Boolean,
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val isNewTrack = prefs.getString(KEY_TRACK, "") != key
        prefs.edit()
            .putString(KEY_TRACK, key)
            .putString(KEY_TITLE, title)
            .putString(KEY_ARTIST, artist)
            .putString(KEY_ALBUM, album)
            .putString(KEY_PACKAGE, playerPackage)
            .putLong(KEY_DURATION, durationMs)
            .putLong(KEY_POSITION, positionMs)
            .putLong(KEY_POSITION_TIME, positionTime)
            .putFloat(KEY_SPEED, speed)
            .putBoolean(KEY_PLAYING, playing)
            .apply()
        return isNewTrack
    }

    fun updatePlayback(context: Context, positionMs: Long, positionTime: Long, speed: Float, playing: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_POSITION, positionMs)
            .putLong(KEY_POSITION_TIME, positionTime)
            .putFloat(KEY_SPEED, speed)
            .putBoolean(KEY_PLAYING, playing)
            .apply()
    }

    fun setLoading(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ATTEMPTED, key)
            .putBoolean(KEY_LOADING, true)
            .putString(KEY_ERROR, "")
            .putString(KEY_SYNCED, "")
            .putString(KEY_PLAIN, "")
            .apply()
    }

    fun saveLyrics(context: Context, key: String, synced: String, plain: String, error: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_TRACK, "") != key) return
        prefs.edit()
            .putString(KEY_SYNCED, synced)
            .putString(KEY_PLAIN, plain)
            .putString(KEY_ERROR, error)
            .putBoolean(KEY_LOADING, false)
            .putString(KEY_ATTEMPTED, key)
            .apply()
    }

    fun wasAttempted(context: Context, key: String): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ATTEMPTED, "") == key

    fun isCurrent(context: Context, key: String): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TRACK, "") == key

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun parseLrc(source: String): List<Pair<Long, String>> {
        val pattern = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?](.*)")
        return source.lineSequence().mapNotNull { line ->
            val match = pattern.matchEntire(line.trim()) ?: return@mapNotNull null
            val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            val fractionText = match.groupValues[3]
            val fractionMs = when (fractionText.length) {
                1 -> (fractionText.toLongOrNull() ?: 0L) * 100L
                2 -> (fractionText.toLongOrNull() ?: 0L) * 10L
                3 -> fractionText.toLongOrNull() ?: 0L
                else -> 0L
            }
            (minutes * 60_000L + seconds * 1000L + fractionMs) to match.groupValues[4].trim()
        }.sortedBy { it.first }.toList()
    }
}
