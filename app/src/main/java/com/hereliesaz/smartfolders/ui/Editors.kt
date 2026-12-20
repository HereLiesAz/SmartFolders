package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.*

/** Monochrome-leaning swatches plus one loud accent. null = launcher default. */
val Swatches: List<Int> = listOf(
    0xFF000000, 0xFF0B0B0B, 0xFF1C1C1C, 0xFF3A3A3A, 0xFF8A8A8A, 0xFFD9D4C7, 0xFFFFF6E8, 0xFFFFFFFF, 0xFF8B1E2D, 0xFFC8A24A,
).map { it.toInt() }

@Composable
fun Stepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton({ onChange((value - 1).coerceIn(range)) }, enabled = value > range.first) { Text("\u2212") }
            Text("$value", Modifier.padding(horizontal = 12.dp))
            OutlinedButton({ onChange((value + 1).coerceIn(range)) }, enabled = value < range.last) { Text("+") }
        }
    }
}

@Composable
fun ColorRow(label: String, value: Int?, onPick: (Int?) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Default", Modifier.clickable(role = Role.Button) { onPick(null) }.border(if (value == null) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
            Swatches.forEach { c ->
                val hex = "#%06X".format(c and 0xFFFFFF)
                Box(Modifier.size(32.dp).clip(CircleShape).background(Color(c)).border(if (value == c) 3.dp else 1.dp, if (value == c) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                    .selectable(selected = value == c, role = Role.RadioButton, onClick = { onPick(c) })
                    .semantics { contentDescription = "$label $hex" })
            }
        }
    }
}

@Composable
fun StyleEditor(style: FolderStyle, onChange: (FolderStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ColorRow("Background", style.background) { onChange(style.copy(background = it)) }
        ColorRow("Labels", style.labelColor) { onChange(style.copy(labelColor = it)) }
        ColorRow("Accent", style.accent) { onChange(style.copy(accent = it)) }
        Text("Corner radius: ${style.cornerRadiusDp?.toString() ?: "default"}", style = MaterialTheme.typography.labelMedium)
        Slider((style.cornerRadiusDp ?: FolderTheme.DEFAULT_CORNER_DP).toFloat(), { onChange(style.copy(cornerRadiusDp = it.toInt())) }, valueRange = 0f..48f)
        Text("Icon size: ${"%.1f".format(style.iconScale)}\u00D7", style = MaterialTheme.typography.labelMedium)
        Slider(style.iconScale, { onChange(style.copy(iconScale = (Math.round(it * 10) / 10f))) }, valueRange = 0.6f..1.6f)
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Show labels", Modifier.weight(1f)); Switch(style.showLabels, { onChange(style.copy(showLabels = it)) }) }
        TextButton({ onChange(FolderStyle()) }) { Text("Reset style to launcher default") }
    }
}

@Composable
fun FolderSettingsDialog(folder: Folder, onSave: (Folder) -> Unit, onDismiss: () -> Unit) {
    var f by remember { mutableStateOf(folder) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Folder settings") },
        text = {
            Column(Modifier.verticalScrollCompat(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(f.name, { f = f.copy(name = it, autoName = false) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Auto-name", Modifier.weight(1f)); Switch(f.autoName, { f = f.copy(autoName = it) }) }
                SmartRuleEditor(f.smart) { f = f.copy(smart = it) }
                Stepper("Rows", f.config.rows, 1..12) { f = f.copy(config = f.config.copy(rows = it)) }
                Stepper("Columns", f.config.columns, 1..12) { f = f.copy(config = f.config.copy(columns = it)) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Scroll instead of pages", Modifier.weight(1f))
                    Switch(f.config.mode == PagingMode.SCROLL, { f = f.copy(config = f.config.copy(mode = if (it) PagingMode.SCROLL else PagingMode.PAGINATED)) })
                }
                StyleEditor(f.config.style) { f = f.copy(config = f.config.copy(style = it)) }
            }
        },
        confirmButton = { TextButton({ onSave(f) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Pick the kind of app a folder keeps itself stocked with, or none. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartRuleEditor(rule: SmartRule?, onChange: (SmartRule?) -> Unit) {
    Column {
        Text("Fill automatically with", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(rule == null, { onChange(null) }, { Text("Nothing") })
            AppCategory.entries.filter { it != AppCategory.OTHER }.forEach { c ->
                FilterChip(rule?.category == c, { onChange(if (rule?.category == c) rule else SmartRule(c)) }, { Text(c.name.lowercase().replaceFirstChar { it.uppercase() }) })
            }
        }
        if (rule != null) Text("New apps of this kind join on their own. Take one out in Edit and it stays out.", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun AreaSettingsDialog(area: Area, onSave: (Area) -> Unit, onDismiss: () -> Unit) {
    var a by remember { mutableStateOf(area) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Area settings") },
        text = {
            Column(Modifier.verticalScrollCompat(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(a.name, { a = a.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
                Stepper("Rows", a.config.rows, 1..12) { a = a.copy(config = a.config.copy(rows = it)) }
                Stepper("Columns", a.config.columns, 1..12) { a = a.copy(config = a.config.copy(columns = it)) }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Scrollable", Modifier.weight(1f)); Switch(a.config.scrollable, { a = a.copy(config = a.config.copy(scrollable = it)) }) }
                StyleEditor(a.config.style) { a = a.copy(config = a.config.copy(style = it)) }
            }
        },
        confirmButton = { TextButton({ onSave(a) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Modifier.verticalScrollCompat(): Modifier = this.then(Modifier.verticalScroll(rememberScrollState()))

/** Simple scrolling pick-one dialog. */
@Composable
fun <T> ChoiceDialog(title: String, options: List<T>, label: (T) -> CharSequence, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(options) { o -> Text(label(o).toString(), Modifier.fillMaxWidth().clickable { onPick(o) }.padding(vertical = 12.dp)) }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
