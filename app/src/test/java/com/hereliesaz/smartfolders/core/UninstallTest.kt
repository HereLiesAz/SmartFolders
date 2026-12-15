package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class UninstallTest {
    @Test fun queueSkipsSelfSystemDuplicates() {
        val q = UninstallQueue.of(listOf("a", "me", "sys", "a", "b"), "me") { it == "sys" }
        assertEquals(listOf("a", "b"), q.pending)
    }
    @Test fun advanceTracksRemovedAndKept() {
        var q = UninstallQueue(listOf("a", "b", "c"))
        q = q.advance(true).advance(false).advance(true)
        assertTrue(q.done); assertEquals(listOf("a", "c"), q.removed); assertEquals(listOf("b"), q.kept); assertNull(q.current)
        assertEquals(q, q.advance(true))
    }
    @Test fun manifestRoundTrips() {
        val e = listOf(ApkEntry("p", "P", "1.0", 1L shl 33, listOf("base.apk", "split_x.apk")))
        assertEquals(e, ApkManifest.fromJson(ApkManifest.toJson(e)))
    }
}
