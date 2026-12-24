package com.pzlab.dualappinstaller.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Hands a downloaded APK to Android's own package installer. Android 8+ also needs the user's
 * "install unknown apps" permission for this app; when it is missing the settings screen for
 * that one switch is opened and the user is told to press install once more.
 */
object UpdateInstaller {

    /** Must match the provider authority in AndroidManifest.xml and res/xml/file_paths.xml. */
    fun authority(context: Context): String = "${context.packageName}.fileprovider"

    const val APK_MIME = "application/vnd.android.package-archive"

    enum class Outcome { LAUNCHED, NEEDS_PERMISSION, NO_INSTALLER, FILE_MISSING }

    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun install(context: Context, apk: File): Outcome {
        if (!apk.exists() || apk.length() <= 0L) return Outcome.FILE_MISSING
        if (!canInstall(context)) {
            openUnknownSourcesSettings(context)
            return Outcome.NEEDS_PERMISSION
        }
        val uri: Uri = FileProvider.getUriForFile(context, authority(context), apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            Outcome.LAUNCHED
        }.getOrElse { Outcome.NO_INSTALLER }
    }

    fun openUnknownSourcesSettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
