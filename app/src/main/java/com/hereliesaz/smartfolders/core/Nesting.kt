package com.hereliesaz.smartfolders.core

/** Nested-folder operations. All pure; return new trees. */
object Nesting {
    const val MAX_DEPTH = 4

    fun depth(f: Folder): Int = 1 + (f.items.filterIsInstance<FolderItem.Sub>().maxOfOrNull { depth(it.folder) } ?: 0)

    /** All packages in the folder and every descendant, in order, de-duplicated. */
    fun allPackages(f: Folder): List<String> = f.items.flatMap {
        when (it) {
            is FolderItem.App -> listOf(it.packageName)
            is FolderItem.Sub -> allPackages(it.folder)
            else -> emptyList()
        }
    }.distinct()

    /** Adds [child] to [parent]; rejects cycles (same id anywhere in child) and excess depth. */
    fun add(parent: Folder, child: Folder): Folder {
        require(!contains(child, parent.id)) { "Folder cannot contain itself" }
        require(depth(child) + 1 <= MAX_DEPTH) { "Max nesting depth is $MAX_DEPTH" }
        return parent.copy(items = parent.items + FolderItem.Sub(child))
    }

    /** Depth of folder [id] within [roots] (a top-level folder is 1), or null if absent. */
    fun depthOf(roots: List<Folder>, id: String, base: Int = 1): Int? {
        for (f in roots) {
            if (f.id == id) return base
            depthOf(f.items.filterIsInstance<FolderItem.Sub>().map { it.folder }, id, base + 1)?.let { return it }
        }
        return null
    }

    /** Adds [child] under [parentId] anywhere in [roots], enforcing [MAX_DEPTH] from the real position. */
    fun addTo(roots: List<Folder>, parentId: String, child: Folder): List<Folder> {
        val d = requireNotNull(depthOf(roots, parentId)) { "No such folder" }
        require(d + depth(child) <= MAX_DEPTH) { "Max nesting depth is $MAX_DEPTH" }
        return FolderTree.update(roots, parentId) { add(it, child) }
    }

    /** Every hosted-widget id inside [f] and its descendants. */
    fun hostedWidgetIds(f: Folder): List<Int> = hostedWidgetIds(f.items)

    fun hostedWidgetIds(items: List<FolderItem>): List<Int> = items.flatMap {
        when (it) { is FolderItem.Widget -> listOf(it.appWidgetId); is FolderItem.Sub -> hostedWidgetIds(it.folder); else -> emptyList() }
    }

    /** Ids of [f] and every folder nested in it. */
    fun folderIds(f: Folder): List<String> = listOf(f.id) + f.items.filterIsInstance<FolderItem.Sub>().flatMap { folderIds(it.folder) }

    private fun contains(f: Folder, id: String): Boolean =
        f.id == id || f.items.filterIsInstance<FolderItem.Sub>().any { contains(it.folder, id) }
}
