package com.pzlab.dualappinstaller.core

/**
 * Parses `cmd package resolve-activity --brief --user <ID> <pkg>`.
 * Example output:
 *   priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
 *   com.pickle.client/.MainActivity
 */
object ResolveActivityParser {
    private val COMPONENT = Regex("""^[A-Za-z0-9_][A-Za-z0-9_.]*(\.[A-Za-z0-9_]+)*/(\.?[A-Za-z0-9_$]+(\.[A-Za-z0-9_$]+)*)$""")

    fun parse(output: String): String? =
        output.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.contains('/') && !it.contains(' ') }
            .lastOrNull { COMPONENT.matches(it) }

    fun isSafeComponent(component: String): Boolean = COMPONENT.matches(component)

    fun isSafePackage(pkg: String): Boolean =
        Regex("""^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+$""").matches(pkg)
}
