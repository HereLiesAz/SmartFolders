package com.hereliesaz.smartfolders.core

/** Converts a widget provider's minimum size to grid cells (launcher cells are ~74dp, minus 2dp padding). */
object Spans {
    fun cells(minDp: Int): Int = maxOf(1, (minDp + 30) / 70)
    fun forWidget(minWidthDp: Int, minHeightDp: Int, maxRows: Int, maxColumns: Int): Pair<Int, Int> =
        cells(minHeightDp).coerceAtMost(maxRows) to cells(minWidthDp).coerceAtMost(maxColumns)
}
