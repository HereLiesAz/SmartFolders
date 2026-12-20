package com.hereliesaz.smartfolders.core

/**
 * The "+" tile every launcher folder ends with. Render-time only: it is appended to what is drawn,
 * never stored in a folder or area, so it cannot leak into layouts, backups or uninstall sets.
 */
object AddSlot {
    val item: FolderItem = FolderItem.Shortcut(packageName = "", shortcutId = "add-slot")
    fun isAdd(i: FolderItem) = i == item
    fun withSlot(items: List<FolderItem>): List<FolderItem> = items + item
}
