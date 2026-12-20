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

    /** An app was removed or replaced: redraw so previews never show a stale or missing icon. */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_PACKAGE_FULLY_REMOVED || intent.action == Intent.ACTION_PACKAGE_REPLACED) {
            refreshAll(context)
            AreaWidgetProvider.refreshAll(context)
        }
    }

    companion object {
        private val iconIds = intArrayOf(R.id.icon0, R.id.icon1, R.id.icon2, R.id.icon3)

        fun refreshAll(context: Context) {
            val m = AppWidgetManager.getInstance(context)
            m.getAppWidgetIds(ComponentName(context, FolderWidgetProvider::class.java)).forEach { update(context, m, it) }
        }

        fun update(context: Context, m: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_folder)
            val folder = WidgetBindings.folderId(context, widgetId)?.let { com.hereliesaz.smartfolders.core.FolderTree.find(Graph.snapshot(context).folders, it) }
            val name = folder?.name ?: context.getString(R.string.widget_folder_missing)
            views.setTextViewText(R.id.widget_name, name)
            views.setContentDescription(R.id.widget_root, name)
            val pkgs = folder?.items?.filterIsInstance<FolderItem.App>()?.map { it.packageName }.orEmpty()
                .filter { runCatching { context.packageManager.getApplicationInfo(it, 0) }.isSuccess }
            iconIds.forEachIndexed { i, id ->
                val bmp = pkgs.getOrNull(i)?.let { icon(context, it) }
                if (bmp != null) views.setImageViewBitmap(id, bmp) else views.setImageViewResource(id, android.R.color.transparent)
            }
            if (folder == null) {
                // The folder is gone: tapping opens the app so the dead tile is explained, not silent.
                val home = Intent(context, com.hereliesaz.smartfolders.MainActivity::class.java)
                views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, widgetId, home, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            } else {
                val open = Intent(context, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, folder.id)
                val pi = PendingIntent.getActivity(context, widgetId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_root, pi)
            }
            val empty = folder != null && folder.items.isEmpty()
            views.setViewVisibility(R.id.widget_add, if (empty) android.view.View.VISIBLE else android.view.View.GONE)
            if (empty) {
                val add = Intent(context, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, folder!!.id).putExtra(FolderActivity.EXTRA_OPEN_DRAWER, true)
                views.setOnClickPendingIntent(R.id.widget_add, PendingIntent.getActivity(context, -widgetId - 1, add, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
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

    /** Drops bindings that point at folders that no longer exist. */
    fun unbindFolders(c: Context, folderIds: Set<String>) = prefs(c).edit { prefs(c).all.filterValues { it in folderIds }.keys.forEach { remove(it) } }
}
