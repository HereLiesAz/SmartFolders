package com.hereliesaz.smartfolders.core

import org.json.JSONArray
import org.json.JSONObject

/** Versioned JSON (de)serialization of the whole folder tree. Round-trips losslessly. */
object LayoutBackup {
    const val VERSION = 1

    fun toJson(folders: List<Folder>): String =
        JSONObject().put("version", VERSION).put("folders", JSONArray(folders.map(::folder))).toString()

    fun fromJson(json: String): List<Folder> {
        val o = JSONObject(json)
        val v = o.getInt("version")
        require(v in 1..VERSION) { "Unsupported backup version $v" }
        return o.getJSONArray("folders").objects().map(::folder)
    }

    private fun folder(f: Folder): JSONObject = JSONObject()
        .put("id", f.id).put("name", f.name).put("autoName", f.autoName)
        .put("config", config(f.config)).put("items", JSONArray(f.items.map(::item)))

    private fun config(c: FolderConfig) = JSONObject().put("rows", c.rows).put("columns", c.columns)
        .put("mode", c.mode.name).put("style", JSONObject()
            .put("background", c.style.background ?: JSONObject.NULL)
            .put("labelColor", c.style.labelColor ?: JSONObject.NULL)
            .put("accent", c.style.accent ?: JSONObject.NULL)
            .put("cornerRadiusDp", c.style.cornerRadiusDp ?: JSONObject.NULL)
            .put("iconScale", c.style.iconScale.toDouble()).put("showLabels", c.style.showLabels))

    private fun item(i: FolderItem): JSONObject = when (i) {
        is FolderItem.App -> JSONObject().put("t", "app").put("pkg", i.packageName)
        is FolderItem.Shortcut -> JSONObject().put("t", "shortcut").put("pkg", i.packageName).put("sid", i.shortcutId)
        is FolderItem.Widget -> JSONObject().put("t", "widget").put("wid", i.appWidgetId).put("r", i.spanRows).put("c", i.spanCols)
        is FolderItem.Sub -> JSONObject().put("t", "folder").put("f", folder(i.folder))
    }

    private fun folder(o: JSONObject) = Folder(
        id = o.getString("id"), name = o.getString("name"), autoName = o.getBoolean("autoName"),
        config = config(o.getJSONObject("config")), items = o.getJSONArray("items").objects().map(::item),
    )

    private fun config(o: JSONObject): FolderConfig {
        val s = o.getJSONObject("style")
        fun int(k: String) = if (s.isNull(k)) null else s.getInt(k)
        return FolderConfig(o.getInt("rows"), o.getInt("columns"), PagingMode.valueOf(o.getString("mode")),
            FolderStyle(int("background"), int("labelColor"), int("accent"), int("cornerRadiusDp"),
                s.getDouble("iconScale").toFloat(), s.getBoolean("showLabels")))
    }

    private fun item(o: JSONObject): FolderItem = when (val t = o.getString("t")) {
        "app" -> FolderItem.App(o.getString("pkg"))
        "shortcut" -> FolderItem.Shortcut(o.getString("pkg"), o.getString("sid"))
        "widget" -> FolderItem.Widget(o.getInt("wid"), o.getInt("r"), o.getInt("c"))
        "folder" -> FolderItem.Sub(folder(o.getJSONObject("f")))
        else -> error("Unknown item type $t")
    }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
