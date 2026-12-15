package com.hereliesaz.smartfolders.data

import android.content.Context
import com.hereliesaz.smartfolders.core.*
import com.hereliesaz.smartfolders.widget.FolderWidgetProvider
import java.io.File
import java.util.UUID

/** Process-wide access to the layout. Every mutation saves and refreshes home-screen faces. */
object Graph {
    private var cached: LayoutBackup.Snapshot? = null

    private fun store(c: Context) = LayoutStore(File(c.applicationContext.filesDir, "smartfolders"))

    @Synchronized fun snapshot(c: Context): LayoutBackup.Snapshot = cached ?: store(c).load().also { cached = it }

    @Synchronized fun mutate(c: Context, fn: (LayoutBackup.Snapshot) -> LayoutBackup.Snapshot) {
        val next = fn(snapshot(c))
        store(c).save(next); cached = next
        FolderWidgetProvider.refreshAll(c.applicationContext)
        com.hereliesaz.smartfolders.widget.AreaWidgetProvider.refreshAll(c.applicationContext)
    }

    fun newFolder(c: Context, name: String = "Folder"): String {
        val id = UUID.randomUUID().toString()
        mutate(c) { it.copy(folders = it.folders + Folder(id, name)) }
        return id
    }

    fun newArea(c: Context, name: String = "Area"): String {
        val id = UUID.randomUUID().toString()
        mutate(c) { it.copy(areas = it.areas + Area(id, name)) }
        return id
    }

    fun newSubFolder(c: Context, parentId: String): String {
        val id = UUID.randomUUID().toString()
        mutate(c) { s -> s.copy(folders = FolderTree.update(s.folders, parentId) { Nesting.add(it, Folder(id, "Folder")) }) }
        return id
    }

    fun addApps(c: Context, folderId: String, pkgs: List<String>) {
        val infos = AppRepository(c).launchable().associateBy { it.packageName }
        mutate(c) { s -> s.copy(folders = FolderTree.update(s.folders, folderId) { FolderTree.addApps(it, pkgs, infos::get) }) }
    }

    fun addItem(c: Context, folderId: String, item: FolderItem) =
        mutate(c) { s -> s.copy(folders = FolderTree.addItem(s.folders, folderId, item)) }

    fun removeItem(c: Context, folderId: String, itemId: String) =
        mutate(c) { s -> s.copy(folders = FolderTree.removeItem(s.folders, folderId, itemId)) }

    fun addAreaItems(c: Context, areaId: String, items: List<FolderItem>) =
        mutate(c) { s -> s.copy(areas = s.areas.map { a -> if (a.id == areaId) a.copy(items = a.items + items.filter { n -> a.items.none { it.id == n.id } }) else a }) }

    fun removeAreaItem(c: Context, areaId: String, itemId: String) =
        updateArea(c, areaId) { a -> a.copy(items = a.items.filterNot { it.id == itemId }) }

    fun removeFolder(c: Context, id: String) = mutate(c) { s -> s.copy(folders = FolderTree.remove(s.folders, id)) }
    fun removeArea(c: Context, id: String) = mutate(c) { s -> s.copy(areas = s.areas.filter { it.id != id }) }

    fun addWeb(c: Context, folderId: String, w: FolderItem.Web) {
        mutate(c) { s -> s.copy(folders = FolderTree.update(s.folders, folderId) { it.copy(items = it.items + w) }) }
        com.hereliesaz.smartfolders.web.SnapshotWorker.renderNow(c.applicationContext)
    }

    fun updateFolder(c: Context, id: String, fn: (Folder) -> Folder) =
        mutate(c) { s -> s.copy(folders = FolderTree.update(s.folders, id, fn)) }

    fun updateArea(c: Context, id: String, fn: (Area) -> Area) =
        mutate(c) { s -> s.copy(areas = s.areas.map { if (it.id == id) fn(it) else it }) }

    fun backupLayout(c: Context): File = store(c).backup(snapshot(c))
    fun backups(c: Context): List<File> = store(c).backups()
    fun restore(c: Context, f: File) { mutate(c) { store(c).restore(f) } }
}
