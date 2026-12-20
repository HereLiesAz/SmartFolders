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
        Folder(name.lowercase(), name, autoName = false, items = pkgs.map { FolderItem.App(it) } + extra)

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

class UnnamedFolderSyncTest {
    private fun f(id: String, name: String, vararg pkgs: String) = Folder(id, name, autoName = name == "Folder", items = pkgs.map { FolderItem.App(it) }, launcherId = "lawnchair:$id")
    private fun pkgs(f: Folder) = f.items.filterIsInstance<FolderItem.App>().map { it.packageName }

    @Test fun unnamedLauncherFoldersStaySeparate() {
        val m = LauncherImport.merge(listOf(f("1", "Folder", "a", "b"), f("2", "Folder", "c"), f("3", "Folder", "d", "e")), emptyList())
        assertEquals(3, m.folders.size); assertEquals(3, m.newFolders)
        assertEquals(listOf(listOf("a", "b"), listOf("c"), listOf("d", "e")), m.folders.map(::pkgs))
    }

    @Test fun unnamedFoldersAreNotPouredIntoAnExistingFolderCalledFolder() {
        val mine = f("mine", "Folder", "z")
        val m = LauncherImport.merge(listOf(f("1", "Folder", "a")), listOf(mine))
        assertEquals(listOf("z"), pkgs(m.folders.first { it.id == "mine" }))
        assertEquals(2, m.folders.size)
    }

    @Test fun syncingUnnamedFoldersAgainAddsNothing() {
        val launcher = listOf(f("1", "Folder", "a", "b"), f("2", "Folder", "c"))
        val once = LauncherImport.merge(launcher, emptyList())
        val twice = LauncherImport.merge(launcher.map { it.copy(id = it.id + "x") }, once.folders) // fresh ids, same launcherIds
        assertEquals(0, twice.newFolders + twice.newApps); assertEquals(once.folders, twice.folders)
    }

    @Test fun uniquelyNamedFolderStillMergesByName() {
        val m = LauncherImport.merge(listOf(f("1", "Games", "a", "b").copy(autoName = false)), listOf(f("mine", "Games", "a").copy(launcherId = null, autoName = false)))
        assertEquals(listOf("a", "b"), pkgs(m.folders.single()))
        assertEquals("lawnchair:1", m.folders.single().launcherId)
    }

    @Test fun twoLauncherFoldersWithTheSameNameAreNotMergedByName() {
        val a = f("1", "Work", "a").copy(autoName = false); val b = f("2", "Work", "b").copy(autoName = false)
        assertEquals(2, LauncherImport.merge(listOf(a, b), emptyList()).folders.size)
    }

    @Test fun launcherIdSurvivesBackup() {
        val x = f("9", "Games", "a")
        assertEquals("lawnchair:9", LayoutBackup.fromJson(LayoutBackup.toJson(listOf(x))).single().launcherId)
        assertNull(LayoutBackup.fromJson(LayoutBackup.toJson(listOf(Folder("p", "P")))).single().launcherId)
    }
}
