package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class LauncherLayoutTest {
    private fun snap(folders: List<Folder> = emptyList(), areas: List<Area> = emptyList()) = LayoutBackup.Snapshot(folders, areas)
    private fun folder(id: String, vararg pkgs: String, placement: Placement? = null, launcherId: String? = null) =
        Folder(id, id, autoName = false, items = pkgs.map { FolderItem.App(it) }, launcherId = launcherId, placement = placement)
    private fun widget(provider: String, wid: Int?, screen: Int, x: Int, y: Int, w: Int = 1, h: Int = 1, container: Long = -100) =
        LauncherImport.Row(100L + (wid ?: 0), "", LauncherImport.TYPE_APPWIDGET, container, null, screen, x, y, w, h, wid, provider)
    private val folderWidget = "com.hereliesaz.smartfolders/com.hereliesaz.smartfolders.widget.FolderWidgetProvider"
    private val areaWidget = "com.hereliesaz.smartfolders/com.hereliesaz.smartfolders.widget.AreaWidgetProvider"

    @Test fun parsesPositionColumnsAndStillParsesTheOldFiveColumnFormat() {
        val out = """
Row: 0 _id=1, title=Google, itemType=2, container=-100, screen=1, cellX=2, cellY=3, spanX=1, spanY=1, appWidgetId=NULL, appWidgetProvider=NULL, intent=NULL
Row: 1 _id=2, title=, itemType=4, container=-100, screen=0, cellX=0, cellY=1, spanX=4, spanY=2, appWidgetId=17, appWidgetProvider=$areaWidget, intent=NULL
Row: 2 _id=3, title=Old, stuff, itemType=2, container=-100, intent=NULL
""".trimIndent()
        val rows = LauncherImport.parse(out)
        assertEquals(3, rows.size)
        assertEquals(Placement(-100, 1, 2, 3), LauncherLayout.placementOf(rows[0]))
        assertEquals(17, rows[1].appWidgetId); assertEquals(areaWidget, rows[1].appWidgetProvider); assertEquals(4, rows[1].spanX)
        assertEquals("Old, stuff", rows[2].title); assertEquals(Placement(-100, 0, 0, 0), LauncherLayout.placementOf(rows[2]))
    }

    @Test fun nativeFolderRowsCarryTheirPlacementIntoTheImportedFolder() {
        val rows = listOf(
            LauncherImport.Row(1, "Games", LauncherImport.TYPE_FOLDER, -100, null, screen = 2, cellX = 1, cellY = 4),
            LauncherImport.Row(2, "Chess", LauncherImport.TYPE_APP, 1, "#Intent;component=com.chess/x.Y;end"),
        )
        val f = LauncherImport.folders(rows) { "n" }.single()
        assertEquals(Placement(-100, 2, 1, 4), f.placement)
    }

    @Test fun ourWidgetsPlaceTheFolderAndAreaTheyAreBoundTo() {
        val s = snap(listOf(folder("f1", "a")), listOf(Area("r1", "Area")))
        val rows = listOf(widget(folderWidget, 5, 0, 0, 0), widget(areaWidget, 6, 1, 0, 2, 4, 2))
        val out = LauncherLayout.assignWidgets(s, rows, { if (it == 5) "f1" else null }, { if (it == 6) "r1" else null })
        assertEquals(Placement(-100, 0, 0, 0), out.folders.single().placement)
        assertEquals(Placement(-100, 1, 0, 2, 4, 2), out.areas.single().placement)
    }

    @Test fun unboundOrForeignWidgetsAreIgnoredAndMirroredFoldersKeepTheirOwnSpot() {
        val own = Placement(-100, 3, 0, 0)
        val s = snap(listOf(folder("f1", "a", launcherId = "lawnchair:1", placement = own)))
        val rows = listOf(widget(folderWidget, 5, 0, 1, 1), widget("com.other/com.other.W", 9, 0, 0, 0), widget(folderWidget, null, 0, 0, 0))
        val out = LauncherLayout.assignWidgets(s, rows, { "f1" }, { null })
        assertEquals(own, out.folders.single().placement)
        assertFalse(LauncherLayout.isOurWidget(rows[1]))
    }

    @Test fun mapGroupsByPageOrdersByCellAndSeparatesTheDock() {
        val s = snap(
            listOf(
                folder("late", "a", placement = Placement(-100, 1, 3, 4)),
                folder("early", "b", "c", placement = Placement(-100, 0, 0, 0)),
                folder("mid", "d", placement = Placement(-100, 0, 2, 0)),
                folder("dock", "e", placement = Placement(-101, 1, 0, 0)),
                folder("unplaced", "f"),
            ),
            listOf(Area("wide", "Wide", placement = Placement(-100, 1, 0, 1, 4, 2))),
        )
        val m = LauncherLayout.map(s)
        assertEquals(listOf(0, 1), m.pages.map { it.screen })
        assertEquals(listOf("early", "mid"), m.pages[0].tiles.map { it.id })
        assertEquals(listOf("wide", "late"), m.pages[1].tiles.map { it.id })
        assertEquals(listOf("dock"), m.dock.map { it.id })
        assertEquals(2, m.pages[0].tiles.first().count)
    }

    @Test fun mapGridGrowsToFitAndNeverShrinksBelowAHomeScreen() {
        assertEquals(4 to 5, LauncherLayout.map(snap(listOf(folder("f", "a", placement = Placement(-100, 0, 0, 0))))).let { it.columns to it.rows })
        val big = LauncherLayout.map(snap(listOf(folder("f", "a", placement = Placement(-100, 0, 5, 6, 2, 2)))))
        assertEquals(7 to 8, big.columns to big.rows)
        assertTrue(LauncherLayout.map(snap(listOf(folder("f", "a")))).isEmpty)
    }

    @Test fun placementSurvivesBackupAndOlderBackupsLoadWithout() {
        val s = snap(listOf(folder("f", "a", placement = Placement(-100, 2, 1, 3, 2, 1))), listOf(Area("r", "R", placement = Placement(-101, 0, 0, 0))))
        val back = LayoutBackup.snapshot(LayoutBackup.toJson(s))
        assertEquals(s.folders.single().placement, back.folders.single().placement)
        assertEquals(s.areas.single().placement, back.areas.single().placement)
        val o = org.json.JSONObject(LayoutBackup.toJson(snap(listOf(folder("g", "a")))))
        o.getJSONArray("folders").getJSONObject(0).remove("placement")
        assertNull(LayoutBackup.snapshot(o.toString()).folders.single().placement)
    }

    @Test fun syncingARenamedLauncherFolderMovesItsPlacementWithoutDuplicating() {
        val first = LauncherImport.merge(listOf(folder("1", "a", placement = Placement(-100, 0, 0, 0), launcherId = "lawnchair:1")), emptyList())
        val again = LauncherImport.merge(listOf(folder("9", "a", placement = Placement(-100, 2, 1, 1), launcherId = "lawnchair:1")), first.folders)
        assertEquals(1, again.folders.size); assertEquals(Placement(-100, 2, 1, 1), again.folders.single().placement)
    }
}
