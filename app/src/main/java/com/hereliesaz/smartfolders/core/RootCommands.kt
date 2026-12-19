package com.hereliesaz.smartfolders.core

/** Builds shell lines for root mode (Magisk / KernelSU `su`). Everything interpolated is validated or quoted. */
object RootCommands {
    private val pkgRegex = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
    const val STAGING = "/data/local/tmp/smartfolders"

    fun isValidPackage(p: String) = pkgRegex.matches(p)

    fun uninstall(pkg: String): String {
        require(isValidPackage(pkg)) { "Invalid package name" }
        return "pm uninstall $pkg"
    }

    /** Single-quote for sh; rejects control characters that could break out. */
    fun quote(s: String): String {
        require(s.none { it.isISOControl() }) { "Control characters not allowed" }
        return "'" + s.replace("'", "'\\''") + "'"
    }

    /** Stages APKs where the package manager's SELinux context can read them, installs, cleans up. */
    fun install(pkg: String, apkPaths: List<String>): String {
        require(isValidPackage(pkg)) { "Invalid package name" }
        require(apkPaths.isNotEmpty() && apkPaths.all { it.startsWith("/") && it.endsWith(".apk") }) { "Absolute .apk paths required" }
        val dir = "$STAGING/$pkg"
        // Index prefix keeps same-named APKs from different directories from overwriting each other.
        val staged = apkPaths.mapIndexed { i, p -> "$dir/$i-${p.substringAfterLast('/')}" }
        return buildString {
            append("mkdir -p ${quote(dir)} && ")
            append(apkPaths.indices.joinToString(" && ") { "cp ${quote(apkPaths[it])} ${quote(staged[it])}" })
            append(" && chmod -R a+r ${quote(dir)}")
            append(" && pm install-multiple -r ${staged.joinToString(" ") { quote(it) }}")
            append("; rc=\$?; rm -rf ${quote(dir)}; exit \$rc")
        }
    }
}
