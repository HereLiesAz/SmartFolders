package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class FolderTreeTest {
    private val leaf = Folder("leaf", "Leaf")
    private val mid = Folder("mid", "Mid", false, listOf(FolderItem.Sub(leaf)))
    private val root = listOf(Folder("root", "Root", false, listOf(FolderItem.Sub(mid), FolderItem.App("a"))))

    @Test fun findsDeep() { assertEquals("Leaf", FolderTree.find(root, "leaf")?.name); assertNull(FolderTree.find(root, "zzz")) }
    @Test fun updatesDeepLeavingRest() {
        val r = FolderTree.update(root, "leaf") { it.copy(name = "New") }
        assertEquals("New", FolderTree.find(r, "leaf")?.name); assertEquals("Mid", FolderTree.find(r, "mid")?.name)
    }
    @Test fun removesNested() { assertNull(FolderTree.find(FolderTree.remove(root, "mid"), "leaf")); assertNotNull(FolderTree.find(FolderTree.remove(root, "mid"), "root")) }
    @Test fun addApps_dedupesAndAutoNames() {
        val info = mapOf("g1" to AppInfo("g1", "G1", AppCategory.GAME), "g2" to AppInfo("g2", "G2", AppCategory.GAME))
        val f = FolderTree.addApps(Folder("f", "Folder", true, listOf(FolderItem.App("g1"))), listOf("g1", "g2", "g2")) { info[it] }
        assertEquals(2, f.items.size); assertEquals("Games", f.name)
        val manual = FolderTree.addApps(Folder("f", "Mine", false), listOf("g1")) { info[it] }
        assertEquals("Mine", manual.name)
    }
}

class ItemEditTest {
    private val root = listOf(Folder("r", "R", false, listOf(FolderItem.App("a"), FolderItem.Sub(Folder("k", "K")))))
    @Test fun removeItemById() { assertEquals(1, FolderTree.find(FolderTree.removeItem(root, "r", "app:a"), "r")!!.items.size) }
    @Test fun addItemIsIdempotentAndNested() {
        val w = FolderItem.Widget(5)
        val once = FolderTree.addItem(root, "k", w)
        assertEquals(1, FolderTree.find(once, "k")!!.items.size)
        assertEquals(1, FolderTree.find(FolderTree.addItem(once, "k", w), "k")!!.items.size)
    }
    @Test fun spansFromDp() {
        assertEquals(1, Spans.cells(40)); assertEquals(2, Spans.cells(110)); assertEquals(4, Spans.cells(250))
        assertEquals(2 to 3, Spans.forWidget(250, 110, 2, 3))
    }
}
