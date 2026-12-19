package com.hereliesaz.smartfolders.core

import org.junit.Assert.*
import org.junit.Test

class RootCommandsTest {
    @Test fun uninstallValidatesPackage() {
        assertEquals("pm uninstall com.a.b", RootCommands.uninstall("com.a.b"))
        listOf("a", "com.a;rm -rf /", "com.a b", "", "com..a", "1com.a").forEach { bad -> assertThrows(IllegalArgumentException::class.java) { RootCommands.uninstall(bad) } }
    }
    @Test fun quoteEscapesSingleQuotes() = assertEquals("'it'\\''s'", RootCommands.quote("it's"))
    @Test fun quoteRejectsControlChars() { assertThrows(IllegalArgumentException::class.java) { RootCommands.quote("a\nb") } }
    @Test fun installStagesInstallsAndCleans() {
        val c = RootCommands.install("com.a.b", listOf("/data/user/0/x/base.apk", "/data/user/0/x/split_a.apk"))
        assertTrue(c.contains("pm install-multiple -r '${RootCommands.STAGING}/com.a.b/0-base.apk' '${RootCommands.STAGING}/com.a.b/1-split_a.apk'"))
        assertTrue(c.contains("rm -rf")); assertTrue(c.endsWith("exit \$rc"))
    }
    @Test fun installRejectsRelativeOrNonApk() {
        assertThrows(IllegalArgumentException::class.java) { RootCommands.install("com.a.b", listOf("base.apk")) }
        assertThrows(IllegalArgumentException::class.java) { RootCommands.install("com.a.b", listOf("/x/y.sh")) }
        assertThrows(IllegalArgumentException::class.java) { RootCommands.install("com.a.b", emptyList()) }
    }
}
