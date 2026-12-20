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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.data.Graph
import com.hereliesaz.smartfolders.ui.ChoiceDialog

/** Choose which area a newly placed area widget shows (or create one). */
class AreaWidgetConfigActivity : ComponentActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val areas = Graph.snapshot(this).areas
        // Launchers show this activity from the widget's long-press menu ("reconfigure"). A widget that is
        // already bound gets a short options list; a fresh one gets the picker below.
        val boundId = AreaBindings.areaId(this, widgetId)
        val exists = boundId != null && Graph.snapshot(this).areas.any { it.id == boundId }
        setContent {
            MaterialTheme(colorScheme = com.hereliesaz.smartfolders.ui.appColorScheme()) {
                var changing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                if (exists && !changing) {
                    val opts = listOf("Add apps", "Area settings", "Change area")
                    ChoiceDialog("Area", opts, { it }, onPick = { o ->
                        when (o) {
                            opts[0] -> { startActivity(Intent(this, com.hereliesaz.smartfolders.AreaActivity::class.java).putExtra(com.hereliesaz.smartfolders.AreaActivity.EXTRA_AREA_ID, boundId).putExtra(com.hereliesaz.smartfolders.AreaActivity.EXTRA_OPEN_DRAWER, true)); finish() }
                            opts[1] -> { startActivity(Intent(this, com.hereliesaz.smartfolders.AreaActivity::class.java).putExtra(com.hereliesaz.smartfolders.AreaActivity.EXTRA_AREA_ID, boundId).putExtra(com.hereliesaz.smartfolders.AreaActivity.EXTRA_OPEN_SETTINGS, true)); finish() }
                            else -> changing = true
                        }
                    }, onDismiss = { finish() })
                } else Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Choose an area", style = MaterialTheme.typography.titleLarge)
                        LazyColumn(Modifier.weight(1f)) {
                            items(areas, key = { it.id }) { a -> Text(a.name, Modifier.fillMaxWidth().clickable { choose(a.id) }.padding(vertical = 16.dp)) }
                        }
                        Button({ choose(Graph.newArea(this@AreaWidgetConfigActivity)) }) { Text("New area") }
                    }
                }
            }
        }
    }

    private fun choose(areaId: String) {
        AreaBindings.bind(this, widgetId, areaId)
        AreaWidgetProvider.update(this, AppWidgetManager.getInstance(this), widgetId)
        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
