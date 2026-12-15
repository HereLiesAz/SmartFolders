package com.hereliesaz.smartfolders.data

import com.hereliesaz.smartfolders.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LayoutStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val snap = LayoutBackup.Snapshot(listOf(Folder("f", "F", false, listOf(FolderItem.App("p")))), listOf(Area("a", "A")))

    @Test fun emptyWhenNothingSaved() = assertEquals(LayoutBackup.Snapshot(emptyList()), LayoutStore(tmp.newFolder()).load())
    @Test fun saveLoadRoundTrips() { val s = LayoutStore(tmp.newFolder()); s.save(snap); assertEquals(snap, s.load()) }
    @Test fun backupsPrunedNewestFirst() {
        val s = LayoutStore(tmp.newFolder(), keep = 2)
        (1L..4L).forEach { s.backup(snap, it) }
        assertEquals(listOf("layout-4.json", "layout-3.json"), s.backups().map { it.name })
    }
    @Test fun restoreReplacesLive() {
        val s = LayoutStore(tmp.newFolder()); val f = s.backup(snap, 1)
        s.save(LayoutBackup.Snapshot(emptyList())); assertEquals(snap, s.restore(f)); assertEquals(snap, s.load())
    }
    @Test fun noTempLeftBehind() { val d = tmp.newFolder(); LayoutStore(d).save(snap); assertFalse(d.listFiles()!!.any { it.name.endsWith(".tmp") }) }
}
