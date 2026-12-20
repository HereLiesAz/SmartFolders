package com.hereliesaz.smartfolders.core

import org.json.JSONArray
import org.json.JSONObject

/** Versioned JSON (de)serialization of the whole folder tree. Round-trips losslessly. */
object LayoutBackup {
    const val VERSION = 2

    data class Snapshot(val folders: List<Folder>, val areas: List<Area> = emptyList())

    fun toJson(folders: List<Folder>): String = toJson(Snapshot(folders))

    fun toJson(s: Snapshot): String = JSONObject().put("version", VERSION)
        .put("folders", JSONArray(s.folders.map(::folder)))
        .put("areas", JSONArray(s.areas.map(::area))).toString()

    fun fromJson(json: String): List<Folder> = snapshot(json).folders

    /** Version 1 backups have no "areas" key and load with none. */
    fun snapshot(json: String): Snapshot {
        val o = JSONObject(json)
        val v = o.getInt("version")
        require(v in 1..VERSION) { "Unsupported backup version $v" }
        val areas = o.optJSONArray("areas")?.objects()?.map(::area) ?: emptyList()
        return Snapshot(o.getJSONArray("folders").objects().map(::folder), areas)
    }

    private fun area(a: Area): JSONObject = JSONObject().put("id", a.id).put("name", a.name)
        .put("rows", a.config.rows).put("columns", a.config.columns).put("scrollable", a.config.scrollable)
        .put("style", style(a.config.style)).put("items", JSONArray(a.items.map(::item))).put("ts", a.updatedAt).put("placement", placement(a.placement))

    private fun area(o: JSONObject) = Area(o.getString("id"), o.getString("name"),
        o.getJSONArray("items").objects().mapNotNull(::item),
        AreaConfig(o.getInt("rows"), o.getInt("columns"), o.getBoolean("scrollable"), style(o.getJSONObject("style"))),
        o.optLong("ts", 0), runCatching { placement(o.optJSONObject("placement")) }.getOrNull())

    private fun placement(p: Placement?): Any = p?.let { JSONObject().put("c", it.container).put("s", it.screen).put("x", it.cellX).put("y", it.cellY).put("w", it.spanX).put("h", it.spanY) } ?: JSONObject.NULL
    private fun placement(o: JSONObject?): Placement? = o?.let { Placement(it.getLong("c"), it.getInt("s"), it.getInt("x"), it.getInt("y"), it.optInt("w", 1), it.optInt("h", 1)) }

    private fun folder(f: Folder): JSONObject = JSONObject()
        .put("id", f.id).put("name", f.name).put("autoName", f.autoName)
        .put("config", config(f.config)).put("items", JSONArray(f.items.map(::item))).put("ts", f.updatedAt)
        .put("launcherId", f.launcherId ?: JSONObject.NULL).put("placement", placement(f.placement))
        .put("smart", f.smart?.let { JSONObject().put("category", it.category.name).put("excluded", JSONArray(it.excluded.sorted())) } ?: JSONObject.NULL)

    private fun config(c: FolderConfig) = JSONObject().put("rows", c.rows).put("columns", c.columns)
        .put("mode", c.mode.name).put("style", style(c.style))

    private fun style(s: FolderStyle) = JSONObject()
        .put("background", s.background ?: JSONObject.NULL)
        .put("labelColor", s.labelColor ?: JSONObject.NULL)
        .put("accent", s.accent ?: JSONObject.NULL)
        .put("cornerRadiusDp", s.cornerRadiusDp ?: JSONObject.NULL)
        .put("iconScale", s.iconScale.toDouble()).put("showLabels", s.showLabels)

    private fun style(s: JSONObject): FolderStyle {
        fun int(k: String) = if (s.isNull(k)) null else s.getInt(k)
        return FolderStyle(int("background"), int("labelColor"), int("accent"), int("cornerRadiusDp"),
            s.getDouble("iconScale").toFloat(), s.getBoolean("showLabels"))
    }

    private fun item(i: FolderItem): JSONObject = when (i) {
        is FolderItem.App -> JSONObject().put("t", "app").put("pkg", i.packageName)
        is FolderItem.Shortcut -> JSONObject().put("t", "shortcut").put("pkg", i.packageName).put("sid", i.shortcutId)
            .put("label", i.label).put("uri", i.intentUri ?: JSONObject.NULL)
        is FolderItem.Widget -> JSONObject().put("t", "widget").put("wid", i.appWidgetId).put("r", i.spanRows).put("c", i.spanCols)
        is FolderItem.Web -> JSONObject().put("t", "web").put("wid", i.widgetId).put("url", i.url).put("title", i.title)
            .put("sel", JSONArray(i.selectors)).put("r", i.spanRows).put("c", i.spanCols)
        is FolderItem.Sub -> JSONObject().put("t", "folder").put("f", folder(i.folder))
    }

    private fun folder(o: JSONObject) = Folder(
        id = o.getString("id"), name = o.getString("name"), autoName = o.getBoolean("autoName"),
        config = config(o.getJSONObject("config")), items = o.getJSONArray("items").objects().mapNotNull(::item),
        updatedAt = o.optLong("ts", 0),
        launcherId = if (o.isNull("launcherId")) null else o.optString("launcherId").ifEmpty { null },
        placement = runCatching { placement(o.optJSONObject("placement")) }.getOrNull(),
        smart = o.optJSONObject("smart")?.let { sm ->
            // An unknown or OTHER category (hand-edited, or from a newer build) drops the rule, never the folder.
            runCatching { AppCategory.valueOf(sm.getString("category")) }.getOrNull()?.takeIf { it != AppCategory.OTHER }
                ?.let { c -> SmartRule(c, sm.optJSONArray("excluded")?.let { a -> (0 until a.length()).map(a::getString).toSet() }.orEmpty()) }
        },
    )

    private fun config(o: JSONObject): FolderConfig {
        return FolderConfig(o.getInt("rows"), o.getInt("columns"), PagingMode.valueOf(o.getString("mode")),
            style(o.getJSONObject("style")))
    }

    /** Null for a web item whose URL is not allowed (hand-edited or damaged backup): dropped, not fatal. */
    private fun item(o: JSONObject): FolderItem? = when (val t = o.getString("t")) {
        "app" -> FolderItem.App(o.getString("pkg"))
        "shortcut" -> FolderItem.Shortcut(o.getString("pkg"), o.getString("sid"), o.optString("label"),
            if (o.isNull("uri")) null else o.getString("uri"))
        "widget" -> FolderItem.Widget(o.getInt("wid"), o.getInt("r"), o.getInt("c"))
        "web" -> o.getString("url").takeIf(com.hereliesaz.smartfolders.core.web.WebWidgets::isAllowedUrl)?.let { url -> FolderItem.Web(o.getString("wid"), url, o.getString("title"),
            o.getJSONArray("sel").let { a -> (0 until a.length()).map(a::getString) }, o.getInt("r"), o.getInt("c")) }
        "folder" -> FolderItem.Sub(folder(o.getJSONObject("f")))
        else -> error("Unknown item type $t")
    }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
