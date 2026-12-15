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
}
