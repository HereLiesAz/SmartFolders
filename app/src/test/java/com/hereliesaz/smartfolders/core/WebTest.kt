package com.hereliesaz.smartfolders.core

import com.hereliesaz.smartfolders.core.web.*
import org.junit.Assert.*
import org.junit.Test

class WebTest {
    private val long = "word ".repeat(60)
    private val page = """<html><head><link rel="manifest" href="/m.json"></head><body>
      <header>Site header text here for you</header>
      <div id="cookie-banner">$long</div>
      <main id="content"><h1>Headlines</h1><p>$long</p><ul><li>a</li><li>b</li><li>c</li></ul></main>
      <aside aria-label="Related" style="display: none">$long</aside>
      <table id="scores"><tr><td>1</td></tr><tr><td>2</td></tr></table>
      <form id="search"><input name="q"></form>
      <script>var x=1</script></body></html>"""

    @Test fun suggestsLandmarksTablesFormsSkipsNoiseAndHidden() {
        val s = ElementSuggester.suggest(page)
        val sel = s.map { it.selector }
        assertTrue(s.any { it.kind == ElementKind.LANDMARK && it.label == "Headlines" })
        assertTrue(s.any { it.kind == ElementKind.TABLE })
        assertTrue(s.any { it.kind == ElementKind.FORM })
        assertTrue(sel.none { it.contains("cookie") })
        assertTrue(s.none { it.label == "Related" })
        assertEquals(sel.size, sel.toSet().size)
    }
    @Test fun dropsDescendantsOfBetterSuggestion() {
        assertTrue(ElementSuggester.suggest(page).none { it.kind == ElementKind.LIST })
    }
    @Test fun limitHonoured() = assertTrue(ElementSuggester.suggest(page, limit = 1).size == 1)
    @Test fun selectorsResolveToOneElement() {
        val doc = org.jsoup.Jsoup.parse(page)
        ElementSuggester.suggest(page).forEach { assertEquals(it.selector, 1, doc.select(it.selector).size) }
    }

    @Test fun pwaManifestUrlAndParse() {
        assertEquals("https://x.com/m.json", Pwa.manifestUrl(page, "https://x.com/a/b"))
        val m = Pwa.parse("""{"name":"App","start_url":"/home","display":"standalone","theme_color":"#000"}""", "https://x.com/m.json")
        assertEquals(PwaManifest("App", "App", "https://x.com/home", "standalone", "#000"), m)
        assertNull(Pwa.manifestUrl("<html></html>", "https://x.com"))
    }

    @Test fun userChoiceDrivesSelectors() {
        val s = ElementSuggester.suggest(page)
        val w = WebWidgets.fromSelection("w1", "https://x.com", "X", listOf(s[0], s[0]))
        assertEquals(listOf(s[0].selector), w.selectors)
        assertTrue(WebWidgets.fullSite("w2", "https://x.com", "X").selectors.isEmpty())
    }
    @Test fun rejectsNonHttp() { assertThrows(IllegalArgumentException::class.java) { WebWidgets.fullSite("w", "javascript:alert(1)", "x") } }
    @Test fun scriptEscapesSelectorsAndNoopsWhenFull() {
        assertEquals("", WebWidgets.isolationScript(emptyList()))
        val js = WebWidgets.isolationScript(listOf("a[href=\"x\"]"))
        assertTrue(js.contains("\"a[href=\\\"x\\\"]\""))
    }

    @Test fun webItemRoundTripsAndSpansCells() {
        val w = FolderItem.Web("w1", "https://x.com", "X", listOf("#a", "main"), 2, 3)
        val f = Folder("f", "F", false, listOf(w))
        assertEquals(listOf(f), LayoutBackup.fromJson(LayoutBackup.toJson(listOf(f))))
        assertEquals(6, Paginator.cellsOf(w, 4, 4))
        assertEquals(1, AreaLayout.view(Area("a", "A", listOf(w), AreaConfig(2, 3))).visible.size)
    }
}

class SnapshotPolicyTest {
    @Test fun staleWhenNeverRenderedOrOld() {
        val p = SnapshotPolicy(intervalMinutes = 30, slackMinutes = 0)
        assertTrue(p.isStale(null, 0))
        assertFalse(p.isStale(0, 29 * 60_000L))
        assertTrue(p.isStale(0, 30 * 60_000L))
    }
    @Test fun intervalClampedToFloor() = assertEquals(15L, SnapshotPolicy(intervalMinutes = 1).effectiveIntervalMinutes)
    @Test fun floorBelow15Rejected() { assertThrows(IllegalArgumentException::class.java) { SnapshotPolicy(minIntervalMinutes = 5) } }
}
