package com.hereliesaz.smartfolders.data

import com.hereliesaz.smartfolders.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Regressions for the findings of the two-agent audit of core/ and data/. */
class AuditRegressionTest {
    @get:Rule val tmp = TemporaryFolder()
    private val snap = LayoutBackup.Snapshot(listOf(Folder("f", "F", false, listOf(FolderItem.App("p")))), listOf(Area("a", "A")))

    // ---- RootShell: the timeout must fire even when the process never closes stdout
    @Test fun runProcessTimesOutWhenProcessHangs() {
        val t0 = System.nanoTime()
        val r = RootShell.runProcess(listOf("sh", "-c", "sleep 30"), 1)
        assertEquals(-1, r.exitCode); assertEquals("timeout", r.output)
        assertTrue("took ${(System.nanoTime() - t0) / 1_000_000} ms", (System.nanoTime() - t0) < 10_000_000_000L)
    }
    @Test fun runProcessCapturesOutputAndExitCode() {
        val r = RootShell.runProcess(listOf("sh", "-c", "echo hi; echo there; exit 3"), 10)
        assertEquals(3, r.exitCode); assertEquals("hi\nthere", r.output)
    }
    @Test fun runProcessReportsMissingBinary() = assertEquals(-1, RootShell.runProcess(listOf("definitely-not-a-binary-sf"), 5).exitCode)

    // ---- AtomicFile
    @Test fun atomicWriteReplacesAndLeavesNoTemp() {
        val d = tmp.newFolder(); val f = File(d, "x.json")
        AtomicFile.write(f, "one"); AtomicFile.write(f, "two")
        assertEquals("two", f.readText()); assertEquals(listOf("x.json"), d.list()!!.toList())
    }

    // ---- LayoutStore: a bad file must not brick the app
    @Test fun corruptLayoutFallsBackToNewestBackupAndIsKept() {
        val d = tmp.newFolder(); val s = LayoutStore(d)
        s.backup(snap, 5); File(d, "layout.json").writeText("{not json")
        assertEquals(snap, s.load())
        assertTrue(d.list()!!.any { it.startsWith("layout.corrupt-") })
        assertFalse(File(d, "layout.json").exists())
    }
    @Test fun corruptLayoutWithoutBackupLoadsEmpty() {
        val d = tmp.newFolder(); File(d, "layout.json").writeText("garbage")
        assertEquals(LayoutBackup.Snapshot(emptyList()), LayoutStore(d).load())
    }
    @Test fun newerVersionLayoutIsQuarantinedNotDeleted() {
        val d = tmp.newFolder(); File(d, "layout.json").writeText("""{"version":99,"folders":[]}""")
        LayoutStore(d).load()
        assertEquals(1, d.list()!!.count { it.startsWith("layout.corrupt-") })
    }
    @Test fun restoreBacksUpTheLayoutItReplaces() {
        val d = tmp.newFolder(); val s = LayoutStore(d)
        val older = s.backup(LayoutBackup.Snapshot(emptyList()), 1)
        s.save(snap)
        s.restore(older)
        assertEquals(LayoutBackup.Snapshot(emptyList()), s.load())
        assertTrue("pre-restore backup holding the replaced layout", s.backups().any { LayoutBackup.snapshot(it.readText()) == snap })
    }

    // ---- ApkBackup
    @Test fun failedCopyKeepsThePreviousBackup() {
        val good = tmp.newFile("base.apk").apply { writeText("OLD") }
        val b = ApkBackup(tmp.newFolder("bk"))
        val e = b.store("p", "P", "1", 1, listOf(good))
        val ghost = File(tmp.root, "gone.apk")
        assertThrows(IllegalArgumentException::class.java) { b.store("p", "P", "2", 2, listOf(good, ghost)) }
        assertEquals("OLD", b.file(e, "base.apk").readText()); assertEquals(listOf("1"), b.entries().map { it.versionName })
    }
    @Test fun corruptManifestIsMovedAsideNotFatal() {
        val root = tmp.newFolder("bk"); File(root, "manifest.json").writeText("{{{")
        val b = ApkBackup(root)
        assertTrue(b.entries().isEmpty())
        assertTrue(root.list()!!.any { it.startsWith("manifest.corrupt-") })
        b.store("p", "P", "1", 1, listOf(tmp.newFile("a.apk")))
        assertEquals(1, b.entries().size)
    }
    @Test fun noStagingLeftBehind() {
        val root = tmp.newFolder("bk"); val b = ApkBackup(root)
        b.store("p", "P", "1", 1, listOf(tmp.newFile("a.apk")))
        assertTrue(root.list()!!.none { it.startsWith(".tmp-") || it.startsWith(".old-") })
    }
}
