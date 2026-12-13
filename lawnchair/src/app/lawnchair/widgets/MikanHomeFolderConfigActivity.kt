// SPDX-License-Identifier: Apache-2.0
// Modified by Mikan Home contributors on 2026-12-13: original shortcut widget setup.
package app.lawnchair.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.android.launcher3.R
import java.util.Locale

/** Lets the user select up to four launcher activities for a direct-launch 2x2 widget. */
class MikanHomeFolderConfigActivity : Activity() {
    private var widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private val choices = mutableListOf<Pair<ComponentName, CheckBox>>()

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

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }
        root.addView(TextView(this).apply {
            text = getString(R.string.mikanhome_superfolder_title)
            textSize = 22f
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = getString(R.string.mikanhome_superfolder_instructions)
            textSize = 14f
            setPadding(0, dp(8), 0, dp(8))
        }, matchWrap())

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list) }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = packageManager.queryIntentActivities(launcherIntent, 0)
            .asSequence()
            .mapNotNull { resolveInfo ->
                val info = resolveInfo.activityInfo ?: return@mapNotNull null
                if (info.packageName == packageName) return@mapNotNull null
                ComponentName(info.packageName, info.name) to info.loadLabel(packageManager).toString()
            }
            .distinctBy { it.first.flattenToString() }
            .sortedBy { it.second.lowercase(Locale.getDefault()) }
            .toList()

        activities.forEach { (component, label) ->
            val checkBox = CheckBox(this).apply {
                text = label
                textSize = 16f
                tag = component.flattenToString()
            }
            choices += component to checkBox
            list.addView(checkBox, matchWrap())
        }

        root.addView(Button(this).apply {
            text = getString(R.string.mikanhome_superfolder_save)
            setOnClickListener { saveSelection() }
        }, matchWrap())
        setContentView(root)
    }

    private fun saveSelection() {
        val selected = choices.filter { it.second.isChecked }.take(4).map { it.first.flattenToString() }
        MikanHomeSuperfolderStore.save(this, widgetId, selected)
        MikanHomeSuperfolderWidget.updateWidget(this, AppWidgetManager.getInstance(this), widgetId)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    )
}
