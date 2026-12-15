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

    private fun contains(f: Folder, id: String): Boolean =
        f.id == id || f.items.filterIsInstance<FolderItem.Sub>().any { contains(it.folder, id) }
}
