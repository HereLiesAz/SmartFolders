package com.hereliesaz.smartfolders

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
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
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.hereliesaz.smartfolders.core.*
import com.hereliesaz.smartfolders.data.*
import com.hereliesaz.smartfolders.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Opens a folder: paged/scrolling grid, nested navigation, editing, add apps/sites/widgets/shortcuts, batch ops. */
class FolderActivity : ComponentActivity() {
    private lateinit var widgetHost: WidgetHost
    private var queue by mutableStateOf<UninstallQueue?>(null)
    private var note by mutableStateOf<String?>(null)
    private var version by mutableIntStateOf(0)
    private var targetFolder = ""
    private var appsVersion by mutableIntStateOf(0)
    private lateinit var adders: ItemAdders
    private lateinit var uninstall: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = WidgetHost(this)
        val rootId = intent.getStringExtra(EXTRA_FOLDER_ID) ?: run { finish(); return }
        uninstall = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val cur = queue?.current
            val gone = it.resultCode == RESULT_OK || (cur != null && !isInstalled(cur))
            queue = queue?.advance(gone)?.also { q -> q.current?.let(::launchUninstall) }
        }
        adders = ItemAdders(this, widgetHost) { Graph.addItem(this, targetFolder, it); version++ }
        savedInstanceState?.let { s ->
            adders.restoreState(s)
            targetFolder = s.getString("target_folder").orEmpty()
            s.getStringArray("uq_pending")?.let { p ->
                queue = UninstallQueue(p.toList(), s.getStringArray("uq_removed")?.toList().orEmpty(), s.getStringArray("uq_kept")?.toList().orEmpty())
            }
        }
        setContent { MaterialTheme(colorScheme = appColorScheme()) { Surface(Modifier.fillMaxSize(), color = Color.Transparent) { FolderScreen(rootId) } } }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        adders.saveState(out)
        out.putString("target_folder", targetFolder)
        queue?.let { q ->
            out.putStringArray("uq_pending", q.pending.toTypedArray())
            out.putStringArray("uq_removed", q.removed.toTypedArray())
            out.putStringArray("uq_kept", q.kept.toTypedArray())
        }
    }

    override fun onStart() { super.onStart(); com.hereliesaz.smartfolders.data.SmartSyncWorker.now(this); appsVersion++; widgetHost.start() }
    override fun onStop() { widgetHost.stop(); super.onStop() }

    // ---- uninstall ----
    private fun isInstalled(pkg: String) = runCatching { packageManager.getPackageInfo(pkg, 0) }.isSuccess

    private fun launchUninstall(pkg: String) = uninstall.launch(
        Intent(Intent.ACTION_DELETE, "package:$pkg".toUri()).putExtra(Intent.EXTRA_RETURN_RESULT, true),
    )

    private fun startUninstall(pkgs: List<String>) {
        val q = UninstallQueue.of(pkgs, packageName) { p -> runCatching { ApkBackup.isSystem(packageManager.getApplicationInfo(p, 0)) }.getOrDefault(true) }
        if (RootPrefs.enabled(this)) {
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) { RootShell.available() }
                if (!ok) { note = "Root not granted; using system dialogs"; queue = q; q.current?.let(::launchUninstall); return@launch }
                var cur = q
                while (!cur.done) {
                    val pkg = cur.current!!
                    val r = withContext(Dispatchers.IO) { RootShell.run(RootCommands.uninstall(pkg)) }
                    cur = cur.advance(r.ok); queue = cur
                }
            }
        } else { queue = q; q.current?.let(::launchUninstall) }
    }

    private fun reinstall(entries: List<com.hereliesaz.smartfolders.core.ApkEntry>) {
        val backup = ApkBackup.forContext(this)
        if (RootPrefs.enabled(this)) {
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) { RootShell.available() }
                if (!ok) { note = "Root not granted; using system installer"; note = installNote(ApkInstaller(this@FolderActivity, backup).installAll(entries), entries.size); return@launch }
                var done = 0
                for (e in entries) withContext(Dispatchers.IO) {
                    if (RootShell.run(RootCommands.install(e.packageName, e.files.map { backup.file(e, it).absolutePath }), 180).ok) done++
                }
                note = "Reinstalled $done of ${entries.size}"
            }
        } else { note = installNote(ApkInstaller(this, backup).installAll(entries), entries.size) }
    }

    private fun installNote(failed: List<String>, total: Int) =
        if (failed.isEmpty()) "Installing $total from backup" else "Queued ${total - failed.size} of $total; could not start: ${failed.joinToString()}"

    private fun open(i: Intent) = runCatching { startActivity(i) }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun FolderScreen(rootId: String) {
        var trail by rememberSaveable(stateSaver = listSaver<List<String>, String>({ it }, { it })) { mutableStateOf(listOf(rootId)) }
        var picking by rememberSaveable { mutableStateOf(false) }
        var confirmUninstall by rememberSaveable { mutableStateOf(false) }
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
        val folder = remember(trail, v) { FolderTree.find(Graph.snapshot(this).folders, trail.last()) }
        // PackageManager is queried off the main thread, and again after returning (installs/uninstalls).
        val apps by produceState(emptyList<AppInfo>(), appsVersion) { value = withContext(Dispatchers.IO) { AppRepository(this@FolderActivity).launchable() } }
        BackHandler(trail.size > 1) { trail = trail.dropLast(1) }
        if (folder == null) { finish(); return }

        if (picking) {
            val current = folder.items.filterIsInstance<FolderItem.App>().mapNotNull { a -> apps.firstOrNull { it.packageName == a.packageName } }
            Surface(Modifier.fillMaxSize()) { AppPicker(apps, current, onDone = { pkgs -> picking = false; lifecycleScope.launch { withContext(Dispatchers.IO) { Graph.addApps(this@FolderActivity, folder.id, pkgs) }; version++ } }, onCancel = { picking = false }) }
            return
        }
        if (addingWeb) WebWidgetDialog(onAdd = { Graph.addWeb(this, folder.id, it); version++; addingWeb = false }, onDismiss = { addingWeb = false })
        if (settings) FolderSettingsDialog(folder, onSave = { n -> Graph.updateFolder(this, folder.id) { n }; version++; settings = false }, onDismiss = { settings = false })
        if (widgetList) {
            val providers = remember { widgetHost.providers().sortedBy { it.loadLabel(packageManager).lowercase() } }
            ChoiceDialog("Add widget", providers, { it.loadLabel(packageManager) }, onPick = { widgetList = false; targetFolder = folder.id; adders.addWidget(it) }, onDismiss = { widgetList = false })
        }
        if (shortcutList) {
            val creators = remember { packageManager.queryIntentActivities(Intent(Intent.ACTION_CREATE_SHORTCUT), 0) }
            ChoiceDialog("Add shortcut", creators, { it.loadLabel(packageManager).toString() + "  ·  " + it.activityInfo.packageName }, onPick = {
                shortcutList = false; targetFolder = folder.id
                adders.addShortcut(ComponentName(it.activityInfo.packageName, it.activityInfo.name))
            }, onDismiss = { shortcutList = false })
        }
        if (deleteAsk) AlertDialog(
            onDismissRequest = { deleteAsk = false }, title = { Text("Delete \"${folder.name}\"?") },
            text = { Text("Removes the folder and everything nested in it. Apps stay installed.") },
            confirmButton = { TextButton({ deleteAsk = false; Graph.removeFolder(this, folder.id); if (trail.size > 1) { trail = trail.dropLast(1); version++ } else finish() }) { Text("Delete") } },
            dismissButton = { TextButton({ deleteAsk = false }) { Text("Cancel") } },
        )
        if (confirmUninstall) AlertDialog(
            onDismissRequest = { confirmUninstall = false },
            title = { Text("Uninstall ${Nesting.allPackages(folder).size} apps?") },
            text = { Text(if (RootPrefs.enabled(this)) "Root mode is on: apps are removed without further prompts. Includes nested folders; system apps are skipped. Back up first if you want to reinstall." else "Includes nested folders. Android asks you to confirm each app. System apps are skipped. Back up first if you want to reinstall.") },
            confirmButton = { TextButton({ confirmUninstall = false; startUninstall(Nesting.allPackages(folder)) }) { Text("Continue") } },
            dismissButton = { TextButton({ confirmUninstall = false }) { Text("Cancel") } },
        )

        removing?.let { item ->
            AlertDialog(
                onDismissRequest = { removing = null }, title = { Text("Remove ${labelFor(item)}?") },
                text = { Text(if (item is FolderItem.App) "It stays installed; it just leaves this folder." else "It leaves this folder.") },
                confirmButton = { TextButton({ removing = null; Graph.removeItem(this@FolderActivity, folder.id, item.id); version++ }) { Text("Remove") } },
                dismissButton = { TextButton({ removing = null }) { Text("Cancel") } },
            )
        }
        val here: Place = Place.InFolder(folder.id)
        SideEffect {
            fun doMove(item: FolderItem, to: Place, index: Int?) { note = Graph.moveItem(this@FolderActivity, here, item.id, to, index); version++ }
            move.onFinish = { item, moved ->
                if (!moved) removing = item
                else when (val t = move.target(folder.items)) {
                    DropTarget.Remove -> removing = item
                    is DropTarget.Destination -> doMove(item, t.place, null)
                    is DropTarget.Cell -> when (val a = DropTargets.onCell(item, t.item, folder.items, here)) {
                        is DropTargets.Action.ReorderTo -> doMove(item, here, a.index)
                        is DropTargets.Action.MoveInto -> doMove(item, a.place, null)
                        DropTargets.Action.None -> {}
                    }
                    DropTarget.Miss -> {}
                }
            }
        }
        val style = FolderTheme.resolve(folder.config.style)
        val allPkgs = Nesting.allPackages(folder)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (drawer) drawer = false else finish() }) {
        Column(Modifier.fillMaxSize()) {
        StandIn(remember { intent.sourceBounds }, Modifier.weight(1f).fillMaxWidth()) {
        Surface(Modifier.widthIn(max = 440.dp).padding(16.dp).pointerInput(Unit) { detectTapGestures { } }, shape = RoundedCornerShape(28.dp), tonalElevation = 3.dp) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(folder.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Box {
                    IconButton({ menu = true }) { Text("\u22EE", Modifier.semantics { contentDescription = "More options" }, style = MaterialTheme.typography.titleLarge) }
                    DropdownMenu(menu, { menu = false }) {
                        @Composable fun entry(label: String, enabled: Boolean = true, run: () -> Unit) = DropdownMenuItem(text = { Text(label) }, enabled = enabled, onClick = { menu = false; run() })
                        entry("Add apps") { drawer = true }
                        entry("Add website") { addingWeb = true }
                        entry("Add widget") { widgetList = true }
                        entry("Add shortcut") { shortcutList = true }
                        entry("New folder inside") { note = if (Graph.newSubFolder(this@FolderActivity, folder.id) == null) "Folders can nest ${Nesting.MAX_DEPTH} deep at most" else null; version++ }
                        entry("Settings") { settings = true }
                        entry("Auto-name") {
                            val name = AutoNamer.name(folder.items.filterIsInstance<FolderItem.App>().mapNotNull { a -> apps.firstOrNull { it.packageName == a.packageName } })
                            Graph.updateFolder(this@FolderActivity, folder.id) { it.copy(name = name, autoName = true) }; version++
                        }
                        entry("Back up apps") { note = "Backing up\u2026"; lifecycleScope.launch { val n = withContext(Dispatchers.IO) { ApkBackup.backupInstalled(this@FolderActivity, allPkgs).size }; note = "Backed up $n of ${allPkgs.size} apps" } }
                        entry("Reinstall from backup") {
                            val b = ApkBackup.forContext(this@FolderActivity)
                            reinstall(b.entries().filter { it.packageName in allPkgs && !isInstalled(it.packageName) })
                        }
                        entry("Uninstall all apps", allPkgs.isNotEmpty()) { confirmUninstall = true }
                        entry("Delete folder") { deleteAsk = true }
                    }
                }
            }
            FolderContent(folder.config, folder.items, modifier = drag.target(Modifier, MaterialTheme.colorScheme.primary), onRemove = { Graph.removeItem(this@FolderActivity, folder.id, it.id); version++ }, onAdd = { drawer = true }, mover = move) { item ->
                when (item) {
                    is FolderItem.App -> AppCell(item.packageName, style, ::open)
                    is FolderItem.Shortcut -> ShortcutCell(item, style, ::open)
                    is FolderItem.Web -> WebCell(item)
                    is FolderItem.Widget -> HostedWidgetCell(item.appWidgetId, widgetHost)
                    is FolderItem.Sub -> SubFolderCell(item.folder.name, style) { trail = trail + item.folder.id }
                }
            }
            note?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            queue?.let { q -> if (q.done) Text("Uninstalled ${q.removed.size}, kept ${q.kept.size}", style = MaterialTheme.typography.labelMedium) }
        }
        }
        }
        if (drawer) {
            val held = folder.items.filterIsInstance<FolderItem.App>().map { it.packageName }.toSet()
            AppDrawer(apps.filter { it.packageName !in held }, drag, onAdd = { pkg -> lifecycleScope.launch { withContext(Dispatchers.IO) { Graph.addApps(this@FolderActivity, folder.id, listOf(pkg)) }; version++ } },
                onMany = { drawer = false; picking = true }, onClose = { drawer = false }, modifier = Modifier)
        }
        }
        DragOverlay(drag)
        MoveTray(move, buildList {
            if (trail.size > 1) FolderTree.find(Graph.snapshot(this@FolderActivity).folders, trail[trail.size - 2])?.let { add(Place.InFolder(it.id) to "Up: ${it.name}") }
            Graph.snapshot(this@FolderActivity).let { sn ->
                sn.folders.filter { it.id != folder.id }.forEach { add(Place.InFolder(it.id) to it.name) }
                sn.areas.forEach { add(Place.InArea(it.id) to it.name) }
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

    companion object { const val EXTRA_FOLDER_ID = "folder_id"
        const val EXTRA_OPEN_DRAWER = "open_drawer"
        const val EXTRA_OPEN_SETTINGS = "open_settings" }
}
