package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class ProbeLogTest {
    @Test fun keepsOnlyTheLastLines() {
        val l = ProbeLog(3)
        listOf("a", "b", "c", "d").forEach(l::add)
        assertEquals("b\nc\nd", l.text()); assertEquals(3, l.size)
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsZeroCapacity() { ProbeLog(0) }
}
