package com.hereliesaz.smartfolders.core

/**
 * Reads folders out of a Launcher3-family favorites table (Lawnchair, Pixel Launcher forks),
 * as printed by `content query`. Read-only: nothing here writes to the launcher.
 */
object LauncherImport {
    const val TYPE_APP = 0
    const val TYPE_SHORTCUT = 1
    const val TYPE_FOLDER = 2
    const val TYPE_DEEP_SHORTCUT = 6

    val COLUMNS = listOf("_id", "title", "itemType", "container", "intent")
    const val PROJECTION = "_id:title:itemType:container:intent"

    data class Row(val id: Long, val title: String, val itemType: Int, val container: Long, val intent: String?)

    private val rowPattern = Regex("""^_id=(\d+), title=(.*), itemType=(\d+), container=(-?\d+), intent=(.*)$""", RegexOption.DOT_MATCHES_ALL)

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
            val m = rowPattern.matchEntire(body)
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
            else Folder(newId(), f.title.ifBlank { "Folder" }, autoName = f.title.isBlank(), items = pkgs.map { FolderItem.App(it) })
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
     * Mirror, additive: a launcher folder whose name matches one of our top-level folders contributes the apps
     * we lack (appended, our order and non-app items untouched); an unmatched one becomes a new folder.
     * Nothing is removed, so re-running after dragging more apps into the launcher folder is safe and idempotent.
     */
    fun merge(imported: List<Folder>, existing: List<Folder>): Merged {
        val out = existing.toMutableList()
        var nf = 0; var na = 0
        for (imp in imported) {
            val impPkgs = imp.items.filterIsInstance<FolderItem.App>().map { it.packageName }
            val at = out.indexOfFirst { it.name == imp.name }
            if (at < 0) { out += imp; nf++; continue }
            val have = out[at].items.filterIsInstance<FolderItem.App>().map { it.packageName }.toSet()
            val add = impPkgs.filter { it !in have }
            if (add.isNotEmpty()) { out[at] = out[at].copy(items = out[at].items + add.map { FolderItem.App(it) }); na += add.size }
        }
        return Merged(out, nf, na)
    }
}
