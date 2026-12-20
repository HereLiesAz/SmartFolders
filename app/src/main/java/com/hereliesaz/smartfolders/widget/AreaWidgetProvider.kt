package com.hereliesaz.smartfolders.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.hereliesaz.smartfolders.LaunchActivity
import com.hereliesaz.smartfolders.R
import com.hereliesaz.smartfolders.core.FolderItem
import com.hereliesaz.smartfolders.core.HomeItems
import com.hereliesaz.smartfolders.data.Graph

/** Home-screen face of an area: a real grid of its apps, shortcuts and sub-folders. Scrolls only if the area does. */
class AreaWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { update(context, manager, it) }
    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { AreaBindings.unbind(context, it) }

    companion object {
        private val layouts = intArrayOf(0, R.layout.widget_area_c1, R.layout.widget_area_c2, R.layout.widget_area_c3, R.layout.widget_area_c4, R.layout.widget_area_c5, R.layout.widget_area_c6)

        fun refreshAll(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, AreaWidgetProvider::class.java))
            ids.forEach { update(c, m, it) }
            m.notifyAppWidgetViewDataChanged(ids, R.id.area_grid)
        }

        fun update(c: Context, m: AppWidgetManager, widgetId: Int) {
            val area = AreaBindings.areaId(c, widgetId)?.let { id -> Graph.snapshot(c).areas.firstOrNull { it.id == id } }
            val views = RemoteViews(c.packageName, layouts[HomeItems.columnsVariant(area?.config?.columns ?: 4)])
            if (area != null) {
                val svc = Intent(c, AreaWidgetService::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId).apply { data = toUri(Intent.URI_INTENT_SCHEME).toUri() }
                views.setRemoteAdapter(R.id.area_grid, svc)
                val tpl = Intent(c, LaunchActivity::class.java)
                views.setPendingIntentTemplate(R.id.area_grid, PendingIntent.getActivity(c, widgetId, tpl, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE))
                val empty = HomeItems.visible(area).isEmpty()
                views.setViewVisibility(R.id.area_add, if (empty) android.view.View.VISIBLE else android.view.View.GONE)
                if (empty) {
                    val add = Intent(c, com.hereliesaz.smartfolders.AreaActivity::class.java).putExtra(com.hereliesaz.smartfolders.AreaActivity.EXTRA_AREA_ID, area.id).putExtra(com.hereliesaz.smartfolders.AreaActivity.EXTRA_OPEN_DRAWER, true)
                    views.setOnClickPendingIntent(R.id.area_add, PendingIntent.getActivity(c, -widgetId - 1, add, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                }
            }
            m.updateAppWidget(widgetId, views)
        }
    }
}

class AreaWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID))

    private class Factory(private val c: Context, private val widgetId: Int) : RemoteViewsFactory {
        private var items: List<FolderItem> = emptyList()
        private var showLabels = true

        override fun onCreate() = load()
        override fun onDataSetChanged() = load()
        override fun onDestroy() {}

        private fun load() {
            val area = AreaBindings.areaId(c, widgetId)?.let { id -> Graph.snapshot(c).areas.firstOrNull { it.id == id } }
            items = area?.let(HomeItems::visible).orEmpty()
            showLabels = area?.config?.style?.showLabels ?: true
        }

        override fun getCount() = items.size
        override fun getViewAt(i: Int): RemoteViews {
            val item = items[i]
            val v = RemoteViews(c.packageName, R.layout.widget_area_item)
            val fill = Intent()
            when (item) {
                is FolderItem.App -> { v.setTextViewText(R.id.item_label, label(item.packageName)); icon(item.packageName)?.let { v.setImageViewBitmap(R.id.item_icon, it) }; fill.putExtra(LaunchActivity.EXTRA_PKG, item.packageName) }
                is FolderItem.Shortcut -> { v.setTextViewText(R.id.item_label, item.label); item.intentUri?.let { fill.putExtra(LaunchActivity.EXTRA_URI, it) } }
                is FolderItem.Sub -> { v.setTextViewText(R.id.item_label, item.folder.name); fill.putExtra(LaunchActivity.EXTRA_FOLDER, item.folder.id) }
                is FolderItem.Web, is FolderItem.Widget -> {} // not supported on the home face; HomeItems.visible filters them out
            }
            if (!showLabels) v.setViewVisibility(R.id.item_label, android.view.View.GONE)
            v.setOnClickFillInIntent(R.id.item_icon, fill); v.setOnClickFillInIntent(R.id.item_label, fill)
            return v
        }

        private fun label(pkg: String) = runCatching { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
        private fun icon(pkg: String): Bitmap? = runCatching {
            val d = c.packageManager.getApplicationIcon(pkg)
            createBitmap(96, 96).also { d.setBounds(0, 0, 96, 96); d.draw(Canvas(it)) }
        }.getOrNull()

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(i: Int) = i.toLong()
        override fun hasStableIds() = false
    }
}

object AreaBindings {
    private fun prefs(c: Context) = c.getSharedPreferences("area_bindings", Context.MODE_PRIVATE)
    fun bind(c: Context, widgetId: Int, areaId: String) = prefs(c).edit { putString(widgetId.toString(), areaId) }
    fun areaId(c: Context, widgetId: Int): String? = prefs(c).getString(widgetId.toString(), null)
    fun unbind(c: Context, widgetId: Int) = prefs(c).edit { remove(widgetId.toString()) }

    /** Drops bindings that point at areas that no longer exist. */
    fun unbindAreas(c: Context, areaIds: Set<String>) = prefs(c).edit { prefs(c).all.filterValues { it in areaIds }.keys.forEach { remove(it) } }
}
