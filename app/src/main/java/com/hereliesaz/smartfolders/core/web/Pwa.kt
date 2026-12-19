package com.hereliesaz.smartfolders.core.web

import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI

data class PwaManifest(val name: String, val shortName: String, val startUrl: String, val display: String, val themeColor: String?)

object Pwa {
    /** Absolute manifest URL declared by the page, or null. */
    fun manifestUrl(html: String, pageUrl: String): String? =
        Jsoup.parse(html, pageUrl).selectFirst("link[rel~=(?i)manifest][href]")?.absUrl("href")?.ifBlank { null }

    /** start_url resolved against the manifest URL; anything that is not an allowed http(s) URL falls back to the manifest URL's own origin. */
    private fun resolveStart(manifestUrl: String, start: String): String {
        val base = runCatching { URI(manifestUrl) }.getOrNull() ?: return manifestUrl
        val resolved = runCatching { base.resolve(start).toString() }.getOrNull()
        return resolved?.takeIf(WebWidgets::isAllowedUrl) ?: base.resolve("/").toString()
    }

    /** Parses a web app manifest; start_url is resolved against the manifest's own URL. */
    fun parse(json: String, manifestUrl: String): PwaManifest {
        val o = JSONObject(json)
        val start = o.optString("start_url", ".")
        val name = o.optString("name").ifBlank { o.optString("short_name") }
        return PwaManifest(
            name = name,
            shortName = o.optString("short_name").ifBlank { name },
            startUrl = resolveStart(manifestUrl, start),
            display = o.optString("display", "browser"),
            themeColor = o.optString("theme_color").ifBlank { null },
        )
    }
}
