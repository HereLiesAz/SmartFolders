package com.hereliesaz.smartfolders.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import androidx.core.content.edit
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import com.hereliesaz.smartfolders.FolderActivity
import com.hereliesaz.smartfolders.R
import com.hereliesaz.smartfolders.core.FolderItem
import com.hereliesaz.smartfolders.data.Graph

/** Home-screen face of a folder: 2x2 icon preview + name. Tap opens [FolderActivity]. */
class FolderWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { update(context, manager, it) }

    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { WidgetBindings.unbind(context, it) }

    companion object {
        private val iconIds = intArrayOf(R.id.icon0, R.id.icon1, R.id.icon2, R.id.icon3)

        fun refreshAll(context: Context) {
            val m = AppWidgetManager.getInstance(context)
            m.getAppWidgetIds(ComponentName(context, FolderWidgetProvider::class.java)).forEach { update(context, m, it) }
        }

        fun update(context: Context, m: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_folder)
            val folder = WidgetBindings.folderId(context, widgetId)?.let { com.hereliesaz.smartfolders.core.FolderTree.find(Graph.snapshot(context).folders, it) }
            views.setTextViewText(R.id.widget_name, folder?.name.orEmpty())
            val pkgs = folder?.items?.filterIsInstance<FolderItem.App>()?.map { it.packageName }.orEmpty()
            iconIds.forEachIndexed { i, id ->
                val bmp = pkgs.getOrNull(i)?.let { icon(context, it) }
                if (bmp != null) views.setImageViewBitmap(id, bmp) else views.setImageViewResource(id, android.R.color.transparent)
            }
            if (folder != null) {
                val open = Intent(context, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, folder.id)
                val pi = PendingIntent.getActivity(context, widgetId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_root, pi)
            }
            m.updateAppWidget(widgetId, views)
        }

        private fun icon(context: Context, pkg: String): Bitmap? = runCatching {
            val d = context.packageManager.getApplicationIcon(pkg)
            createBitmap(96, 96).also { d.setBounds(0, 0, 96, 96); d.draw(Canvas(it)) }
        }.getOrNull()
    }
}

/** Which folder each placed widget instance shows. */
object WidgetBindings {
    private fun prefs(c: Context) = c.getSharedPreferences("widget_bindings", Context.MODE_PRIVATE)
    fun bind(c: Context, widgetId: Int, folderId: String) = prefs(c).edit { putString(widgetId.toString(), folderId) }
    fun folderId(c: Context, widgetId: Int): String? = prefs(c).getString(widgetId.toString(), null)
    fun unbind(c: Context, widgetId: Int) = prefs(c).edit { remove(widgetId.toString()) }
}
