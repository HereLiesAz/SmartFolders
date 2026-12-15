package com.hereliesaz.smartfolders.data

import java.net.HttpURLConnection
import java.net.URL

/** Minimal capped HTML fetch for element suggestion. http(s) only; run off the main thread. */
object WebFetcher {
    const val MAX_BYTES = 2 * 1024 * 1024

    fun fetch(url: String): String {
        require(url.substringBefore(":").lowercase() in setOf("http", "https")) { "Only http(s) URLs are allowed" }
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) SmartFolders")
        return try { c.inputStream.use { limited(it.readNBytes(MAX_BYTES + 1)) } } finally { c.disconnect() }
    }

    internal fun limited(b: ByteArray): String {
        require(b.size <= MAX_BYTES) { "Page larger than ${MAX_BYTES / 1024 / 1024} MB" }
        return String(b, Charsets.UTF_8)
    }
}
