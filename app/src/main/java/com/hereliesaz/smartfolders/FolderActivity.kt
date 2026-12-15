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
import androidx.core.net.toUri
import androidx.activity.result.contract.ActivityResultContracts
import com.hereliesaz.smartfolders.data.ApkBackup
import com.hereliesaz.smartfolders.data.ApkInstaller
import com.hereliesaz.smartfolders.data.AppRepository
import com.hereliesaz.smartfolders.data.Graph
import com.hereliesaz.smartfolders.data.WidgetHost
import com.hereliesaz.smartfolders.ui.*

/** Opens a folder: paged/scrolling grid, nested navigation, multi-select add, auto-name. */
class FolderActivity : ComponentActivity() {
    private lateinit var widgetHost: WidgetHost
    private var queue by mutableStateOf<UninstallQueue?>(null)
    private lateinit var uninstall: androidx.activity.result.ActivityResultLauncher<Intent>

    private fun isInstalled(pkg: String) = runCatching { packageManager.getPackageInfo(pkg, 0) }.isSuccess

    private fun launchUninstall(pkg: String) = uninstall.launch(
        Intent(Intent.ACTION_DELETE, "package:$pkg".toUri()).putExtra(Intent.EXTRA_RETURN_RESULT, true),
    )

    private fun startUninstall(pkgs: List<String>) {
        val q = UninstallQueue.of(pkgs, packageName) { p -> runCatching { ApkBackup.isSystem(packageManager.getApplicationInfo(p, 0)) }.getOrDefault(true) }
        queue = q; q.current?.let(::launchUninstall)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = WidgetHost(this)
        uninstall = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            // RESULT_OK = removed. Re-check the package too: some OEM dialogs return CANCELED on success.
            val cur = queue?.current
            val gone = it.resultCode == RESULT_OK || (cur != null && !isInstalled(cur))
            queue = queue?.advance(gone)?.also { q -> q.current?.let(::launchUninstall) }
        }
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
        var confirmUninstall by remember { mutableStateOf(false) }
        var addingWeb by remember { mutableStateOf(false) }
        var note by remember { mutableStateOf<String?>(null) }
        val folder = remember(trail, version) { FolderTree.find(Graph.snapshot(this).folders, trail.last()) }
        val apps = remember { AppRepository(this).launchable() }
        BackHandler(trail.size > 1) { trail = trail.dropLast(1) }
        if (folder == null) { finish(); return }

        if (picking) {
            val current = folder.items.filterIsInstance<FolderItem.App>().mapNotNull { a -> apps.firstOrNull { it.packageName == a.packageName } }
            AppPicker(apps, current, onDone = { Graph.addApps(this, folder.id, it); version++; picking = false }, onCancel = { picking = false })
            return
        }
        if (addingWeb) WebWidgetDialog(onAdd = { Graph.addWeb(this, folder.id, it); version++; addingWeb = false }, onDismiss = { addingWeb = false })
        if (confirmUninstall) AlertDialog(
            onDismissRequest = { confirmUninstall = false },
            title = { Text("Uninstall ${Nesting.allPackages(folder).size} apps?") },
            text = { Text("Includes nested folders. Android asks you to confirm each app. System apps are skipped. Back up first if you want to reinstall.") },
            confirmButton = { TextButton({ confirmUninstall = false; startUninstall(Nesting.allPackages(folder)) }) { Text("Continue") } },
            dismissButton = { TextButton({ confirmUninstall = false }) { Text("Cancel") } },
        )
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
            note?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            queue?.let { q -> if (q.done) Text("Uninstalled ${q.removed.size}, kept ${q.kept.size}", style = MaterialTheme.typography.labelMedium) }
            val allPkgs = Nesting.allPackages(folder)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ note = "Backed up ${ApkBackup.backupInstalled(this@FolderActivity, allPkgs).size} of ${allPkgs.size} apps" }) { Text("Back up apps") }
                OutlinedButton({
                    val b = ApkBackup.forContext(this@FolderActivity)
                    val entries = b.entries().filter { it.packageName in allPkgs && !isInstalled(it.packageName) }
                    ApkInstaller(this@FolderActivity, b).installAll(entries); note = "Installing ${entries.size} from backup"
                }) { Text("Reinstall") }
                OutlinedButton({ confirmUninstall = true }, enabled = allPkgs.isNotEmpty()) { Text("Uninstall all") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ picking = true }) { Text("Add apps") }
                OutlinedButton({ addingWeb = true }) { Text("Add website") }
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
