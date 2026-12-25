package com.pzlab.dualappinstaller.core

import java.net.URI

/**
 * Pure rules for the app's official App Link: https://pzsx.github.io/open/dualapp(?user=96).
 * The same host/path is declared with android:autoVerify="true" in AndroidManifest.xml and
 * verified through https://pzsx.github.io/.well-known/assetlinks.json.
 */
object DeepLinkLogic {
    const val HOST = "pzsx.github.io"
    const val PATH_PREFIX = "/open/dualapp"
    const val USER_PARAM = "user"

    /** A parsed App Link; [userId] is the optional `?user=<id>` profile request. */
    data class Link(val userId: Int?)

    /** True when [url] is an https link on our host under /open/dualapp. */
    fun isAppLink(url: String?): Boolean = parse(url) != null

    /** Profile id from `?user=<id>`; null when missing, malformed or not on our App Link path. */
    fun parseUserId(url: String?): Int? = parse(url)?.userId

    /** Parses [url] into the requested profile id; returns null for any other URL. */
    fun parse(url: String?): Link? {
        if (url.isNullOrBlank()) return null
        val uri = try {
            URI(url.trim())
        } catch (_: Exception) {
            return null
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (!uri.host.equals(HOST, ignoreCase = true)) return null
        val path = uri.path ?: return null
        if (path != PATH_PREFIX && !path.startsWith("$PATH_PREFIX/")) return null
        return Link(parseQueryUserId(uri.rawQuery))
    }

    private fun parseQueryUserId(rawQuery: String?): Int? {
        if (rawQuery.isNullOrBlank()) return null
        for (part in rawQuery.split('&')) {
            val idx = part.indexOf('=')
            if (idx <= 0) continue
            if (part.substring(0, idx) != USER_PARAM) continue
            val id = part.substring(idx + 1).trim().toIntOrNull() ?: return null
            return if (id > 0) id else null
        }
        return null
    }

    fun notFoundMessage(id: Int): String =
        "요청한 프로필 ${id}번을 찾지 못해 기본 프로필을 선택했습니다."
}
