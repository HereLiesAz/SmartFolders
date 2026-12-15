package com.hereliesaz.smartfolders.data

import android.content.Context
import androidx.core.content.edit
import java.util.concurrent.TimeUnit

/** Optional root via the `su` that Magisk or KernelSU provides. The manager shows its own grant prompt on first use. */
object RootShell {
    data class Result(val exitCode: Int, val output: String) { val ok get() = exitCode == 0 }

    fun run(command: String, timeoutSec: Long = 60): Result = runCatching {
        val p = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) { p.destroyForcibly(); Result(-1, "timeout") } else Result(p.exitValue(), out.trim())
    }.getOrElse { Result(-1, it.message.orEmpty()) }

    /** True only if su answers and reports uid 0 (i.e. the user granted it). */
    fun available(): Boolean = run("id -u", 15).let { it.ok && it.output.lines().last().trim() == "0" }
}

object RootPrefs {
    private const val KEY = "use_root"
    private fun p(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun enabled(c: Context) = p(c).getBoolean(KEY, false)
    fun set(c: Context, v: Boolean) = p(c).edit { putBoolean(KEY, v) }
}
