package com.hereliesaz.smartfolders.data

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import com.hereliesaz.smartfolders.core.FolderItem
import com.hereliesaz.smartfolders.core.Spans
import java.util.UUID

/**
 * Multi-step flows that need activity results (bind + configure a widget, create a shortcut).
 * Construct in onCreate so the launchers register before STARTED. Finished items go to [onItem].
 */
class ItemAdders(private val activity: ComponentActivity, private val host: WidgetHost, private val onItem: (FolderItem) -> Unit) {
    private var pending: Pair<Int, ComponentName>? = null

    private val bind: ActivityResultLauncher<Intent> = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val (id, _) = pending ?: return@registerForActivityResult
        if (it.resultCode == android.app.Activity.RESULT_OK) afterBind(id) else abandon(id)
    }
    private val configure: ActivityResultLauncher<Intent> = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val (id, _) = pending ?: return@registerForActivityResult
        if (it.resultCode == android.app.Activity.RESULT_OK) finish(id) else abandon(id)
    }
    private val shortcut: ActivityResultLauncher<Intent> = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val data = r.data ?: return@registerForActivityResult
        @Suppress("DEPRECATION") val target = data.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT) ?: return@registerForActivityResult
        val name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME).orEmpty().ifBlank { "Shortcut" }
        val pkg = target.component?.packageName ?: target.`package` ?: activity.packageName
        onItem(FolderItem.Shortcut(pkg, UUID.randomUUID().toString(), name, target.toUri(0)))
    }

    fun addWidget(p: AppWidgetProviderInfo) {
        val id = host.allocate()
        pending = id to p.provider
        if (host.tryBind(id, p.provider)) afterBind(id) else bind.launch(host.bindIntent(id, p.provider))
    }

    fun addShortcut(creator: ComponentName) =
        shortcut.launch(Intent(Intent.ACTION_CREATE_SHORTCUT).setComponent(creator))

    private fun afterBind(id: Int) { host.configureIntent(id)?.let(configure::launch) ?: finish(id) }

    private fun abandon(id: Int) { host.release(id); pending = null }

    private fun finish(id: Int) {
        val info = AppWidgetManager.getInstance(activity).getAppWidgetInfo(id)
        val d = activity.resources.displayMetrics.density
        val (r, c) = Spans.forWidget(((info?.minWidth ?: 110) / d).toInt(), ((info?.minHeight ?: 110) / d).toInt(), 4, 4)
        pending = null
        onItem(FolderItem.Widget(id, r, c))
    }
}
