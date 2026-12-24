package com.pzlab.dualappinstaller.core

/** Package of the Pickle client, pinned at the top of the app list. */
const val PICKLE_PACKAGE = "com.pickle.client"

/** Notice shown when the SSAID crash of a freshly created Samsung DUAL_APP profile is detected. */
const val SSAID_NOTICE =
    "⚠️ SSAID 크래시 감지: 삼성 설정 → 듀얼 메신저 OFF → 재부팅 → ON으로 새 프로필 생성 필요"

enum class ShizukuStatus { NOT_INSTALLED, NOT_RUNNING, PERMISSION_REQUIRED, READY }

object ShizukuStatusText {
    fun title(status: ShizukuStatus, uid: Int? = null): String = when (status) {
        ShizukuStatus.NOT_INSTALLED -> "Shizuku 미설치"
        ShizukuStatus.NOT_RUNNING -> "Shizuku 미실행"
        ShizukuStatus.PERMISSION_REQUIRED -> "권한 필요"
        ShizukuStatus.READY -> if (uid != null) "연결됨 (uid=$uid)" else "연결됨"
    }

    fun hint(status: ShizukuStatus, serviceReady: Boolean): String = when (status) {
        ShizukuStatus.NOT_INSTALLED -> "Shizuku 앱을 설치한 뒤 이 앱을 다시 열어 주세요."
        ShizukuStatus.NOT_RUNNING -> "Shizuku 앱에서 서비스를 시작한 뒤 새로고침해 주세요."
        ShizukuStatus.PERMISSION_REQUIRED -> "Shizuku 접근 권한을 허용해 주세요."
        ShizukuStatus.READY -> if (serviceReady) "셸 서비스 연결됨" else "셸 서비스 연결 중…"
    }
}

data class AndroidUser(val id: Int, val name: String, val flags: String)

data class UserChip(
    val id: Int,
    val name: String,
    val isDualApp: Boolean,
    val isWorkProfile: Boolean = false,
    val isGuest: Boolean = false,
)

data class ShellResult(val exitCode: Int, val output: String) {
    val isSuccess: Boolean get() = exitCode == 0
}

data class AppEntry(val packageName: String, val label: String)
