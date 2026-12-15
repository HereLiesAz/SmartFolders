package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.FolderItem
import com.hereliesaz.smartfolders.core.web.ElementSuggester
import com.hereliesaz.smartfolders.core.web.ElementSuggestion
import com.hereliesaz.smartfolders.core.web.WebWidgets
import com.hereliesaz.smartfolders.data.WebFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** Add a site: full, or only elements the user ticks from automatic suggestions. */
@Composable
fun WebWidgetDialog(onAdd: (FolderItem.Web) -> Unit, onDismiss: () -> Unit) {
    var url by remember { mutableStateOf("https://") }
    var suggestions by remember { mutableStateOf<List<ElementSuggestion>?>(null) }
    var ticked by remember { mutableStateOf(setOf<String>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val title = remember(url) { runCatching { java.net.URI(url).host }.getOrNull() ?: url }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add website") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(url, { url = it; suggestions = null; error = null }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Address") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                suggestions?.let { list ->
                    if (list.isEmpty()) Text("Nothing distinct found; add the full site.")
                    LazyColumn(Modifier.heightIn(max = 260.dp)) {
                        items(list, key = { it.selector }) { s ->
                            Row(Modifier.fillMaxWidth().clickable { ticked = if (s.selector in ticked) ticked - s.selector else ticked + s.selector }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(s.selector in ticked, { ticked = if (s.selector in ticked) ticked - s.selector else ticked + s.selector })
                                Column { Text(s.label); Text(s.preview, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (suggestions == null) {
                    Button(enabled = !busy, onClick = {
                        busy = true; error = null
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { ElementSuggester.suggest(WebFetcher.fetch(url), url) } }
                                .onSuccess { suggestions = it }.onFailure { error = it.message ?: "Could not load page" }
                            busy = false
                        }
                    }) { Text(if (busy) "Loading…" else "Suggest elements") }
                } else {
                    Button(enabled = ticked.isNotEmpty(), onClick = {
                        onAdd(WebWidgets.fromSelection(UUID.randomUUID().toString(), url, title, suggestions.orEmpty().filter { it.selector in ticked }))
                    }) { Text("Add selected") }
                }
                TextButton(onClick = { runCatching { onAdd(WebWidgets.fullSite(UUID.randomUUID().toString(), url, title)) }.onFailure { error = it.message } }) { Text("Full site") }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
