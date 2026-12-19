package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class RecentsTest {
    private fun snap(f: List<Folder> = emptyList(), a: List<Area> = emptyList()) = LayoutBackup.Snapshot(f, a)

    @Test fun newestChangeFirstAcrossFoldersAndAreas() {
        val s = snap(listOf(Folder("f1", "F1", updatedAt = 10), Folder("f2", "F2", updatedAt = 30)), listOf(Area("a1", "A1", updatedAt = 20)))
        assertEquals(listOf("f2", "a1", "f1"), Recents.order(s).map { it.id })
    }
    @Test fun unstampedLayoutsKeepLaterCreatedFirst() {
        val s = snap(listOf(Folder("f1", "F1"), Folder("f2", "F2")), listOf(Area("a1", "A1")))
        assertEquals(listOf("a1", "f2", "f1"), Recents.order(s).map { it.id })
    }
    @Test fun entriesCarryNameKindAndCount() {
        val e = Recents.order(snap(listOf(Folder("f", "F", items = listOf(FolderItem.App("p")))), listOf(Area("a", "A")))).associateBy { it.id }
        assertTrue(e.getValue("f") is Recents.FolderEntry); assertEquals(1, e.getValue("f").itemCount)
        assertTrue(e.getValue("a") is Recents.AreaEntry); assertEquals("A", e.getValue("a").name)
    }

    @Test fun stampMarksOnlyNewOrChanged() {
        val prev = snap(listOf(Folder("f1", "F1", updatedAt = 5), Folder("f2", "F2", updatedAt = 6)), listOf(Area("a", "A", updatedAt = 7)))
        val next = snap(
            listOf(Folder("f1", "F1", updatedAt = 5), Folder("f2", "Renamed", updatedAt = 6), Folder("f3", "New")),
            listOf(Area("a", "A", updatedAt = 7)),
        )
        val out = Recents.stamp(prev, next, 99)
        assertEquals(5L, out.folders[0].updatedAt); assertEquals(99L, out.folders[1].updatedAt); assertEquals(99L, out.folders[2].updatedAt)
        assertEquals(7L, out.areas[0].updatedAt)
    }
    @Test fun editingAnAreaMakesItTheLatest() {
        val prev = snap(listOf(Folder("f", "F", updatedAt = 50)), listOf(Area("a", "A", updatedAt = 10)))
        val next = prev.copy(areas = listOf(Area("a", "A", items = listOf(FolderItem.App("p")), updatedAt = 10)))
        assertEquals("a", Recents.order(Recents.stamp(prev, next, 100)).first().id)
    }
    @Test fun timestampSurvivesBackupAndOldBackupsLoadAsZero() {
        val s = snap(listOf(Folder("f", "F", updatedAt = 123)), listOf(Area("a", "A", updatedAt = 456)))
        assertEquals(s, LayoutBackup.snapshot(LayoutBackup.toJson(s)))
        val legacy = LayoutBackup.toJson(s).replace(Regex(",\"ts\":\\d+"), "")
        assertEquals(0L, LayoutBackup.snapshot(legacy).folders.single().updatedAt)
    }
}
