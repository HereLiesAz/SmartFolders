package com.hereliesaz.smartfolders.data

import android.content.Context
import android.content.pm.ApplicationInfo
import com.hereliesaz.smartfolders.core.ApkEntry
import com.hereliesaz.smartfolders.core.ApkManifest
import java.io.File

/** Copies installed apps' APKs (base + splits) into app storage with a manifest. */
class ApkBackup(private val root: File) {
    private val manifestFile get() = File(root, "manifest.json")

    /** A corrupt manifest is moved aside (not deleted) instead of failing every later backup and removal. */
    fun entries(): List<ApkEntry> {
        if (!manifestFile.exists()) return emptyList()
        return runCatching { ApkManifest.fromJson(manifestFile.readText()) }.getOrElse {
            runCatching { AtomicFile.move(manifestFile, File(root, "manifest.corrupt-${System.currentTimeMillis()}.json")) }
            emptyList()
        }
    }

    fun file(entry: ApkEntry, name: String) = File(File(root, entry.packageName), name)

    /** Copies [sources] under root/<pkg>/ and records the entry (replacing any older one for the package). */
    fun store(pkg: String, label: String, versionName: String, versionCode: Long, sources: List<File>): ApkEntry {
        require(sources.isNotEmpty() && sources.all { it.isFile }) { "APK sources missing for $pkg" }
        root.mkdirs()
        // Copy into a temp dir first so a failed copy (e.g. disk full) never destroys the previous backup.
        val staging = File(root, ".tmp-$pkg").apply { deleteRecursively(); mkdirs() }
        val dest = File(root, pkg)
        val old = File(root, ".old-$pkg")
        try {
            sources.forEach { it.copyTo(File(staging, it.name), overwrite = true) }
            old.deleteRecursively()
            if (dest.exists()) check(dest.renameTo(old)) { "Could not replace backup for $pkg" }
            if (!staging.renameTo(dest)) { old.renameTo(dest); error("Could not store backup for $pkg") }
        } finally { staging.deleteRecursively() }
        old.deleteRecursively()
        val entry = ApkEntry(pkg, label, versionName, versionCode, sources.map { it.name })
        AtomicFile.write(manifestFile, ApkManifest.toJson(entries().filter { it.packageName != pkg } + entry))
        return entry
    }

    fun remove(pkg: String) {
        AtomicFile.write(manifestFile, ApkManifest.toJson(entries().filter { it.packageName != pkg }))
        File(root, pkg).deleteRecursively()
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
