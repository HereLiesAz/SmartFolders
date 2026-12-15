package com.hereliesaz.smartfolders.data

import com.hereliesaz.smartfolders.core.LayoutBackup
import java.io.File

/**
 * File-backed store for the whole layout (folders + areas). Writes are atomic
 * (temp file + rename) so a crash never leaves a truncated layout. Timestamped
 * backups are kept alongside and pruned to [keep].
 */
class LayoutStore(private val dir: File, private val keep: Int = 10) {
    private val live = File(dir, "layout.json")

    init { dir.mkdirs() }

    fun load(): LayoutBackup.Snapshot =
        if (!live.exists()) LayoutBackup.Snapshot(emptyList()) else LayoutBackup.snapshot(live.readText())

    fun save(snapshot: LayoutBackup.Snapshot) = atomicWrite(live, LayoutBackup.toJson(snapshot))

    /** Writes a backup file and returns it. [stamp] is injectable for tests. */
    fun backup(snapshot: LayoutBackup.Snapshot, stamp: Long = System.currentTimeMillis()): File {
        val f = File(backupDir(), "layout-$stamp.json")
        atomicWrite(f, LayoutBackup.toJson(snapshot))
        backups().drop(keep).forEach { it.delete() }
        return f
    }

    /** Newest first. */
    fun backups(): List<File> =
        backupDir().listFiles { f -> f.name.matches(Regex("layout-\\d+\\.json")) }.orEmpty()
            .sortedByDescending { it.name.removePrefix("layout-").removeSuffix(".json").toLong() }

    fun restore(file: File): LayoutBackup.Snapshot = LayoutBackup.snapshot(file.readText()).also(::save)

    private fun backupDir() = File(dir, "backups").also { it.mkdirs() }

    private fun atomicWrite(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) { target.delete(); check(tmp.renameTo(target)) { "Could not write ${target.name}" } }
    }
}
