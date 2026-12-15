package com.hereliesaz.smartfolders.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Hosts other apps' widgets inside folders/areas. Binding needs the user's consent the first
 * time ([bindIntent]); once granted, [tryBind] succeeds silently.
 */
class WidgetHost(private val context: Context) {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)

    fun providers(): List<AppWidgetProviderInfo> = manager.installedProviders

    fun allocate(): Int = host.allocateAppWidgetId()

    fun tryBind(id: Int, provider: ComponentName): Boolean = manager.bindAppWidgetIdIfAllowed(id, provider)

    /** Launch for result when [tryBind] returns false; RESULT_OK means bound. */
    fun bindIntent(id: Int, provider: ComponentName): Intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)

    /** Provider needs a configure step first, if non-null. */
    fun configureIntent(id: Int): Intent? = manager.getAppWidgetInfo(id)?.configure?.let {
        Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(it).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }

    fun view(id: Int): AppWidgetHostView? = manager.getAppWidgetInfo(id)?.let { host.createView(context, id, it) }

    fun release(id: Int) = host.deleteAppWidgetId(id)
    fun start() = host.startListening()
    fun stop() = host.stopListening()

    private companion object { const val HOST_ID = 0x5F01 }
}
