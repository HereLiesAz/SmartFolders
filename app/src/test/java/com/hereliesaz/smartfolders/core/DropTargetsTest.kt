package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class DropTargetsTest {
    private val a = FolderItem.App("a"); private val b = FolderItem.App("b")
    private val sub = FolderItem.Sub(Folder("kid", "Kid"))
    private val items = listOf(a, b, sub)
    private val cells = mapOf(a.id to Bounds(0f, 100f, 50f, 150f), b.id to Bounds(50f, 100f, 100f, 150f), sub.id to Bounds(100f, 100f, 150f, 150f))
    private val here = Place.InFolder("here")

    @Test fun removeBarAndChipsBeatCellsUnderThem() {
        val remove = Bounds(0f, 0f, 200f, 120f)
        assertEquals(DropTarget.Remove, DropTargets.resolve(10f, 110f, remove, emptyMap(), cells, items))
        val chip = Place.InArea("r")
        assertEquals(DropTarget.Destination(chip), DropTargets.resolve(10f, 110f, null, mapOf(chip to Bounds(0f, 90f, 40f, 130f)), cells, items))
    }
    @Test fun cellHitResolvesToItsItemAndMissesAreMisses() {
        assertEquals(DropTarget.Cell(b), DropTargets.resolve(60f, 120f, null, emptyMap(), cells, items))
        assertEquals(DropTarget.Miss, DropTargets.resolve(500f, 500f, null, emptyMap(), cells, items))
    }
    @Test fun boundsAreHalfOpen() {
        assertEquals(DropTarget.Cell(b), DropTargets.resolve(50f, 100f, null, emptyMap(), cells, items))
        assertEquals(DropTarget.Cell(a), DropTargets.resolve(49.9f, 149.9f, null, emptyMap(), cells, items))
    }
    @Test fun droppingOnAFolderMovesIntoItButOnAnAppReorders() {
        assertEquals(DropTargets.Action.MoveInto(Place.InFolder("kid")), DropTargets.onCell(a, sub, items, here))
        assertEquals(DropTargets.Action.ReorderTo(1), DropTargets.onCell(a, b, items, here))
        assertEquals(DropTargets.Action.None, DropTargets.onCell(a, a, items, here))
    }
    @Test fun aWebsiteDroppedOnAFolderReordersInsteadOfEnteringIt() {
        val web = FolderItem.Web("w", "https://a.b", "t")
        assertEquals(DropTargets.Action.ReorderTo(2), DropTargets.onCell(web, sub, items + web, here))
    }
}
