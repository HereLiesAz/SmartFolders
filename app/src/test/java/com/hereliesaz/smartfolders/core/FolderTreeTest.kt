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
