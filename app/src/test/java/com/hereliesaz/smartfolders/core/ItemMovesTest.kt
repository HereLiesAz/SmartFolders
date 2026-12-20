package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class ItemMovesTest {
    private fun app(p: String) = FolderItem.App(p)
    private fun ids(items: List<FolderItem>) = items.map { it.id }
    private fun folder(id: String, vararg items: FolderItem, smart: SmartRule? = null) = Folder(id, id, autoName = false, items = items.toList(), smart = smart)
    private fun snap(folders: List<Folder> = emptyList(), areas: List<Area> = emptyList()) = LayoutBackup.Snapshot(folders, areas)
    private fun area(id: String, vararg items: FolderItem) = Area(id, id, items.toList())

    // ---- reorder
    @Test fun reorderPutsTheItemAtTheIndex() {
        val l = listOf(app("a"), app("b"), app("c"), app("d"))
        assertEquals(listOf("app:b", "app:c", "app:a", "app:d"), ids(ItemMoves.reorder(l, "app:a", 2)))
        assertEquals(listOf("app:d", "app:a", "app:b", "app:c"), ids(ItemMoves.reorder(l, "app:d", 0)))
    }
    @Test fun reorderClampsAndIgnoresUnknown() {
        val l = listOf(app("a"), app("b"))
        assertEquals(listOf("app:b", "app:a"), ids(ItemMoves.reorder(l, "app:a", 99)))
        assertSame(l, ItemMoves.reorder(l, "app:zzz", 0))
    }

    // ---- within one container
    @Test fun sameFolderMoveIsAReorder() {
        val r = ItemMoves.move(snap(listOf(folder("f", app("a"), app("b"), app("c")))), Place.InFolder("f"), "app:c", Place.InFolder("f"), 0)
        assertTrue(r.ok); assertEquals(listOf("app:c", "app:a", "app:b"), ids(r.snapshot.folders.single().items))
    }
    @Test fun webAndWidgetsCanBeReorderedInPlace() {
        val web = FolderItem.Web("w", "https://a.b", "t")
        val r = ItemMoves.move(snap(listOf(folder("f", web, app("a")))), Place.InFolder("f"), web.id, Place.InFolder("f"), 1)
        assertEquals(listOf("app:a", web.id), ids(r.snapshot.folders.single().items))
    }

    // ---- between containers
    @Test fun appMovesBetweenFoldersAtAnIndex() {
        val r = ItemMoves.move(snap(listOf(folder("f", app("a"), app("b")), folder("g", app("x"), app("y")))), Place.InFolder("f"), "app:a", Place.InFolder("g"), 1)
        assertTrue(r.ok)
        assertEquals(listOf("app:b"), ids(r.snapshot.folders[0].items)); assertEquals(listOf("app:x", "app:a", "app:y"), ids(r.snapshot.folders[1].items))
    }
    @Test fun appMovesFromFolderToAreaAndBack() {
        val s = snap(listOf(folder("f", app("a"))), listOf(area("r")))
        val there = ItemMoves.move(s, Place.InFolder("f"), "app:a", Place.InArea("r"))
        assertEquals(listOf("app:a"), ids(there.snapshot.areas.single().items)); assertTrue(there.snapshot.folders.single().items.isEmpty())
        val back = ItemMoves.move(there.snapshot, Place.InArea("r"), "app:a", Place.InFolder("f"))
        assertEquals(listOf("app:a"), ids(back.snapshot.folders.single().items)); assertTrue(back.snapshot.areas.single().items.isEmpty())
    }
    @Test fun movingAnAppAlreadyInTheDestinationDoesNotDuplicateIt() {
        val r = ItemMoves.move(snap(listOf(folder("f", app("a")), folder("g", app("a"), app("b")))), Place.InFolder("f"), "app:a", Place.InFolder("g"))
        assertTrue(r.snapshot.folders[0].items.isEmpty()); assertEquals(listOf("app:a", "app:b"), ids(r.snapshot.folders[1].items))
    }
    @Test fun websitesAndWidgetsCannotLeaveTheirContainer() {
        val web = FolderItem.Web("w", "https://a.b", "t"); val widget = FolderItem.Widget(7)
        val s = snap(listOf(folder("f", web, widget), folder("g")))
        for (item in listOf(web, widget)) {
            val r = ItemMoves.move(s, Place.InFolder("f"), item.id, Place.InFolder("g"))
            assertFalse(r.ok); assertSame(s, r.snapshot)
        }
    }
    @Test fun missingSourceItemOrDestinationIsRejectedUntouched() {
        val s = snap(listOf(folder("f", app("a"))))
        assertFalse(ItemMoves.move(s, Place.InFolder("f"), "app:nope", Place.InFolder("f")).ok)
        assertFalse(ItemMoves.move(s, Place.InFolder("f"), "app:a", Place.InFolder("gone")).ok)
        assertFalse(ItemMoves.move(s, Place.InFolder("gone"), "app:a", Place.InFolder("f")).ok)
    }

    // ---- folders
    @Test fun folderMovesIntoAnotherFolderWithItsApps() {
        val inner = folder("in", app("a"))
        val r = ItemMoves.move(snap(listOf(folder("f", FolderItem.Sub(inner)), folder("g"))), Place.InFolder("f"), "folder:in", Place.InFolder("g"))
        assertTrue(r.ok)
        assertEquals(listOf("a"), Nesting.allPackages(r.snapshot.folders.first { it.id == "g" }))
        assertTrue(r.snapshot.folders.first { it.id == "f" }.items.isEmpty())
    }
    @Test fun folderCannotGoIntoItselfOrItsDescendant() {
        val grand = folder("grand"); val child = folder("child", FolderItem.Sub(grand)); val top = folder("top", FolderItem.Sub(child))
        val s = snap(listOf(folder("root", FolderItem.Sub(top))))
        assertFalse(ItemMoves.move(s, Place.InFolder("root"), "folder:top", Place.InFolder("top")).ok)
        assertFalse(ItemMoves.move(s, Place.InFolder("root"), "folder:top", Place.InFolder("grand")).ok)
    }
    @Test fun nestingDepthLimitIsEnforcedFromTheRealPosition() {
        // d1 > d2 > d3 sits 3 deep; another top-level folder with one child cannot go under d3 (3 + 2 > 4).
        val d3 = folder("d3"); val d2 = folder("d2", FolderItem.Sub(d3)); val d1 = folder("d1", FolderItem.Sub(d2))
        val mover = folder("mover", FolderItem.Sub(folder("kid")))
        val r = ItemMoves.move(snap(listOf(d1, folder("host", FolderItem.Sub(mover)))), Place.InFolder("host"), "folder:mover", Place.InFolder("d3"))
        assertFalse(r.ok)
    }
    @Test fun folderCanMoveToAnAreaAndOutOfOne() {
        val s = snap(listOf(folder("f", FolderItem.Sub(folder("in", app("a"))))), listOf(area("r")))
        val a = ItemMoves.move(s, Place.InFolder("f"), "folder:in", Place.InArea("r"))
        assertTrue(a.ok); assertEquals(listOf("folder:in"), ids(a.snapshot.areas.single().items))
        val b = ItemMoves.move(a.snapshot, Place.InArea("r"), "folder:in", Place.InFolder("f"))
        assertTrue(b.ok); assertEquals(listOf("folder:in"), ids(b.snapshot.folders.single().items))
    }

    // ---- smart folders
    @Test fun appMovedOutOfASmartFolderStaysOut() {
        val smart = folder("g", app("a"), smart = SmartRule(AppCategory.GAME))
        val r = ItemMoves.move(snap(listOf(smart, folder("h"))), Place.InFolder("g"), "app:a", Place.InFolder("h"))
        assertEquals(setOf("a"), r.snapshot.folders.first { it.id == "g" }.smart!!.excluded)
    }
    @Test fun reorderInsideASmartFolderExcludesNothing() {
        val smart = folder("g", app("a"), app("b"), smart = SmartRule(AppCategory.GAME))
        val r = ItemMoves.move(snap(listOf(smart)), Place.InFolder("g"), "app:a", Place.InFolder("g"), 1)
        assertTrue(r.snapshot.folders.single().smart!!.excluded.isEmpty())
    }
}
