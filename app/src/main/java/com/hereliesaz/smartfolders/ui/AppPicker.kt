package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.*

/**
 * Multi-select app picker: search, per-row toggles, and an "Add suggested" action driven by
 * [AutoSelector] from what the folder already holds.
 */
@Composable
fun AppPicker(
    all: List<AppInfo>, current: List<AppInfo>, onDone: (List<String>) -> Unit, onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf(Selection()) }
    val candidates = remember(all, current) { all.filter { a -> current.none { it.packageName == a.packageName } } }
    val shown = remember(candidates, query) { Selection.filter(candidates, query) }
    val suggested = remember(candidates, current) { AutoSelector.suggest(current, candidates) }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search apps") }, singleLine = true)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (suggested.isNotEmpty()) {
                AssistChip(onClick = { sel = sel.addAll(suggested.map { it.packageName }) }, label = { Text("Add ${suggested.size} suggested") })
            }
            AssistChip(onClick = { sel = sel.addAll(shown.map { it.packageName }) }, label = { Text("Select shown") })
            if (sel.picked.isNotEmpty()) AssistChip(onClick = { sel = sel.clear() }, label = { Text("Clear") })
        }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.packageName }) { app ->
                Row(
                    Modifier.fillMaxWidth().toggleable(app.packageName in sel, role = Role.Checkbox) { sel = sel.toggle(app.packageName) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(app.packageName in sel, null)
                    Text(app.label, Modifier.padding(start = 8.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onCancel) { Text("Cancel") }
            Button({ onDone(sel.picked.toList()) }, enabled = sel.picked.isNotEmpty()) { Text("Add ${sel.picked.size}") }
        }
    }
}
