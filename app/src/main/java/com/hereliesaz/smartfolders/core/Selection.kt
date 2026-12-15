package com.hereliesaz.smartfolders.core

/** Multi-select state for the app picker. Immutable; every operation returns a new state. */
data class Selection(val picked: Set<String> = emptySet()) {
    fun toggle(pkg: String) = copy(picked = if (pkg in picked) picked - pkg else picked + pkg)
    fun addAll(pkgs: Collection<String>) = copy(picked = picked + pkgs)
    fun clear() = Selection()
    operator fun contains(pkg: String) = pkg in picked

    /** Case-insensitive label/package filter; blank query returns everything. */
    companion object {
        fun filter(apps: List<AppInfo>, query: String): List<AppInfo> {
            val q = query.trim().lowercase()
            return if (q.isEmpty()) apps else apps.filter { q in it.label.lowercase() || q in it.packageName.lowercase() }
        }
    }
}
