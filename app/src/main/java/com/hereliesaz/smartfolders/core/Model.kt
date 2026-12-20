package com.hereliesaz.smartfolders.core

/** Coarse app category, mirrors ApplicationInfo.CATEGORY_* without Android deps. */
enum class AppCategory { GAME, AUDIO, VIDEO, IMAGE, SOCIAL, NEWS, MAPS, PRODUCTIVITY, ACCESSIBILITY, OTHER }

/** An installed, launchable app as seen by the picker and auto-selector. */
data class AppInfo(val packageName: String, val label: String, val category: AppCategory = AppCategory.OTHER)

/** Anything a folder can hold. */
sealed interface FolderItem {
    val id: String

    data class App(val packageName: String) : FolderItem { override val id get() = "app:$packageName" }
    /** Legacy (ACTION_CREATE_SHORTCUT) shortcut: label + intent URI, launched directly. */
    data class Shortcut(val packageName: String, val shortcutId: String, val label: String = "", val intentUri: String? = null) : FolderItem {
        override val id get() = "shortcut:$packageName/$shortcutId"
    }
    data class Widget(val appWidgetId: Int, val spanRows: Int = 1, val spanCols: Int = 1) : FolderItem { override val id get() = "widget:$appWidgetId" }
    /** A site or PWA, whole or reduced to user-chosen elements, shown inside a folder or area. */
    data class Web(
        val widgetId: String,
        val url: String,
        val title: String,
        val selectors: List<String> = emptyList(), // empty = full site
        val spanRows: Int = 2,
        val spanCols: Int = 2,
    ) : FolderItem { override val id get() = "web:$widgetId" }

    data class Sub(val folder: Folder) : FolderItem { override val id get() = "folder:${folder.id}" }

}

enum class PagingMode { PAGINATED, SCROLL }

/** Colors are ARGB ints; null means "inherit launcher default". */
data class FolderStyle(
    val background: Int? = null,
    val labelColor: Int? = null,
    val accent: Int? = null,
    val cornerRadiusDp: Int? = null,
    val iconScale: Float = 1f,
    val showLabels: Boolean = true,
)

data class FolderConfig(
    val rows: Int = 3,
    val columns: Int = 3,
    val mode: PagingMode = PagingMode.PAGINATED,
    val style: FolderStyle = FolderStyle(),
) {
    init { require(rows in 1..12 && columns in 1..12) { "rows/columns must be 1..12" } }
}

/**
 * Where something sits on the launcher, as the launcher's own database records it. [container] is -100 for a home
 * screen and -101 for the dock; [screen] is the page (or dock slot); cells count from the top left.
 */
data class Placement(val container: Long, val screen: Int, val cellX: Int, val cellY: Int, val spanX: Int = 1, val spanY: Int = 1) {
    val inDock get() = container == -101L
    val onScreen get() = container == -100L
}

/** "Keep this folder stocked": every launchable app of [category] joins it, except those the user took out. */
data class SmartRule(val category: AppCategory, val excluded: Set<String> = emptySet()) {
    init { require(category != AppCategory.OTHER) { "OTHER would swallow every uncategorised app" } }
}

data class Folder(
    val id: String,
    val name: String,
    val autoName: Boolean = true,
    val items: List<FolderItem> = emptyList(),
    val config: FolderConfig = FolderConfig(),
    /** Epoch millis of the last change; 0 for layouts saved before this was recorded. */
    val updatedAt: Long = 0,
    val smart: SmartRule? = null,
    /** Which launcher folder this mirrors (e.g. "lawnchair:42"); null for folders made here. Lets a sync find its folder even if both are unnamed. */
    val launcherId: String? = null,
    /** Where this folder (or the widget showing it) sits on the launcher; null until synced. */
    val placement: Placement? = null,
)
