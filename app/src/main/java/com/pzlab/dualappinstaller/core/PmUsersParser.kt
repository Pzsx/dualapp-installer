package com.pzlab.dualappinstaller.core

/** Parses `pm list users` and picks the Samsung DUAL_APP (dual messenger) user. */
object PmUsersParser {
    // Android's ICU regex engine rejects an unescaped `}` outside a character class, so the
    // closing brace must be escaped (`\}`). Keep `}` literal inside `[...]` and exclude line
    // breaks so one UserInfo entry can never span lines.
    private val USER_REGEX = Regex("""UserInfo\{(\d+):([^:}\r\n]*):([^}\r\n]*)\}""")

    fun parse(output: String): List<AndroidUser> =
        USER_REGEX.findAll(output).map { match ->
            AndroidUser(
                id = match.groupValues[1].toIntOrNull() ?: -1,
                name = match.groupValues[2].trim(),
                flags = match.groupValues[3].trim(),
            )
        }.filter { it.id >= 0 }.toList()

    fun isDualApp(user: AndroidUser): Boolean = user.name.contains("DUAL_APP", ignoreCase = true)

    /**
     * Selectable secondary users: excludes owner (0) and Secure Folder (150).
     * DUAL_APP users come first, then ascending user id.
     */
    fun candidates(users: List<AndroidUser>): List<AndroidUser> =
        users.filter { it.id != 0 && it.id != 150 }
            .sortedWith(compareBy({ if (isDualApp(it)) 0 else 1 }, { it.id }))

    /** DUAL_APP first; fallback to the first secondary user (e.g. Island user 10); null if none. */
    fun defaultSelection(candidates: List<AndroidUser>): AndroidUser? =
        candidates.firstOrNull { isDualApp(it) } ?: candidates.firstOrNull()

    fun chips(candidates: List<AndroidUser>): List<UserChip> =
        candidates.map {
            UserChip(
                id = it.id,
                name = it.name.ifBlank { "user ${it.id}" },
                isDualApp = isDualApp(it),
                isWorkProfile = WorkProfileLogic.isManagedProfileUser(it),
                isGuest = GuestModeLogic.isGuestUser(it),
            )
        }
}
