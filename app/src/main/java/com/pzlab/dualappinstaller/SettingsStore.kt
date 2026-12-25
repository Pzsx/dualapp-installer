package com.pzlab.dualappinstaller

import android.content.Context
import com.pzlab.dualappinstaller.core.CommandConsoleLogic

/**
 * Behaviour toggles edited on the ⚙ settings screen, stored in SharedPreferences.
 * Defaults match the v1.0.3 behaviour: installing pins automatically, deleting keeps the pin,
 * and the bottom log panel is hidden.
 */
data class AppSettings(
    val autoPinOnInstall: Boolean = true,
    val autoUnpinOnDelete: Boolean = false,
    val showLogPanel: Boolean = false,
)

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        autoPinOnInstall = prefs.getBoolean(KEY_AUTO_PIN_ON_INSTALL, true),
        autoUnpinOnDelete = prefs.getBoolean(KEY_AUTO_UNPIN_ON_DELETE, false),
        showLogPanel = prefs.getBoolean(KEY_SHOW_LOG_PANEL, false),
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_AUTO_PIN_ON_INSTALL, settings.autoPinOnInstall)
            .putBoolean(KEY_AUTO_UNPIN_ON_DELETE, settings.autoUnpinOnDelete)
            .putBoolean(KEY_SHOW_LOG_PANEL, settings.showLogPanel)
            .apply()
    }

    // --- Work profile ownership (v1.0.5) ---

    /** User id of the work profile this app created and may remove; null when none/unknown. */
    fun loadOwnedWorkProfileId(): Int? =
        prefs.getInt(KEY_WORK_PROFILE_OWNED_ID, NO_PROFILE_ID).takeIf { it != NO_PROFILE_ID }

    fun saveOwnedWorkProfileId(id: Int?) {
        val editor = prefs.edit()
        if (id == null) editor.remove(KEY_WORK_PROFILE_OWNED_ID) else editor.putInt(KEY_WORK_PROFILE_OWNED_ID, id)
        editor.apply()
    }

    /**
     * Set when provisioning returned RESULT_OK and the new profile id has not been detected yet
     * (e.g. the process was killed during the system provisioning screen). The next refresh
     * that finds the work profile claims it as ours.
     */
    fun isWorkProfileOwnershipPending(): Boolean =
        prefs.getBoolean(KEY_WORK_PROFILE_OWNED_PENDING, false)

    fun setWorkProfileOwnershipPending(pending: Boolean) {
        prefs.edit().putBoolean(KEY_WORK_PROFILE_OWNED_PENDING, pending).apply()
    }

    // --- Console command history (v1.0.7) ---

    /** Recent one-off shell commands typed into the 실행 로그 panel (newest first, max 5). */
    fun loadCommandHistory(): List<String> =
        CommandConsoleLogic.decodeHistory(prefs.getString(KEY_COMMAND_HISTORY, null))

    fun saveCommandHistory(history: List<String>) {
        prefs.edit()
            .putString(KEY_COMMAND_HISTORY, CommandConsoleLogic.encodeHistory(history))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "dualapp_settings"
        const val KEY_AUTO_PIN_ON_INSTALL = "auto_pin_on_install"
        const val KEY_AUTO_UNPIN_ON_DELETE = "auto_unpin_on_delete"
        const val KEY_SHOW_LOG_PANEL = "show_log_panel"
        const val KEY_WORK_PROFILE_OWNED_ID = "work_profile_owned_id"
        const val KEY_WORK_PROFILE_OWNED_PENDING = "work_profile_owned_pending"
        const val KEY_COMMAND_HISTORY = "command_history"
        const val NO_PROFILE_ID = -1
    }
}
