package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class SmartSyncTest {
    private fun app(p: String, c: AppCategory) = AppInfo(p, p, c)
    private val apps = listOf(app("g1", AppCategory.GAME), app("g2", AppCategory.GAME), app("m1", AppCategory.AUDIO), app("x", AppCategory.OTHER))
    private fun pkgs(f: Folder) = f.items.filterIsInstance<FolderItem.App>().map { it.packageName }

    @Test fun addsOnlyMatchingCategory() {
        val out = SmartSync.apply(listOf(Folder("f", "Games", smart = SmartRule(AppCategory.GAME))), apps).single()
        assertEquals(listOf("g1", "g2"), pkgs(out))
    }

    @Test fun keepsWhatIsThereAndIsIdempotent() {
        val f = Folder("f", "Games", items = listOf(FolderItem.App("m1"), FolderItem.App("g1")), smart = SmartRule(AppCategory.GAME))
        val once = SmartSync.apply(listOf(f), apps)
        assertEquals(listOf("m1", "g1", "g2"), pkgs(once.single()))
        assertEquals(once, SmartSync.apply(once, apps))
    }

    @Test fun excludedAppsStayOut() {
        val f = Folder("f", "Games", smart = SmartRule(AppCategory.GAME, setOf("g1")))
        assertEquals(listOf("g2"), pkgs(SmartSync.apply(listOf(f), apps).single()))
    }

    @Test fun folderWithoutRuleIsUntouched() {
        val f = Folder("f", "Plain", items = listOf(FolderItem.App("m1")))
        assertSame(f, SmartSync.apply(listOf(f), apps).single())
    }

    @Test fun nestedSmartFolderIsFilled() {
        val inner = Folder("in", "Games", smart = SmartRule(AppCategory.GAME))
        val outer = Folder("out", "All", items = listOf(FolderItem.Sub(inner)))
        val sub = SmartSync.apply(listOf(outer), apps).single().items.single() as FolderItem.Sub
        assertEquals(listOf("g1", "g2"), pkgs(sub.folder))
    }

    @Test fun excludeRemembersOnlyForSmartFolders() {
        val smart = Folder("f", "G", smart = SmartRule(AppCategory.GAME))
        assertEquals(setOf("g1"), SmartSync.exclude(smart, "g1").smart!!.excluded)
        val plain = Folder("p", "P")
        assertSame(plain, SmartSync.exclude(plain, "g1"))
    }

    @Test fun otherCategoryRuleIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { SmartRule(AppCategory.OTHER) }
    }

    @Test fun ruleSurvivesBackupAndLegacyBackupsLoadWithout() {
        val f = Folder("f", "G", smart = SmartRule(AppCategory.VIDEO, setOf("a", "b")))
        assertEquals(f.smart, LayoutBackup.fromJson(LayoutBackup.toJson(listOf(f))).single().smart)
        // A pre-rule backup has no "smart" key at all (key order in org.json is unspecified, so remove it structurally).
        val o = org.json.JSONObject(LayoutBackup.toJson(listOf(Folder("f", "G"))))
        o.getJSONArray("folders").getJSONObject(0).remove("smart")
        val legacy = o.toString()
        assertNull(LayoutBackup.fromJson(legacy).single().smart)
    }

    @Test fun damagedRuleDropsTheRuleNotTheFolder() {
        val json = LayoutBackup.toJson(listOf(Folder("f", "G", smart = SmartRule(AppCategory.GAME)))).replace("\"GAME\"", "\"BOGUS\"")
        val back = LayoutBackup.fromJson(json).single()
        assertNull(back.smart); assertEquals("G", back.name)
    }
}
