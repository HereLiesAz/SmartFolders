package com.hereliesaz.smartfolders.core

/** Last-N line buffer for the drop probe's on-screen readout. Oldest lines fall off. */
class ProbeLog(private val max: Int) {
    private val lines = ArrayDeque<String>()
    init { require(max >= 1) }

    fun add(line: String) { lines.addLast(line); while (lines.size > max) lines.removeFirst() }
    fun text(): String = lines.joinToString("\n")
    val size get() = lines.size
}
