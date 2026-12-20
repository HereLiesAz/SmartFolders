package com.hereliesaz.smartfolders.core

/** A container that holds items: a folder (at any depth) or an area. */
sealed interface Place {
    data class InFolder(val id: String) : Place
    data class InArea(val id: String) : Place
}

/** Outcome of a move. A rejected move returns the snapshot untouched, with a reason fit to show the user. */
data class MoveResult(val snapshot: LayoutBackup.Snapshot, val rejected: String? = null) {
    val ok get() = rejected == null
}

/**
 * Reorder items inside a container, and move them between folders and areas. Pure; every call returns a new snapshot.
 *
 * Rules, each enforced in [move]:
 * - Reordering works for every kind of item. Moving *between* containers is limited to apps, shortcuts and folders:
 *   websites are bound to their container's home widget and hosted widgets are placed by the system, so moving
 *   either would silently break what points at them.
 * - A folder cannot go into itself or anything inside it, and nesting depth stays within [Nesting.MAX_DEPTH].
 * - An app already in the destination is not duplicated; the move just removes it from the source.
 * - An app taken out of a smart folder stays out (the rule's exclusion list), exactly as when it is removed.
 */
object ItemMoves {
    /** Puts [itemId] at index [toIndex] of the resulting list (clamped). Unknown id or no change returns [items]. */
    fun reorder(items: List<FolderItem>, itemId: String, toIndex: Int): List<FolderItem> {
        val from = items.indexOfFirst { it.id == itemId }
        if (from < 0) return items
        val rest = items.toMutableList().also { it.removeAt(from) }
        rest.add(toIndex.coerceIn(0, rest.size), items[from])
        return rest
    }

    fun move(s: LayoutBackup.Snapshot, from: Place, itemId: String, to: Place, toIndex: Int? = null): MoveResult {
        val src = items(s, from) ?: return reject(s, "That item is no longer here")
        val item = src.firstOrNull { it.id == itemId } ?: return reject(s, "That item is no longer here")
        if (items(s, to) == null) return reject(s, "That destination no longer exists")

        if (from == to) return MoveResult(setItems(s, from, reorder(src, itemId, toIndex ?: src.lastIndex)))

        if (item is FolderItem.Web || item is FolderItem.Widget) return reject(s, "Websites and widgets stay where they are; they can only be reordered")
        if (item is FolderItem.Sub) {
            val inside = Nesting.folderIds(item.folder)
            if (to is Place.InFolder && to.id in inside) return reject(s, "A folder cannot go inside itself")
            val destDepth = if (to is Place.InFolder) Nesting.depthOf(s.folders, to.id) ?: return reject(s, "That destination no longer exists") else 0
            if (destDepth + Nesting.depth(item.folder) > Nesting.MAX_DEPTH) return reject(s, "Folders nest ${Nesting.MAX_DEPTH} deep at most")
        }

        // Out of the source, then into the destination. Read the destination after the removal: both can be in one tree.
        var next = setItems(s, from, src.filterNot { it.id == itemId })
        if (from is Place.InFolder && item is FolderItem.App) {
            next = next.copy(folders = FolderTree.update(next.folders, from.id) { SmartSync.exclude(it, item.packageName) })
        }
        val dest = items(next, to)!!
        if (dest.none { it.id == itemId }) next = setItems(next, to, dest.toMutableList().also { it.add((toIndex ?: dest.size).coerceIn(0, dest.size), item) })
        return MoveResult(next)
    }

    private fun reject(s: LayoutBackup.Snapshot, why: String) = MoveResult(s, why)

    fun items(s: LayoutBackup.Snapshot, p: Place): List<FolderItem>? = when (p) {
        is Place.InFolder -> FolderTree.find(s.folders, p.id)?.items
        is Place.InArea -> s.areas.firstOrNull { it.id == p.id }?.items
    }

    private fun setItems(s: LayoutBackup.Snapshot, p: Place, items: List<FolderItem>): LayoutBackup.Snapshot = when (p) {
        is Place.InFolder -> s.copy(folders = FolderTree.update(s.folders, p.id) { it.copy(items = items) })
        is Place.InArea -> s.copy(areas = s.areas.map { if (it.id == p.id) it.copy(items = items) else it })
    }
}
