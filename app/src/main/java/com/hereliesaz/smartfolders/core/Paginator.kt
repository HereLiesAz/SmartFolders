package com.hereliesaz.smartfolders.core

/**
 * Splits items into pages of rows x columns cells. A widget occupies spanRows x spanCols cells
 * (clamped to the grid); items never split across pages and order is preserved.
 */
object Paginator {
    fun paginate(items: List<FolderItem>, rows: Int, columns: Int): List<List<FolderItem>> {
        require(rows >= 1 && columns >= 1)
        val capacity = rows * columns
        val pages = mutableListOf<MutableList<FolderItem>>()
        var used = capacity // forces first page
        for (item in items) {
            val cells = cellsOf(item, rows, columns)
            if (used + cells > capacity) { pages.add(mutableListOf()); used = 0 }
            pages.last().add(item)
            used += cells
        }
        return pages
    }

    /** Scroll mode: one continuous page. */
    fun single(items: List<FolderItem>): List<List<FolderItem>> = if (items.isEmpty()) emptyList() else listOf(items)

    fun cellsOf(item: FolderItem, rows: Int, columns: Int): Int =
        when (item) {
            is FolderItem.Widget -> item.spanRows.coerceIn(1, rows) * item.spanCols.coerceIn(1, columns)
            is FolderItem.Web -> item.spanRows.coerceIn(1, rows) * item.spanCols.coerceIn(1, columns)
            else -> 1
        }
}
