package com.hereliesaz.smartfolders

import android.app.Application
import com.hereliesaz.smartfolders.web.SnapshotWorker

class SmartFoldersApp : Application() {
    override fun onCreate() { super.onCreate(); SnapshotWorker.schedule(this) }
}
