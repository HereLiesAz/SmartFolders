package com.hereliesaz.smartfolders.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AddSlotTest {
    private fun apps(n: Int) = List(n) { FolderItem.App("p$it") }

    @Test fun slotTrailsTheItems() {
        val p = Paginator.paginatePlaced(AddSlot.withSlot(apps(3)), 2, 2).single()
        assertTrue(AddSlot.isAdd(p.last().item))
        assertEquals(1 to 1, p.last().row to p.last().col)
    }

    @Test fun fullPageSpillsSlotToNextPage() {
        val pages = Paginator.paginatePlaced(AddSlot.withSlot(apps(4)), 2, 2)
        assertEquals(2, pages.size)
        assertTrue(AddSlot.isAdd(pages[1].single().item))
    }

    @Test fun slotNeverCollidesWithRealItems() {
        assertFalse(apps(5).any(AddSlot::isAdd))
        assertFalse(AddSlot.isAdd(FolderItem.Shortcut("", "other")))
    }

    @Test fun areaHasRoomOnlyWhileTheSlotFits() {
        val cfg = AreaConfig(rows = 1, columns = 2)
        assertTrue(AreaLayout.hasRoom(Area("a", "A", apps(1), cfg)))
        assertFalse(AreaLayout.hasRoom(Area("a", "A", apps(2), cfg)))
        assertTrue(AreaLayout.hasRoom(Area("a", "A", apps(9), cfg.copy(scrollable = true))))
    }
}
