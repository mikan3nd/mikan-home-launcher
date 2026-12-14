// SPDX-License-Identifier: Apache-2.0
// Added by Mikan Home contributors on 2026-12-14: switchable clock, weather and live lyrics widget.
package app.lawnchair.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import com.android.launcher3.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * A single resizable home-screen widget with two switchable cards:
 * clock/weather and the same live lyric state used by Mikan Home Lyrics.
 */
class MikanHomeWidgetStackWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_NEXT -> {
                val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, INVALID_WIDGET_ID)
                if (widgetId != INVALID_WIDGET_ID) {
                    val next = (currentPage(context, widgetId) + 1) % PAGE_COUNT
                    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .edit().putInt(pageKey(widgetId), next).apply()
                    updateWidget(context, AppWidgetManager.getInstance(context), widgetId)
                }
            }
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> refreshAll(context)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            appWidgetIds.forEach { id ->
                remove(pageKey(id))
                remove(weatherKey(id))
                remove(weatherCityKey(id))
                remove(weatherTimeKey(id))
                remove(weatherLoadingKey(id))
            }
        }.apply()
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        private const val PREFS = "mikan_home_widget_stack"
        private const val ACTION_NEXT = "app.lawnchair.widgetstack.NEXT"
        private const val PAGE_COUNT = 2
        private const val INVALID_WIDGET_ID = AppWidgetManager.INVALID_APPWIDGET_ID
        private const val WEATHER_REFRESH_INTERVAL_MS = 30L * 60L * 1000L

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MikanHomeWidgetStackWidget::class.java))
            ids.forEach { updateWidget(context, manager, it) }
        }

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.widget_mikanhome_stack)
            val city = MikanHomeClockWeatherWidget.cityFor(context, widgetId)
            val cachedCity = prefs.getString(weatherCityKey(widgetId), "").orEmpty()
            val cachedWeather = if (cachedCity == city) prefs.getString(weatherKey(widgetId), "").orEmpty() else ""
            val weatherText = when {
                city.isBlank() -> context.getString(R.string.mikanhome_weather_set_city)
                cachedWeather.isNotBlank() -> cachedWeather
                else -> context.getString(R.string.mikanhome_weather_loading, city)
            }

            views.setTextViewText(
                R.id.mikanhome_stack_date,
                DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date()),
            )
            views.setTextViewText(R.id.mikanhome_stack_weather_text, weatherText)

            val lyrics = MikanHomeLyricsState.read(context)
            val hasTrack = lyrics.title.isNotBlank()
            val lines = lyrics.visibleLines()
            views.setTextViewText(
                R.id.mikanhome_stack_lyrics_title,
                if (hasTrack) lyrics.title else context.getString(R.string.mikanhome_stack_lyrics_waiting),
            )
            views.setTextViewText(R.id.mikanhome_stack_lyrics_artist, lyrics.artist)
            views.setTextViewText(R.id.mikanhome_stack_lyrics_previous, lines.first)
            views.setTextViewText(R.id.mikanhome_stack_lyrics_current, lines.second)
            views.setTextViewText(R.id.mikanhome_stack_lyrics_next, lines.third)

            val listenerEnabled = MikanHomeLyricsListenerService.isEnabled(context)
            val lyricStatus = when {
                !listenerEnabled -> context.getString(R.string.mikanhome_stack_lyrics_enable_access)
                !hasTrack -> context.getString(R.string.mikanhome_lyrics_status_idle)
                lyrics.errorText.isNotBlank() -> lyrics.errorText
                lyrics.lyricsLoading -> context.getString(R.string.mikanhome_lyrics_status_loading)
                lyrics.syncedLyrics.isNotBlank() -> context.getString(R.string.mikanhome_lyrics_status_synced)
                lyrics.plainLyrics.isNotBlank() -> context.getString(R.string.mikanhome_lyrics_status_plain)
                else -> context.getString(R.string.mikanhome_lyrics_status_not_found)
            }
            views.setTextViewText(R.id.mikanhome_stack_lyrics_status, lyricStatus)
            val showingLyrics = currentPage(context, widgetId) == 1
            views.setViewVisibility(
                R.id.mikanhome_stack_page_clock,
                if (showingLyrics) View.GONE else View.VISIBLE,
            )
            views.setViewVisibility(
                R.id.mikanhome_stack_page_lyrics,
                if (showingLyrics) View.VISIBLE else View.GONE,
            )

            val nextIntent = Intent(context, MikanHomeWidgetStackWidget::class.java)
                .setAction(ACTION_NEXT)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            val nextPendingIntent = PendingIntent.getBroadcast(
                context,
                widgetId + 86000,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.mikanhome_stack_switch, nextPendingIntent)
            views.setOnClickPendingIntent(R.id.mikanhome_stack_root, nextPendingIntent)

            val configIntent = Intent(context, MikanHomeWidgetStackConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val configPendingIntent = PendingIntent.getActivity(
                context,
                widgetId + 86100,
                configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.mikanhome_stack_weather_text, configPendingIntent)
            views.setOnClickPendingIntent(R.id.mikanhome_stack_lyrics_status, configPendingIntent)
            manager.updateAppWidget(widgetId, views)

            val lastFetch = prefs.getLong(weatherTimeKey(widgetId), 0L)
            val isLoading = prefs.getBoolean(weatherLoadingKey(widgetId), false)
            val cityChanged = cachedCity != city
            if (city.isNotBlank() && !isLoading &&
                (cityChanged || System.currentTimeMillis() - lastFetch >= WEATHER_REFRESH_INTERVAL_MS)
            ) {
                refreshWeather(context, manager, widgetId, city)
            }
        }

        private fun refreshWeather(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            city: String,
        ) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.edit().putBoolean(weatherLoadingKey(widgetId), true).apply()
            thread(name = "MikanHomeStackWeather") {
                val result = runCatching {
                    MikanHomeClockWeatherWidget.fetchWeatherForStack(context, city)
                }.getOrElse {
                    context.getString(R.string.mikanhome_weather_unavailable, city)
                }
                Handler(Looper.getMainLooper()).post {
                    if (MikanHomeClockWeatherWidget.cityFor(context, widgetId) != city) {
                        prefs.edit().putBoolean(weatherLoadingKey(widgetId), false).apply()
                        return@post
                    }
                    prefs.edit()
                        .putString(weatherCityKey(widgetId), city)
                        .putString(weatherKey(widgetId), result)
                        .putLong(weatherTimeKey(widgetId), System.currentTimeMillis())
                        .putBoolean(weatherLoadingKey(widgetId), false)
                        .apply()
                    updateWidget(context, manager, widgetId)
                }
            }
        }

        private fun currentPage(context: Context, widgetId: Int): Int =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(pageKey(widgetId), 0).coerceIn(0, PAGE_COUNT - 1)

        private fun pageKey(id: Int) = "page_$id"
        private fun weatherKey(id: Int) = "weather_$id"
        private fun weatherCityKey(id: Int) = "weather_city_$id"
        private fun weatherTimeKey(id: Int) = "weather_time_$id"
        private fun weatherLoadingKey(id: Int) = "weather_loading_$id"
    }
}
