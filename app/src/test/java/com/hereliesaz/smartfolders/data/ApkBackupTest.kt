package com.hereliesaz.smartfolders.data

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkBackupTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun storesCopiesAndManifest() {
        val src = tmp.newFolder("src"); val base = java.io.File(src, "base.apk").apply { writeText("B") }; val split = java.io.File(src, "split_a.apk").apply { writeText("S") }
        val b = ApkBackup(tmp.newFolder("bk"))
        val e = b.store("p.q", "PQ", "1.2", 7, listOf(base, split))
        assertEquals(listOf(e), b.entries())
        assertEquals("S", b.file(e, "split_a.apk").readText())
    }
    @Test fun restoringSamePackageReplaces() {
        val f = tmp.newFile("base.apk"); val b = ApkBackup(tmp.newFolder("bk"))
        b.store("p", "P", "1", 1, listOf(f)); b.store("p", "P", "2", 2, listOf(f))
        assertEquals(listOf("2"), b.entries().map { it.versionName })
    }
    @Test fun removeDeletesFilesAndEntry() {
        val f = tmp.newFile("base.apk"); val b = ApkBackup(tmp.newFolder("bk"))
        val e = b.store("p", "P", "1", 1, listOf(f)); b.remove("p")
        assertTrue(b.entries().isEmpty()); assertFalse(b.file(e, "base.apk").exists())
    }
    @Test fun missingSourceRejected() { assertThrows(IllegalArgumentException::class.java) { ApkBackup(tmp.newFolder()).store("p", "P", "1", 1, listOf(java.io.File("nope.apk"))) } }
}
