package com.pzlab.dualappinstaller

import android.content.Context
import com.pzlab.dualappinstaller.core.PinnedAppsLogic

/**
 * Persists the ordered pinned package list in SharedPreferences.
 *
 * Only when the preference key has never been written (very first install) is it seeded
 * with Pickle. After that, an empty list or a custom order is honored as the user left it.
 */
class PinnedAppsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<String> {
        if (!prefs.contains(KEY_PINNED)) {
            val seed = PinnedAppsLogic.defaultPinned()
            save(seed)
            return seed
        }
        return PinnedAppsLogic.decode(prefs.getString(KEY_PINNED, ""))
    }

    fun save(pinned: List<String>) {
        prefs.edit().putString(KEY_PINNED, PinnedAppsLogic.encode(pinned)).apply()
    }

    private companion object {
        const val PREFS_NAME = "dualapp_pinned_apps"
        const val KEY_PINNED = "pinned_packages"
    }
}
