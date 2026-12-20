package com.hereliesaz.smartfolders.core

/**
 * Where folders and areas sit on the launcher, recreated for the app's home screen so each one can be found by where it is.
 * Positions come from the launcher's favorites table: native folders carry their own cell; one of our widgets is a
 * widget row, tied to the folder or area it shows by the widget id (the same id our own bindings use).
 */
object LauncherLayout {
    private const val FOLDER_WIDGET = "widget.FolderWidgetProvider"
    private const val AREA_WIDGET = "widget.AreaWidgetProvider"
    private const val OUR_PACKAGE = "com.hereliesaz.smartfolders"

    fun placementOf(r: LauncherImport.Row) = Placement(r.container, r.screen, r.cellX, r.cellY, r.spanX.coerceAtLeast(1), r.spanY.coerceAtLeast(1))

    private fun provider(r: LauncherImport.Row) = r.appWidgetProvider.orEmpty()
    fun isFolderWidget(r: LauncherImport.Row) = r.itemType == LauncherImport.TYPE_APPWIDGET && provider(r).startsWith("$OUR_PACKAGE/") && provider(r).endsWith(FOLDER_WIDGET)
    fun isAreaWidget(r: LauncherImport.Row) = r.itemType == LauncherImport.TYPE_APPWIDGET && provider(r).startsWith("$OUR_PACKAGE/") && provider(r).endsWith(AREA_WIDGET)
    fun isOurWidget(r: LauncherImport.Row) = isFolderWidget(r) || isAreaWidget(r)

    /**
     * Records where our widgets sit on the folders and areas they show. [folderOf] / [areaOf] map a widget id to the id
     * of what it is bound to (null if unbound). A folder that already mirrors a native launcher folder keeps that
     * position; a widget only places folders and areas that have none.
     */
    fun assignWidgets(s: LayoutBackup.Snapshot, rows: List<LauncherImport.Row>, folderOf: (Int) -> String?, areaOf: (Int) -> String?): LayoutBackup.Snapshot {
        var next = s
        for (r in rows) {
            val wid = r.appWidgetId ?: continue
            val where = placementOf(r)
            if (isFolderWidget(r)) folderOf(wid)?.let { id ->
                next = next.copy(folders = FolderTree.update(next.folders, id) { f -> if (f.launcherId != null && f.placement != null) f else f.copy(placement = where) })
            } else if (isAreaWidget(r)) areaOf(wid)?.let { id ->
                next = next.copy(areas = next.areas.map { if (it.id == id) it.copy(placement = where) else it })
            }
        }
        return next
    }

    enum class Kind { FOLDER, AREA }

    /** One folder or area on the map: [apps] are the first few packages, for its preview. */
    data class Tile(val kind: Kind, val id: String, val name: String, val placement: Placement, val count: Int, val apps: List<String>)

    data class Page(val screen: Int, val tiles: List<Tile>)

    /** [columns] x [rows] is the smallest grid that holds every tile, never smaller than a typical home screen. */
    data class Map(val pages: List<Page>, val dock: List<Tile>, val columns: Int, val rows: Int) {
        val isEmpty get() = pages.isEmpty() && dock.isEmpty()
    }

    fun map(s: LayoutBackup.Snapshot): Map {
        val tiles = buildList {
            s.folders.forEach { f -> f.placement?.let { add(Tile(Kind.FOLDER, f.id, f.name, it, Nesting.allPackages(f).size, Nesting.allPackages(f).take(4))) } }
            s.areas.forEach { a -> a.placement?.let { add(Tile(Kind.AREA, a.id, a.name, it, a.items.size, a.items.filterIsInstance<FolderItem.App>().map { app -> app.packageName }.take(4))) } }
        }
        val onScreen = tiles.filter { it.placement.onScreen }
        val pages = onScreen.groupBy { it.placement.screen }.toSortedMap().map { (screen, ts) ->
            Page(screen, ts.sortedWith(compareBy({ it.placement.cellY }, { it.placement.cellX })))
        }
        val dock = tiles.filter { it.placement.inDock }.sortedBy { it.placement.screen }
        val columns = maxOf(DEFAULT_COLUMNS, onScreen.maxOfOrNull { it.placement.cellX + it.placement.spanX } ?: 0)
        val rows = maxOf(DEFAULT_ROWS, onScreen.maxOfOrNull { it.placement.cellY + it.placement.spanY } ?: 0)
        return Map(pages, dock, columns, rows)
    }

    private const val DEFAULT_COLUMNS = 4
    private const val DEFAULT_ROWS = 5
}
