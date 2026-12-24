package com.pzlab.dualappinstaller

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pzlab.dualappinstaller.core.AppEntry
import com.pzlab.dualappinstaller.core.InstalledPackagesParser
import com.pzlab.dualappinstaller.core.PinnedAppsLogic
import com.pzlab.dualappinstaller.core.PmUsersParser
import com.pzlab.dualappinstaller.core.ResolveActivityParser
import com.pzlab.dualappinstaller.core.SSAID_NOTICE
import com.pzlab.dualappinstaller.core.ShizukuStatus
import com.pzlab.dualappinstaller.core.ShellResult
import com.pzlab.dualappinstaller.core.SsaidCrashDetector
import com.pzlab.dualappinstaller.core.UserChip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val uid: Int? = null,
    val serviceReady: Boolean = false,
    val users: List<UserChip> = emptyList(),
    val selectedUserId: Int? = null,
    val installedPackages: Set<String> = emptySet(),
    val apps: List<AppEntry> = emptyList(),
    val pinnedPackages: List<String> = emptyList(),
    val query: String = "",
    val busyPackage: String? = null,
    val busyLabel: String? = null,
    val logTitle: String = "",
    val logText: String = "",
    val ssaidWarning: Boolean = false,
    val message: String? = null,
) {
    val filteredApps: List<AppEntry>
        get() = PinnedAppsLogic.visibleApps(apps, pinnedPackages, query)
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = AppScanner(application)
    private val pinnedStore = PinnedAppsStore(application)
    private val _state = MutableStateFlow(UiState(pinnedPackages = pinnedStore.load()))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val controller = ShizukuController(
        context = application,
        onStatusChanged = { status, uid ->
            _state.update { it.copy(shizukuStatus = status, uid = uid) }
        },
        onServiceChanged = { ready ->
            _state.update { it.copy(serviceReady = ready) }
            if (ready) viewModelScope.launch { refreshFromShell(silent = true) }
        },
    )

    init {
        loadLocalApps()
        controller.start()
    }

    fun onAppResumed() {
        controller.refreshStatus()
    }

    fun requestShizukuPermission() = controller.requestPermission()

    fun setQuery(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun togglePinned(pkg: String) = updatePinned { PinnedAppsLogic.togglePin(it, pkg) }

    fun movePinnedUp(pkg: String) = updatePinned { PinnedAppsLogic.moveUp(it, pkg) }

    fun movePinnedDown(pkg: String) = updatePinned { PinnedAppsLogic.moveDown(it, pkg) }

    private fun updatePinned(transform: (List<String>) -> List<String>) {
        val current = _state.value.pinnedPackages
        val next = transform(current)
        if (next == current) return
        pinnedStore.save(next)
        _state.update { it.copy(pinnedPackages = next) }
    }

    fun clearSsaidWarning() {
        _state.update { it.copy(ssaidWarning = false) }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    fun refreshAll() {
        if (_state.value.busyPackage != null) return
        loadLocalApps()
        viewModelScope.launch { refreshFromShell(silent = false) }
    }

    fun selectUser(id: Int) {
        val st = _state.value
        if (st.selectedUserId == id || st.busyPackage != null) return
        _state.update { it.copy(selectedUserId = id, installedPackages = emptySet(), ssaidWarning = false) }
        viewModelScope.launch { refreshInstalled(id) }
    }

    private fun loadLocalApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) { scanner.loadUserApps() }
            _state.update { it.copy(apps = apps) }
        }
    }

    private suspend fun refreshFromShell(silent: Boolean) {
        if (!_state.value.serviceReady) {
            if (!silent) _state.update { it.copy(message = "Shizuku 셸 서비스 연결을 기다리는 중입니다.") }
            return
        }
        _state.update { it.copy(busyLabel = "프로필 확인 중") }
        try {
            val usersRes = controller.run("pm list users")
            val candidates = PmUsersParser.candidates(PmUsersParser.parse(usersRes.output))
            val chips = PmUsersParser.chips(candidates)
            val current = _state.value.selectedUserId
            val selected = if (candidates.any { it.id == current }) {
                current
            } else {
                PmUsersParser.defaultSelection(candidates)?.id
            }
            _state.update { it.copy(users = chips, selectedUserId = selected) }
            if (selected == null) {
                _state.update {
                    it.copy(
                        installedPackages = emptySet(),
                        logTitle = "pm list users",
                        logText = describe(usersRes),
                        message = "DUAL_APP 프로필이 감지되지 않았습니다. 삼성 설정 → 듀얼 메신저에서 앱을 하나 켜 주세요.",
                    )
                }
                return
            }
            val packagesRes = controller.run("pm list packages --user $selected")
            val installed = InstalledPackagesParser.parse(packagesRes.output)
            _state.update {
                it.copy(
                    installedPackages = installed,
                    logTitle = "pm list packages --user $selected",
                    logText = describe(packagesRes),
                    message = if (!silent) "프로필 $selected 기준으로 새로고침했습니다." else it.message,
                )
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            setLog(
                "프로필 확인 오류",
                "${t.javaClass.name}: ${t.message ?: ""}",
                message = "프로필 확인 중 오류: ${t.message ?: t.javaClass.simpleName}",
            )
        } finally {
            _state.update { it.copy(busyLabel = null) }
        }
    }

    private suspend fun refreshInstalled(userId: Int) {
        if (!_state.value.serviceReady) return
        val res = controller.run("pm list packages --user $userId")
        val installed = InstalledPackagesParser.parse(res.output)
        _state.update { if (it.selectedUserId == userId) it.copy(installedPackages = installed) else it }
    }

    private fun runAction(pkg: String, label: String, block: suspend (Int) -> Unit) {
        val st = _state.value
        if (st.busyPackage != null) return
        val userId = st.selectedUserId
        if (!st.serviceReady || userId == null) {
            _state.update {
                it.copy(
                    message = if (!st.serviceReady) "Shizuku 연결과 권한을 먼저 확인해 주세요."
                    else "대상 프로필을 먼저 선택해 주세요."
                )
            }
            return
        }
        _state.update { it.copy(busyPackage = pkg, busyLabel = label) }
        viewModelScope.launch {
            try {
                block(userId)
            } catch (t: Throwable) {
                setLog(label, "오류: ${t.message ?: t.javaClass.simpleName}")
            } finally {
                _state.update { it.copy(busyPackage = null, busyLabel = null) }
            }
        }
    }

    private fun setLog(
        title: String,
        text: String,
        message: String? = null,
        ssaid: Boolean? = null,
        clearMessage: Boolean = false,
    ) {
        _state.update {
            it.copy(
                logTitle = title,
                logText = text.ifBlank { "(출력 없음)" },
                message = if (clearMessage) null else (message ?: it.message),
                ssaidWarning = ssaid ?: it.ssaidWarning,
            )
        }
    }

    private fun describe(res: ShellResult): String {
        val body = res.output.trim()
        return if (body.isEmpty()) "exit=${res.exitCode}" else "exit=${res.exitCode}\n$body"
    }

    fun copyInstall(pkg: String) = runAction(pkg, "복사 설치") { userId ->
        if (!ResolveActivityParser.isSafePackage(pkg)) return@runAction
        val cmd = "pm install-existing --user $userId $pkg"
        val res = controller.run(cmd)
        refreshInstalled(userId)
        val installedNow = _state.value.installedPackages.contains(pkg)
        if (installedNow) updatePinned { PinnedAppsLogic.pin(it, pkg) }
        setLog(
            cmd,
            describe(res),
            message = if (installedNow) "$pkg → 프로필 ${userId}에 설치했습니다." else "복사 설치 실패 (exit ${res.exitCode})",
        )
    }

    fun launchApp(pkg: String) = runAction(pkg, "실행") { userId ->
        if (!ResolveActivityParser.isSafePackage(pkg)) return@runAction
        val markerRes = controller.run("logcat -b events -d -t 1")
        val marker = markerRes.output.lines().map { it.trimEnd() }.lastOrNull { it.isNotBlank() }

        val resolveCmd = "cmd package resolve-activity --brief --user $userId $pkg"
        val resolveRes = controller.run(resolveCmd)
        val component = ResolveActivityParser.parse(resolveRes.output)
        if (component == null || !ResolveActivityParser.isSafeComponent(component)) {
            setLog(resolveCmd, describe(resolveRes), message = "실행 가능한 액티비티를 찾지 못했습니다.")
            return@runAction
        }

        val startCmd = "am start --user $userId -n $component"
        val startRes = controller.run(startCmd)
        delay(1500)
        val logCmd = "logcat -b events -b crash -d -t 50"
        val logRes = controller.run(logCmd)
        val newLines = SsaidCrashDetector.linesAfterMarker(logRes.output, marker)
        val crash = SsaidCrashDetector.detect(newLines, pkg)

        val logText = buildString {
            append("$ ").append(startCmd).append('\n')
            append(describe(startRes)).append("\n\n")
            append("$ ").append(logCmd).append('\n')
            append(newLines.joinToString("\n").ifBlank { "(새 로그 없음)" })
            if (crash) append("\n\n").append(SSAID_NOTICE)
        }
        setLog(
            title = startCmd,
            text = logText,
            message = when {
                crash -> null
                startRes.isSuccess -> "$pkg 실행 요청을 보냈습니다."
                else -> "실행 요청 실패 (exit ${startRes.exitCode})"
            },
            ssaid = crash,
            // SSAID crash is shown only through the dedicated warning card, never also as a message.
            clearMessage = crash,
        )
    }

    fun deleteApp(pkg: String) = runAction(pkg, "삭제") { userId ->
        if (!ResolveActivityParser.isSafePackage(pkg)) return@runAction
        val cmd = "pm uninstall --user $userId $pkg"
        val res = controller.run(cmd)
        refreshInstalled(userId)
        val removed = !_state.value.installedPackages.contains(pkg)
        if (removed) updatePinned { PinnedAppsLogic.unpin(it, pkg) }
        setLog(
            cmd,
            describe(res),
            message = if (removed) "$pkg → 프로필 ${userId}에서 삭제했습니다." else "삭제 실패 (exit ${res.exitCode})",
        )
    }

    override fun onCleared() {
        controller.stop()
        super.onCleared()
    }
}
