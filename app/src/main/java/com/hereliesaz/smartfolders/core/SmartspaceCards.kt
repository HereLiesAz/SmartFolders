package com.hereliesaz.smartfolders.core

/** One folder as a Smartspacer (At a Glance) card. Plain data so the selection rules are testable without the SDK. */
data class FolderCard(val folderId: String, val title: String, val apps: List<String>) {
    val count get() = apps.size
}

object SmartspaceCards {
    const val MAX_CARDS = 8
    /** Smartspacer shows at most this many shortcuts under a Target. */
    const val MAX_SHORTCUTS = 10

    /**
     * Top-level folders that hold at least one installed app, in layout order. A card lists the folder's apps (nested
     * folders included, each once). Empty folders and folders of uninstalled apps get no card.
     */
    fun of(folders: List<Folder>, installed: (String) -> Boolean): List<FolderCard> =
        folders.mapNotNull { f ->
            val apps = Nesting.allPackages(f).filter(installed).distinct()
            if (apps.isEmpty()) null else FolderCard(f.id, f.name, apps)
        }.take(MAX_CARDS)
}
