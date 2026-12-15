package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class UpdateCheckTest {
    @Test fun parsesVersions() {
        assertEquals(listOf(1, 2, 3), UpdateCheck.parseVersion("v1.2.3"))
        assertEquals(listOf(0, 1, 0, 0), UpdateCheck.parseVersion("0.1.0.0"))
        assertEquals(listOf(2, 0), UpdateCheck.parseVersion("2.0-beta"))
        assertNull(UpdateCheck.parseVersion("nightly")); assertNull(UpdateCheck.parseVersion(""))
    }
    @Test fun comparesNumericallyNotLexically() {
        assertTrue(UpdateCheck.isNewer("0.9.0", "0.10.0"))
        assertTrue(UpdateCheck.isNewer("1.0", "1.0.1"))
        assertFalse(UpdateCheck.isNewer("1.0.1", "1.0")); assertFalse(UpdateCheck.isNewer("1.0.0", "v1.0")); assertFalse(UpdateCheck.isNewer("1.0", "junk"))
    }
    private val json = """{"tag_name":"v0.2.0","name":"Second","html_url":"https://github.com/HereLiesAz/SmartFolders/releases/tag/v0.2.0","draft":false,"prerelease":false,
        "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt"},{"name":"app-release.apk","browser_download_url":"https://x/app.apk"}]}"""
    @Test fun parsesRelease() {
        val r = UpdateCheck.parseRelease(json)!!
        assertEquals("v0.2.0", r.tag); assertEquals("Second", r.name); assertEquals("https://x/app.apk", r.apkUrl)
    }
    @Test fun ignoresDraftsPrereleasesAndGarbage() {
        assertNull(UpdateCheck.parseRelease(json.replace("\"prerelease\":false", "\"prerelease\":true")))
        assertNull(UpdateCheck.parseRelease(json.replace("\"draft\":false", "\"draft\":true")))
        assertNull(UpdateCheck.parseRelease("not json")); assertNull(UpdateCheck.parseRelease("{}"))
    }
    @Test fun rejectsNonHttpsApk() { assertNull(UpdateCheck.parseRelease(json.replace("https://x/app.apk", "http://x/app.apk"))!!.apkUrl) }
    @Test fun notifiesOncePerTag() {
        val r = ReleaseInfo("v0.2.0", "n", "https://u", null)
        assertTrue(UpdateCheck.shouldNotify("0.1.0", r, null))
        assertFalse(UpdateCheck.shouldNotify("0.1.0", r, "v0.2.0"))
        assertFalse(UpdateCheck.shouldNotify("0.2.0", r, null))
        assertTrue(UpdateCheck.shouldNotify("0.1.0", r.copy(tag = "v0.3.0"), "v0.2.0"))
    }
}
