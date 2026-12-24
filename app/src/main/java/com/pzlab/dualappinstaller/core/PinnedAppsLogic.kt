package com.pzlab.dualappinstaller.core

/**
 * Pure pin-list and ordering logic for the app list.
 *
 * The pinned list is an ordered list of package names persisted as-is. Pinned apps are shown
 * first in that exact custom order; every other app follows sorted by label
 * (case-insensitive), then package name.
 */
object PinnedAppsLogic {

    /** Seed used only when the preference has never been written (very first install). */
    fun defaultPinned(): List<String> = listOf(PICKLE_PACKAGE)

    /** Serializes the pinned list for SharedPreferences (one package per line). */
    fun encode(pinned: List<String>): String =
        pinned.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("\n")

    /** Parses a stored value; blank entries and duplicates are dropped, order is kept. */
    fun decode(stored: String?): List<String> =
        stored.orEmpty()
            .split('\n')
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    fun isPinned(pinned: List<String>, pkg: String): Boolean = pinned.contains(pkg)

    /** Pin if not pinned, unpin if pinned. Newly pinned apps go to the end of the pinned list. */
    fun togglePin(pinned: List<String>, pkg: String): List<String> =
        if (pinned.contains(pkg)) pinned.filterNot { it == pkg } else pinned + pkg

    /** Adds [pkg] to the end of the pinned list if it is not there yet (idempotent). */
    fun pin(pinned: List<String>, pkg: String): List<String> =
        if (pinned.contains(pkg)) pinned else pinned + pkg

    /**
     * Removes [pkg] from the pinned list (no-op when absent).
     * Used only for manual unpin via the ★ toggle; deleting an app keeps it pinned.
     */
    fun unpin(pinned: List<String>, pkg: String): List<String> =
        pinned.filterNot { it == pkg }

    /** Moves [pkg] one slot toward the top. No-op at the first position or when absent. */
    fun moveUp(pinned: List<String>, pkg: String): List<String> {
        val index = pinned.indexOf(pkg)
        if (index <= 0) return pinned
        val result = pinned.toMutableList()
        val above = result[index - 1]
        result[index - 1] = result[index]
        result[index] = above
        return result
    }

    /** Moves [pkg] one slot toward the bottom. No-op at the last position or when absent. */
    fun moveDown(pinned: List<String>, pkg: String): List<String> {
        val index = pinned.indexOf(pkg)
        if (index < 0 || index >= pinned.size - 1) return pinned
        val result = pinned.toMutableList()
        val below = result[index + 1]
        result[index + 1] = result[index]
        result[index] = below
        return result
    }

    fun canMoveUp(pinned: List<String>, pkg: String): Boolean = pinned.indexOf(pkg) > 0

    fun canMoveDown(pinned: List<String>, pkg: String): Boolean {
        val index = pinned.indexOf(pkg)
        return index >= 0 && index < pinned.size - 1
    }

    /** Pinned apps in the exact custom order, then the remaining apps alphabetically. */
    fun sortApps(apps: List<AppEntry>, pinned: List<String>): List<AppEntry> {
        if (apps.isEmpty()) return emptyList()
        val byPackage = apps.associateBy { it.packageName }
        val pinnedApps = pinned.asSequence()
            .distinct()
            .mapNotNull { byPackage[it] }
            .toList()
        val pinnedSet = pinned.toSet()
        val rest = apps
            .filter { it.packageName !in pinnedSet }
            .sortedWith(
                compareBy<AppEntry> { it.label.lowercase() }
                    .thenBy { it.packageName }
            )
        return pinnedApps + rest
    }

    /** Applies the search filter while keeping the pinned-first custom order. */
    fun filterApps(sorted: List<AppEntry>, query: String): List<AppEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return sorted
        return sorted.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    /** Sort and filter in one step: pinned apps keep their custom order in the results. */
    fun visibleApps(apps: List<AppEntry>, pinned: List<String>, query: String): List<AppEntry> =
        filterApps(sortApps(apps, pinned), query)
}
