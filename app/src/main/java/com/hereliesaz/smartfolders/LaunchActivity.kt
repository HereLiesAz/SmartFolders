package com.hereliesaz.smartfolders

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.net.toUri

/** Trampoline for home-widget taps: launches an app, a shortcut intent or a folder, then vanishes. */
class LaunchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target: Intent? = when {
            intent.hasExtra(EXTRA_FOLDER) -> Intent(this, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, intent.getStringExtra(EXTRA_FOLDER))
            intent.hasExtra(EXTRA_URI) -> runCatching { Intent.parseUri(intent.getStringExtra(EXTRA_URI), 0) }.getOrNull()
            intent.hasExtra(EXTRA_PKG) -> packageManager.getLaunchIntentForPackage(intent.getStringExtra(EXTRA_PKG).orEmpty())
            else -> null
        }
        target?.let { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        finish()
    }

    companion object { const val EXTRA_PKG = "pkg"; const val EXTRA_URI = "uri"; const val EXTRA_FOLDER = "folder" }
}
