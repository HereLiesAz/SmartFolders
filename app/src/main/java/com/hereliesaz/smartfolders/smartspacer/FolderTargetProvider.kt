package com.hereliesaz.smartfolders.smartspacer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.core.graphics.createBitmap
import com.hereliesaz.smartfolders.FolderActivity
import com.hereliesaz.smartfolders.R
import com.hereliesaz.smartfolders.core.SmartspaceCards
import com.hereliesaz.smartfolders.data.Graph
import com.kieronquinn.app.smartspacer.sdk.model.SmartspaceTarget
import com.kieronquinn.app.smartspacer.sdk.model.expanded.ExpandedState
import com.kieronquinn.app.smartspacer.sdk.model.uitemplatedata.Icon
import com.kieronquinn.app.smartspacer.sdk.model.uitemplatedata.TapAction
import com.kieronquinn.app.smartspacer.sdk.model.uitemplatedata.Text
import com.kieronquinn.app.smartspacer.sdk.provider.SmartspacerTargetProvider
import com.kieronquinn.app.smartspacer.sdk.utils.TargetTemplate

/**
 * Shows each folder as an At a Glance card through Smartspacer: tap opens the folder, the expanded card lists its apps as
 * shortcuts. Display and launch only; Smartspacer offers no way to drop an icon onto a card.
 * Registered disabled below API 29 (Smartspacer's own minimum), so nothing here loads on older devices.
 */
class FolderTargetProvider : SmartspacerTargetProvider() {
    override fun getSmartspaceTargets(smartspacerId: String): List<SmartspaceTarget> {
        val ctx = provideContext()
        val pm = ctx.packageManager
        val cards = SmartspaceCards.of(Graph.snapshot(ctx).folders) { runCatching { pm.getApplicationInfo(it, 0) }.isSuccess }
        return cards.map { card ->
            val open = Intent(ctx, FolderActivity::class.java).putExtra(FolderActivity.EXTRA_FOLDER_ID, card.folderId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val shortcuts = card.apps.take(SmartspaceCards.MAX_SHORTCUTS).mapNotNull { pkg ->
                val launch = pm.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return@mapNotNull null
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)) }.getOrDefault(pkg)
                ExpandedState.Shortcuts.Shortcut(label = label, icon = icon(ctx, pkg), intent = launch)
            }
            TargetTemplate.Basic(
                id = "folder_${card.folderId}",
                componentName = ComponentName(ctx, FolderTargetProvider::class.java),
                title = Text(card.title),
                subtitle = Text("${card.count} apps"),
                icon = icon(ctx, card.apps.first()),
                onClick = TapAction(intent = open),
            ).create().apply {
                canBeDismissed = false
                if (shortcuts.isNotEmpty()) expandedState = ExpandedState(shortcuts = ExpandedState.Shortcuts(shortcuts))
            }
        }
    }

    override fun getConfig(smartspacerId: String?): Config = Config(
        label = "SmartFolders",
        description = "Your folders as cards, with their apps one tap away",
        icon = android.graphics.drawable.Icon.createWithResource(provideContext(), R.mipmap.ic_launcher),
    )

    /** Cards are the folders themselves; removing one is done in SmartFolders. */
    override fun onDismiss(smartspacerId: String, targetId: String): Boolean = false

    /** App icons are redrawn at card size: a launcher's full-size bitmap would bloat the binder transaction to Smartspacer. */
    private fun icon(c: Context, pkg: String) = Icon(android.graphics.drawable.Icon.createWithBitmap(bitmap(c, pkg)), shouldTint = false)

    private fun bitmap(c: Context, pkg: String): Bitmap = createBitmap(SIZE, SIZE).also { b ->
        runCatching { c.packageManager.getApplicationIcon(pkg) }.getOrNull()?.let { d -> d.setBounds(0, 0, SIZE, SIZE); d.draw(Canvas(b)) }
    }

    companion object {
        private const val SIZE = 96

        /** Asks Smartspacer to re-read the cards. Safe anywhere; does nothing below API 29 or if Smartspacer is absent. */
        fun refresh(c: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
            runCatching { SmartspacerTargetProvider.notifyChange(c, FolderTargetProvider::class.java) }
        }
    }
}
