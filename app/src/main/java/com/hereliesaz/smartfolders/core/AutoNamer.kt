package com.hereliesaz.smartfolders.core

/** Names a folder from its contents: dominant category wins; ties break by enum order; otherwise "Folder". */
object AutoNamer {
    private val names = mapOf(
        AppCategory.GAME to "Games", AppCategory.AUDIO to "Music", AppCategory.VIDEO to "Video",
        AppCategory.IMAGE to "Photos", AppCategory.SOCIAL to "Social", AppCategory.NEWS to "News",
        AppCategory.MAPS to "Maps", AppCategory.PRODUCTIVITY to "Productivity", AppCategory.ACCESSIBILITY to "Accessibility",
    )

    fun name(apps: List<AppInfo>): String {
        val top = apps.filter { it.category != AppCategory.OTHER }
            .groupingBy { it.category }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<AppCategory, Int>> { it.value }.thenBy { it.key.ordinal })
            .firstOrNull() ?: return "Folder"
        return names.getValue(top.key)
    }
}
