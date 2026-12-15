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

    /**
     * `content query` prints `Row: N _id=1, title=A, B, itemType=2, ...`. Titles and intents may
     * contain ", ", so split only where the next token is a known column name.
     */
    fun parse(output: String): List<Row> {
        val splitter = Regex(", (?=(?:${COLUMNS.joinToString("|")})=)")
        return output.lineSequence().mapNotNull { line ->
            val body = line.substringAfter("Row:", "").trim().substringAfter(' ', "")
            if (body.isEmpty()) return@mapNotNull null
            val m = splitter.split(body).mapNotNull { kv -> kv.indexOf('=').takeIf { it > 0 }?.let { kv.substring(0, it) to kv.substring(it + 1) } }.toMap()
            runCatching {
                Row(m.getValue("_id").toLong(), m["title"].orEmpty().let { if (it == "NULL") "" else it }, m.getValue("itemType").toInt(), m.getValue("container").toLong(), m["intent"]?.takeIf { it != "NULL" })
            }.getOrNull()
        }.toList()
    }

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
}
