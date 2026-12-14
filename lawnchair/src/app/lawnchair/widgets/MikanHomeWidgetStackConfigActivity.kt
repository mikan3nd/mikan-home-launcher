// SPDX-License-Identifier: Apache-2.0
// Added by Mikan Home contributors on 2026-12-14: city and lyric-access setup for the widget stack.
package app.lawnchair.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.android.launcher3.R

class MikanHomeWidgetStackConfigActivity : Activity() {
    private var widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        setResult(RESULT_CANCELED)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val padding = (22 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }
        root.addView(TextView(this).apply {
            text = getString(R.string.mikanhome_stack_config_title)
            textSize = 22f
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = getString(R.string.mikanhome_stack_privacy_note)
            textSize = 14f
            setPadding(0, padding / 2, 0, padding / 2)
        }, matchWrap())

        val cityInput = EditText(this).apply {
            hint = getString(R.string.mikanhome_stack_city_hint)
            setSingleLine(true)
            setText(MikanHomeClockWeatherWidget.cityFor(this@MikanHomeWidgetStackConfigActivity, widgetId))
        }
        root.addView(cityInput, matchWrap())
        root.addView(Button(this).apply {
            text = getString(R.string.mikanhome_stack_save)
            setOnClickListener {
                MikanHomeClockWeatherWidget.saveCity(
                    this@MikanHomeWidgetStackConfigActivity,
                    widgetId,
                    cityInput.text.toString(),
                )
                MikanHomeWidgetStackWidget.updateWidget(
                    this@MikanHomeWidgetStackConfigActivity,
                    AppWidgetManager.getInstance(this@MikanHomeWidgetStackConfigActivity),
                    widgetId,
                )
                setResult(RESULT_OK, intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                finish()
            }
        }, matchWrap())
        root.addView(Button(this).apply {
            text = getString(R.string.mikanhome_stack_lyrics_enable_access)
            setOnClickListener {
                runCatching {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
        }, matchWrap())
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            MikanHomeLyricsListenerService.isEnabled(this)
        ) {
            MikanHomeLyricsListenerService.requestRebind(this)
            MikanHomeWidgetStackWidget.updateWidget(
                this,
                AppWidgetManager.getInstance(this),
                widgetId,
            )
        }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    )
}
