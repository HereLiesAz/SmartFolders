package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.FolderItem
import com.hereliesaz.smartfolders.core.Placed

/** Draws [placed] on a [columns]-wide grid of square cells filling the available width. */
@Composable
fun PlacedGrid(
    placed: List<Placed>, columns: Int, rows: Int, modifier: Modifier = Modifier,
    onRemove: ((FolderItem) -> Unit)? = null,
    mover: MoveDrag? = null,
    cell: @Composable (FolderItem) -> Unit,
) {
    BoxWithConstraints(modifier) {
        val side: Dp = maxWidth / columns
        Box(Modifier.size(maxWidth, side * rows)) {
            placed.forEach { p ->
              androidx.compose.runtime.key(p.item.id) {
                var origin by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                val draggable = mover != null && !com.hereliesaz.smartfolders.core.AddSlot.isAdd(p.item)
                // Long-press picks the cell up. This sits on the wrapper, not the cell, so a cell must not claim long-press itself.
                val dragMod = if (draggable) Modifier
                    .onGloballyPositioned { origin = it.positionInRoot(); mover!!.cells[p.item.id] = it.boundsInRoot().toBounds() }
                    .pointerInput(p.item.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { mover!!.begin(p.item, origin + it) },
                            onDrag = { change, delta -> change.consume(); mover!!.dragBy(delta) },
                            onDragEnd = { mover!!.finish() },
                            onDragCancel = { mover!!.cancel() },
                        )
                    } else Modifier
                androidx.compose.runtime.DisposableEffect(p.item.id) { onDispose { mover?.cells?.remove(p.item.id) } }
                Box(Modifier.offset(side * p.col, side * p.row).size(side * p.colSpan, side * p.rowSpan).then(dragMod)) {
                    cell(p.item)
                    if (onRemove != null && (p.item is FolderItem.Web || p.item is FolderItem.Widget) && !com.hereliesaz.smartfolders.core.AddSlot.isAdd(p.item)) {
                        androidx.compose.material3.FilledTonalIconButton({ onRemove(p.item) }, Modifier.align(androidx.compose.ui.Alignment.TopEnd).size(28.dp)) {
                            androidx.compose.material3.Text("\u2715", Modifier.semantics { contentDescription = "Remove from this view" }, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                        }
                    }
                }
              }
            }
        }
    }
}

/** Total height a grid needs, for sizing pagers. */
fun gridHeight(width: Dp, columns: Int, rows: Int): Dp = (width / columns) * rows

