package com.hereliesaz.smartfolders.core

/** What the first screen lists: folders and areas together, latest saved first. Pure. */
object Recents {
    sealed interface Entry {
        val id: String
        val name: String
        val itemCount: Int
        val updatedAt: Long
    }

    data class FolderEntry(val folder: Folder) : Entry {
        override val id get() = folder.id
        override val name get() = folder.name
        override val itemCount get() = folder.items.size
        override val updatedAt get() = folder.updatedAt
    }

    data class AreaEntry(val area: Area) : Entry {
        override val id get() = area.id
        override val name get() = area.name
        override val itemCount get() = area.items.size
        override val updatedAt get() = area.updatedAt
    }

    /**
     * Newest change first. Entries with no recorded time (saved before it was tracked) keep a
     * stable order: the later in the layout, the nearer the top.
     */
    fun order(s: LayoutBackup.Snapshot): List<Entry> {
        val all: List<Entry> = s.folders.map(::FolderEntry) + s.areas.map(::AreaEntry)
        return all.withIndex().sortedWith(compareByDescending<IndexedValue<Entry>> { it.value.updatedAt }.thenByDescending { it.index }).map { it.value }
    }

    /** Stamps [now] on every top-level folder or area that is new or changed in [next] compared with [prev]. */
    fun stamp(prev: LayoutBackup.Snapshot, next: LayoutBackup.Snapshot, now: Long): LayoutBackup.Snapshot {
        val oldFolders = prev.folders.associateBy { it.id }
        val oldAreas = prev.areas.associateBy { it.id }
        return LayoutBackup.Snapshot(
            next.folders.map { f -> if (oldFolders[f.id]?.copy(updatedAt = 0) == f.copy(updatedAt = 0)) f else f.copy(updatedAt = now) },
            next.areas.map { a -> if (oldAreas[a.id]?.copy(updatedAt = 0) == a.copy(updatedAt = 0)) a else a.copy(updatedAt = now) },
        )
    }
}
