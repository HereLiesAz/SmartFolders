package com.hereliesaz.smartfolders.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.work.*
import com.hereliesaz.smartfolders.core.ReleaseInfo
import com.hereliesaz.smartfolders.core.UpdateCheck
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/** Checks GitHub Releases for a newer build and leaves a notification. Sends no user data. */
object UpdateChecker {
    private const val LATEST = "https://api.github.com/repos/HereLiesAz/SmartFolders/releases/latest"
    private const val CHANNEL = "updates"
    private const val NOTIFICATION_ID = 0x5F02
    private const val WORK = "update-check"

    sealed interface Outcome {
        data object UpToDate : Outcome
        data class Available(val release: ReleaseInfo) : Outcome
        data class Failed(val reason: String) : Outcome
    }

    private fun prefs(c: Context) = c.getSharedPreferences("updates", Context.MODE_PRIVATE)
    fun autoEnabled(c: Context) = prefs(c).getBoolean("auto", true)
    fun setAuto(c: Context, on: Boolean) { prefs(c).edit { putBoolean("auto", on) }; if (on) schedule(c) else WorkManager.getInstance(c).cancelUniqueWork(WORK) }

    fun currentVersion(c: Context): String = c.packageManager.getPackageInfo(c.packageName, 0).versionName.orEmpty()

    /** Network call: run off the main thread. No release published (404) counts as up to date. */
    fun check(c: Context): Outcome {
        val conn = URL(LATEST).openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 10_000; conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "SmartFolders-update-check")
            when (conn.responseCode) {
                404 -> Outcome.UpToDate
                200 -> {
                    val rel = UpdateCheck.parseRelease(conn.inputStream.use { it.readBytes().toString(Charsets.UTF_8) })
                    if (rel != null && UpdateCheck.isNewer(currentVersion(c), rel.tag)) Outcome.Available(rel) else Outcome.UpToDate
                }
                else -> Outcome.Failed("GitHub answered ${conn.responseCode}")
            }
        } catch (e: Exception) { Outcome.Failed(e.message ?: "Network error") } finally { conn.disconnect() }
    }

    /** Posts the notification once per release tag. Returns true if one was posted. */
    fun notifyIfNew(c: Context, release: ReleaseInfo): Boolean {
        if (!UpdateCheck.shouldNotify(currentVersion(c), release, prefs(c).getString("notified", null))) return false
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 0, Intent(Intent.ACTION_VIEW, release.pageUrl.toUri()), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Smart Folders ${release.tag} is available")
            .setContentText("You have ${currentVersion(c)}. Tap to see what's new.")
            .setContentIntent(open).setAutoCancel(true).build()
        NotificationManagerCompat.from(c).notify(NOTIFICATION_ID, n)
        prefs(c).edit { putString("notified", release.tag) }
        return true
    }

    fun schedule(c: Context) {
        if (!autoEnabled(c)) return
        val req = PeriodicWorkRequestBuilder<UpdateWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (!UpdateChecker.autoEnabled(applicationContext)) return Result.success()
        return when (val o = UpdateChecker.check(applicationContext)) {
            is UpdateChecker.Outcome.Available -> { UpdateChecker.notifyIfNew(applicationContext, o.release); Result.success() }
            UpdateChecker.Outcome.UpToDate -> Result.success()
            is UpdateChecker.Outcome.Failed -> Result.retry()
        }
    }
}
