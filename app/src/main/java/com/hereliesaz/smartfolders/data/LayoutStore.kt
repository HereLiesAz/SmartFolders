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

    /**
     * Never throws on a bad file. An unreadable or newer-version layout is moved aside to
     * `layout.corrupt-<time>.json` (kept, not deleted) and the newest readable backup is used instead.
     */
    fun load(): LayoutBackup.Snapshot {
        if (!live.exists()) return LayoutBackup.Snapshot(emptyList())
        return runCatching { LayoutBackup.snapshot(live.readText()) }.getOrElse {
            runCatching { AtomicFile.move(live, File(dir, "layout.corrupt-${System.currentTimeMillis()}.json")) }
            backups().firstNotNullOfOrNull { b -> runCatching { LayoutBackup.snapshot(b.readText()) }.getOrNull() }
                ?: LayoutBackup.Snapshot(emptyList())
        }
    }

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

    /** Replaces the live layout with [file]'s; the layout being replaced is backed up first. */
    fun restore(file: File): LayoutBackup.Snapshot {
        val restored = LayoutBackup.snapshot(file.readText())
        if (live.exists()) runCatching { backup(load()) }
        return restored.also(::save)
    }

    private fun backupDir() = File(dir, "backups").also { it.mkdirs() }

    private fun atomicWrite(target: File, text: String) = AtomicFile.write(target, text)
}
