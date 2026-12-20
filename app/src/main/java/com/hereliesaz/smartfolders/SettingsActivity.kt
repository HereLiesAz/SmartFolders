package com.hereliesaz.smartfolders

import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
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
import com.hereliesaz.smartfolders.data.LawnchairBackupReader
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

/** App-wide options: root mode, updates, Lawnchair, layout backup and restore. Nothing here belongs to one folder. */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = com.hereliesaz.smartfolders.ui.appColorScheme()) { Surface(Modifier.fillMaxSize()) { Home() } } }
    }

    /** Bumped on every return to this screen so folders deleted or edited elsewhere never show stale. */
    private var resumes by mutableIntStateOf(0)
    override fun onResume() { super.onResume(); resumes++ }

    /** Folds launcher folders into ours (additive mirror) and says what changed. */
    private fun applySync(r: LawnchairBridge.Result.Ok): String {
        var m = LauncherImport.Merged(emptyList(), 0, 0)
        Graph.mutate(this) { snap -> m = LauncherImport.merge(r.folders, snap.folders); snap.copy(folders = m.folders) }
        return "Synced: ${m.newFolders} new folders, ${m.newApps} apps added" + if (r.skippedRows > 0) " (${r.skippedRows} unreadable rows skipped)" else ""
    }

    @Composable
    private fun Home() {
        var version by remember { mutableIntStateOf(0) }
        var message by remember { mutableStateOf<String?>(null) }
        var restoring by remember { mutableStateOf(false) }
        var restoreTarget by remember { mutableStateOf<java.io.File?>(null) }
        val snap = remember(version, resumes) { Graph.snapshot(this) }
        val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) lifecycleScope.launch {
                message = "Reading backup…"
                message = when (val r = withContext(Dispatchers.IO) { LawnchairBackupReader.read(this@SettingsActivity, uri) }) {
                    is LawnchairBridge.Result.Failed -> r.reason
                    is LawnchairBridge.Result.Ok -> applySync(r)
                }
                version++
            }
        }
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
                        message = withContext(Dispatchers.IO) { runCatching { Graph.restore(this@SettingsActivity, f) }.fold({ "Restored" }, { "Restore failed: ${it.message}" }) }
                        version++
                    }
                }) { Text("Restore") } },
                dismissButton = { TextButton({ restoreTarget = null }) { Text("Cancel") } },
            )
        }
        Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    lifecycleScope.launch {
                        message = withContext(Dispatchers.IO) { runCatching { Graph.backupLayout(this@SettingsActivity).name }.fold({ "Backed up: $it" }, { "Backup failed: ${it.message}" }) }
                    }
                }) { Text("Backup") }
                OutlinedButton({ restoring = true }) { Text("Restore") }
            }
            var root by remember { mutableStateOf(RootPrefs.enabled(this@SettingsActivity)) }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Root mode (Magisk / KernelSU)", style = MaterialTheme.typography.titleSmall)
                    Text("Silent uninstall and reinstall. Falls back to system dialogs if su is not granted.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(root, { root = it; RootPrefs.set(this@SettingsActivity, it) })
            }
            var auto by remember { mutableStateOf(UpdateChecker.autoEnabled(this@SettingsActivity)) }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Check for updates daily", style = MaterialTheme.typography.titleSmall)
                    Text("Version ${UpdateChecker.currentVersion(this@SettingsActivity)}. Leaves a notification when a newer release exists.", style = MaterialTheme.typography.labelSmall)
                }
                Switch(auto, { auto = it; UpdateChecker.setAuto(this@SettingsActivity, it) })
            }
            OutlinedButton({
                lifecycleScope.launch {
                    message = "Checking…"
                    message = when (val o = withContext(Dispatchers.IO) { UpdateChecker.check(this@SettingsActivity) }) {
                        UpdateChecker.Outcome.UpToDate -> "You're up to date"
                        is UpdateChecker.Outcome.Failed -> "Update check failed: ${o.reason}"
                        is UpdateChecker.Outcome.Available -> { UpdateChecker.notifyIfNew(this@SettingsActivity, o.release); "${o.release.tag} is available" }
                    }
                }
            }) { Text("Check now") }
            val lawn = remember { LawnchairBridge.installed(this@SettingsActivity) }
            if (lawn != null) {
                Text(if (LawnchairBridge.isDefaultLauncher(this@SettingsActivity)) "Lawnchair is your launcher" else "Lawnchair is installed", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ LawnchairBridge.openSettings(this@SettingsActivity, lawn) }) { Text("Lawnchair settings") }
                    OutlinedButton(enabled = root, onClick = {
                        lifecycleScope.launch {
                            val r = withContext(Dispatchers.IO) { LawnchairBridge.readFolders(lawn) }
                            message = when (r) {
                                is LawnchairBridge.Result.Failed -> r.reason
                                is LawnchairBridge.Result.Ok -> { version++; applySync(r) }
                            }
                        }
                    }) { Text("Sync folders (root)") }
                    OutlinedButton({ pickBackup.launch(arrayOf("application/zip", "application/x-zip", "application/octet-stream")) }) { Text("Sync from backup file") }
                }
                Text("Drag apps into the folder in Lawnchair as usual, back up there (Layout and settings), then sync. Apps are added here; none are removed.", style = MaterialTheme.typography.labelSmall)
            }
            Text("Drop probe (diagnostic)", style = MaterialTheme.typography.titleSmall)
            Text("Floats a small window over the launcher and prints any drag it is offered. Drag an app out of the launcher's drawer onto it to see whether launcher drops can reach us.", style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())) }) { Text("Grant overlay") }
                OutlinedButton(enabled = android.provider.Settings.canDrawOverlays(this@SettingsActivity), onClick = { startService(Intent(this@SettingsActivity, com.hereliesaz.smartfolders.probe.DropProbeService::class.java)) }) { Text("Start probe") }
                OutlinedButton({ stopService(Intent(this@SettingsActivity, com.hereliesaz.smartfolders.probe.DropProbeService::class.java)) }) { Text("Stop") }
            }
            message?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
        }
    }
}
