package com.hereliesaz.smartfolders.data

import android.content.Context
import com.hereliesaz.smartfolders.core.*
import com.hereliesaz.smartfolders.widget.FolderWidgetProvider
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/** Process-wide access to the layout. Every mutation saves and refreshes home-screen faces. */
object Graph {
    private var cached: LayoutBackup.Snapshot? = null

    /** Disk writes and widget refreshes run here, in order, so UI-thread mutations never block on IO. */
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "smartfolders-io").apply { isDaemon = true } }

    private fun store(c: Context) = LayoutStore(File(c.applicationContext.filesDir, "smartfolders"))

    @Synchronized fun snapshot(c: Context): LayoutBackup.Snapshot = cached ?: store(c).load().also { cached = it }

    @Synchronized fun mutate(c: Context, fn: (LayoutBackup.Snapshot) -> LayoutBackup.Snapshot) {
        val prev = snapshot(c)
        val next = Recents.stamp(prev, fn(prev), System.currentTimeMillis())
        cached = next
        val app = c.applicationContext
        io.execute {
            runCatching { store(app).save(next) }
            FolderWidgetProvider.refreshAll(app)
            com.hereliesaz.smartfolders.widget.AreaWidgetProvider.refreshAll(app)
            com.hereliesaz.smartfolders.smartspacer.FolderTargetProvider.refresh(app)
        }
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

    /** New folder inside [parentId]; null when that would exceed [Nesting.MAX_DEPTH]. */
    fun newSubFolder(c: Context, parentId: String): String? {
        val id = UUID.randomUUID().toString()
        val ok = runCatching { mutate(c) { s -> s.copy(folders = Nesting.addTo(s.folders, parentId, Folder(id, "Folder"))) } }.isSuccess
        return id.takeIf { ok }
    }

    fun addApps(c: Context, folderId: String, pkgs: List<String>) {
        val infos = AppRepository(c).launchable().associateBy { it.packageName }
        mutate(c) { s -> s.copy(folders = FolderTree.update(s.folders, folderId) { FolderTree.addApps(it, pkgs, infos::get) }) }
    }

    /** Tops up every smart folder from the installed apps. Blocking (queries PackageManager): call off the main thread. */
    fun syncSmart(c: Context) {
        val apps = AppRepository(c).launchable()
        val cur = snapshot(c).folders
        if (SmartSync.apply(cur, apps) != cur) mutate(c) { s -> s.copy(folders = SmartSync.apply(s.folders, apps)) }
    }

    fun addItem(c: Context, folderId: String, item: FolderItem) =
        mutate(c) { s -> s.copy(folders = FolderTree.addItem(s.folders, folderId, item)) }

    fun removeItem(c: Context, folderId: String, itemId: String) {
        val gone = FolderTree.find(snapshot(c).folders, folderId)?.items?.filter { it.id == itemId }.orEmpty()
        mutate(c) { s ->
            val removed = FolderTree.removeItem(s.folders, folderId, itemId)
            // In a smart folder, an app taken out stays out.
            val pkg = (gone.singleOrNull() as? FolderItem.App)?.packageName
            s.copy(folders = if (pkg == null) removed else FolderTree.update(removed, folderId) { SmartSync.exclude(it, pkg) })
        }
        releaseWidgets(c, Nesting.hostedWidgetIds(gone))
    }

    /** Moves or reorders an item (see [ItemMoves]). Returns null on success, or the reason it was refused. */
    fun moveItem(c: Context, from: Place, itemId: String, to: Place, toIndex: Int? = null): String? {
        var refused: String? = null
        mutate(c) { s -> ItemMoves.move(s, from, itemId, to, toIndex).also { refused = it.rejected }.snapshot }
        return refused
    }

    fun addAreaItems(c: Context, areaId: String, items: List<FolderItem>) =
        mutate(c) { s -> s.copy(areas = s.areas.map { a -> if (a.id == areaId) a.copy(items = a.items + items.filter { n -> a.items.none { it.id == n.id } }) else a }) }

    fun removeAreaItem(c: Context, areaId: String, itemId: String) {
        val gone = snapshot(c).areas.firstOrNull { it.id == areaId }?.items?.filter { it.id == itemId }.orEmpty()
        updateArea(c, areaId) { a -> a.copy(items = a.items.filterNot { it.id == itemId }) }
        releaseWidgets(c, Nesting.hostedWidgetIds(gone))
    }

    fun removeFolder(c: Context, id: String) {
        val gone = FolderTree.find(snapshot(c).folders, id)
        mutate(c) { s -> s.copy(folders = FolderTree.remove(s.folders, id)) }
        if (gone != null) {
            releaseWidgets(c, Nesting.hostedWidgetIds(gone))
            val folderIds = Nesting.folderIds(gone).toSet()
            com.hereliesaz.smartfolders.widget.WidgetBindings.unbindFolders(c, folderIds)
            com.hereliesaz.smartfolders.widget.WebBindings.unbindContainers(c, folderIds)
        }
        FolderWidgetProvider.refreshAll(c.applicationContext)
        com.hereliesaz.smartfolders.widget.WebWidgetProvider.refreshAll(c.applicationContext)
    }

    fun removeArea(c: Context, id: String) {
        val ids = Nesting.hostedWidgetIds(snapshot(c).areas.firstOrNull { it.id == id }?.items.orEmpty())
        mutate(c) { s -> s.copy(areas = s.areas.filter { it.id != id }) }
        releaseWidgets(c, ids)
        com.hereliesaz.smartfolders.widget.AreaBindings.unbindAreas(c, setOf(id))
        com.hereliesaz.smartfolders.widget.WebBindings.unbindContainers(c, setOf(id))
        com.hereliesaz.smartfolders.widget.AreaWidgetProvider.refreshAll(c.applicationContext)
        com.hereliesaz.smartfolders.widget.WebWidgetProvider.refreshAll(c.applicationContext)
    }

    /** Frees host-allocated widget ids that no layout item references any more. */
    private fun releaseWidgets(c: Context, ids: List<Int>) {
        if (ids.isEmpty()) return
        val host = WidgetHost(c.applicationContext)
        ids.forEach { runCatching { host.release(it) } }
    }

    fun addWeb(c: Context, folderId: String, w: FolderItem.Web) {
        mutate(c) { s -> s.copy(folders = FolderTree.update(s.folders, folderId) { it.copy(items = it.items + w) }) }
        com.hereliesaz.smartfolders.web.SnapshotWorker.renderNow(c.applicationContext)
    }

    fun updateFolder(c: Context, id: String, fn: (Folder) -> Folder) =
        mutate(c) { s -> s.copy(folders = FolderTree.update(s.folders, id, fn)) }

    fun updateArea(c: Context, id: String, fn: (Area) -> Area) =
        mutate(c) { s -> s.copy(areas = s.areas.map { if (it.id == id) fn(it) else it }) }

    fun backupLayout(c: Context): File = store(c).also { it.save(snapshot(c)) }.backup(snapshot(c))
    fun backups(c: Context): List<File> = store(c).backups()
    /** Restores [f]; the layout it replaces is backed up first. */
    @Synchronized fun restore(c: Context, f: File) {
        val restored = store(c).restore(f)
        cached = restored
        val app = c.applicationContext
        FolderWidgetProvider.refreshAll(app)
        com.hereliesaz.smartfolders.widget.AreaWidgetProvider.refreshAll(app)
    }
}
