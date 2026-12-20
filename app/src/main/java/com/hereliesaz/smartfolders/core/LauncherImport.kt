package com.hereliesaz.smartfolders.core

/**
 * Reads folders out of a Launcher3-family favorites table (Lawnchair, Pixel Launcher forks),
 * as printed by `content query`. Read-only: nothing here writes to the launcher.
 */
object LauncherImport {
    const val TYPE_APP = 0
    const val TYPE_SHORTCUT = 1
    const val TYPE_FOLDER = 2
    const val TYPE_APPWIDGET = 4
    const val TYPE_DEEP_SHORTCUT = 6
    const val CONTAINER_DESKTOP = -100L
    const val CONTAINER_HOTSEAT = -101L

    val COLUMNS = listOf("_id", "title", "itemType", "container", "screen", "cellX", "cellY", "spanX", "spanY", "appWidgetId", "appWidgetProvider", "intent")
    const val PROJECTION = "_id:title:itemType:container:screen:cellX:cellY:spanX:spanY:appWidgetId:appWidgetProvider:intent"

    /** One favorites row. The position columns default to a 1x1 cell at the origin for rows read without them. */
    data class Row(
        val id: Long, val title: String, val itemType: Int, val container: Long, val intent: String?,
        val screen: Int = 0, val cellX: Int = 0, val cellY: Int = 0, val spanX: Int = 1, val spanY: Int = 1,
        val appWidgetId: Int? = null, val appWidgetProvider: String? = null,
    )

    private val rowPattern = Regex(
        """^_id=(\d+), title=(.*), itemType=(\d+), container=(-?\d+), screen=(-?\d+|NULL), cellX=(-?\d+|NULL), cellY=(-?\d+|NULL), spanX=(-?\d+|NULL), spanY=(-?\d+|NULL), appWidgetId=(-?\d+|NULL), appWidgetProvider=([^,]*), intent=(.*)$""",
        RegexOption.DOT_MATCHES_ALL,
    )
    /** The older five-column output, still understood so saved fixtures and older launchers keep parsing. */
    private val legacyPattern = Regex("""^_id=(\d+), title=(.*), itemType=(\d+), container=(-?\d+), intent=(.*)$""", RegexOption.DOT_MATCHES_ALL)

    data class Parsed(val rows: List<Row>, val skipped: Int)

    /**
     * `content query` prints `Row: N _id=1, title=A, B, itemType=2, container=-100, intent=...` in projection
     * order. The title is matched greedily up to the fixed `itemType=, container=, intent=` tail, so a title
     * that itself contains ", itemType=" still parses. Rows that do not fit are counted, not silently lost.
     */
    fun parseCounted(output: String): Parsed {
        val rows = mutableListOf<Row>()
        var skipped = 0
        output.lineSequence().filter { it.trimStart().startsWith("Row:") }.forEach { line ->
            val body = line.substringAfter("Row:").trim().substringAfter(' ', "")
            val full = rowPattern.matchEntire(body)
            if (full != null) {
                val g = full.groupValues
                rows += Row(
                    g[1].toLong(), if (g[2] == "NULL") "" else g[2], g[3].toInt(), g[4].toLong(), g[12].takeIf { it != "NULL" },
                    g[5].toIntOrNull() ?: 0, g[6].toIntOrNull() ?: 0, g[7].toIntOrNull() ?: 0, (g[8].toIntOrNull() ?: 1).coerceAtLeast(1), (g[9].toIntOrNull() ?: 1).coerceAtLeast(1),
                    g[10].toIntOrNull(), g[11].takeIf { it != "NULL" && it.isNotBlank() },
                )
                return@forEach
            }
            val m = legacyPattern.matchEntire(body)
            if (m == null) { skipped++; return@forEach }
            val (id, title, type, container, intent) = m.destructured
            rows += Row(id.toLong(), if (title == "NULL") "" else title, type.toInt(), container.toLong(), intent.takeIf { it != "NULL" })
        }
        return Parsed(rows, skipped)
    }

    fun parse(output: String): List<Row> = parseCounted(output).rows

    private val component = Regex("component=([A-Za-z0-9_.]+)/")
    private val pkgOnly = Regex("package=([A-Za-z0-9_.]+)")

    fun packageOf(intent: String?): String? =
        intent?.let { component.find(it)?.groupValues?.get(1) ?: pkgOnly.find(it)?.groupValues?.get(1) }

    /**
     * One Folder per launcher folder, holding the apps inside it (by package, in launcher id order).
     * [newId] supplies our folder ids. Empty folders are skipped; unknown item kinds are ignored.
     */
    fun folders(rows: List<Row>, newId: () -> String): List<Folder> {
        val byFolder = rows.filter { it.itemType == TYPE_APP || it.itemType == TYPE_DEEP_SHORTCUT }.groupBy { it.container }
        return rows.filter { it.itemType == TYPE_FOLDER }.sortedBy { it.id }.mapNotNull { f ->
            val pkgs = byFolder[f.id].orEmpty().sortedBy { it.id }.mapNotNull { packageOf(it.intent) }.distinct()
            if (pkgs.isEmpty()) null
            else Folder(newId(), f.title.ifBlank { "Folder" }, autoName = f.title.isBlank(), items = pkgs.map { FolderItem.App(it) }, launcherId = "lawnchair:${f.id}", placement = LauncherLayout.placementOf(f))
        }
    }

    /** Drop imports that duplicate an existing top-level folder (same name and same app set). */
    fun fresh(imported: List<Folder>, existing: List<Folder>): List<Folder> {
        fun key(f: Folder) = f.name to f.items.filterIsInstance<FolderItem.App>().map { it.packageName }.toSet()
        val have = existing.map(::key).toSet()
        return imported.filter { key(it) !in have }
    }

    /** Result of folding launcher folders into ours. */
    data class Merged(val folders: List<Folder>, val newFolders: Int, val newApps: Int)

    /**
     * Mirror, additive. An imported folder finds its counterpart by [Folder.launcherId] first. Failing that, a
     * folder the user actually named adopts our one same-named, not-yet-linked folder, but only when that name is
     * unique on both sides: unnamed launcher folders all import as "Folder", and matching those by name once
     * poured every unnamed folder's apps into a single one. Anything unmatched becomes a new folder.
     * Matched folders gain the apps they lack (appended; our order and non-app items untouched). Nothing is removed,
     * so re-running is safe and idempotent.
     */
    fun merge(imported: List<Folder>, existing: List<Folder>): Merged {
        val out = existing.toMutableList()
        val namedCount = imported.filter { !it.autoName }.groupingBy { it.name }.eachCount()
        var nf = 0; var na = 0
        for (imp in imported) {
            val impPkgs = imp.items.filterIsInstance<FolderItem.App>().map { it.packageName }
            var at = imp.launcherId?.let { id -> out.indexOfFirst { it.launcherId == id } } ?: -1
            if (at < 0 && !imp.autoName && namedCount[imp.name] == 1) {
                val same = out.indices.filter { out[it].name == imp.name && out[it].launcherId == null }
                if (same.size == 1) at = same.single()
            }
            if (at < 0) { out += imp; nf++; continue }
            val have = out[at].items.filterIsInstance<FolderItem.App>().map { it.packageName }.toSet()
            val add = impPkgs.filter { it !in have }
            out[at] = out[at].copy(items = out[at].items + add.map { FolderItem.App(it) }, launcherId = out[at].launcherId ?: imp.launcherId, placement = imp.placement ?: out[at].placement)
            na += add.size
        }
        return Merged(out, nf, na)
    }
}
