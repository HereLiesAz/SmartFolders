package com.hereliesaz.smartfolders.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.hereliesaz.smartfolders.core.Folder
import com.hereliesaz.smartfolders.core.LauncherImport
import com.hereliesaz.smartfolders.core.ZipEntries
import java.io.File
import java.util.UUID

/**
 * Root-free route to the launcher's real folders: Lawnchair's own Backup writes a `.lawnchairbackup` zip whose
 * `launcher.db` is the Launcher3 favorites database. Read-only; the backup file is never modified.
 */
object LawnchairBackupReader {
    private const val DB_ENTRY = "launcher.db"

    /** Call off the main thread. */
    fun read(c: Context, uri: Uri): LawnchairBridge.Result {
        val tmp = File.createTempFile("lawnchair-", ".db", c.cacheDir)
        try {
            val found = c.contentResolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { ZipEntries.extract(i, DB_ENTRY, it) } }
                ?: return LawnchairBridge.Result.Failed("Could not open the file")
            if (!found) return LawnchairBridge.Result.Failed("Not a Lawnchair backup: no $DB_ENTRY inside. Back up with \"Layout and settings\" ticked")
            val rows = runCatching {
                SQLiteDatabase.openDatabase(tmp.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.rawQuery("SELECT _id, title, itemType, container, intent FROM favorites", null).use { q ->
                        buildList { while (q.moveToNext()) add(LauncherImport.Row(q.getLong(0), q.getString(1).orEmpty(), q.getInt(2), q.getLong(3), q.getString(4))) }
                    }
                }
            }.getOrElse { return LawnchairBridge.Result.Failed("Could not read the launcher database: ${it.message?.take(120)}") }
            if (rows.isEmpty()) return LawnchairBridge.Result.Failed("The backup holds no launcher layout")
            return LawnchairBridge.Result.Ok(LauncherImport.folders(rows) { UUID.randomUUID().toString() })
        } finally { tmp.delete() }
    }
}
