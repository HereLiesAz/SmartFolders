package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class SmartspaceCardsTest {
    private fun f(id: String, vararg pkgs: String, extra: List<FolderItem> = emptyList()) =
        Folder(id, id.uppercase(), items = pkgs.map { FolderItem.App(it) } + extra)

    @Test fun emptyAndUninstalledFoldersGetNoCard() {
        val cards = SmartspaceCards.of(listOf(f("a"), f("b", "gone"), f("c", "x")), { it == "x" })
        assertEquals(listOf("c"), cards.map { it.folderId })
    }

    @Test fun cardListsInstalledAppsOnceIncludingNestedFolders() {
        val inner = f("in", "y", "x")
        val outer = f("out", "x", extra = listOf(FolderItem.Sub(inner)))
        val c = SmartspaceCards.of(listOf(outer)) { true }.single()
        assertEquals(listOf("x", "y"), c.apps); assertEquals(2, c.count); assertEquals("OUT", c.title)
    }

    @Test fun cardsAreCappedInLayoutOrder() {
        val folders = (1..12).map { f("f$it", "p$it") }
        val cards = SmartspaceCards.of(folders) { true }
        assertEquals(SmartspaceCards.MAX_CARDS, cards.size); assertEquals("f1", cards.first().folderId)
    }
}
