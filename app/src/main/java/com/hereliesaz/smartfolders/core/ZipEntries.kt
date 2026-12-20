package com.hereliesaz.smartfolders.core

import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipInputStream

/** Pulls one named entry out of a zip stream, e.g. `launcher.db` from a `.lawnchairbackup`. */
object ZipEntries {
    /** Copies entry [name] to [out]; false if the archive has no such entry. Reads sequentially, so it works on content-URI streams. */
    fun extract(zip: InputStream, name: String, out: OutputStream): Boolean {
        ZipInputStream(zip).use { z ->
            while (true) {
                val e = z.nextEntry ?: return false
                if (!e.isDirectory && e.name == name) { z.copyTo(out); return true }
            }
        }
    }
}
