package com.hereliesaz.smartfolders.web

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/** PNG snapshots of web widgets, one per widget id; file mtime is the render time. */
class SnapshotStore(private val dir: File) {
    private fun file(widgetId: String) = File(dir, "${widgetId.filter { it.isLetterOrDigit() || it == '-' }}.png")

    fun lastRendered(widgetId: String): Long? = file(widgetId).takeIf { it.exists() }?.lastModified()

    fun save(widgetId: String, bmp: Bitmap) {
        dir.mkdirs()
        val tmp = File(dir, "tmp-${System.nanoTime()}.png")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        check(tmp.renameTo(file(widgetId).also { it.delete() })) { "Could not store snapshot" }
    }

    fun load(widgetId: String): Bitmap? = file(widgetId).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
}
