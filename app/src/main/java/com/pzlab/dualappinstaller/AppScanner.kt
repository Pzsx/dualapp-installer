package com.pzlab.dualappinstaller

import android.app.Application
import android.content.pm.ApplicationInfo
import com.pzlab.dualappinstaller.core.AppEntry
import com.pzlab.dualappinstaller.core.PICKLE_PACKAGE

/** Lists user-installed apps (main profile, user 0); system-only apps are excluded. */
class AppScanner(private val app: Application) {

    fun loadUserApps(): List<AppEntry> {
        val pm = app.packageManager
        val installed = try {
            pm.getInstalledApplications(0)
        } catch (_: Throwable) {
            emptyList()
        }
        val myPackage = app.packageName
        return installed.asSequence()
            .filter { it.packageName != myPackage }
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { info ->
                val label = try {
                    info.loadLabel(pm).toString().trim()
                } catch (_: Throwable) {
                    ""
                }
                AppEntry(
                    packageName = info.packageName,
                    label = label.ifBlank { info.packageName },
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(
                compareBy(
                    { if (it.packageName == PICKLE_PACKAGE) 0 else 1 },
                    { it.label.lowercase() },
                    { it.packageName },
                )
            )
            .toList()
    }
}
