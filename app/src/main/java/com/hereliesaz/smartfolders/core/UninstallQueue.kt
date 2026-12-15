package com.hereliesaz.smartfolders.core

/**
 * Android has no silent uninstall: each app needs its own system confirmation. This walks a
 * list one app at a time and records which were actually removed.
 */
data class UninstallQueue(
    val pending: List<String>,
    val removed: List<String> = emptyList(),
    val kept: List<String> = emptyList(),
) {
    val current: String? get() = pending.firstOrNull()
    val done: Boolean get() = pending.isEmpty()

    fun advance(wasRemoved: Boolean): UninstallQueue {
        val head = current ?: return this
        return copy(pending = pending.drop(1), removed = if (wasRemoved) removed + head else removed, kept = if (wasRemoved) kept else kept + head)
    }

    companion object {
        /** Drops this app, system apps and duplicates; keeps order. */
        fun of(pkgs: List<String>, self: String, isSystem: (String) -> Boolean) =
            UninstallQueue(pkgs.distinct().filter { it != self && !isSystem(it) })
    }
}
