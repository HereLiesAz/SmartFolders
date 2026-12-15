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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
        setContent { MaterialTheme(colorScheme = appColorScheme()) { Surface(Modifier.fillMaxSize()) { FolderScreen(rootId) } } }
    }

    override fun onStart() { super.onStart(); widgetHost.start() }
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
                if (!ok) { note = "Root not granted; using system installer"; ApkInstaller(this@FolderActivity, backup).installAll(entries); return@launch }
                var done = 0
                for (e in entries) withContext(Dispatchers.IO) {
                    if (RootShell.run(RootCommands.install(e.packageName, e.files.map { backup.file(e, it).absolutePath }), 180).ok) done++
                }
                note = "Reinstalled $done of ${entries.size}"
            }
        } else { ApkInstaller(this, backup).installAll(entries); note = "Installing ${entries.size} from backup" }
    }

    private fun open(i: Intent) = runCatching { startActivity(i) }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun FolderScreen(rootId: String) {
        var trail by remember { mutableStateOf(listOf(rootId)) }
        var picking by remember { mutableStateOf(false) }
        var confirmUninstall by remember { mutableStateOf(false) }
        var addingWeb by remember { mutableStateOf(false) }
        var settings by remember { mutableStateOf(false) }
        var editing by remember { mutableStateOf(false) }
        var widgetList by remember { mutableStateOf(false) }
        var shortcutList by remember { mutableStateOf(false) }
        var deleteAsk by remember { mutableStateOf(false) }
        val v = version
        val folder = remember(trail, v) { FolderTree.find(Graph.snapshot(this).folders, trail.last()) }
        val apps = remember { AppRepository(this).launchable() }
        BackHandler(trail.size > 1) { trail = trail.dropLast(1) }
        if (folder == null) { finish(); return }

        if (picking) {
            val current = folder.items.filterIsInstance<FolderItem.App>().mapNotNull { a -> apps.firstOrNull { it.packageName == a.packageName } }
            AppPicker(apps, current, onDone = { Graph.addApps(this, folder.id, it); version++; picking = false }, onCancel = { picking = false })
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

        val style = FolderTheme.resolve(folder.config.style)
        val allPkgs = Nesting.allPackages(folder)
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(folder.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton({ editing = !editing }) { Text(if (editing) "Done" else "Edit") }
                TextButton({ settings = true }) { Text("Settings") }
            }
            FolderContent(folder.config, folder.items, onRemove = if (editing) ({ Graph.removeItem(this@FolderActivity, folder.id, it.id); version++ }) else null) { item ->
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button({ picking = true }) { Text("Add apps") }
                OutlinedButton({ addingWeb = true }) { Text("Add website") }
                OutlinedButton({ widgetList = true }) { Text("Add widget") }
                OutlinedButton({ shortcutList = true }) { Text("Add shortcut") }
                OutlinedButton({ Graph.newSubFolder(this@FolderActivity, folder.id); version++ }) { Text("New folder") }
                OutlinedButton({
                    val name = AutoNamer.name(folder.items.filterIsInstance<FolderItem.App>().mapNotNull { a -> apps.firstOrNull { it.packageName == a.packageName } })
                    Graph.updateFolder(this@FolderActivity, folder.id) { it.copy(name = name, autoName = true) }; version++
                }) { Text("Auto-name") }
                OutlinedButton({ note = "Backed up ${ApkBackup.backupInstalled(this@FolderActivity, allPkgs).size} of ${allPkgs.size} apps" }) { Text("Back up apps") }
                OutlinedButton({
                    val b = ApkBackup.forContext(this@FolderActivity)
                    reinstall(b.entries().filter { it.packageName in allPkgs && !isInstalled(it.packageName) })
                }) { Text("Reinstall") }
                OutlinedButton({ confirmUninstall = true }, enabled = allPkgs.isNotEmpty()) { Text("Uninstall all") }
                TextButton({ deleteAsk = true }) { Text("Delete folder") }
            }
        }
    }

    companion object { const val EXTRA_FOLDER_ID = "folder_id" }
}
