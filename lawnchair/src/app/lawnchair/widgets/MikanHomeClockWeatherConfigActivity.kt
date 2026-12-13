// SPDX-License-Identifier: Apache-2.0
// Modified by Mikan Home contributors on 2026-12-13: original city preference screen for weather widget.
package app.lawnchair.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.android.launcher3.R

class MikanHomeClockWeatherConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        setResult(RESULT_CANCELED)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val padding = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }
        root.addView(TextView(this).apply {
            text = getString(R.string.mikanhome_weather_config_title)
            textSize = 22f
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = getString(R.string.mikanhome_weather_privacy_note)
            textSize = 14f
            setPadding(0, padding / 2, 0, padding / 2)
        }, matchWrap())
        val cityInput = EditText(this).apply {
            hint = getString(R.string.mikanhome_weather_city_hint)
            setSingleLine(true)
            setText(MikanHomeClockWeatherWidget.cityFor(this@MikanHomeClockWeatherConfigActivity, widgetId))
        }
        root.addView(cityInput, matchWrap())
        root.addView(Button(this).apply {
            text = getString(R.string.mikanhome_weather_save_city)
            setOnClickListener {
                MikanHomeClockWeatherWidget.saveCity(this@MikanHomeClockWeatherConfigActivity, widgetId, cityInput.text.toString())
                MikanHomeClockWeatherWidget.updateWidget(
                    this@MikanHomeClockWeatherConfigActivity,
                    AppWidgetManager.getInstance(this@MikanHomeClockWeatherConfigActivity),
                    widgetId,
                )
                setResult(RESULT_OK, intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                finish()
            }
        }, matchWrap())
        setContentView(root)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    )
}
