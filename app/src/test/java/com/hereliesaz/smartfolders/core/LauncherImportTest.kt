package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class LauncherImportTest {
    private val out = """
Row: 0 _id=1, title=Google, itemType=2, container=-100, intent=NULL
Row: 1 _id=2, title=Chrome, itemType=0, container=1, intent=#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;launchFlags=0x10200000;component=com.android.chrome/com.google.android.apps.chrome.Main;end
Row: 2 _id=3, title=Maps, itemType=0, container=1, intent=#Intent;action=android.intent.action.MAIN;component=com.google.android.apps.maps/com.google.android.maps.MapsActivity;end
Row: 3 _id=4, title=Work, stuff, itemType=2, container=-100, intent=NULL
Row: 4 _id=5, title=Slack, itemType=0, container=4, intent=#Intent;component=com.Slack/com.Slack.MainActivity;end
Row: 5 _id=6, title=Dup, itemType=0, container=1, intent=#Intent;component=com.android.chrome/x.Y;end
Row: 6 _id=7, title=Empty, itemType=2, container=-100, intent=NULL
Row: 7 _id=8, title=Clock, itemType=0, container=-100, intent=#Intent;component=com.google.android.deskclock/x.Y;end
""".trimIndent()

    @Test fun parsesRowsIncludingCommasInTitles() {
        val rows = LauncherImport.parse(out)
        assertEquals(8, rows.size)
        assertEquals("Work, stuff", rows.first { it.id == 4L }.title)
        assertNull(rows.first().intent)
        assertEquals(-100L, rows.first().container)
    }
    @Test fun packageFromComponentOrPackage() {
        assertEquals("com.android.chrome", LauncherImport.packageOf("#Intent;component=com.android.chrome/a.B;end"))
        assertEquals("com.x.y", LauncherImport.packageOf("#Intent;package=com.x.y;end"))
        assertNull(LauncherImport.packageOf("#Intent;end")); assertNull(LauncherImport.packageOf(null))
    }
    @Test fun buildsFoldersSkipsEmptyAndDedupes() {
        var n = 0
        val f = LauncherImport.folders(LauncherImport.parse(out)) { "id${n++}" }
        assertEquals(listOf("Google", "Work, stuff"), f.map { it.name })
        assertEquals(listOf("com.android.chrome", "com.google.android.apps.maps"), f[0].items.map { (it as FolderItem.App).packageName })
        assertFalse(f.any { it.autoName })
    }
    @Test fun garbageLinesIgnored() = assertTrue(LauncherImport.parse("No result found.\nRow: x\n\n").isEmpty())
    @Test fun freshDropsDuplicates() {
        val a = Folder("a", "Google", false, listOf(FolderItem.App("p")))
        assertTrue(LauncherImport.fresh(listOf(a.copy(id = "z")), listOf(a)).isEmpty())
        assertEquals(1, LauncherImport.fresh(listOf(a.copy(id = "z", items = listOf(FolderItem.App("q")))), listOf(a)).size)
    }
}
