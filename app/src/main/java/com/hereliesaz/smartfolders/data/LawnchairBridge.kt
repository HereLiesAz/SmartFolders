package com.hereliesaz.smartfolders.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import com.hereliesaz.smartfolders.core.Folder
import com.hereliesaz.smartfolders.core.LauncherImport
import com.hereliesaz.smartfolders.core.RootCommands
import java.util.UUID

/**
 * Integration with Lawnchair (and other Launcher3 forks). Lawnchair guards its layout provider with a
 * signature-level permission, so reading its folders needs root (Magisk / KernelSU `su`). Read-only.
 */
object LawnchairBridge {
    val PACKAGES = listOf("app.lawnchair", "app.lawnchair.nightly", "app.lawnchair.play", "app.lawnchair.debug", "app.lawnchair.nightly.debug", "app.lawnchair.play.debug")

    fun installed(c: Context): String? = PACKAGES.firstOrNull { p -> runCatching { c.packageManager.getPackageInfo(p, 0) }.isSuccess }

    fun isDefaultLauncher(c: Context): Boolean {
        val home = c.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        return home?.activityInfo?.packageName in PACKAGES
    }

    /** Opens Lawnchair's own settings screen via its documented deep link. */
    fun openSettings(c: Context, pkg: String) =
        runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, "lawnchair://settings/".toUri()).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    sealed interface Result {
        data class Ok(val folders: List<Folder>, val skippedRows: Int = 0) : Result
        data class Failed(val reason: String) : Result
    }

    /** Runs `content query` as root against Lawnchair's favorites table and builds folders. Call off the main thread. */
    fun readFolders(pkg: String): Result {
        if (!RootCommands.isValidPackage(pkg)) return Result.Failed("Unexpected launcher package")
        if (!RootShell.available()) return Result.Failed("Root was not granted")
        val r = RootShell.run("content query --uri content://$pkg.settings/favorites --projection ${LauncherImport.PROJECTION}", 30)
        if (!r.ok) return Result.Failed("Could not read the launcher layout: ${r.output.take(120)}")
        val parsed = LauncherImport.parseCounted(r.output)
        if (parsed.rows.isEmpty()) return Result.Failed("The launcher returned no rows")
        return Result.Ok(LauncherImport.folders(parsed.rows) { UUID.randomUUID().toString() }, parsed.skipped)
    }
}
