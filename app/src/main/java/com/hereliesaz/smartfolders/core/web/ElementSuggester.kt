package com.hereliesaz.smartfolders.core.web

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

enum class ElementKind { LANDMARK, LIST, TABLE, FORM, MEDIA, CONTENT }

/** A candidate piece of a page. The user decides; nothing is included automatically. */
data class ElementSuggestion(val selector: String, val label: String, val kind: ElementKind, val score: Int, val preview: String)

/**
 * Proposes page elements worth showing alone. Heuristic, deterministic, offline:
 * landmarks, lists, tables, forms, media and substantial content blocks, minus hidden
 * elements and boilerplate (ads, cookie banners, modals). Descendants of a better-scoring
 * suggestion are dropped so the list stays short.
 */
object ElementSuggester {
    private val noise = Regex("(^|[-_ ])(ad|ads|advert|advertisement|cookie|consent|gdpr|popup|modal|newsletter|subscribe|banner|sponsor)([-_ ]|$)")
    private val landmarks = mapOf("main" to 100, "article" to 90, "nav" to 60, "header" to 40, "aside" to 40, "footer" to 20)
    private val roles = mapOf("main" to 100, "navigation" to 60, "complementary" to 40, "search" to 70, "feed" to 80)

    fun suggest(html: String, baseUrl: String = "", limit: Int = 12): List<ElementSuggestion> {
        val doc = Jsoup.parse(html, baseUrl)
        val all = doc.body().allElements.filter { it !== doc.body() && !hidden(it) && !isNoise(it) }
        val scored = all.mapNotNull { e -> classify(e)?.let { (kind, score) -> Triple(e, kind, score) } }
            .sortedWith(compareByDescending<Triple<Element, ElementKind, Int>> { it.third }.thenBy { depth(it.first) })
        val kept = mutableListOf<Triple<Element, ElementKind, Int>>()
        for (c in scored) {
            if (kept.any { k -> c.first.parents().contains(k.first) || k.first.parents().contains(c.first) }) continue
            kept += c
            if (kept.size == limit) break
        }
        return kept.map { (e, kind, score) -> ElementSuggestion(e.cssSelector(), label(e), kind, score, e.text().take(80)) }
    }

    private fun classify(e: Element): Pair<ElementKind, Int>? {
        val tag = e.normalName()
        if (tag in setOf("script", "style", "noscript", "head", "html", "body")) return null
        landmarks[tag]?.let { if (e.text().length >= 20 || e.select("img,video").isNotEmpty()) return ElementKind.LANDMARK to it }
        roles[e.attr("role")]?.let { return ElementKind.LANDMARK to it }
        return when {
            tag == "table" && e.select("tr").size >= 2 -> ElementKind.TABLE to 70
            tag == "form" && e.select("input,select,textarea").size >= 1 -> ElementKind.FORM to 65
            tag in setOf("video", "canvas") || (tag == "iframe" && e.hasAttr("src")) -> ElementKind.MEDIA to 55
            tag in setOf("ul", "ol") && e.children().count { it.normalName() == "li" } >= 3 -> ElementKind.LIST to 50
            tag in setOf("section", "div") && (e.id().isNotEmpty() || e.classNames().isNotEmpty()) && e.text().length >= 200 ->
                ElementKind.CONTENT to (30 + minOf(20, e.text().length / 200) + if (e.id().isNotEmpty()) 5 else 0)
            else -> null
        }
    }

    private fun hidden(e: Element): Boolean =
        (listOf(e) + e.parents()).any {
            it.hasAttr("hidden") || it.attr("aria-hidden") == "true" ||
                it.attr("style").replace(" ", "").lowercase().let { s -> "display:none" in s || "visibility:hidden" in s }
        }

    private fun isNoise(e: Element): Boolean =
        (listOf(e) + e.parents()).any { noise.containsMatchIn((it.id() + " " + it.className()).lowercase()) }

    private fun depth(e: Element) = e.parents().size

    private fun label(e: Element): String =
        e.attr("aria-label").ifBlank { e.selectFirst("h1,h2,h3,caption,legend")?.text().orEmpty() }
            .ifBlank { e.id().replace(Regex("[-_]+"), " ") }.ifBlank { e.normalName() }.take(40)
}
