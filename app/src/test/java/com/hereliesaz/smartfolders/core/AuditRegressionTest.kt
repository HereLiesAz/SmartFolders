package com.hereliesaz.smartfolders.core

import com.hereliesaz.smartfolders.core.web.*
import org.junit.Assert.*
import org.junit.Test

/** Regressions for the findings of the two-agent audit of core/. */
class AuditRegressionTest {
    private fun chain(n: Int): List<Folder> {
        var inner = Folder("d$n", "d$n")
        for (i in n - 1 downTo 1) inner = Folder("d$i", "d$i", true, listOf(FolderItem.Sub(inner)))
        return listOf(inner)
    }

    // ---- Nesting: the limit applies at the parent's real depth
    @Test fun depthOfIsFromTheRoot() {
        val roots = chain(3)
        assertEquals(1, Nesting.depthOf(roots, "d1")); assertEquals(3, Nesting.depthOf(roots, "d3")); assertNull(Nesting.depthOf(roots, "zz"))
    }
    @Test fun addingBelowTheDeepestAllowedFolderIsRejected() {
        val roots = chain(Nesting.MAX_DEPTH)
        assertThrows(IllegalArgumentException::class.java) { Nesting.addTo(roots, "d${Nesting.MAX_DEPTH}", Folder("new", "n")) }
    }
    @Test fun addingBelowAShallowerFolderWorks() {
        val out = Nesting.addTo(chain(Nesting.MAX_DEPTH), "d${Nesting.MAX_DEPTH - 1}", Folder("new", "n"))
        assertEquals(Nesting.MAX_DEPTH, Nesting.depthOf(out, "new"))
    }
    @Test fun addToUnknownParentFails() { assertThrows(IllegalArgumentException::class.java) { Nesting.addTo(chain(2), "nope", Folder("n", "n")) } }
    @Test fun hostedWidgetsAndFolderIdsIncludeDescendants() {
        val f = Folder("a", "A", true, listOf(FolderItem.Widget(7), FolderItem.Sub(Folder("b", "B", true, listOf(FolderItem.Widget(9))))))
        assertEquals(listOf(7, 9), Nesting.hostedWidgetIds(f)); assertEquals(listOf("a", "b"), Nesting.folderIds(f))
    }

    // ---- Snapshot policy: jitter slack
    @Test fun runningASliverEarlyStillRefreshes() {
        val p = SnapshotPolicy(); val now = 10L * 3_600_000
        assertTrue(p.isStale(now - 59 * 60_000, now))
        assertFalse(p.isStale(now - 30 * 60_000, now))
        assertTrue(p.isStale(null, now))
    }

    // ---- Hosts and URLs
    @Test fun localHostsRefusedLanAllowed() {
        listOf("https://localhost/x", "https://127.0.0.1/", "https://[::1]/", "https://169.254.169.254/latest", "https://0.0.0.0/").forEach { assertFalse(it, WebWidgets.isAllowedUrl(it)) }
        listOf("https://example.com/", "https://192.168.1.5/dash").forEach { assertTrue(it, WebWidgets.isAllowedUrl(it)) }
    }
    @Test fun plainHttpRefusedBecauseAndroidBlocksCleartext() = assertFalse(WebWidgets.isAllowedUrl("http://example.com/"))
    @Test fun nonWebSchemesRefused() {
        listOf("file:///etc/passwd", "javascript:alert(1)", "content://x/y", "intent://x#Intent;end", "ftp://x/").forEach { assertFalse(it, WebWidgets.isAllowedUrl(it)) }
    }
    @Test fun pwaStartUrlWithBadSchemeFallsBackToOrigin() {
        val m = Pwa.parse("""{"name":"A","start_url":"javascript:alert(1)"}""", "https://example.com/app/manifest.json")
        assertEquals("https://example.com/", m.startUrl)
        assertEquals("https://example.com/app/home", Pwa.parse("""{"name":"A","start_url":"home"}""", "https://example.com/app/manifest.json").startUrl)
    }
    @Test fun pwaMalformedManifestUrlDoesNotThrow() = assertNotNull(Pwa.parse("""{"name":"A"}""", "not a url"))
    @Test fun restoredWebItemWithBadUrlIsDroppedNotFatal() {
        val web = FolderItem.Web("w", "https://example.com/", "T", emptyList())
        val json = LayoutBackup.toJson(listOf(Folder("f", "F", false, listOf(web, FolderItem.App("p")))))
            .replace("https://example.com/", "file:///etc/passwd")
        val back = LayoutBackup.fromJson(json)
        assertEquals(listOf(FolderItem.App("p")), back.single().items)
    }

    // ---- Root staging names never collide
    @Test fun sameBasenameFromDifferentDirsStagesSeparately() {
        val c = RootCommands.install("com.a.b", listOf("/x/one/base.apk", "/x/two/base.apk"))
        assertTrue(c.contains("0-base.apk")); assertTrue(c.contains("1-base.apk"))
    }

    // ---- Launcher import
    @Test fun titleContainingColumnNamesStillParses() {
        val out = "Row: 0 _id=5, title=A, itemType=9, B, itemType=2, container=-100, intent=NULL\n"
        val r = LauncherImport.parse(out).single()
        assertEquals("A, itemType=9, B", r.title); assertEquals(2, r.itemType); assertEquals(-100L, r.container)
    }
    @Test fun unreadableRowsAreCounted() {
        val p = LauncherImport.parseCounted("Row: 0 _id=1, title=A, itemType=2, container=-100, intent=NULL\nRow: 1 garbage\nNo result found.\n")
        assertEquals(1, p.rows.size); assertEquals(1, p.skipped)
    }

    // ---- Docs that must not drift from behaviour
    @Test fun parseVersionKeepsAllNumericParts() = assertEquals(listOf(1, 2, 3, 4), UpdateCheck.parseVersion("1.2.3.4-beta"))
}
