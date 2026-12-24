package com.pzlab.dualappinstaller.update

import android.content.Context
import com.pzlab.dualappinstaller.core.ReleaseInfo
import com.pzlab.dualappinstaller.core.UpdateLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Talks to the public GitHub Releases channel of Pzsx/dualapp-installer: the latest-release
 * check and the APK download. Tag parsing, JSON reading, asset picking and progress numbers
 * live in [UpdateLogic] and are unit-tested; this object only does the HTTP I/O.
 */
object UpdateChecker {

    private const val CONNECT_TIMEOUT_MILLIS = 8_000
    private const val READ_TIMEOUT_MILLIS = 15_000

    /**
     * The state the settings screen shows for a check result: a newer tag offers an update,
     * anything else (including no release at all) means this build is current.
     */
    fun stateFor(current: String, release: ReleaseInfo?): UpdateState =
        if (release != null && UpdateLogic.isNewer(release.tagName, current)) {
            UpdateState.Available(release, current)
        } else {
            UpdateState.UpToDate(current, release)
        }

    /**
     * Fetches `releases/latest` unauthenticated (the repository is public). A 404 means the
     * channel has no published release yet and is returned as null rather than an error.
     */
    suspend fun fetchLatest(userAgent: String): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val body = httpGet(
                url = UpdateLogic.LATEST_RELEASE_URL,
                userAgent = userAgent,
                accept = "application/vnd.github+json",
                allowNotFound = true,
            ) ?: return@runCatching null
            UpdateLogic.parseRelease(body)
                ?: throw IllegalStateException("릴리스 정보를 읽을 수 없습니다")
        }
    }

    /**
     * Downloads the release APK into `cacheDir/updates/`, which is the path the manifest's
     * FileProvider exposes. [onProgress] is called on the IO thread with the cumulative byte
     * count and the total size (Content-Length, else the GitHub asset size, else null).
     */
    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        userAgent: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit = { _, _ -> },
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val url = release.apkUrl ?: throw IllegalStateException("APK 파일이 없는 릴리스입니다")
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val safeName = UpdateLogic.safeFileName(release.apkName, release.tagName)
            val target = File(dir, safeName)
            val partial = File(dir, "$safeName.part")
            if (partial.exists()) partial.delete()
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MILLIS
                readTimeout = READ_TIMEOUT_MILLIS
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/octet-stream")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("다운로드 실패 (HTTP $code)")
                }
                val headerTotal = connection.contentLengthLong.takeIf { it > 0L }
                val total = headerTotal ?: release.apkSize?.takeIf { it > 0L }
                val downloaded = try {
                    connection.inputStream.use { input ->
                        partial.outputStream().use { output ->
                            pumpWithProgress(input, output, total, onProgress = onProgress)
                        }
                    }
                } catch (error: Throwable) {
                    partial.delete()
                    throw error
                }
                if (total != null && downloaded < total) {
                    partial.delete()
                    throw IllegalStateException("내려받은 파일이 중간에 끊겼습니다")
                }
            } finally {
                connection.disconnect()
            }
            if (partial.length() <= 0L) {
                partial.delete()
                throw IllegalStateException("내려받은 파일이 비어 있습니다")
            }
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                throw IllegalStateException("업데이트 파일을 저장하지 못했습니다")
            }
            target
        }
    }

    private fun httpGet(
        url: String,
        userAgent: String,
        accept: String,
        allowNotFound: Boolean = false,
    ): String? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = READ_TIMEOUT_MILLIS
            requestMethod = "GET"
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", accept)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        return try {
            val code = connection.responseCode
            if (allowNotFound && code == 404) return null
            if (code !in 200..299) {
                throw IllegalStateException("서버 응답 오류 ($code)")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

/**
 * Copies [input] to [output] buffer by buffer and reports the cumulative byte count after each
 * read (starting with 0). Returns the number of bytes copied. Kept separate from the HTTP code
 * so the progress callbacks can be unit-tested with in-memory streams.
 */
internal fun pumpWithProgress(
    input: InputStream,
    output: OutputStream,
    totalBytes: Long?,
    bufferSize: Int = DEFAULT_COPY_BUFFER_BYTES,
    onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
): Long {
    val total = totalBytes?.takeIf { it > 0L }
    val buffer = ByteArray(bufferSize.coerceAtLeast(1))
    var downloaded = 0L
    onProgress(0L, total)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (read == 0) continue
        output.write(buffer, 0, read)
        downloaded += read
        onProgress(downloaded, total)
    }
    return downloaded
}

internal const val DEFAULT_COPY_BUFFER_BYTES = 64 * 1024
