package com.pzlab.dualappinstaller.core

/**
 * Pure rules for the one-off shell command input inside the 실행 로그 panel (v1.0.7).
 * The actual shell run happens in [com.pzlab.dualappinstaller.ShellUserService] as uid=2000.
 */
object CommandConsoleLogic {
    const val HISTORY_LIMIT = 5
    const val TIMEOUT_SECONDS = 15
    const val TIMEOUT_EXIT_CODE = -2
    const val OUTPUT_EMPTY = "(출력 없음)"

    const val NEEDS_SHIZUKU_MESSAGE =
        "Shizuku 셸 서비스가 연결되지 않았습니다. Shizuku 앱에서 서비스를 시작하고 이 앱의 권한을 허용해 주세요."

    /** Compact chips shown when there is no recent history yet. */
    val DEFAULT_SUGGESTIONS = listOf(
        "pm list users",
        "pm list packages --user 0",
        "pm list packages -3 --user 0 | head -20",
    )

    /** Trimmed single-line command, or null when nothing meaningful was entered. */
    fun normalize(raw: String): String? {
        val singleLine = raw.replace('\n', ' ').replace('\r', ' ').trim()
        return singleLine.ifEmpty { null }
    }

    /** Moves [command] to the front, removes duplicates and keeps at most [limit] entries. */
    fun addHistory(history: List<String>, command: String, limit: Int = HISTORY_LIMIT): List<String> {
        val cmd = normalize(command) ?: return history
        return (listOf(cmd) + history.filter { it != cmd }).take(limit.coerceAtLeast(1))
    }

    /** Recent commands for the chips; the default suggestions appear only before any history. */
    fun suggestions(history: List<String>, limit: Int = HISTORY_LIMIT): List<String> {
        val recent = history.mapNotNull { normalize(it) }.distinct().take(limit.coerceAtLeast(1))
        if (recent.isEmpty()) return DEFAULT_SUGGESTIONS.take(limit)
        return recent
    }

    fun encodeHistory(history: List<String>): String =
        history.mapNotNull { normalize(it) }.distinct().take(HISTORY_LIMIT).joinToString("\n")

    fun decodeHistory(raw: String?): List<String> =
        raw.orEmpty().split('\n').mapNotNull { normalize(it) }.distinct().take(HISTORY_LIMIT)

    /** One log block for a finished command: `$ cmd`, `exit=<code>`, then merged stdout/stderr. */
    fun formatEntry(command: String, result: ShellResult): String = buildString {
        append("$ ").append(command).append('\n')
        append("exit=").append(result.exitCode)
        val body = result.output.trim()
        if (result.exitCode == TIMEOUT_EXIT_CODE && !body.contains("시간 초과")) {
            append(" (시간 초과 ${TIMEOUT_SECONDS}초)")
        }
        append('\n')
        append(body.ifEmpty { OUTPUT_EMPTY })
    }

    /** Appends a block below earlier output without losing it. */
    fun appendLog(existing: String, entry: String): String {
        val prev = existing.trimEnd()
        return if (prev.isBlank()) entry else "$prev\n\n$entry"
    }
}
