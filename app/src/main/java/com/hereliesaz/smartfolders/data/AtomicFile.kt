package com.hereliesaz.smartfolders.data

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Crash-safe file replacement: the target is either the old content or the new, never absent or partial. */
object AtomicFile {
    fun write(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        try { tmp.writeText(text); move(tmp, target) } finally { tmp.delete() }
    }

    /** Moves [from] over [to] in one step where the filesystem allows it. */
    fun move(from: File, to: File) {
        try { Files.move(from.toPath(), to.toPath(), ATOMIC_MOVE, REPLACE_EXISTING) }
        catch (e: AtomicMoveNotSupportedException) { Files.move(from.toPath(), to.toPath(), REPLACE_EXISTING) }
    }
}
