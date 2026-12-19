package com.hereliesaz.smartfolders

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.Recents
import com.hereliesaz.smartfolders.data.Graph

/**
 * First screen: every folder and area, the one saved most recently first. Making a new one or
 * choosing a saved one opens that item's own screen; app-wide options live in [SettingsActivity].
 */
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

    /** Bumped on every return so edits and deletions made on other screens show at once. */
    private var resumes by mutableIntStateOf(0)
    override fun onResume() { super.onResume(); resumes++ }

    private fun open(e: Recents.Entry) = startActivity(when (e) {
        is Recents.FolderEntry -> Intent(this, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, e.id)
        is Recents.AreaEntry -> Intent(this, AreaActivity::class.java).putExtra(AreaActivity.EXTRA_AREA_ID, e.id)
    })

    @Composable
    private fun Home() {
        val entries = remember(resumes) { Recents.order(Graph.snapshot(this)) }
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Smart Folders", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                TextButton({ startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }) { Text("Settings") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ startActivity(Intent(this@MainActivity, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, Graph.newFolder(this@MainActivity))) }) { Text("New folder") }
                OutlinedButton({ startActivity(Intent(this@MainActivity, AreaActivity::class.java).putExtra(AreaActivity.EXTRA_AREA_ID, Graph.newArea(this@MainActivity))) }) { Text("New area") }
            }
            if (entries.isEmpty()) Text("Nothing here yet. Make a folder, or an area that stays open on a screen.", style = MaterialTheme.typography.bodyMedium)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(entries, key = { it.id }) { e ->
                    val kind = if (e is Recents.AreaEntry) "Area" else "Folder"
                    Column(Modifier.fillMaxWidth().clickable { open(e) }.padding(vertical = 12.dp)) {
                        Text(e.name, style = MaterialTheme.typography.titleMedium)
                        Text("$kind · ${e.itemCount} items", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
