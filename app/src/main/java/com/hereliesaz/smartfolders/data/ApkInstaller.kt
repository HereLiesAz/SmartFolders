package com.hereliesaz.smartfolders.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.hereliesaz.smartfolders.core.ApkEntry

/** Installs backed-up APKs through a PackageInstaller session; the system asks the user to confirm. */
class ApkInstaller(private val context: Context, private val backup: ApkBackup) {
    fun install(entry: ApkEntry) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(entry.packageName)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            entry.files.forEach { name ->
                val f = backup.file(entry, name)
                f.inputStream().use { input -> session.openWrite(name, 0, f.length()).use { out -> input.copyTo(out); session.fsync(out) } }
            }
            val pi = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallResultReceiver::class.java).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(pi.intentSender)
        }
    }

    fun installAll(entries: List<ApkEntry>) = entries.forEach(::install)
}

/** Forwards the installer's "needs user confirmation" step to the UI. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
