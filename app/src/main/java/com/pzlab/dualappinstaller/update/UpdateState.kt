package com.pzlab.dualappinstaller.update

import com.pzlab.dualappinstaller.core.ReleaseInfo
import com.pzlab.dualappinstaller.core.UpdateLogic
import java.io.File

/** One snapshot of the in-app APK download shown on the settings screen. */
data class DownloadProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
) {
    val hasTotal: Boolean get() = totalBytes != null && totalBytes > 0L

    /** Whole-number percent 0..100, or null while the total size is unknown. */
    val percent: Int? get() = UpdateLogic.percent(downloadedBytes, totalBytes)

    /** 0f..1f for a determinate progress bar, or null while the total size is unknown. */
    val fraction: Float? get() = UpdateLogic.fraction(downloadedBytes, totalBytes)
}

/** What the 설정 화면의 `앱 업데이트` section is currently showing. */
sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    /**
     * Latest release tag is not newer than this build. The latest release is kept as well,
     * so the settings screen can offer `최신 버전 다시 받기` even without a newer update.
     */
    data class UpToDate(val current: String, val release: ReleaseInfo? = null) : UpdateState

    data class Available(val release: ReleaseInfo, val current: String) : UpdateState

    data class Downloading(
        val release: ReleaseInfo,
        val progress: DownloadProgress = DownloadProgress(),
    ) : UpdateState

    /**
     * The APK is fully downloaded. [progress] stays as the completed snapshot (100% bar,
     * received / total size) until another check, download or error replaces the state.
     */
    data class Ready(
        val release: ReleaseInfo,
        val file: File,
        val progress: DownloadProgress = DownloadProgress(),
    ) : UpdateState

    data class Failed(val message: String) : UpdateState
}
