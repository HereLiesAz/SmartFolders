package com.hereliesaz.smartfolders.data

import org.junit.Assert.*
import org.junit.Test

class WebFetcherTest {
    @Test fun rejectsNonHttp() { assertThrows(IllegalArgumentException::class.java) { WebFetcher.fetch("file:///etc/passwd") }; assertThrows(IllegalArgumentException::class.java) { WebFetcher.fetch("javascript:1") } }
    @Test fun capsSize() { assertThrows(IllegalArgumentException::class.java) { WebFetcher.limited(ByteArray(WebFetcher.MAX_BYTES + 1)) }; assertEquals("hi", WebFetcher.limited("hi".toByteArray())) }
}
