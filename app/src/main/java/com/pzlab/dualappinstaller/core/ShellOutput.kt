package com.pzlab.dualappinstaller.core

/**
 * Wire format between [ShellUserService] (running as uid=2000 shell) and the app.
 * First line is `__EXIT__:<code>`, the rest is the merged stdout + stderr text.
 */
object ShellOutput {
    const val EXIT_PREFIX = "__EXIT__:"

    fun encode(exitCode: Int, output: String): String = "$EXIT_PREFIX$exitCode\n$output"

    fun decode(raw: String?): ShellResult {
        val text = raw ?: return ShellResult(-1, "")
        val newline = text.indexOf('\n')
        val first = if (newline >= 0) text.substring(0, newline) else text
        if (!first.startsWith(EXIT_PREFIX)) return ShellResult(-1, text)
        val code = first.removePrefix(EXIT_PREFIX).trim().toIntOrNull() ?: -1
        val body = if (newline >= 0) text.substring(newline + 1) else ""
        return ShellResult(code, body)
    }
}
