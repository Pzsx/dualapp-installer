package com.pzlab.dualappinstaller

import android.content.Context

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

    private companion object {
        const val PREFS_NAME = "dualapp_settings"
        const val KEY_AUTO_PIN_ON_INSTALL = "auto_pin_on_install"
        const val KEY_AUTO_UNPIN_ON_DELETE = "auto_unpin_on_delete"
        const val KEY_SHOW_LOG_PANEL = "show_log_panel"
    }
}
