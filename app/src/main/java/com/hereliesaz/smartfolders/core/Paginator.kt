package com.hereliesaz.smartfolders.core

/** An item positioned on a page grid. Spans are already clamped to the grid. */
data class Placed(val item: FolderItem, val row: Int, val col: Int, val rowSpan: Int, val colSpan: Int)

/** First-fit, row-major occupancy grid. [rows] null = grows downward without limit. */
class GridPlacer(private val columns: Int, private val rows: Int? = null) {
    private val used = mutableListOf<BooleanArray>()
    val rowCount: Int get() = used.size

    fun place(item: FolderItem): Placed? {
        val (rs, cs) = Paginator.spanOf(item, rows ?: Int.MAX_VALUE, columns)
        var r = 0
        while (rows == null || r + rs <= rows) {
            for (c in 0..columns - cs) if (free(r, c, rs, cs)) { mark(r, c, rs, cs); return Placed(item, r, c, rs, cs) }
            r++
        }
        return null
    }

    private fun free(r: Int, c: Int, rs: Int, cs: Int) =
        (r until r + rs).all { rr -> rr >= used.size || (c until c + cs).none { used[rr][it] } }

    private fun mark(r: Int, c: Int, rs: Int, cs: Int) {
        while (used.size < r + rs) used.add(BooleanArray(columns))
        for (rr in r until r + rs) for (cc in c until c + cs) used[rr][cc] = true
    }
}

object Paginator {
    /** Pages of rows x columns cells; items never split across pages. Items are placed in list order, each in the first free slot, so a small later item may fill a gap ahead of a larger earlier one. */
    fun paginate(items: List<FolderItem>, rows: Int, columns: Int): List<List<FolderItem>> =
        paginatePlaced(items, rows, columns).map { page -> page.map { it.item } }

    fun paginatePlaced(items: List<FolderItem>, rows: Int, columns: Int): List<List<Placed>> {
        require(rows >= 1 && columns >= 1)
        val pages = mutableListOf<MutableList<Placed>>()
        var placer: GridPlacer? = null
        for (item in items) {
            var p = placer?.place(item)
            if (p == null) { placer = GridPlacer(columns, rows); pages.add(mutableListOf()); p = placer.place(item)!! }
            pages.last().add(p)
        }
        return pages
    }

    /** Scroll mode: one unbounded page; returns placements and the row count. */
    fun scrollPlaced(items: List<FolderItem>, columns: Int): Pair<List<Placed>, Int> {
        require(columns >= 1)
        val g = GridPlacer(columns)
        val placed = items.map { g.place(it)!! }
        return placed to g.rowCount
    }

    fun single(items: List<FolderItem>): List<List<FolderItem>> = if (items.isEmpty()) emptyList() else listOf(items)

    fun spanOf(item: FolderItem, rows: Int, columns: Int): Pair<Int, Int> = when (item) {
        is FolderItem.Widget -> item.spanRows.coerceIn(1, rows) to item.spanCols.coerceIn(1, columns)
        is FolderItem.Web -> item.spanRows.coerceIn(1, rows) to item.spanCols.coerceIn(1, columns)
        else -> 1 to 1
    }

    fun cellsOf(item: FolderItem, rows: Int, columns: Int): Int = spanOf(item, rows, columns).let { it.first * it.second }
}
