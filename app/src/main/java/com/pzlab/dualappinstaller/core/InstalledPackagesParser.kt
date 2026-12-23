package com.pzlab.dualappinstaller.core

/** Parses `pm list packages --user <ID>` output into a set of package names. */
object InstalledPackagesParser {
    fun parse(output: String): Set<String> =
        output.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim().substringBefore(' ') }
            .filter { it.isNotEmpty() }
            .toSet()
}
