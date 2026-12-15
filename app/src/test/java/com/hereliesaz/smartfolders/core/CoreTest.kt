package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    private fun apps(n: Int) = (1..n).map { FolderItem.App("p$it") }

    @Test fun paginatesByGrid() {
        val p = Paginator.paginate(apps(10), 2, 2)
        assertEquals(listOf(4, 4, 2), p.map { it.size })
    }
    @Test fun widgetSpanConsumesCells() {
        val items = listOf(FolderItem.Widget(1, 2, 2)) + apps(3)
        val p = Paginator.paginate(items, 2, 2)
        assertEquals(listOf(1, 3), p.map { it.size })
    }
    @Test fun oversizedWidgetClamped() {
        assertEquals(1, Paginator.paginate(listOf(FolderItem.Widget(1, 9, 9)), 2, 2).size)
    }
    @Test fun emptyHasNoPages() = assertTrue(Paginator.paginate(emptyList(), 3, 3).isEmpty())
    @Test fun scrollIsSinglePage() = assertEquals(1, Paginator.single(apps(50)).size)

    @Test fun namesByDominantCategory() {
        val a = listOf(AppInfo("a", "A", AppCategory.GAME), AppInfo("b", "B", AppCategory.GAME), AppInfo("c", "C", AppCategory.AUDIO))
        assertEquals("Games", AutoNamer.name(a))
        assertEquals("Folder", AutoNamer.name(listOf(AppInfo("x", "X"))))
    }
    @Test fun suggestsSameCategoryAndSkipsPresent() {
        val cur = listOf(AppInfo("a", "Chess Pro", AppCategory.GAME))
        val cand = listOf(AppInfo("a", "Chess Pro", AppCategory.GAME), AppInfo("b", "Sudoku", AppCategory.GAME), AppInfo("c", "Mail", AppCategory.SOCIAL))
        assertEquals(listOf("b"), AutoSelector.suggest(cur, cand).map { it.packageName })
        assertTrue(AutoSelector.suggest(emptyList(), cand).isEmpty())
    }

    private val sample = Folder("root", "Root", false, listOf(
        FolderItem.App("p1"), FolderItem.Shortcut("p2", "s"), FolderItem.Widget(7, 2, 3),
        FolderItem.Sub(Folder("kid", "Kid", true, listOf(FolderItem.App("p3")), FolderConfig(2, 4, PagingMode.SCROLL)))),
        FolderConfig(4, 3, PagingMode.PAGINATED, FolderStyle(0xFF112233.toInt(), null, 5, 12, 1.25f, false)))

    @Test fun backupRoundTrips() = assertEquals(listOf(sample), LayoutBackup.fromJson(LayoutBackup.toJson(listOf(sample))))
    @Test fun backupRejectsFutureVersion() { assertThrows(IllegalArgumentException::class.java) { LayoutBackup.fromJson("""{"version":99,"folders":[]}""") } }

    @Test fun nestingGuards() {
        assertEquals(listOf("p1", "p3"), Nesting.allPackages(sample))
        assertThrows(IllegalArgumentException::class.java) { Nesting.add(sample, sample) }
        var f = Folder("d0", "d0")
        repeat(Nesting.MAX_DEPTH - 1) { i -> f = Nesting.add(Folder("d${i + 1}", "x"), f) }
        assertThrows(IllegalArgumentException::class.java) { Nesting.add(Folder("top", "t"), f) }
    }
    @Test fun invalidGridRejected() { assertThrows(IllegalArgumentException::class.java) { FolderConfig(0, 3) } }

    @Test fun areaDefaultsToNonScrolling() = assertFalse(AreaConfig().scrollable)
    @Test fun areaClipsAndReportsOverflow() {
        val a = Area("a", "A", apps(7), AreaConfig(2, 2))
        val v = AreaLayout.view(a)
        assertEquals(4, v.visible.size); assertEquals(3, v.hidden)
    }
    @Test fun scrollableAreaShowsAll() {
        val v = AreaLayout.view(Area("a", "A", apps(7), AreaConfig(2, 2, scrollable = true)))
        assertEquals(7, v.visible.size); assertEquals(0, v.hidden)
    }
    @Test fun areaWidgetSpanCounts() {
        val a = Area("a", "A", listOf(FolderItem.Widget(1, 2, 2)) + apps(2), AreaConfig(2, 2))
        assertEquals(1, AreaLayout.view(a).visible.size)
    }
    @Test fun snapshotRoundTripsAreas() {
        val area = Area("ar", "Dock", listOf(FolderItem.App("p1"), FolderItem.Sub(sample)), AreaConfig(1, 5, true, FolderStyle(background = 7)))
        val snap = LayoutBackup.Snapshot(listOf(sample), listOf(area))
        assertEquals(snap, LayoutBackup.snapshot(LayoutBackup.toJson(snap)))
    }
    @Test fun v1BackupStillLoads() {
        val v1 = LayoutBackup.toJson(listOf(sample)).replace("\"version\":2", "\"version\":1").replace(Regex(",\"areas\":\\[\\]"), "")
        assertEquals(LayoutBackup.Snapshot(listOf(sample)), LayoutBackup.snapshot(v1))
    }
}

class PlacementTest {
    private fun apps(n: Int) = (1..n).map { FolderItem.App("p$it") }
    @Test fun spanGeometryNotJustCount() {
        // 2x3 grid; 2x2 widget leaves a 2x1 column: two apps fit beside it.
        val p = Paginator.paginatePlaced(listOf(FolderItem.Widget(1, 2, 2)) + apps(2), 2, 3).single()
        assertEquals(listOf(0 to 0, 0 to 2, 1 to 2), p.map { it.row to it.col })
    }
    @Test fun widgetThatCannotFitOpensNewPage() {
        val pages = Paginator.paginatePlaced(apps(3) + FolderItem.Widget(1, 2, 2), 2, 2)
        assertEquals(listOf(3, 1), pages.map { it.size })
    }
    @Test fun scrollGrowsRows() {
        val (placed, rows) = Paginator.scrollPlaced(apps(7), 3)
        assertEquals(7, placed.size); assertEquals(3, rows)
    }
    @Test fun scrollSpansClampToColumns() {
        val (placed, _) = Paginator.scrollPlaced(listOf(FolderItem.Widget(1, 1, 9)), 3)
        assertEquals(3, placed.single().colSpan)
    }
    @Test fun areaStopsAtFirstMisfit() {
        val a = Area("a", "A", apps(1) + FolderItem.Widget(1, 2, 2) + apps(1), AreaConfig(2, 2))
        assertEquals(1, AreaLayout.view(a).visible.size)
    }
}

class SelectionTest {
    private val apps = listOf(AppInfo("com.a.chess", "Chess"), AppInfo("com.b.mail", "Mail"))
    @Test fun toggleAndClear() {
        var s = Selection().toggle("x"); assertTrue("x" in s)
        s = s.toggle("x"); assertTrue(s.picked.isEmpty())
        assertTrue(Selection().addAll(listOf("a", "b")).clear().picked.isEmpty())
    }
    @Test fun filterByLabelOrPackage() {
        assertEquals(1, Selection.filter(apps, "CHE").size)
        assertEquals(1, Selection.filter(apps, "com.b").size)
        assertEquals(2, Selection.filter(apps, "  ").size)
    }
    @Test fun legacyShortcutRoundTrips() {
        val f = Folder("f", "F", false, listOf(FolderItem.Shortcut("p", "s", "Call Mom", "intent:#Intent;end"), FolderItem.Shortcut("p", "t")))
        assertEquals(listOf(f), LayoutBackup.fromJson(LayoutBackup.toJson(listOf(f))))
    }
}
