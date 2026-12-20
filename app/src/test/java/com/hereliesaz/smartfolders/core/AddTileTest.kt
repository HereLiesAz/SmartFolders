package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class AddTileTest {
    private fun apps(n: Int) = (1..n).map { FolderItem.App("p$it") }

    @Test fun tileSitsAfterTheLastItem() {
        val pages = Paginator.paginate(apps(3) + FolderItem.AddTile, 2, 2)
        assertEquals(1, pages.size); assertEquals(FolderItem.AddTile, pages.single().last())
    }
    @Test fun tileMovesToANewPageWhenTheLastIsFull() {
        val pages = Paginator.paginate(apps(4) + FolderItem.AddTile, 2, 2)
        assertEquals(listOf(4, 1), pages.map { it.size }); assertEquals(FolderItem.AddTile, pages.last().single())
    }
    @Test fun emptyFolderStillShowsTheTile() = assertEquals(listOf(listOf<FolderItem>(FolderItem.AddTile)), Paginator.paginate(listOf(FolderItem.AddTile), 3, 3))
    @Test fun fullAreaClipsTheTileInsteadOfEvictingItems() {
        val area = Area("a", "A", apps(4) + FolderItem.AddTile, AreaConfig(rows = 2, columns = 2))
        val v = AreaLayout.view(area)
        assertEquals(apps(4), v.visible); assertEquals(1, v.hidden)
    }
    @Test fun tileIsNeverSaved() {
        val f = Folder("f", "F", items = listOf(FolderItem.AddTile))
        assertThrows(IllegalStateException::class.java) { LayoutBackup.toJson(listOf(f)) }
    }
    @Test fun tileIsNotOnTheHomeWidget() = assertFalse(HomeItems.supported(FolderItem.AddTile))
}
