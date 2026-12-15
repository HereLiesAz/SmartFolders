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
        return try { c.inputStream.use { limited(readCapped(it)) } } finally { c.disconnect() }
    }

    /** Reads at most MAX_BYTES + 1 so oversize pages are detectable without buffering them whole. */
    internal fun readCapped(input: java.io.InputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() <= MAX_BYTES) {
            val n = input.read(buf, 0, minOf(buf.size, MAX_BYTES + 1 - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    internal fun limited(b: ByteArray): String {
        require(b.size <= MAX_BYTES) { "Page larger than ${MAX_BYTES / 1024 / 1024} MB" }
        return String(b, Charsets.UTF_8)
    }
}
