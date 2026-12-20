package com.hereliesaz.smartfolders.core

/** An on-screen rectangle in any one coordinate space, kept free of Android and Compose so drop rules are testable. */
data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(x: Float, y: Float) = x >= left && x < right && y >= top && y < bottom
}

/** What the finger is over when an item is dropped. */
sealed interface DropTarget {
    /** The remove bar. */
    data object Remove : DropTarget
    /** A destination chip: another folder or area (or the parent folder). */
    data class Destination(val place: Place) : DropTarget
    /** A cell in the grid being dragged within; [item] is the cell's item. */
    data class Cell(val item: FolderItem) : DropTarget
    data object Miss : DropTarget
}

object DropTargets {
    /**
     * Resolve a drop at ([x], [y]). Chips and the remove bar sit above the grid, so they win over cells.
     * [cells] maps item id to its bounds; [items] is the container's items in order.
     */
    fun resolve(x: Float, y: Float, remove: Bounds?, destinations: Map<Place, Bounds>, cells: Map<String, Bounds>, items: List<FolderItem>): DropTarget {
        if (remove?.contains(x, y) == true) return DropTarget.Remove
        destinations.entries.firstOrNull { it.value.contains(x, y) }?.let { return DropTarget.Destination(it.key) }
        val hit = cells.entries.firstOrNull { it.value.contains(x, y) }?.key ?: return DropTarget.Miss
        return items.firstOrNull { it.id == hit }?.let { DropTarget.Cell(it) } ?: DropTarget.Miss
    }

    /**
     * What dropping [dragged] on [cell] means. A folder cell takes the item into it (the way every launcher
     * does) unless it is the dragged folder itself; any other cell is a reorder to that cell's position.
     */
    fun onCell(dragged: FolderItem, cell: FolderItem, items: List<FolderItem>, container: Place): Action = when {
        cell.id == dragged.id -> Action.None
        cell is FolderItem.Sub && dragged !is FolderItem.Web && dragged !is FolderItem.Widget -> Action.MoveInto(Place.InFolder(cell.folder.id))
        else -> Action.ReorderTo(items.indexOfFirst { it.id == cell.id }.coerceAtLeast(0))
    }

    sealed interface Action {
        data object None : Action
        data class ReorderTo(val index: Int) : Action
        data class MoveInto(val place: Place) : Action
    }
}
