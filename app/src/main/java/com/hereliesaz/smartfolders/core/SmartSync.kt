package com.hereliesaz.smartfolders.core

/** Applies [SmartRule]s: pure, additive, idempotent. Never removes an app the user (or a rule) put in. */
object SmartSync {
    /** Returns [folders] with every smart folder (at any depth) topped up from [apps]. Same list instance content if nothing changed. */
    fun apply(folders: List<Folder>, apps: List<AppInfo>): List<Folder> = folders.map { top(it, apps) }

    private fun top(f: Folder, apps: List<AppInfo>): Folder {
        val items = f.items.map { if (it is FolderItem.Sub) FolderItem.Sub(top(it.folder, apps)) else it }
        val rule = f.smart ?: return if (items == f.items) f else f.copy(items = items)
        val have = items.filterIsInstance<FolderItem.App>().map { it.packageName }.toSet()
        val add = apps.filter { it.category == rule.category && it.packageName !in rule.excluded && it.packageName !in have }
            .map { FolderItem.App(it.packageName) }
        return if (add.isEmpty() && items == f.items) f else f.copy(items = items + add)
    }

    /** The user took [pkg] out of a smart folder: remember it, or the next sync would put it straight back. */
    fun exclude(f: Folder, pkg: String): Folder = f.smart?.let { f.copy(smart = it.copy(excluded = it.excluded + pkg)) } ?: f
}
