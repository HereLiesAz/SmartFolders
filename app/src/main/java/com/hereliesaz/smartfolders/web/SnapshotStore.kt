package com.hereliesaz.smartfolders.web

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.hereliesaz.smartfolders.data.AtomicFile
import java.io.File

/** PNG snapshots of web widgets, one per widget id; file mtime is the render time. */
class SnapshotStore(private val dir: File) {
    private fun name(widgetId: String) = "${widgetId.filter { it.isLetterOrDigit() || it == '-' }}.png"
    private fun file(widgetId: String) = File(dir, name(widgetId))

    fun lastRendered(widgetId: String): Long? = file(widgetId).takeIf { it.exists() }?.lastModified()

    /** Replaces the snapshot in one step: readers see the old image or the new one, never none. */
    fun save(widgetId: String, bmp: Bitmap) {
        dir.mkdirs()
        val tmp = File(dir, "tmp-${System.nanoTime()}.png")
        try {
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            AtomicFile.move(tmp, file(widgetId))
        } finally { tmp.delete() }
    }

    fun load(widgetId: String): Bitmap? = file(widgetId).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    /** Deletes snapshots (and stray temp files) for every widget not in [keep]. */
    fun retain(keep: Collection<String>) {
        val names = keep.map(::name).toSet()
        dir.listFiles().orEmpty().filter { it.isFile && (it.name !in names || it.name.startsWith("tmp-")) }.forEach { it.delete() }
    }
}
