package com.hereliesaz.smartfolders.core.web

import java.net.InetAddress

/**
 * Which hosts a fetched or rendered site may live on. Loopback, unspecified, link-local
 * (this includes cloud metadata at 169.254.169.254) and multicast addresses are refused.
 * Ordinary LAN addresses stay allowed: widgets over a home dashboard are a legitimate use.
 */
object HostPolicy {
    fun isAllowed(a: InetAddress): Boolean =
        !(a.isLoopbackAddress || a.isAnyLocalAddress || a.isLinkLocalAddress || a.isMulticastAddress)

    private val ipv4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")

    /** Syntactic check, no DNS: names that can only mean this device, and literal addresses. */
    fun isAllowedHost(host: String): Boolean {
        val h = host.trim('[', ']').lowercase().trimEnd('.')
        if (h.isEmpty() || h == "localhost" || h.endsWith(".localhost")) return false
        if (ipv4.matches(h) || ':' in h) return runCatching { isAllowed(InetAddress.getByName(h)) }.getOrDefault(false)
        return true
    }
}
