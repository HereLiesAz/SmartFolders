package com.hereliesaz.smartfolders.core

/** Area options: folder options minus pagination. Scrolling is opt-in and off by default. */
data class AreaConfig(
    val rows: Int = 4,
    val columns: Int = 4,
    val scrollable: Boolean = false,
    val style: FolderStyle = FolderStyle(),
) {
    init { require(rows in 1..12 && columns in 1..12) { "rows/columns must be 1..12" } }
}

/** A literal region of a launcher screen. Never collapses; holds the same items as a folder. */
data class Area(
    val id: String,
    val name: String,
    val items: List<FolderItem> = emptyList(),
    val config: AreaConfig = AreaConfig(),
)

/** What an area shows. Non-scrollable areas clip to the grid and report the overflow. */
data class AreaView(val visible: List<FolderItem>, val hidden: Int)

object AreaLayout {
    fun view(area: Area): AreaView {
        if (area.config.scrollable) return AreaView(area.items, 0)
        val capacity = area.config.rows * area.config.columns
        var used = 0
        val shown = mutableListOf<FolderItem>()
        for (item in area.items) {
            val cells = Paginator.cellsOf(item, area.config.rows, area.config.columns)
            if (used + cells > capacity) break
            shown.add(item); used += cells
        }
        return AreaView(shown, area.items.size - shown.size)
    }
}
