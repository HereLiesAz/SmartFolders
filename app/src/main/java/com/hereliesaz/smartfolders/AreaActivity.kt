package com.hereliesaz.smartfolders

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.*
import com.hereliesaz.smartfolders.data.*
import com.hereliesaz.smartfolders.ui.*

/** An area on its own screen: never collapses, no pages; scroll only if enabled. Fully editable. */
class AreaActivity : ComponentActivity() {
    private lateinit var widgetHost: WidgetHost
    private lateinit var adders: ItemAdders
    private var version by mutableIntStateOf(0)
    /** Why a move was refused, shown under the grid. */
    private var note by mutableStateOf<String?>(null)
    private var areaId = ""
    private var appsVersion by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        areaId = intent.getStringExtra(EXTRA_AREA_ID) ?: run { finish(); return }
        widgetHost = WidgetHost(this)
        adders = ItemAdders(this, widgetHost) { Graph.addAreaItems(this, areaId, listOf(it)); version++ }
        adders.restoreState(savedInstanceState)
        setContent { MaterialTheme(colorScheme = appColorScheme()) { Surface(Modifier.fillMaxSize(), color = Color.Transparent) { AreaScreen() } } }
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); adders.saveState(out) }

    override fun onStart() { super.onStart(); com.hereliesaz.smartfolders.data.SmartSyncWorker.now(this); appsVersion++; widgetHost.start() }
    override fun onStop() { widgetHost.stop(); super.onStop() }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun AreaScreen() {
        var picking by rememberSaveable { mutableStateOf(false) }
        var addingWeb by rememberSaveable { mutableStateOf(false) }
        var settings by rememberSaveable { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) }
        var menu by rememberSaveable { mutableStateOf(false) }
        var removing by remember { mutableStateOf<FolderItem?>(null) }
        var widgetList by rememberSaveable { mutableStateOf(false) }
        var shortcutList by rememberSaveable { mutableStateOf(false) }
        var deleteAsk by rememberSaveable { mutableStateOf(false) }
        var drawer by rememberSaveable { mutableStateOf(intent.getBooleanExtra(EXTRA_OPEN_DRAWER, false)) }
        val drag = remember { DragAdd() }
        val move = remember { MoveDrag() }
        val v = version
        val area = remember(v) { Graph.snapshot(this).areas.firstOrNull { it.id == areaId } }
        val apps by produceState(emptyList<AppInfo>(), appsVersion) { value = withContext(Dispatchers.IO) { AppRepository(this@AreaActivity).launchable() } }
        if (area == null) { finish(); return }

        if (picking) {
            val current = area.items.filterIsInstance<FolderItem.App>().mapNotNull { a -> apps.firstOrNull { it.packageName == a.packageName } }
            Surface(Modifier.fillMaxSize()) { AppPicker(apps, current, onDone = { pkgs -> picking = false; lifecycleScope.launch { withContext(Dispatchers.IO) { Graph.addAreaItems(this@AreaActivity, areaId, pkgs.map { FolderItem.App(it) }) }; version++ } }, onCancel = { picking = false }) }
            return
        }
        if (addingWeb) WebWidgetDialog(onAdd = { Graph.addAreaItems(this, areaId, listOf(it)); com.hereliesaz.smartfolders.web.SnapshotWorker.renderNow(this); version++; addingWeb = false }, onDismiss = { addingWeb = false })
        if (settings) AreaSettingsDialog(area, onSave = { n -> Graph.updateArea(this, areaId) { n }; version++; settings = false }, onDismiss = { settings = false })
        if (widgetList) {
            val providers = remember { widgetHost.providers().sortedBy { it.loadLabel(packageManager).lowercase() } }
            ChoiceDialog("Add widget", providers, { it.loadLabel(packageManager) }, onPick = { widgetList = false; adders.addWidget(it) }, onDismiss = { widgetList = false })
        }
        if (shortcutList) {
            val creators = remember { packageManager.queryIntentActivities(Intent(Intent.ACTION_CREATE_SHORTCUT), 0) }
            ChoiceDialog("Add shortcut", creators, { it.loadLabel(packageManager).toString() + "  ·  " + it.activityInfo.packageName }, onPick = {
                shortcutList = false; adders.addShortcut(ComponentName(it.activityInfo.packageName, it.activityInfo.name))
            }, onDismiss = { shortcutList = false })
        }
        if (deleteAsk) AlertDialog(
            onDismissRequest = { deleteAsk = false }, title = { Text("Delete \"${area.name}\"?") },
            text = { Text("Removes the area. Apps stay installed.") },
            confirmButton = { TextButton({ deleteAsk = false; Graph.removeArea(this, areaId); finish() }) { Text("Delete") } },
            dismissButton = { TextButton({ deleteAsk = false }) { Text("Cancel") } },
        )

        removing?.let { item ->
            AlertDialog(
                onDismissRequest = { removing = null }, title = { Text("Remove ${labelFor(item)}?") },
                text = { Text(if (item is FolderItem.App) "It stays installed; it just leaves this area." else "It leaves this area.") },
                confirmButton = { TextButton({ removing = null; Graph.removeAreaItem(this@AreaActivity, areaId, item.id); version++ }) { Text("Remove") } },
                dismissButton = { TextButton({ removing = null }) { Text("Cancel") } },
            )
        }
        val here: Place = Place.InArea(areaId)
        SideEffect {
            fun doMove(item: FolderItem, to: Place, index: Int?) { note = Graph.moveItem(this@AreaActivity, here, item.id, to, index); version++ }
            move.onFinish = { item, moved ->
                if (!moved) removing = item
                else when (val t = move.target(area.items)) {
                    DropTarget.Remove -> removing = item
                    is DropTarget.Destination -> doMove(item, t.place, null)
                    is DropTarget.Cell -> when (val a = DropTargets.onCell(item, t.item, area.items, here)) {
                        is DropTargets.Action.ReorderTo -> doMove(item, here, a.index)
                        is DropTargets.Action.MoveInto -> doMove(item, a.place, null)
                        DropTargets.Action.None -> {}
                    }
                    DropTarget.Miss -> {}
                }
            }
        }
        val style = FolderTheme.resolve(area.config.style)
        val hidden = AreaLayout.view(area).hidden
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (drawer) drawer = false else finish() }) {
        Column(Modifier.fillMaxSize()) {
        StandIn(remember { intent.sourceBounds }, Modifier.weight(1f).fillMaxWidth()) {
        Surface(Modifier.widthIn(max = 440.dp).padding(16.dp).pointerInput(Unit) { detectTapGestures { } }, shape = RoundedCornerShape(28.dp), tonalElevation = 3.dp) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(area.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Box {
                    IconButton({ menu = true }) { Text("\u22EE", Modifier.semantics { contentDescription = "More options" }, style = MaterialTheme.typography.titleLarge) }
                    DropdownMenu(menu, { menu = false }) {
                        @Composable fun entry(label: String, run: () -> Unit) = DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; run() })
                        entry("Add apps") { drawer = true }
                        entry("Add website") { addingWeb = true }
                        entry("Add widget") { widgetList = true }
                        entry("Add shortcut") { shortcutList = true }
                        entry("Settings") { settings = true }
                        entry("Delete area") { deleteAsk = true }
                    }
                }
            }
            AreaContent(area, modifier = drag.target(Modifier, MaterialTheme.colorScheme.primary), onRemove = { Graph.removeAreaItem(this@AreaActivity, areaId, it.id); version++ }, onAdd = { drawer = true }, mover = move) { item ->
                when (item) {
                    is FolderItem.App -> AppCell(item.packageName, style, { runCatching { startActivity(it) } })
                    is FolderItem.Shortcut -> ShortcutCell(item, style, { runCatching { startActivity(it) } })
                    is FolderItem.Web -> WebCell(item)
                    is FolderItem.Widget -> HostedWidgetCell(item.appWidgetId, widgetHost)
                    is FolderItem.Sub -> SubFolderCell(item.folder.name, style) {
                        startActivity(Intent(this@AreaActivity, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, item.folder.id))
                    }
                }
            }
            note?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            if (hidden > 0) Text("$hidden more not shown: enable scrolling or add rows in Settings", style = MaterialTheme.typography.labelMedium)
        }
        }
        }
        if (drawer) {
            val held = area.items.filterIsInstance<FolderItem.App>().map { it.packageName }.toSet()
            AppDrawer(apps.filter { it.packageName !in held }, drag, onAdd = { pkg -> lifecycleScope.launch { withContext(Dispatchers.IO) { Graph.addAreaItems(this@AreaActivity, areaId, listOf(FolderItem.App(pkg))) }; version++ } },
                onMany = { drawer = false; picking = true }, onClose = { drawer = false }, modifier = Modifier)
        }
        }
        DragOverlay(drag)
        MoveTray(move, buildList {
            Graph.snapshot(this@AreaActivity).let { sn ->
                sn.folders.forEach { add(Place.InFolder(it.id) to it.name) }
                sn.areas.filter { it.id != areaId }.forEach { add(Place.InArea(it.id) to it.name) }
            }
        }.take(24))
        MoveOverlay(move)
        }
    }

    private fun labelFor(item: FolderItem): String = when (item) {
        is FolderItem.App -> runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(item.packageName, 0)).toString() }.getOrDefault(item.packageName)
        is FolderItem.Shortcut -> item.label.ifBlank { "shortcut" }
        is FolderItem.Sub -> item.folder.name
        is FolderItem.Web -> item.title
        else -> "item"
    }

    companion object { const val EXTRA_AREA_ID = "area_id"
        const val EXTRA_OPEN_DRAWER = "open_drawer"
        const val EXTRA_OPEN_SETTINGS = "open_settings" }
}
