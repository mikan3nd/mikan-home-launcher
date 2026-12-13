// SPDX-License-Identifier: Apache-2.0
// Added by Mikan Home contributors on 2026-12-14: explicit notification-access setup for beta lyrics.
package app.lawnchair.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.android.launcher3.R

class MikanHomeLyricsConfigActivity : Activity() {
    private var widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var completed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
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
            text = getString(R.string.mikanhome_lyrics_setup_title)
            textSize = 22f
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = getString(R.string.mikanhome_lyrics_setup_privacy)
            textSize = 15f
            setPadding(0, padding / 2, 0, padding)
        }, matchWrap())
        root.addView(Button(this).apply {
            text = getString(R.string.mikanhome_lyrics_enable_access)
            setOnClickListener {
                runCatching {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }.onFailure {
                    Toast.makeText(this@MikanHomeLyricsConfigActivity, R.string.mikanhome_lyrics_settings_unavailable, Toast.LENGTH_LONG).show()
                }
            }
        }, matchWrap())
        root.addView(Button(this).apply {
            text = getString(R.string.mikanhome_lyrics_cancel)
            setOnClickListener { finish() }
        }, matchWrap())
        setContentView(root)

        if (MikanHomeLyricsListenerService.isEnabled(this)) completeConfiguration()
    }

    override fun onResume() {
        super.onResume()
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && MikanHomeLyricsListenerService.isEnabled(this)) {
            completeConfiguration()
        }
    }

    private fun completeConfiguration() {
        if (completed) return
        completed = true
        MikanHomeLyricsListenerService.requestRebind(this)
        MikanHomeLyricsWidget.refreshAll(this)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        setResult(RESULT_OK, result)
        finish()
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    )
}
