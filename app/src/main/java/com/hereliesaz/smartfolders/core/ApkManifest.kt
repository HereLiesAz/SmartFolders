package com.hereliesaz.smartfolders.core

import org.json.JSONArray
import org.json.JSONObject

/** One backed-up app: package, version, and the APK files (base + splits) stored for it. */
data class ApkEntry(val packageName: String, val label: String, val versionName: String, val versionCode: Long, val files: List<String>)

object ApkManifest {
    fun toJson(entries: List<ApkEntry>): String = JSONObject().put("version", 1).put("apps", JSONArray(entries.map {
        JSONObject().put("pkg", it.packageName).put("label", it.label).put("versionName", it.versionName)
            .put("versionCode", it.versionCode).put("files", JSONArray(it.files))
    })).toString()

    fun fromJson(json: String): List<ApkEntry> {
        val a = JSONObject(json).getJSONArray("apps")
        return (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            val f = o.getJSONArray("files")
            ApkEntry(o.getString("pkg"), o.getString("label"), o.getString("versionName"), o.getLong("versionCode"), (0 until f.length()).map(f::getString))
        }
    }
}
