package com.hereliesaz.smartfolders.core

import org.json.JSONObject

/** A published release, as far as update checking cares. */
data class ReleaseInfo(val tag: String, val name: String, val pageUrl: String, val apkUrl: String?)

object UpdateCheck {
    /** "v1.2.3", "1.2", "1.2.3.4-beta" -> [1,2,3,4]; non-numeric parts are ignored; null if no digits lead. */
    fun parseVersion(s: String): List<Int>? {
        val core = s.trim().removePrefix("v").removePrefix("V").takeWhile { it.isDigit() || it == '.' }
        val parts = core.split('.').filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
        return parts.takeIf { it.isNotEmpty() }
    }

    /** True if [candidate] is strictly newer than [current]; missing parts count as 0. Unparseable = false. */
    fun isNewer(current: String, candidate: String): Boolean {
        val a = parseVersion(current) ?: return false
        val b = parseVersion(candidate) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (y != x) return y > x
        }
        return false
    }

    /** Latest-release JSON from the GitHub API; drafts and prereleases are ignored. */
    fun parseRelease(json: String): ReleaseInfo? = runCatching {
        val o = JSONObject(json)
        if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null
        val tag = o.getString("tag_name")
        val assets = o.optJSONArray("assets")
        val apk = assets?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") }?.optString("browser_download_url") }
        ReleaseInfo(tag, o.optString("name").ifBlank { tag }, o.getString("html_url"), apk?.takeIf { it.startsWith("https://") })
    }.getOrNull()

    /** Notify only for a newer release we haven't already told the user about. */
    fun shouldNotify(current: String, release: ReleaseInfo, lastNotifiedTag: String?): Boolean =
        isNewer(current, release.tag) && release.tag != lastNotifiedTag
}
