package com.hereliesaz.smartfolders

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.data.Graph
import com.hereliesaz.smartfolders.data.RootPrefs
import com.hereliesaz.smartfolders.data.LawnchairBridge
import com.hereliesaz.smartfolders.data.UpdateChecker
import androidx.activity.result.contract.ActivityResultContracts
import com.hereliesaz.smartfolders.core.LauncherImport
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hereliesaz.smartfolders.ui.AreaContent
import com.hereliesaz.smartfolders.ui.ChoiceDialog
import com.hereliesaz.smartfolders.ui.AppCell
import com.hereliesaz.smartfolders.ui.FolderTheme
import com.hereliesaz.smartfolders.core.FolderItem

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ask once; after a refusal, repeated prompts only annoy (and Android stops showing them anyway).
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        if (android.os.Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("asked_notifications", false) &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            prefs.edit().putBoolean("asked_notifications", true).apply()
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { }.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { MaterialTheme(colorScheme = com.hereliesaz.smartfolders.ui.appColorScheme()) { Surface(Modifier.fillMaxSize()) { Home() } } }
    }

    /** Bumped on every return to this screen so folders deleted or edited elsewhere never show stale. */
    private var resumes by mutableIntStateOf(0)
    override fun onResume() { super.onResume(); resumes++ }

    @Composable
    private fun Home() {
        var version by remember { mutableIntStateOf(0) }
        var message by remember { mutableStateOf<String?>(null) }
        var restoring by remember { mutableStateOf(false) }
        var restoreTarget by remember { mutableStateOf<java.io.File?>(null) }
        val snap = remember(version, resumes) { Graph.snapshot(this) }
        if (restoring) {
            val backups = remember { Graph.backups(this) }
            if (backups.isEmpty()) { message = "No layout backups yet"; restoring = false }
            else ChoiceDialog("Restore layout", backups, { java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.name.removePrefix("layout-").removeSuffix(".json").toLong())) },
                onPick = { restoring = false; restoreTarget = it }, onDismiss = { restoring = false })
        }
        restoreTarget?.let { f ->
            AlertDialog(
                onDismissRequest = { restoreTarget = null }, title = { Text("Restore this backup?") },
                text = { Text("Replaces the current layout. The current layout is backed up first, so this can be undone.") },
                confirmButton = { TextButton({
                    restoreTarget = null
                    lifecycleScope.launch {
                        message = withContext(Dispatchers.IO) { runCatching { Graph.restore(this@MainActivity, f) }.fold({ "Restored" }, { "Restore failed: ${it.message}" }) }
                        version++
                    }
                }) { Text("Restore") } },
                dismissButton = { TextButton({ restoreTarget = null }) { Text("Cancel") } },
            )
        }
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Smart Folders", style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ Graph.newFolder(this@MainActivity); version++ }) { Text("New folder") }
                OutlinedButton({ Graph.newArea(this@MainActivity); version++ }) { Text("New area") }
                OutlinedButton({
                    lifecycleScope.launch {
                        message = withContext(Dispatchers.IO) { runCatching { Graph.backupLayout(this@MainActivity).name }.fold({ "Backed up: $it" }, { "Backup failed: ${it.message}" }) }
                    }
                }) { Text("Backup") }
                OutlinedButton({ restoring = true }) { Text("Restore") }
            }
            var root by remember { mutableStateOf(RootPrefs.enabled(this@MainActivity)) }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Root mode (Magisk / KernelSU)", style = MaterialTheme.typography.titleSmall)
                    Text("Silent uninstall and reinstall. Falls back to system dialogs if su is not granted.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(root, { root = it; RootPrefs.set(this@MainActivity, it) })
            }
            var auto by remember { mutableStateOf(UpdateChecker.autoEnabled(this@MainActivity)) }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Check for updates daily", style = MaterialTheme.typography.titleSmall)
                    Text("Version ${UpdateChecker.currentVersion(this@MainActivity)}. Leaves a notification when a newer release exists.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(auto, { auto = it; UpdateChecker.setAuto(this@MainActivity, it) })
            }
            OutlinedButton({
                lifecycleScope.launch {
                    message = "Checking…"
                    message = when (val o = withContext(Dispatchers.IO) { UpdateChecker.check(this@MainActivity) }) {
                        UpdateChecker.Outcome.UpToDate -> "You're up to date"
                        is UpdateChecker.Outcome.Failed -> "Update check failed: ${o.reason}"
                        is UpdateChecker.Outcome.Available -> { UpdateChecker.notifyIfNew(this@MainActivity, o.release); "${o.release.tag} is available" }
                    }
                }
            }) { Text("Check now") }
            val lawn = remember { LawnchairBridge.installed(this@MainActivity) }
            if (lawn != null) {
                Text(if (LawnchairBridge.isDefaultLauncher(this@MainActivity)) "Lawnchair is your launcher" else "Lawnchair is installed", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ LawnchairBridge.openSettings(this@MainActivity, lawn) }) { Text("Lawnchair settings") }
                    OutlinedButton(enabled = root, onClick = {
                        lifecycleScope.launch {
                            val r = withContext(Dispatchers.IO) { LawnchairBridge.readFolders(lawn) }
                            message = when (r) {
                                is LawnchairBridge.Result.Failed -> r.reason
                                is LawnchairBridge.Result.Ok -> {
                                    val add = LauncherImport.fresh(r.folders, Graph.snapshot(this@MainActivity).folders)
                                    Graph.mutate(this@MainActivity) { it.copy(folders = it.folders + add) }; version++
                                    "Imported ${add.size} of ${r.folders.size} Lawnchair folders" + if (r.skippedRows > 0) " (${r.skippedRows} unreadable rows skipped)" else ""
                                }
                            }
                        }
                    }) { Text("Import its folders (root)") }
                }
            }
            message?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(snap.folders, key = { it.id }) { f ->
                    Text("\uD83D\uDCC1 ${f.name}  (${f.items.size})", Modifier.fillMaxWidth().clickable {
                        startActivity(Intent(this@MainActivity, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, f.id))
                    }.padding(vertical = 12.dp))
                }
                items(snap.areas, key = { it.id }) { a ->
                    val style = FolderTheme.resolve(a.config.style)
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(a.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        TextButton({ startActivity(Intent(this@MainActivity, AreaActivity::class.java).putExtra(AreaActivity.EXTRA_AREA_ID, a.id)) }) { Text("Open") }
                    }
                    AreaContent(a) { item -> if (item is FolderItem.App) AppCell(item.packageName, style, { runCatching { startActivity(it) } }) }
                }
            }
        }
    }
}
