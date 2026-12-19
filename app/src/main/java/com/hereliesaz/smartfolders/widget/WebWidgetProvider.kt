package com.hereliesaz.smartfolders.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import androidx.core.content.edit
import android.content.Intent
import android.widget.RemoteViews
import com.hereliesaz.smartfolders.FolderActivity
import com.hereliesaz.smartfolders.R
import com.hereliesaz.smartfolders.core.FolderItem
import com.hereliesaz.smartfolders.core.FolderTree
import com.hereliesaz.smartfolders.data.Graph
import com.hereliesaz.smartfolders.web.SnapshotWorker

/**
 * Home face of a web widget. Home widgets cannot host a WebView, so this shows the latest snapshot;
 * tapping opens the folder holding the live view.
 */
class WebWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
        val store = SnapshotWorker.store(context)
        if (ids.any { id -> WebBindings.get(context, id)?.let { store.lastRendered(it.webId) == null } == true }) SnapshotWorker.renderNow(context)
    }

    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { WebBindings.unbind(context, it) }

    companion object {
        fun refreshAll(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            m.getAppWidgetIds(ComponentName(c, WebWidgetProvider::class.java)).forEach { update(c, m, it) }
        }

        private fun webItems(items: List<FolderItem>): List<FolderItem.Web> =
            items.flatMap { when (it) { is FolderItem.Web -> listOf(it); is FolderItem.Sub -> webItems(it.folder.items); else -> emptyList() } }

        fun update(c: Context, m: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(c.packageName, R.layout.widget_web)
            val b = WebBindings.get(c, widgetId)
            if (b != null) {
                SnapshotWorker.store(c).load(b.webId)?.let { views.setImageViewBitmap(R.id.web_image, it) }
                val snap = Graph.snapshot(c)
                val folder = FolderTree.find(snap.folders, b.folderId)
                val area = snap.areas.firstOrNull { it.id == b.folderId }
                val items = folder?.items ?: area?.items.orEmpty()
                val title = webItems(items).firstOrNull { it.widgetId == b.webId }?.title
                val shownTitle = title ?: c.getString(R.string.widget_web_missing)
                views.setTextViewText(R.id.web_title, shownTitle)
                views.setContentDescription(R.id.web_image, shownTitle)
                val open = if (area != null) Intent(c, com.hereliesaz.smartfolders.AreaActivity::class.java).putExtra(com.hereliesaz.smartfolders.AreaActivity.EXTRA_AREA_ID, area.id)
                else Intent(c, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, b.folderId)
                views.setOnClickPendingIntent(R.id.web_root, PendingIntent.getActivity(c, widgetId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
            m.updateAppWidget(widgetId, views)
        }
    }
}

data class WebBinding(val folderId: String, val webId: String)

object WebBindings {
    private fun prefs(c: Context) = c.getSharedPreferences("web_bindings", Context.MODE_PRIVATE)
    fun bind(c: Context, widgetId: Int, b: WebBinding) = prefs(c).edit { putString(widgetId.toString(), "${b.folderId}|${b.webId}") }
    fun get(c: Context, widgetId: Int): WebBinding? = prefs(c).getString(widgetId.toString(), null)?.split("|")?.takeIf { it.size == 2 }?.let { WebBinding(it[0], it[1]) }
    fun unbind(c: Context, widgetId: Int) = prefs(c).edit { remove(widgetId.toString()) }

    /** Drops bindings whose container (folder or area) no longer exists. */
    fun unbindContainers(c: Context, containerIds: Set<String>) = prefs(c).edit {
        prefs(c).all.filterValues { (it as? String)?.substringBefore("|") in containerIds }.keys.forEach { remove(it) }
    }
}
