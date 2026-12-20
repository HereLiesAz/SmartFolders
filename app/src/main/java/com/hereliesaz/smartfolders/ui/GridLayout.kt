package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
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
    cell: @Composable (FolderItem) -> Unit,
) {
    BoxWithConstraints(modifier) {
        val side: Dp = maxWidth / columns
        Box(Modifier.size(maxWidth, side * rows)) {
            placed.forEach { p ->
                Box(Modifier.offset(side * p.col, side * p.row).size(side * p.colSpan, side * p.rowSpan)) {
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

/** Total height a grid needs, for sizing pagers. */
fun gridHeight(width: Dp, columns: Int, rows: Int): Dp = (width / columns) * rows

