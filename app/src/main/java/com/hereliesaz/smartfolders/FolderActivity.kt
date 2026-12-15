package com.hereliesaz.smartfolders

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.*
import com.hereliesaz.smartfolders.data.AppRepository
import com.hereliesaz.smartfolders.data.Graph
import com.hereliesaz.smartfolders.data.WidgetHost
import com.hereliesaz.smartfolders.ui.*

/** Opens a folder: paged/scrolling grid, nested navigation, multi-select add, auto-name. */
class FolderActivity : ComponentActivity() {
    private lateinit var widgetHost: WidgetHost

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = WidgetHost(this)
        val rootId = intent.getStringExtra(EXTRA_FOLDER_ID) ?: run { finish(); return }
        setContent {
            MaterialTheme(colorScheme = appColorScheme()) {
                Surface(Modifier.fillMaxSize()) { FolderScreen(rootId) }
            }
        }
    }

    override fun onStart() { super.onStart(); widgetHost.start() }
    override fun onStop() { widgetHost.stop(); super.onStop() }

    @Composable
    private fun FolderScreen(rootId: String) {
        var trail by remember { mutableStateOf(listOf(rootId)) }
        var version by remember { mutableIntStateOf(0) }
        var picking by remember { mutableStateOf(false) }
        val folder = remember(trail, version) { FolderTree.find(Graph.snapshot(this).folders, trail.last()) }
        val apps = remember { AppRepository(this).launchable() }
        BackHandler(trail.size > 1) { trail = trail.dropLast(1) }
        if (folder == null) { finish(); return }

        if (picking) {
            val current = folder.items.filterIsInstance<FolderItem.App>().mapNotNull { a -> apps.firstOrNull { it.packageName == a.packageName } }
            AppPicker(apps, current, onDone = { Graph.addApps(this, folder.id, it); version++; picking = false }, onCancel = { picking = false })
            return
        }
        val style = FolderTheme.resolve(folder.config.style)
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(folder.name, style = MaterialTheme.typography.headlineSmall)
            FolderContent(folder.config, folder.items) { item ->
                when (item) {
                    is FolderItem.App -> AppCell(item.packageName, style, ::open)
                    is FolderItem.Shortcut -> ShortcutCell(item, style, ::open)
                    is FolderItem.Web -> WebCell(item)
                    is FolderItem.Widget -> HostedWidgetCell(item.appWidgetId, widgetHost)
                    is FolderItem.Sub -> SubFolderCell(item.folder.name, style) { trail = trail + item.folder.id }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ picking = true }) { Text("Add apps") }
                OutlinedButton({ Graph.newSubFolder(this@FolderActivity, folder.id); version++ }) { Text("New folder") }
                OutlinedButton({
                    val name = AutoNamer.name(folder.items.filterIsInstance<FolderItem.App>().mapNotNull { a -> apps.firstOrNull { it.packageName == a.packageName } })
                    Graph.updateFolder(this@FolderActivity, folder.id) { it.copy(name = name, autoName = true) }; version++
                }) { Text("Auto-name") }
            }
        }
    }

    private fun open(i: Intent) = runCatching { startActivity(i) }

    companion object { const val EXTRA_FOLDER_ID = "folder_id" }
}
