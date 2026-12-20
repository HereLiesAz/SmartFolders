package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.AppInfo
import kotlin.math.roundToInt

/** Drag-and-drop session shared by the drawer (source) and the folder/area grid (target). Positions are in root coordinates. */
class DragAdd {
    var pkg by mutableStateOf<String?>(null)
    var pos by mutableStateOf(Offset.Zero)
    var bounds by mutableStateOf<Rect?>(null)
    val hovering get() = pkg != null && bounds?.contains(pos) == true

    /** Marks the grid as the drop target and outlines it while an icon is over it. */
    fun target(m: Modifier, outline: androidx.compose.ui.graphics.Color): Modifier =
        m.onGloballyPositioned { bounds = it.boundsInRoot() }.then(if (hovering) Modifier.border(2.dp, outline) else Modifier)
}

/**
 * Pixel-launcher-style adding: long-press an icon here and drag it into the grid above. Tap also adds,
 * so the flow works without drag. [onMany] opens the multi-select picker.
 */
@Composable
fun AppDrawer(apps: List<AppInfo>, drag: DragAdd, onAdd: (String) -> Unit, onMany: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth().height(300.dp), tonalElevation = 6.dp, shadowElevation = 8.dp) {
        Column(Modifier.padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Drag apps into the folder, or tap to add", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                TextButton(onMany) { Text("Select many") }
                TextButton(onClose) { Text("Done") }
            }
            LazyVerticalGrid(GridCells.Adaptive(72.dp), Modifier.weight(1f)) {
                items(apps, key = { it.packageName }) { app -> DrawerCell(app, drag, onAdd) }
            }
        }
    }
}

@Composable
private fun DrawerCell(app: AppInfo, drag: DragAdd, onAdd: (String) -> Unit) {
    val ctx = LocalContext.current
    val icon = remember(app.packageName) { ctx.iconBitmap(app.packageName) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Column(
        Modifier.fillMaxWidth().padding(4.dp)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clickable(onClickLabel = "Add ${app.label}") { onAdd(app.packageName) }
            .pointerInput(app.packageName) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { drag.pkg = app.packageName; drag.pos = origin + it },
                    onDrag = { change, delta -> change.consume(); drag.pos += delta },
                    onDragEnd = { val p = drag.pkg; if (p != null && drag.hovering) onAdd(p); drag.pkg = null },
                    onDragCancel = { drag.pkg = null },
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) Image(icon.asImageBitmap(), null, Modifier.size(48.dp)) else Spacer(Modifier.size(48.dp))
        Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
    }
}

/** The icon under the finger while dragging. Place last inside a full-screen Box. */
@Composable
fun DragOverlay(drag: DragAdd) {
    val pkg = drag.pkg ?: return
    val ctx = LocalContext.current
    val icon = remember(pkg) { ctx.iconBitmap(pkg) } ?: return
    Image(icon.asImageBitmap(), null, Modifier.offset { IntOffset((drag.pos.x - 28.dp.toPx()).roundToInt(), (drag.pos.y - 28.dp.toPx()).roundToInt()) }.size(56.dp))
}
