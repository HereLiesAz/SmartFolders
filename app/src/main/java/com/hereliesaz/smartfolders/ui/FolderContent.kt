package com.hereliesaz.smartfolders.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.hereliesaz.smartfolders.core.*

/** Renders items per [config]: paged by default, one scrolling grid when opted in. */
@Composable
fun FolderContent(config: FolderConfig, items: List<FolderItem>, modifier: Modifier = Modifier, onAdd: (() -> Unit)? = null, onRemove: ((FolderItem) -> Unit)? = null, cell: @Composable (FolderItem) -> Unit) {
    val s = FolderTheme.resolve(config.style)
    val shown = if (onAdd != null) items + FolderItem.AddTile else items
    val cell: @Composable (FolderItem) -> Unit = { item -> if (item is FolderItem.AddTile) AddTileCell(s) { onAdd?.invoke() } else cell(item) }
    Column(
        modifier.clip(RoundedCornerShape(s.cornerRadiusDp.dp)).background(s.background).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (config.mode) {
            PagingMode.PAGINATED -> {
                val pages = remember(shown, config.rows, config.columns) { Paginator.paginatePlaced(shown, config.rows, config.columns) }
                val pager = rememberPagerState { maxOf(1, pages.size) }
                HorizontalPager(pager) { i ->
                    PlacedGrid(pages.getOrElse(i) { emptyList() }, config.columns, config.rows, onRemove = onRemove, cell = cell)
                }
                if (pages.size > 1) PageDots(pages.size, pager.currentPage, s.accent)
            }
            PagingMode.SCROLL -> {
                val (placed, rows) = remember(shown, config.columns) { Paginator.scrollPlaced(shown, config.columns) }
                // Show `config.rows` rows tall, scroll the rest.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val max = gridHeight(maxWidth, config.columns, config.rows)
                    Box(Modifier.heightIn(max = max).verticalScroll(rememberScrollState())) {
                        PlacedGrid(placed, config.columns, maxOf(1, rows), onRemove = onRemove, cell = cell)
                    }
                }
            }
        }
    }
}

/** Area: always visible, never paginated; scrolls only if opted in, else clips to its grid. */
@Composable
fun AreaContent(base: Area, modifier: Modifier = Modifier, onAdd: (() -> Unit)? = null, onRemove: ((FolderItem) -> Unit)? = null, cell: @Composable (FolderItem) -> Unit) {
    val area = if (onAdd != null) base.copy(items = base.items + FolderItem.AddTile) else base
    val c = area.config
    val s = FolderTheme.resolve(c.style)
    val cell: @Composable (FolderItem) -> Unit = { item -> if (item is FolderItem.AddTile) AddTileCell(s) { onAdd?.invoke() } else cell(item) }
    Box(modifier.clip(RoundedCornerShape(s.cornerRadiusDp.dp)).background(s.background).padding(8.dp)) {
        if (c.scrollable) {
            val (placed, rows) = remember(area.items, c.columns) { Paginator.scrollPlaced(area.items, c.columns) }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                Box(Modifier.heightIn(max = gridHeight(maxWidth, c.columns, c.rows)).verticalScroll(rememberScrollState())) {
                    PlacedGrid(placed, c.columns, maxOf(1, rows), onRemove = onRemove, cell = cell)
                }
            }
        } else {
            val placed = remember(area.items, c.rows, c.columns) {
                Paginator.paginatePlaced(AreaLayout.view(area).visible, c.rows, c.columns).firstOrNull().orEmpty()
            }
            PlacedGrid(placed, c.columns, c.rows, onRemove = onRemove, cell = cell)
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int, accent: androidx.compose.ui.graphics.Color) {
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(if (it == current) accent else accent.copy(alpha = 0.3f)))
        }
    }
}
