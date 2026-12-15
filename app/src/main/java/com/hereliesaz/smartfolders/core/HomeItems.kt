package com.hereliesaz.smartfolders.core

/** What a home-screen area widget (RemoteViews grid) can show. Hosted widgets and web views need the area screen. */
object HomeItems {
    fun supported(i: FolderItem) = i is FolderItem.App || i is FolderItem.Shortcut || i is FolderItem.Sub

    /** Items for the home grid, honoring the area's clip rule; hidden count excludes unsupported kinds. */
    fun visible(area: Area): List<FolderItem> = AreaLayout.view(area).visible.filter(::supported)

    /** Layout variant index 1..6 for the grid's column count. */
    fun columnsVariant(columns: Int): Int = columns.coerceIn(1, 6)
}
