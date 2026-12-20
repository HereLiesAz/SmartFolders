package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupSyncTest {
    private fun zip(vararg e: Pair<String, String>): ByteArray {
        val b = ByteArrayOutputStream()
        ZipOutputStream(b).use { z -> e.forEach { (n, c) -> z.putNextEntry(ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry() } }
        return b.toByteArray()
    }

    @Test fun extractsNamedEntryAmongOthers() {
        val out = ByteArrayOutputStream()
        assertTrue(ZipEntries.extract(ByteArrayInputStream(zip("info.pb" to "x", "launcher.db" to "DB", "wallpaper.png" to "p")), "launcher.db", out))
        assertEquals("DB", out.toString())
    }

    @Test fun missingEntryIsFalseNotThrow() {
        assertFalse(ZipEntries.extract(ByteArrayInputStream(zip("info.pb" to "x")), "launcher.db", ByteArrayOutputStream()))
    }

    private fun f(name: String, vararg pkgs: String, extra: List<FolderItem> = emptyList()) =
        Folder(name.lowercase(), name, items = pkgs.map { FolderItem.App(it) } + extra)

    @Test fun mergeAddsOnlyMissingAppsToSameNamedFolder() {
        val web = FolderItem.Web("w", "https://a.b", "t")
        val m = LauncherImport.merge(listOf(f("Games", "a", "b", "c")), listOf(f("Games", "a", extra = listOf(web))))
        assertEquals(2, m.newApps); assertEquals(0, m.newFolders)
        assertEquals(listOf<FolderItem>(FolderItem.App("a"), web, FolderItem.App("b"), FolderItem.App("c")), m.folders.single().items)
    }

    @Test fun mergeCreatesUnmatchedFolderAndIsIdempotent() {
        val once = LauncherImport.merge(listOf(f("Work", "x")), emptyList())
        assertEquals(1, once.newFolders)
        val twice = LauncherImport.merge(listOf(f("Work", "x")), once.folders)
        assertEquals(0, twice.newFolders + twice.newApps)
        assertEquals(once.folders, twice.folders)
    }

    @Test fun mergeNeverRemovesWhatTheLauncherDropped() {
        val m = LauncherImport.merge(listOf(f("Games", "a")), listOf(f("Games", "a", "b")))
        assertEquals(listOf("a", "b"), m.folders.single().items.filterIsInstance<FolderItem.App>().map { it.packageName })
    }
}
