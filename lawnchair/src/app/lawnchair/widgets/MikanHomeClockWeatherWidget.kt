// SPDX-License-Identifier: Apache-2.0
// Modified by Mikan Home contributors on 2026-12-13: original clock, date, and opt-in city weather widget.
// Modified by Mikan Home contributors on 2026-12-15: add accessible manual weather refresh with stale-response protection.
package app.lawnchair.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import com.android.launcher3.R
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import org.json.JSONObject

class MikanHomeClockWeatherWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WEATHER -> {
                val widgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
                val manager = AppWidgetManager.getInstance(context)
                val city = cityFor(context, widgetId)
                if (city.isBlank()) {
                    updateWidget(context, manager, widgetId)
                    return
                }
                renderWidget(
                    context,
                    manager,
                    widgetId,
                    city,
                    context.getString(R.string.mikanhome_weather_loading, city),
                    isRefreshing = true,
                )
                refreshWeather(context, manager, widgetId, city)
            }

            in refreshActions -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, javaClass))
                onUpdate(context, manager, ids)
            }
        }
    }

    companion object {
        private const val PREFS = "mikan_home_widget_settings"
        private const val CITY_PREFIX = "weather_city_"
        private const val ACTION_REFRESH_WEATHER = "io.github.mikan3nd.mikanhome.action.REFRESH_WEATHER"
        private const val WEATHER_REFRESH_REQUEST_OFFSET = 200000
        private val refreshGenerations = ConcurrentHashMap<Int, AtomicLong>()
        private val refreshActions = setOf(
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )

        fun cityFor(context: Context, widgetId: Int): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(CITY_PREFIX + widgetId, "")
            .orEmpty()

        fun saveCity(context: Context, widgetId: Int, city: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(CITY_PREFIX + widgetId, city.trim())
                .apply()
        }

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val city = cityFor(context, widgetId)
            renderWidget(
                context,
                manager,
                widgetId,
                city,
                if (city.isBlank()) {
                    context.getString(R.string.mikanhome_weather_set_city)
                } else {
                    context.getString(R.string.mikanhome_weather_loading, city)
                },
                isRefreshing = city.isNotBlank(),
            )
            if (city.isNotBlank()) refreshWeather(context, manager, widgetId, city)
        }

        private fun renderWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            city: String,
            weatherText: String,
            isRefreshing: Boolean,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_mikanhome_clock_weather)
            views.setTextViewText(
                R.id.widget_date,
                DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date()),
            )
            views.setTextViewText(R.id.widget_weather, weatherText)
            val configureIntent = Intent(context, MikanHomeClockWeatherConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val configurePendingIntent = PendingIntent.getActivity(
                context,
                widgetId,
                configureIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_weather, configurePendingIntent)
            val refreshPendingIntent = if (city.isBlank()) {
                PendingIntent.getActivity(
                    context,
                    widgetId + WEATHER_REFRESH_REQUEST_OFFSET,
                    configureIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            } else {
                val refreshIntent = Intent(context, MikanHomeClockWeatherWidget::class.java)
                    .setAction(ACTION_REFRESH_WEATHER)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                PendingIntent.getBroadcast(
                    context,
                    widgetId + WEATHER_REFRESH_REQUEST_OFFSET,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
            views.setOnClickPendingIntent(R.id.widget_weather_refresh, refreshPendingIntent)
            views.setBoolean(R.id.widget_weather_refresh, "setEnabled", !isRefreshing)
            manager.updateAppWidget(widgetId, views)
        }

        private fun refreshWeather(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            city: String,
        ) {
            val generation = refreshGenerations.computeIfAbsent(widgetId) { AtomicLong() }.incrementAndGet()
            thread(name = "MikanHomeWeather") {
                val weatherText = runCatching { fetchWeather(context, city) }
                    .getOrElse { context.getString(R.string.mikanhome_weather_unavailable, city) }
                Handler(Looper.getMainLooper()).post {
                    if (refreshGenerations[widgetId]?.get() != generation) return@post
                    if (cityFor(context, widgetId) != city) return@post
                    renderWidget(context, manager, widgetId, city, weatherText, isRefreshing = false)
                }
            }
        }

        internal fun fetchWeatherForStack(context: Context, city: String): String = fetchWeather(context, city)

        private fun fetchWeather(context: Context, city: String): String {
            val encodedCity = URLEncoder.encode(city, StandardCharsets.UTF_8.name())
            val language = URLEncoder.encode(Locale.getDefault().language, StandardCharsets.UTF_8.name())
            val geocoding = getJson(
                "https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1&language=$language&format=json",
            )
            val location = geocoding.optJSONArray("results")?.optJSONObject(0)
                ?: return context.getString(R.string.mikanhome_weather_city_not_found, city)
            val latitude = location.getDouble("latitude")
            val longitude = location.getDouble("longitude")
            val resolvedName = location.optString("name", city)
            val query = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code&timezone=auto"
            val current = getJson(query).optJSONObject("current")
                ?: return context.getString(R.string.mikanhome_weather_unavailable, resolvedName)
            val temperature = current.getDouble("temperature_2m").toInt()
            val description = weatherDescription(context, current.optInt("weather_code", -1))
            return context.getString(R.string.mikanhome_weather_result, resolvedName, temperature, description)
        }

        private fun getJson(address: String): JSONObject {
            val connection = URL(address).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 7000
                connection.readTimeout = 7000
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", "MikanHome/1.0")
                if (connection.responseCode !in 200..299) error("Weather service returned ${connection.responseCode}")
                return connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                    JSONObject(reader.readText())
                }
            } finally {
                connection.disconnect()
            }
        }

        private fun weatherDescription(context: Context, code: Int): String {
            val resource = when (code) {
                0 -> R.string.mikanhome_weather_clear
                1, 2 -> R.string.mikanhome_weather_partly_cloudy
                3, 45, 48 -> R.string.mikanhome_weather_cloudy
                in 51..67, in 80..82 -> R.string.mikanhome_weather_rain
                in 71..77, 85, 86 -> R.string.mikanhome_weather_snow
                in 95..99 -> R.string.mikanhome_weather_storm
                else -> R.string.mikanhome_weather_conditions
            }
            return context.getString(resource)
        }
    }
}
