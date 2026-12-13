// SPDX-License-Identifier: Apache-2.0
// Modified by Mikan Home contributors on 2026-12-13: original 2x2 direct-launch widget.
package app.lawnchair.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.widget.RemoteViews
import com.android.launcher3.R

internal object MikanHomeSuperfolderStore {
    private const val PREFS = "mikan_home_superfolder_widgets"

    fun read(context: Context, widgetId: Int, slot: Int): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key(widgetId, slot), null)

    fun save(context: Context, widgetId: Int, componentNames: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            repeat(4) { remove(key(widgetId, it)) }
            componentNames.take(4).forEachIndexed { index, name -> putString(key(widgetId, index), name) }
        }.apply()
    }

    fun remove(context: Context, widgetIds: IntArray) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            widgetIds.forEach { id -> repeat(4) { remove(key(id, it)) } }
        }.apply()
    }

    private fun key(widgetId: Int, slot: Int) = "widget_${widgetId}_slot_$slot"
}

class MikanHomeSuperfolderWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateWidget(context, manager, it) }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        MikanHomeSuperfolderStore.remove(context, appWidgetIds)
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        private val cellIds = intArrayOf(R.id.folder_cell_0, R.id.folder_cell_1, R.id.folder_cell_2, R.id.folder_cell_3)
        private val iconIds = intArrayOf(R.id.folder_icon_0, R.id.folder_icon_1, R.id.folder_icon_2, R.id.folder_icon_3)
        private val labelIds = intArrayOf(R.id.folder_label_0, R.id.folder_label_1, R.id.folder_label_2, R.id.folder_label_3)

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_mikanhome_superfolder)
            val pm = context.packageManager
            repeat(4) { slot ->
                val flattened = MikanHomeSuperfolderStore.read(context, widgetId, slot)
                val component = flattened?.let { ComponentName.unflattenFromString(it) }
                val activityInfo = try {
                    component?.let { pm.getActivityInfo(it, 0) }
                } catch (_: PackageManager.NameNotFoundException) {
                    null
                }
                if (component != null && activityInfo != null) {
                    views.setImageViewBitmap(iconIds[slot], drawableToBitmap(activityInfo.loadIcon(pm)))
                    views.setTextViewText(labelIds[slot], activityInfo.loadLabel(pm))
                    val launchIntent = Intent(Intent.ACTION_MAIN)
                        .addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(component)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    val click = PendingIntent.getActivity(
                        context,
                        widgetId * 10 + slot,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(cellIds[slot], click)
                } else {
                    views.setImageViewResource(iconIds[slot], R.drawable.ic_mikanhome_add_app)
                    views.setTextViewText(labelIds[slot], context.getString(R.string.mikanhome_add_app))
                    val configIntent = Intent(context, MikanHomeFolderConfigActivity::class.java)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val click = PendingIntent.getActivity(
                        context,
                        widgetId * 10 + slot,
                        configIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(cellIds[slot], click)
                }
            }
            manager.updateAppWidget(widgetId, views)
        }

        private fun drawableToBitmap(drawable: Drawable): Bitmap {
            val size = 96
            return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, size, size)
                drawable.draw(canvas)
            }
        }
    }
}
