package com.hereliesaz.smartfolders.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.*
import com.hereliesaz.smartfolders.data.Graph

/** Pick which web widget (from any folder) this home widget mirrors. */
class WebWidgetConfigActivity : ComponentActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val options = Graph.snapshot(this).folders.flatMap(::collect)
        setContent {
            MaterialTheme(colorScheme = com.hereliesaz.smartfolders.ui.appColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Choose a web widget", style = MaterialTheme.typography.titleLarge)
                        if (options.isEmpty()) Text("Add a website inside a folder first.")
                        LazyColumn {
                            items(options, key = { it.second.widgetId }) { (folder, w) ->
                                Text("${w.title} · ${folder.name}", Modifier.fillMaxWidth().clickable { choose(folder.id, w.widgetId) }.padding(vertical = 16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun collect(f: Folder): List<Pair<Folder, FolderItem.Web>> = f.items.flatMap {
        when (it) { is FolderItem.Web -> listOf(f to it); is FolderItem.Sub -> collect(it.folder); else -> emptyList() }
    }

    private fun choose(folderId: String, webId: String) {
        WebBindings.bind(this, widgetId, WebBinding(folderId, webId))
        WebWidgetProvider.update(this, AppWidgetManager.getInstance(this), widgetId)
        com.hereliesaz.smartfolders.web.SnapshotWorker.renderNow(this)
        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
