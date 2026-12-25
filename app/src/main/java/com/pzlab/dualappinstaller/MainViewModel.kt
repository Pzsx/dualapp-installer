package com.pzlab.dualappinstaller

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pzlab.dualappinstaller.core.AndroidUser
import com.pzlab.dualappinstaller.core.AppEntry
import com.pzlab.dualappinstaller.core.CommandConsoleLogic
import com.pzlab.dualappinstaller.core.DeepLinkLogic
import com.pzlab.dualappinstaller.core.GuestModeLogic
import com.pzlab.dualappinstaller.core.InstalledPackagesParser
import com.pzlab.dualappinstaller.core.PinnedAppsLogic
import com.pzlab.dualappinstaller.core.PmUsersParser
import com.pzlab.dualappinstaller.core.ResolveActivityParser
import com.pzlab.dualappinstaller.core.ShizukuStatus
import com.pzlab.dualappinstaller.core.ShellResult
import com.pzlab.dualappinstaller.core.SsaidCrashDetector
import com.pzlab.dualappinstaller.core.UpdateLogic
import com.pzlab.dualappinstaller.core.UserChip
import com.pzlab.dualappinstaller.core.WorkProfileLogic
import com.pzlab.dualappinstaller.core.WorkProfileStatus
import com.pzlab.dualappinstaller.update.DownloadProgress
import com.pzlab.dualappinstaller.update.UpdateChecker
import com.pzlab.dualappinstaller.update.UpdateInstaller
import com.pzlab.dualappinstaller.update.UpdateState
import com.pzlab.dualappinstaller.workprofile.WorkProfileManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen { HOME, SETTINGS }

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
    val commandHistory: List<String> = emptyList(),
    val commandRunning: Boolean = false,
    val ssaidWarning: Boolean = false,
    val message: String? = null,
    val settings: AppSettings = AppSettings(),
    val screen: AppScreen = AppScreen.HOME,
    val updateState: UpdateState = UpdateState.Idle,
    val workProfile: WorkProfileStatus = WorkProfileStatus(),
    val workProfileBusy: Boolean = false,
) {
    val filteredApps: List<AppEntry>
        get() = PinnedAppsLogic.visibleApps(apps, pinnedPackages, query)

    /** True when the selected target is a guest / switchable full user (install·delete only). */
    val selectedIsGuest: Boolean
        get() = GuestModeLogic.isGuestChip(users.firstOrNull { it.id == selectedUserId })
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = AppScanner(application)
    private val pinnedStore = PinnedAppsStore(application)
    private val settingsStore = SettingsStore(application)
    private val _state = MutableStateFlow(
        UiState(
            pinnedPackages = pinnedStore.load(),
            settings = settingsStore.load(),
            commandHistory = settingsStore.loadCommandHistory(),
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val appVersion: String get() = BuildConfig.VERSION_NAME
    private val updateUserAgent: String get() = UpdateLogic.userAgent(appVersion)

    /** Latest `pm list users` output (empty until the Shizuku shell service has answered). */
    private var pmUsers: List<AndroidUser> = emptyList()

    /** Profile asked for by an App Link (`?user=96`), applied once the profile list is known. */
    private var pendingDeepLinkUserId: Int? = null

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
        refreshWorkProfile()
    }

    fun onAppResumed() {
        controller.refreshStatus()
        refreshWorkProfile()
        // Refresh the profile list too: a work profile may have been created or removed while
        // this app was in the background (system provisioning screen, Settings).
        if (_state.value.serviceReady && _state.value.busyPackage == null) {
            viewModelScope.launch { refreshFromShell(silent = true) }
        }
    }

    fun requestShizukuPermission() = controller.requestPermission()

    /**
     * Handles the app's official App Link (https://pzsx.github.io/open/dualapp?user=96).
     * Without `user` it only brings the app home; with `user` it selects that profile when it
     * exists, or waits for the first profile list when the shell has not answered yet.
     */
    fun handleDeepLink(url: String?) {
        if (!DeepLinkLogic.isAppLink(url)) return
        _state.update { it.copy(screen = AppScreen.HOME) }
        val requested = DeepLinkLogic.parseUserId(url) ?: return
        val users = _state.value.users
        if (users.isEmpty()) {
            pendingDeepLinkUserId = requested
            return
        }
        pendingDeepLinkUserId = null
        if (users.none { it.id == requested }) {
            _state.update { it.copy(message = DeepLinkLogic.notFoundMessage(requested)) }
            return
        }
        selectUser(requested)
    }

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

    // --- 실행 로그: one-off shell command console (v1.0.7) ---

    /**
     * Runs a one-off command typed in the 로그 panel as Shizuku shell (uid=2000) with a 15s
     * timeout. Blank input is ignored, a second submission is ignored while one is running,
     * and a missing Shizuku service shows guidance instead of crashing.
     */
    fun runConsoleCommand(raw: String) {
        val cmd = CommandConsoleLogic.normalize(raw) ?: return
        val st = _state.value
        if (st.commandRunning) return
        if (!st.serviceReady) {
            _state.update { it.copy(message = CommandConsoleLogic.NEEDS_SHIZUKU_MESSAGE) }
            return
        }
        val history = CommandConsoleLogic.addHistory(st.commandHistory, cmd)
        settingsStore.saveCommandHistory(history)
        _state.update { it.copy(commandRunning = true, commandHistory = history) }
        viewModelScope.launch {
            try {
                val res = controller.runQuick(cmd)
                val entry = CommandConsoleLogic.formatEntry(cmd, res)
                _state.update {
                    it.copy(
                        logTitle = cmd,
                        logText = CommandConsoleLogic.appendLog(it.logText, entry),
                        commandRunning = false,
                    )
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                _state.update {
                    it.copy(
                        commandRunning = false,
                        message = "명령 실행 오류: ${t.message ?: t.javaClass.simpleName}",
                    )
                }
            }
        }
    }

    fun clearLog() {
        _state.update { it.copy(logTitle = "", logText = "") }
    }

    // --- Settings screen ---

    fun openSettings() {
        _state.update { it.copy(screen = AppScreen.SETTINGS, message = null) }
    }

    fun closeSettings() {
        _state.update { it.copy(screen = AppScreen.HOME, message = null) }
    }

    fun setAutoPinOnInstall(enabled: Boolean) = updateSettings { it.copy(autoPinOnInstall = enabled) }

    fun setAutoUnpinOnDelete(enabled: Boolean) = updateSettings { it.copy(autoUnpinOnDelete = enabled) }

    fun setShowLogPanel(enabled: Boolean) = updateSettings { it.copy(showLogPanel = enabled) }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = _state.value.settings
        val next = transform(current)
        if (next == current) return
        settingsStore.save(next)
        _state.update { it.copy(settings = next) }
    }

    // --- Work profile (managed profile) ---

    private fun refreshWorkProfile(users: List<AndroidUser>? = null) {
        val app = getApplication<Application>()
        val knownUsers = users ?: pmUsers
        val facts = WorkProfileManager.collectFacts(app)
        var ownedId = settingsStore.loadOwnedWorkProfileId()
        val status = WorkProfileLogic.resolve(knownUsers, facts, ownedId)
        if (status.present && status.userId != null) {
            if (settingsStore.isWorkProfileOwnershipPending()) {
                settingsStore.saveOwnedWorkProfileId(status.userId)
                settingsStore.setWorkProfileOwnershipPending(false)
                ownedId = status.userId
            } else if (ownedId != null && ownedId != status.userId) {
                // A different work profile now exists (ours was removed and another app made one).
                settingsStore.saveOwnedWorkProfileId(null)
                ownedId = null
            }
        } else if (!status.present && ownedId != null && knownUsers.isNotEmpty()) {
            // The profile we created is gone (removed in Settings or by another app).
            settingsStore.saveOwnedWorkProfileId(null)
            ownedId = null
        }
        val finalStatus = if (status.present && status.userId != null) {
            status.copy(ownedByThisApp = ownedId == status.userId)
        } else {
            status
        }
        _state.update { it.copy(workProfile = finalStatus) }
    }

    /**
     * Returns the system provisioning intent when creating a work profile is possible right now;
     * otherwise shows why in the message card and returns null.
     */
    fun requestWorkProfileProvisioning(): Intent? {
        refreshWorkProfile()
        val app = getApplication<Application>()
        val status = _state.value.workProfile
        val error = when {
            !status.supported -> WorkProfileLogic.UNSUPPORTED_HINT
            status.present -> "이미 업무 프로필이 있습니다. 기기에는 업무 프로필을 하나만 만들 수 있습니다."
            !status.provisioningAllowed -> "지금은 업무 프로필을 만들 수 없습니다. ${WorkProfileLogic.BLOCKED_HINT}"
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(message = error) }
            return null
        }
        val intent = WorkProfileManager.provisioningIntent(app)
        if (intent.resolveActivity(app.packageManager) == null) {
            _state.update { it.copy(message = "이 기기에서 업무 프로필 설정 화면을 찾을 수 없습니다.") }
            return null
        }
        _state.update { it.copy(workProfileBusy = true, message = null) }
        return intent
    }

    fun onWorkProfileLaunchFailed(detail: String) {
        _state.update {
            it.copy(
                workProfileBusy = false,
                message = "업무 프로필 설정 화면을 열지 못했습니다" +
                    if (detail.isBlank()) "" else ": $detail",
            )
        }
    }

    fun onWorkProfileProvisioningResult(resultOk: Boolean) {
        _state.update { it.copy(workProfileBusy = false) }
        if (resultOk) settingsStore.setWorkProfileOwnershipPending(true)
        viewModelScope.launch {
            if (resultOk) delay(800)
            refreshFromShell(silent = true)
            refreshWorkProfile()
            val status = _state.value.workProfile
            _state.update { it.copy(message = WorkProfileLogic.provisioningResultMessage(resultOk, status)) }
        }
    }

    /** Removes the work profile this app created (only when ownedByThisApp), via Shizuku shell. */
    fun deleteOwnWorkProfile() {
        val st = _state.value
        val wp = st.workProfile
        val userId = wp.userId
        if (!wp.present || !wp.ownedByThisApp || userId == null) {
            _state.update { it.copy(message = WorkProfileLogic.notOwnedDeleteMessage()) }
            return
        }
        if (st.workProfileBusy || st.busyPackage != null) return
        if (!st.serviceReady) {
            _state.update { it.copy(message = WorkProfileLogic.DELETE_NEEDS_SHIZUKU_MESSAGE) }
            return
        }
        _state.update { it.copy(workProfileBusy = true) }
        viewModelScope.launch {
            val cmd = "pm remove-user $userId"
            try {
                val res = controller.run(cmd)
                delay(600)
                refreshFromShell(silent = true)
                refreshWorkProfile()
                if (!_state.value.workProfile.present) {
                    settingsStore.saveOwnedWorkProfileId(null)
                    settingsStore.setWorkProfileOwnershipPending(false)
                    setLog(cmd, describe(res), message = WorkProfileLogic.deleteSuccessMessage(userId))
                } else {
                    setLog(cmd, describe(res), message = WorkProfileLogic.DELETE_FAILED_MESSAGE)
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                setLog(
                    "업무 프로필 삭제 오류",
                    "${t.javaClass.name}: ${t.message ?: ""}",
                    message = WorkProfileLogic.DELETE_FAILED_MESSAGE,
                )
            } finally {
                _state.update { it.copy(workProfileBusy = false) }
            }
        }
    }

    // --- GitHub Releases updater ---

    fun checkForUpdate() {
        val update = _state.value.updateState
        if (update is UpdateState.Checking || update is UpdateState.Downloading) return
        _state.update { it.copy(updateState = UpdateState.Checking) }
        viewModelScope.launch {
            val result = UpdateChecker.fetchLatest(updateUserAgent)
            val next = if (result.isSuccess) {
                UpdateChecker.stateFor(appVersion, result.getOrNull())
            } else {
                val error = result.exceptionOrNull()
                if (error is CancellationException) throw error
                UpdateState.Failed(error?.message ?: "업데이트 확인에 실패했습니다.")
            }
            _state.update { it.copy(updateState = next) }
        }
    }

    /** Downloads the APK of the release offered by `다운로드 및 설치` or `최신 버전 다시 받기`. */
    fun downloadUpdate() {
        val current = _state.value.updateState
        if (current is UpdateState.Downloading) return
        val release = when (current) {
            is UpdateState.Available -> current.release
            is UpdateState.UpToDate -> current.release
            else -> null
        } ?: return
        if (release.apkUrl == null) {
            _state.update {
                it.copy(updateState = UpdateState.Failed("이 릴리스에는 APK 파일이 없습니다."))
            }
            return
        }
        _state.update {
            it.copy(
                updateState = UpdateState.Downloading(
                    release = release,
                    progress = DownloadProgress(0L, release.apkSize),
                )
            )
        }
        viewModelScope.launch {
            val result = UpdateChecker.downloadApk(
                context = getApplication<Application>(),
                release = release,
                userAgent = updateUserAgent,
                onProgress = { downloaded, total ->
                    _state.update { state ->
                        val downloading = state.updateState as? UpdateState.Downloading
                            ?: return@update state
                        state.copy(
                            updateState = downloading.copy(
                                progress = DownloadProgress(
                                    downloadedBytes = downloaded.coerceAtLeast(0L),
                                    totalBytes = total ?: downloading.progress.totalBytes,
                                )
                            )
                        )
                    }
                },
            )
            val file = result.getOrNull()
            if (file == null) {
                val error = result.exceptionOrNull()
                if (error is CancellationException) throw error
                _state.update {
                    it.copy(updateState = UpdateState.Failed(error?.message ?: "다운로드에 실패했습니다."))
                }
                return@launch
            }
            // Keep the completed snapshot so the bar stays at 100% with received / total size.
            val size = file.length()
            val done = DownloadProgress(downloadedBytes = size, totalBytes = size)
            _state.update { it.copy(updateState = UpdateState.Ready(release, file, done)) }
            installApk(file)
        }
    }

    /** Re-opens Android's installer for the APK that is already downloaded. */
    fun installDownloaded() {
        val ready = _state.value.updateState as? UpdateState.Ready ?: return
        installApk(ready.file)
    }

    private fun installApk(file: java.io.File) {
        when (UpdateInstaller.install(getApplication<Application>(), file)) {
            UpdateInstaller.Outcome.LAUNCHED ->
                _state.update { it.copy(message = null) }
            UpdateInstaller.Outcome.NEEDS_PERMISSION ->
                _state.update {
                    it.copy(message = "‘앱 설치 허용’을 켠 뒤 [설치 화면 다시 열기]를 눌러 주세요.")
                }
            UpdateInstaller.Outcome.NO_INSTALLER ->
                _state.update {
                    it.copy(message = "이 기기에서 설치 화면을 열 수 없습니다. 파일 관리자에서 APK를 직접 열어 주세요.")
                }
            UpdateInstaller.Outcome.FILE_MISSING ->
                _state.update {
                    it.copy(message = "업데이트 파일이 없습니다. [업데이트 확인]부터 다시 해 주세요.")
                }
        }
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
            val allUsers = PmUsersParser.parse(usersRes.output)
            pmUsers = allUsers
            refreshWorkProfile(allUsers)
            val candidates = PmUsersParser.candidates(allUsers)
            val chips = PmUsersParser.chips(candidates)
            val current = _state.value.selectedUserId
            val requested = pendingDeepLinkUserId
            val requestedFound = requested != null && candidates.any { it.id == requested }
            val missingRequested = if (requested != null && !requestedFound) requested else null
            if (requested != null) pendingDeepLinkUserId = null
            val selected = when {
                requestedFound -> requested
                candidates.any { it.id == current } -> current
                else -> PmUsersParser.defaultSelection(candidates)?.id
            }
            _state.update { it.copy(users = chips, selectedUserId = selected) }
            if (selected == null) {
                _state.update {
                    it.copy(
                        installedPackages = emptySet(),
                        logTitle = "pm list users",
                        logText = describe(usersRes),
                        message = if (silent) it.message else "DUAL_APP 프로필이 감지되지 않았습니다. 삼성 설정 → 듀얼 메신저에서 앱을 하나 켜 주세요.",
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
                    message = when {
                        missingRequested != null -> DeepLinkLogic.notFoundMessage(missingRequested)
                        !silent -> "프로필 $selected 기준으로 새로고침했습니다."
                        else -> it.message
                    },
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
        if (installedNow && _state.value.settings.autoPinOnInstall) {
            updatePinned { PinnedAppsLogic.pin(it, pkg) }
        }
        setLog(
            cmd,
            describe(res),
            message = if (installedNow) "$pkg → 프로필 ${userId}에 설치했습니다." else "복사 설치 실패 (exit ${res.exitCode})",
        )
    }

    fun launchApp(pkg: String) {
        val selectedGuest = _state.value.selectedIsGuest
        if (!GuestModeLogic.canLaunch(isGuest = selectedGuest)) {
            _state.update { it.copy(message = GuestModeLogic.GUEST_LAUNCH_BLOCKED) }
            return
        }
        runAction(pkg, "실행") { userId ->
            // Defense in depth: never send `am start --user <guest>` even if the state changed.
            if (GuestModeLogic.isGuestChip(_state.value.users.firstOrNull { it.id == userId })) {
                setLog("실행 차단", GuestModeLogic.GUEST_LAUNCH_BLOCKED, message = GuestModeLogic.GUEST_LAUNCH_BLOCKED)
                return@runAction
            }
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
    }

    fun deleteApp(pkg: String) = runAction(pkg, "삭제") { userId ->
        if (!ResolveActivityParser.isSafePackage(pkg)) return@runAction
        val cmd = "pm uninstall --user $userId $pkg"
        val res = controller.run(cmd)
        refreshInstalled(userId)
        val removed = !_state.value.installedPackages.contains(pkg)
        // Deleting keeps the pin by default (삭제 시 자동 해제 is off); unpin manually via ★ or the toggle.
        if (removed && _state.value.settings.autoUnpinOnDelete) {
            updatePinned { PinnedAppsLogic.unpin(it, pkg) }
        }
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
