package com.hereliesaz.smartfolders.data

import android.content.Context
import android.content.pm.ApplicationInfo
import com.hereliesaz.smartfolders.core.ApkEntry
import com.hereliesaz.smartfolders.core.ApkManifest
import java.io.File

/** Copies installed apps' APKs (base + splits) into app storage with a manifest. */
class ApkBackup(private val root: File) {
    private val manifestFile get() = File(root, "manifest.json")

    fun entries(): List<ApkEntry> = if (manifestFile.exists()) ApkManifest.fromJson(manifestFile.readText()) else emptyList()

    fun file(entry: ApkEntry, name: String) = File(File(root, entry.packageName), name)

    /** Copies [sources] under root/<pkg>/ and records the entry (replacing any older one for the package). */
    fun store(pkg: String, label: String, versionName: String, versionCode: Long, sources: List<File>): ApkEntry {
        require(sources.isNotEmpty() && sources.all { it.isFile }) { "APK sources missing for $pkg" }
        val dir = File(root, pkg).apply { deleteRecursively(); mkdirs() }
        sources.forEach { it.copyTo(File(dir, it.name), overwrite = true) }
        val entry = ApkEntry(pkg, label, versionName, versionCode, sources.map { it.name })
        root.mkdirs()
        manifestFile.writeText(ApkManifest.toJson(entries().filter { it.packageName != pkg } + entry))
        return entry
    }

    fun remove(pkg: String) {
        File(root, pkg).deleteRecursively()
        manifestFile.writeText(ApkManifest.toJson(entries().filter { it.packageName != pkg }))
    }

    companion object {
        fun forContext(c: Context) = ApkBackup(File(c.applicationContext.filesDir, "apk-backup"))

        /** Backs up every non-system package in [pkgs]; returns the packages stored. */
        fun backupInstalled(c: Context, pkgs: List<String>): List<String> {
            val pm = c.packageManager
            val store = forContext(c)
            return pkgs.distinct().mapNotNull { pkg ->
                runCatching {
                    val pi = pm.getPackageInfo(pkg, 0)
                    val ai = pi.applicationInfo ?: return@runCatching null
                    if (isSystem(ai)) return@runCatching null
                    val files = listOf(ai.sourceDir) + ai.splitSourceDirs.orEmpty()
                    store.store(pkg, pm.getApplicationLabel(ai).toString(), pi.versionName.orEmpty(), pi.longVersionCode, files.map(::File))
                    pkg
                }.getOrNull()
            }
        }

        fun isSystem(ai: ApplicationInfo) = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0 && ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0
    }
}
