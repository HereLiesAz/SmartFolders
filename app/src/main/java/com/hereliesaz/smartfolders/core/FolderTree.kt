package com.hereliesaz.smartfolders.core

/** Locate / rewrite folders anywhere in the nested tree. Pure. */
object FolderTree {
    fun find(folders: List<Folder>, id: String): Folder? {
        for (f in folders) {
            if (f.id == id) return f
            find(f.items.filterIsInstance<FolderItem.Sub>().map { it.folder }, id)?.let { return it }
        }
        return null
    }

    fun update(folders: List<Folder>, id: String, fn: (Folder) -> Folder): List<Folder> = folders.map { f ->
        if (f.id == id) fn(f) else f.copy(items = f.items.map { if (it is FolderItem.Sub) FolderItem.Sub(update(listOf(it.folder), id, fn).single()) else it })
    }

    fun remove(folders: List<Folder>, id: String): List<Folder> = folders.filter { it.id != id }.map { f ->
        f.copy(items = f.items.mapNotNull { if (it is FolderItem.Sub) (if (it.folder.id == id) null else FolderItem.Sub(remove(listOf(it.folder), id).single())) else it })
    }

    /** Adds [pkgs] not already directly in the folder; re-derives the name when autoName is on. */
    fun addApps(f: Folder, pkgs: List<String>, infoOf: (String) -> AppInfo?): Folder {
        val have = f.items.filterIsInstance<FolderItem.App>().map { it.packageName }.toSet()
        val next = f.copy(items = f.items + pkgs.filter { it !in have }.distinct().map { FolderItem.App(it) })
        return if (next.autoName) next.copy(name = AutoNamer.name(next.items.filterIsInstance<FolderItem.App>().mapNotNull { infoOf(it.packageName) }).ifBlank { next.name }) else next
    }

    fun removeItem(folders: List<Folder>, folderId: String, itemId: String): List<Folder> =
        update(folders, folderId) { f -> f.copy(items = f.items.filterNot { it.id == itemId }) }

    fun addItem(folders: List<Folder>, folderId: String, item: FolderItem): List<Folder> =
        update(folders, folderId) { f -> if (f.items.any { it.id == item.id }) f else f.copy(items = f.items + item) }
}
