// SPDX-License-Identifier: Apache-2.0
// Modified by Mikan Home contributors on 2026-12-15: load the app picker asynchronously and virtualize its rows.
package app.lawnchair.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import com.android.launcher3.R
import java.util.Locale
import kotlin.concurrent.thread

/** Lets the user select up to four launcher activities for a direct-launch 2x2 widget. */
class MikanHomeFolderConfigActivity : Activity() {
    private data class AppChoice(val component: ComponentName, val label: String)

    private var widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var choices: List<AppChoice> = emptyList()
    private lateinit var appList: ListView
    private lateinit var loadingIndicator: ProgressBar
    private lateinit var saveButton: Button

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
        root.addView(
            TextView(this).apply {
                text = getString(R.string.mikanhome_superfolder_title)
                textSize = 22f
            },
            matchWrap(),
        )
        root.addView(
            TextView(this).apply {
                text = getString(R.string.mikanhome_superfolder_instructions)
                textSize = 14f
                setPadding(0, dp(8), 0, dp(8))
            },
            matchWrap(),
        )

        loadingIndicator = ProgressBar(this)
        root.addView(
            loadingIndicator,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL },
        )

        appList = ListView(this).apply {
            choiceMode = ListView.CHOICE_MODE_MULTIPLE
            adapter = ArrayAdapter(
                this@MikanHomeFolderConfigActivity,
                android.R.layout.simple_list_item_multiple_choice,
                mutableListOf<String>(),
            )
        }
        root.addView(appList, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        saveButton = Button(this).apply {
            text = getString(R.string.mikanhome_superfolder_save)
            isEnabled = false
            setOnClickListener { saveSelection() }
        }
        root.addView(saveButton, matchWrap())
        setContentView(root)
        loadActivities()
    }

    private fun loadActivities() {
        thread(name = "MikanHomeAppPicker") {
            val activities = runCatching {
                val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                packageManager.queryIntentActivities(launcherIntent, 0)
                    .asSequence()
                    .mapNotNull { resolveInfo ->
                        val info = resolveInfo.activityInfo ?: return@mapNotNull null
                        if (info.packageName == packageName) return@mapNotNull null
                        AppChoice(
                            ComponentName(info.packageName, info.name),
                            info.loadLabel(packageManager).toString(),
                        )
                    }
                    .distinctBy { it.component.flattenToString() }
                    .sortedBy { it.label.lowercase(Locale.getDefault()) }
                    .toList()
            }.getOrDefault(emptyList())
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                choices = activities
                val adapter = appList.adapter as ArrayAdapter<String>
                adapter.addAll(activities.map(AppChoice::label))
                loadingIndicator.visibility = View.GONE
                saveButton.isEnabled = true
            }
        }
    }

    private fun saveSelection() {
        val selected = buildList {
            val checkedPositions = appList.checkedItemPositions
            for (position in choices.indices) {
                if (checkedPositions.get(position)) add(choices[position].component.flattenToString())
                if (size == 4) break
            }
        }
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
