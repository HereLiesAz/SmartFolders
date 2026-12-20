package com.hereliesaz.smartfolders.probe

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.DragEvent
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import com.hereliesaz.smartfolders.core.ProbeLog

/**
 * Diagnostic. Floats a small touchable window over everything and prints every global drag it is offered
 * (mime types on start; the clip's intent/text/uri on drop). Drag an app icon out of the launcher's drawer onto
 * it: if lines appear, a window of ours can receive launcher drops. Tap the window to close it.
 */
class DropProbeService : Service() {
    private var view: TextView? = null
    private val log = ProbeLog(14)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (view == null) show()
        return START_NOT_STICKY
    }

    private fun show() {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        val wm = getSystemService(WindowManager::class.java)
        val d = resources.displayMetrics.density
        val tv = TextView(this).apply {
            setBackgroundColor(0xE6000000.toInt()); setTextColor(Color.WHITE); textSize = 9f; typeface = Typeface.MONOSPACE
            setPadding((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt())
            text = HEADER
            setOnClickListener { stopSelf() }
            setOnDragListener { _, e -> onDrag(e); true }
        }
        val lp = WindowManager.LayoutParams(
            (240 * d).toInt(), (260 * d).toInt(), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        wm.addView(tv, lp)
        view = tv
    }

    private fun onDrag(e: DragEvent) {
        when (e.action) {
            DragEvent.ACTION_DRAG_STARTED -> note("STARTED " + (0 until (e.clipDescription?.mimeTypeCount ?: 0)).joinToString { e.clipDescription.getMimeType(it) }.ifEmpty { "(no clip description)" })
            DragEvent.ACTION_DRAG_ENTERED -> note("ENTERED")
            DragEvent.ACTION_DRAG_EXITED -> note("EXITED")
            DragEvent.ACTION_DROP -> {
                note("DROP")
                val clip = e.clipData
                if (clip == null) note("  no clip data")
                else for (i in 0 until clip.itemCount) clip.getItemAt(i).let { note("  item$i intent=${it.intent?.toUri(0)} text=${it.text} uri=${it.uri}") }
            }
            DragEvent.ACTION_DRAG_ENDED -> note("ENDED result=${e.result}")
            else -> {} // LOCATION floods the readout
        }
    }

    private fun note(line: String) { Log.d(TAG, line); log.add(line); view?.text = HEADER + "\n" + log.text() }

    override fun onDestroy() {
        view?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        view = null
        super.onDestroy()
    }

    private companion object {
        const val TAG = "DropProbe"
        const val HEADER = "DROP PROBE: drag an app here from the launcher's drawer. Tap to close."
    }
}
