package com.hereliesaz.smartfolders.data

import com.hereliesaz.smartfolders.core.web.HostPolicy
import com.hereliesaz.smartfolders.core.web.WebWidgets
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

/** Minimal capped HTML fetch for element suggestion. http(s) only; run off the main thread. */
object WebFetcher {
    const val MAX_BYTES = 2 * 1024 * 1024

    private const val MAX_REDIRECTS = 5

    /** Follows redirects by hand so every hop is re-checked against [HostPolicy] (resolved addresses, not just names). */
    fun fetch(url: String): String {
        var current = url
        repeat(MAX_REDIRECTS + 1) {
            requireAllowed(current)
            val c = URL(current).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000; c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) SmartFolders")
            try {
                if (c.responseCode in 300..399) {
                    val next = c.getHeaderField("Location") ?: error("Redirect without Location")
                    current = URL(URL(current), next).toString()
                } else return c.inputStream.use { limited(readCapped(it)) }
            } finally { c.disconnect() }
        }
        error("Too many redirects")
    }

    private fun requireAllowed(url: String) {
        require(WebWidgets.isAllowedUrl(url)) { "Only http(s) URLs to non-local hosts are allowed" }
        val host = URL(url).host
        require(InetAddress.getAllByName(host).all(HostPolicy::isAllowed)) { "Host resolves to a local address" }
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
