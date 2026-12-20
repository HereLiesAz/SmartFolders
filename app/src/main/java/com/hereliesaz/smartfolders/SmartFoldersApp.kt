package com.hereliesaz.smartfolders

import android.app.Application
import com.hereliesaz.smartfolders.data.SmartSyncWorker
import com.hereliesaz.smartfolders.data.UpdateChecker
import com.hereliesaz.smartfolders.web.SnapshotWorker

class SmartFoldersApp : Application() {
    override fun onCreate() { super.onCreate(); SnapshotWorker.schedule(this); UpdateChecker.schedule(this); SmartSyncWorker.schedule(this); SmartSyncWorker.now(this) }
}
