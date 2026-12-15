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
import com.hereliesaz.smartfolders.data.Graph

/** Choose which folder a newly placed widget shows (or create one). */
class FolderWidgetConfigActivity : ComponentActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val folders = Graph.snapshot(this).folders
        setContent {
            MaterialTheme(colorScheme = com.hereliesaz.smartfolders.ui.appColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Choose a folder", style = MaterialTheme.typography.titleLarge)
                        LazyColumn(Modifier.weight(1f)) {
                            items(folders, key = { it.id }) { f ->
                                Text(f.name, Modifier.fillMaxWidth().clickable { choose(f.id) }.padding(vertical = 16.dp))
                            }
                        }
                        Button({ choose(Graph.newFolder(this@FolderWidgetConfigActivity)) }) { Text("New folder") }
                    }
                }
            }
        }
    }

    private fun choose(folderId: String) {
        WidgetBindings.bind(this, widgetId, folderId)
        FolderWidgetProvider.update(this, AppWidgetManager.getInstance(this), widgetId)
        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
