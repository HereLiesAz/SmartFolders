package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.*
import kotlin.math.roundToInt

/**
 * One drag of an item inside a folder or area screen: long-press an icon, drag it. Positions are in root
 * coordinates. Dropping on another icon reorders, on a folder icon moves into it, on a chip in the tray moves to that
 * folder or area, on the Remove chip removes. Releasing a long-press without moving it asks about removal instead.
 */
class MoveDrag {
    var item by mutableStateOf<FolderItem?>(null)
        private set
    var pos by mutableStateOf(Offset.Zero)
        private set
    private var start = Offset.Zero

    /** Bounds of the cells and chips currently on screen, read only at the moment of a drop. */
    val cells = HashMap<String, Bounds>()
    val destinations = HashMap<Place, Bounds>()
    var remove: Bounds? = null

    /** Called when the finger lifts: the item, and whether it travelled far enough to count as a drag. */
    var onFinish: (FolderItem, Boolean) -> Unit = { _, _ -> }

    val moved: Boolean get() = item != null && (pos - start).getDistance() > SLOP_PX

    fun begin(i: FolderItem, at: Offset) { item = i; pos = at; start = at }
    fun dragBy(d: Offset) { pos += d }
    fun cancel() { item = null }
    fun finish() { val i = item ?: return; val m = moved; item = null; onFinish(i, m) }
    fun target(items: List<FolderItem>): DropTarget = DropTargets.resolve(pos.x, pos.y, remove, destinations, cells, items)

    private companion object { const val SLOP_PX = 24f }
}

fun androidx.compose.ui.geometry.Rect.toBounds() = Bounds(left, top, right, bottom)

/** What an item looks like under the finger. */
@Composable
fun MoveOverlay(drag: MoveDrag) {
    val item = drag.item ?: return
    if (!drag.moved) return
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.offset { IntOffset((drag.pos.x - 28.dp.toPx()).roundToInt(), (drag.pos.y - 28.dp.toPx()).roundToInt()) }.size(56.dp), contentAlignment = Alignment.Center) {
            when (item) {
                is FolderItem.App -> remember(item.packageName) { ctx.iconBitmap(item.packageName) }?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                is FolderItem.Sub -> Text("\uD83D\uDCC1", style = MaterialTheme.typography.headlineMedium)
                is FolderItem.Shortcut -> Text("\u2197", style = MaterialTheme.typography.headlineMedium)
                else -> Text("\u25A2", style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}

/**
 * The strip of places to drop onto, shown only while an item is being dragged: Remove, then each [destinations] folder
 * or area. Websites and widgets can only be reordered or removed, so they get no destinations.
 */
@Composable
fun MoveTray(drag: MoveDrag, destinations: List<Pair<Place, String>>, modifier: Modifier = Modifier) {
    val item = drag.item ?: return
    if (!drag.moved) return
    val movable = item is FolderItem.App || item is FolderItem.Shortcut || item is FolderItem.Sub
    Row(modifier.fillMaxWidth().padding(top = 48.dp, start = 12.dp, end = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TrayChip("Remove", danger = true, hot = drag.remove?.contains(drag.pos.x, drag.pos.y) == true) { b -> drag.remove = b }
        if (movable) destinations.forEach { (place, name) ->
            key(place) { TrayChip(name, danger = false, hot = drag.destinations[place]?.contains(drag.pos.x, drag.pos.y) == true, onBounds = { b -> drag.destinations[place] = b }, onGone = { drag.destinations.remove(place) }) }
        }
    }
    DisposableEffect(Unit) { onDispose { drag.remove = null; drag.destinations.clear() } }
}

@Composable
private fun TrayChip(label: String, danger: Boolean, hot: Boolean, onGone: () -> Unit = {}, onBounds: (Bounds) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val bg = when { danger && hot -> scheme.error; danger -> scheme.errorContainer; hot -> scheme.primary; else -> scheme.secondaryContainer }
    val fg = when { danger && hot -> scheme.onError; danger -> scheme.onErrorContainer; hot -> scheme.onPrimary; else -> scheme.onSecondaryContainer }
    Surface(
        Modifier.onGloballyPositioned { onBounds(it.boundsInRoot().toBounds()) },
        shape = RoundedCornerShape(20.dp), color = bg, contentColor = fg, tonalElevation = 2.dp,
    ) { Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), maxLines = 1, style = MaterialTheme.typography.labelLarge) }
    DisposableEffect(label) { onDispose(onGone) }
}
