package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.*

/**
 * App picker laid out like the launcher's drawer: an icon grid, tap to toggle, check badge on the
 * picked. Search and "Add suggested" (driven by [AutoSelector]) sit above it.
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
        LazyVerticalGrid(GridCells.Adaptive(76.dp), Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.packageName }) { app -> PickerCell(app, app.packageName in sel) { sel = sel.toggle(app.packageName) } }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onCancel) { Text("Cancel") }
            Button({ onDone(sel.picked.toList()) }, enabled = sel.picked.isNotEmpty()) { Text("Add ${sel.picked.size}") }
        }
    }
}

@Composable
private fun PickerCell(app: AppInfo, picked: Boolean, onToggle: () -> Unit) {
    val ctx = LocalContext.current
    val icon = remember(app.packageName) { ctx.iconBitmap(app.packageName) }
    Column(
        Modifier.fillMaxWidth().toggleable(picked, role = Role.Checkbox, onValueChange = { onToggle() }).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            if (icon != null) Image(icon.asImageBitmap(), null, Modifier.size(48.dp))
            else Spacer(Modifier.size(48.dp))
            if (picked) Box(Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Text("\u2713", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
    }
}
