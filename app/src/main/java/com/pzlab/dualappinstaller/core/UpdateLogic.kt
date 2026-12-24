package com.pzlab.dualappinstaller.core

import org.json.JSONObject
import java.util.Locale

/** One asset attached to a GitHub release. */
data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long?,
)

/** One GitHub release of Pzsx/dualapp-installer, as far as the updater needs it. */
data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val apkUrl: String?,
    val apkName: String?,
    val apkSize: Long?,
    val htmlUrl: String,
    val publishedAt: String,
) {
    /** Tag without the leading "v": "v1.0.5-261225" → "1.0.5-261225". */
    val displayVersion: String get() = UpdateLogic.displayVersion(tagName)

    /** Numbers only: "v1.0.5-261225" → "1.0.5". */
    val semver: String get() = UpdateLogic.semver(tagName)
}

/**
 * Pure logic behind the GitHub Releases updater: tag parsing, version comparison, release JSON
 * reading, APK asset picking, safe file names and download progress formatting. Nothing here
 * touches the network or Android, so all of it is unit-tested on the JVM.
 */
object UpdateLogic {

    const val REPO = "Pzsx/dualapp-installer"
    const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/Pzsx/dualapp-installer/releases/latest"
    const val USER_AGENT_PREFIX = "DualAppInstaller"

    /** GitHub asks every API request to identify the caller: "DualAppInstaller/1.0.4". */
    fun userAgent(versionName: String): String =
        "$USER_AGENT_PREFIX/${versionName.trim().ifBlank { "unknown" }}"

    /**
     * Numeric parts of a version tag: "1.0.4", "v1.0.5-261225", "V1.5", "1.0.4+meta" and
     * "1.0.4.2" all read as their dotted numbers. A leading "v", a pre-release/build-date suffix
     * after "-" or "+" and surrounding spaces are ignored. Anything else non-numeric is null,
     * so an unexpected tag is never mistaken for a newer build.
     */
    fun versionNumbers(raw: String?): List<Int>? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val core = trimmed
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (core.isEmpty()) return null
        val parts = core.split('.')
        if (parts.size > 4) return null
        val numbers = ArrayList<Int>(parts.size)
        for (part in parts) {
            if (part.isEmpty() || part.any { !it.isDigit() }) return null
            numbers.add(part.toIntOrNull() ?: return null)
        }
        return numbers.ifEmpty { null }
    }

    /**
     * Three-way comparison of two version tags. Missing parts count as 0, so
     * 1.0.4 < 1.0.5 < 1.1.0, and an unreadable tag never wins.
     */
    fun compareVersions(latest: String?, current: String?): Int {
        val a = versionNumbers(latest)
        val b = versionNumbers(current)
        if (a == null && b == null) return 0
        if (a == null) return -1
        if (b == null) return 1
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val left = a.getOrElse(index) { 0 }
            val right = b.getOrElse(index) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }

    /** True when [latest] is a strictly newer version than [current]. */
    fun isNewer(latest: String?, current: String?): Boolean =
        compareVersions(latest, current) > 0

    /** "v1.0.5-261225" → "1.0.5-261225" (leading v dropped, build-date suffix kept). */
    fun displayVersion(raw: String?): String =
        raw?.trim().orEmpty().removePrefix("v").removePrefix("V")

    /** "v1.0.5-261225" → "1.0.5"; unreadable tags fall back to the display text. */
    fun semver(raw: String?): String =
        versionNumbers(raw)?.joinToString(".") ?: displayVersion(raw)

    /** First `.apk` asset with a download URL, or null when the release has none. */
    fun pickApkAsset(assets: List<ReleaseAsset>): ReleaseAsset? =
        assets.firstOrNull { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) && asset.downloadUrl.isNotBlank()
        }

    /** Reads the GitHub `releases/latest` JSON body; null when it holds no usable version tag. */
    fun parseRelease(json: String): ReleaseInfo? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val tag = root.optString("tag_name").trim()
        if (tag.isEmpty() || versionNumbers(tag) == null) return null
        val assets = ArrayList<ReleaseAsset>()
        root.optJSONArray("assets")?.let { array ->
            for (index in 0 until array.length()) {
                val asset = array.optJSONObject(index) ?: continue
                val name = asset.optString("name").trim()
                val url = asset.optString("browser_download_url").trim()
                val size = asset.optLong("size", -1L).takeIf { it > 0L }
                assets.add(ReleaseAsset(name, url, size))
            }
        }
        val apk = pickApkAsset(assets)
        return ReleaseInfo(
            tagName = tag,
            title = root.optString("name").trim().ifBlank { tag },
            notes = root.optString("body").trim(),
            apkUrl = apk?.downloadUrl,
            apkName = apk?.name,
            apkSize = apk?.size,
            htmlUrl = root.optString("html_url").trim(),
            publishedAt = root.optString("published_at").trim(),
        )
    }

    /** File name inside `cacheDir/updates/`: no path separators or unusual characters. */
    fun safeFileName(apkName: String?, fallbackTag: String): String {
        val raw = apkName?.trim().orEmpty()
        val base = raw.ifEmpty { "dualapp-installer-${displayVersion(fallbackTag)}.apk" }
        val cleaned = buildString {
            for (ch in base) {
                val safe = (ch in 'A'..'Z') || (ch in 'a'..'z') || (ch in '0'..'9') ||
                    ch == '.' || ch == '_' || ch == '-'
                append(if (safe) ch else '_')
            }
        }.trim('.')
        val name = cleaned.ifEmpty { "dualapp-installer.apk" }
        return if (name.endsWith(".apk", ignoreCase = true)) name else "$name.apk"
    }

    /** Whole-number percent 0..100 (floored so it never reads 100% early); null when unknown. */
    fun percent(downloadedBytes: Long, totalBytes: Long?): Int? {
        if (totalBytes == null || totalBytes <= 0L) return null
        val downloaded = downloadedBytes.coerceAtLeast(0L).coerceAtMost(totalBytes)
        return ((downloaded * 100.0) / totalBytes).toInt().coerceIn(0, 100)
    }

    /** 0f..1f for a determinate progress bar; null while the total size is unknown. */
    fun fraction(downloadedBytes: Long, totalBytes: Long?): Float? {
        if (totalBytes == null || totalBytes <= 0L) return null
        return (downloadedBytes.coerceAtLeast(0L).toDouble() / totalBytes).toFloat().coerceIn(0f, 1f)
    }

    private const val KB = 1024.0
    private const val MB = KB * 1024.0
    private const val GB = MB * 1024.0

    /** 1024-based size with a fixed "." decimal mark: "512 B", "45.3 KB", "4.2 MB", "1.25 GB". */
    fun formatBytes(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L)
        if (value < 1024L) return "$value B"
        val kb = value / KB
        if (kb < 99.95) return String.format(Locale.US, "%.1f KB", kb)
        if (kb < 999.5) return String.format(Locale.US, "%.0f KB", kb)
        val mb = value / MB
        if (mb < 999.95) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", value / GB)
    }

    /** "4.2 MB / 11.5 MB" when the total is known, just "4.2 MB" otherwise. */
    fun formatSize(downloadedBytes: Long, totalBytes: Long?): String {
        val downloaded = formatBytes(downloadedBytes)
        return if (totalBytes != null && totalBytes > 0L) {
            "$downloaded / ${formatBytes(totalBytes)}"
        } else {
            downloaded
        }
    }
}
