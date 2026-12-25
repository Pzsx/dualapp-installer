package com.pzlab.dualappinstaller.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pzlab.dualappinstaller.BuildConfig
import com.pzlab.dualappinstaller.UiState
import com.pzlab.dualappinstaller.core.UpdateLogic
import com.pzlab.dualappinstaller.core.WorkProfileLogic
import com.pzlab.dualappinstaller.update.DownloadProgress
import com.pzlab.dualappinstaller.update.UpdateState

/**
 * ⚙ settings screen: behaviour toggles (auto pin on install, auto unpin on delete, show log
 * panel) and the in-app GitHub Releases updater for Pzsx/dualapp-installer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: UiState,
    onBack: () -> Unit,
    onAutoPinOnInstallChange: (Boolean) -> Unit,
    onAutoUnpinOnDeleteChange: (Boolean) -> Unit,
    onShowLogPanelChange: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onDismissMessage: () -> Unit,
    onCreateWorkProfile: () -> Unit,
    onDeleteWorkProfile: () -> Unit,
    onOpenAccountSettings: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("설정", fontWeight = FontWeight.Bold)
                        Text(
                            "v${BuildConfig.VERSION_NAME}-${BuildConfig.BUILD_DATE}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "뒤로 가기",
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.message?.let { msg -> SettingsMessageCard(msg, onDismissMessage) }

            SettingsSectionTitle("업무 프로필")
            WorkProfileCard(
                state = state,
                onCreateWorkProfile = onCreateWorkProfile,
                onDeleteWorkProfile = onDeleteWorkProfile,
                onOpenAccountSettings = onOpenAccountSettings,
            )

            SettingsSectionTitle("동작")
            Card {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                ) {
                    SettingsSwitchRow(
                        title = "설치 시 자동 고정",
                        subtitle = "복사 설치가 끝나면 해당 앱을 상단 고정 목록에 자동으로 추가합니다.",
                        checked = state.settings.autoPinOnInstall,
                        onCheckedChange = onAutoPinOnInstallChange,
                    )
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "삭제 시 자동 해제",
                        subtitle = "프로필에서 앱을 삭제하면 상단 고정에서도 자동으로 해제합니다.",
                        checked = state.settings.autoUnpinOnDelete,
                        onCheckedChange = onAutoUnpinOnDeleteChange,
                    )
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "실행 로그 표시",
                        subtitle = "홈 화면 아래에 실행 로그 패널을 표시합니다. 켜면 접힌 상태로 나타나며 헤더를 누르면 펼쳐집니다. 펼치면 실행 로그 확인과 셸 명령어 입력·실행이 가능합니다.",
                        checked = state.settings.showLogPanel,
                        onCheckedChange = onShowLogPanelChange,
                    )
                }
            }

            SettingsSectionTitle("앱 업데이트")
            Card {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "현재 버전 v${BuildConfig.VERSION_NAME}-${BuildConfig.BUILD_DATE} " +
                            "(versionCode ${BuildConfig.VERSION_CODE})",
                        fontWeight = FontWeight.SemiBold,
                    )
                    SettingsHint("공개 저장소 ${UpdateLogic.REPO} 의 최신 릴리스와 비교합니다.")

                    val update = state.updateState
                    SlimButton(
                        onClick = onCheckUpdate,
                        enabled = update !is UpdateState.Checking && update !is UpdateState.Downloading,
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (update is UpdateState.Checking) "확인 중…" else "업데이트 확인")
                    }

                    when (update) {
                        UpdateState.Idle ->
                            SettingsHint("새 버전이 있으면 여기에서 내려받아 바로 설치할 수 있습니다.")
                        UpdateState.Checking ->
                            Text(
                                "최신 버전을 확인하는 중…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        is UpdateState.UpToDate -> UpToDateContent(update, onDownloadUpdate)
                        is UpdateState.Available -> AvailableContent(update, onDownloadUpdate)
                        is UpdateState.Downloading -> DownloadingContent(update)
                        is UpdateState.Ready -> ReadyContent(update, onInstallDownloaded)
                        is UpdateState.Failed -> FailedContent(update, onCheckUpdate)
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkProfileCard(
    state: UiState,
    onCreateWorkProfile: () -> Unit,
    onDeleteWorkProfile: () -> Unit,
    onOpenAccountSettings: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val wp = state.workProfile
    val busy = state.workProfileBusy || state.busyPackage != null

    Card {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                Text(
                    WorkProfileLogic.statusTitle(wp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (wp.present) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                WorkProfileLogic.statusDetail(wp)?.let { detail ->
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SettingsHint(WorkProfileLogic.statusHint(wp))
            if (state.workProfileBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                SettingsHint("업무 프로필 설정을 처리하는 중…")
            }
            when {
                wp.canCreate -> {
                    SlimButton(
                        onClick = onCreateWorkProfile,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        wide = true,
                    ) {
                        Text("업무 프로필 만들기")
                    }
                }
                wp.present && wp.ownedByThisApp -> {
                    SlimOutlinedButton(
                        onClick = { confirmDelete = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        wide = true,
                    ) {
                        Text("업무 프로필 삭제")
                    }
                }
                wp.present || !wp.supported -> Unit
                else -> {
                    SlimOutlinedButton(
                        onClick = onOpenAccountSettings,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        wide = true,
                    ) {
                        Text("계정 설정 열기")
                    }
                }
            }
            HorizontalDivider()
            SettingsHint(WorkProfileLogic.COMMON_HINT)
        }
    }

    if (confirmDelete) {
        val userId = wp.userId
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("업무 프로필 삭제") },
            text = {
                Text(
                    "이 앱이 만든 업무 프로필" + (userId?.let { " (user $it)" } ?: "") +
                        "을 삭제할까요?\n업무 프로필 안의 모든 앱과 데이터가 삭제되며 되돌릴 수 없습니다."
                )
            },
            confirmButton = {
                SlimTextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteWorkProfile()
                    },
                ) {
                    Text("삭제", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                SlimTextButton(onClick = { confirmDelete = false }) { Text("취소") }
            },
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun SettingsHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SettingsMessageCard(message: String, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                message,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            SlimTextButton(onClick = onDismiss) { Text("닫기") }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun UpToDateContent(state: UpdateState.UpToDate, onDownload: () -> Unit) {
    Text(
        "최신 버전입니다 (v${state.current})",
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
    val latest = state.release
    when {
        latest == null ->
            SettingsHint("저장소에 표시된 릴리스가 없어 다시 받을 파일이 없습니다.")
        latest.apkUrl == null ->
            SettingsHint("이 릴리스에는 APK 파일이 없습니다.")
        else -> {
            SlimOutlinedButton(onClick = onDownload) { Text("최신 버전 다시 받기") }
            SettingsHint(
                "지금 버전의 설치 파일(${latest.apkName ?: "APK"})을 다시 내려받은 뒤 안드로이드 설치 화면을 엽니다."
            )
        }
    }
}

@Composable
private fun AvailableContent(state: UpdateState.Available, onDownload: () -> Unit) {
    Text(
        "새 버전 v${state.release.semver} 이 있습니다",
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
    if (state.release.displayVersion != state.release.semver) {
        SettingsHint("릴리스 태그 ${state.release.tagName}")
    }
    if (state.release.notes.isNotBlank()) {
        Text(
            state.release.notes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (state.release.apkUrl == null) {
        SettingsHint("이 릴리스에는 APK 파일이 없습니다. GitHub 저장소에서 직접 받아 주세요.")
    } else {
        SlimButton(onClick = onDownload) { Text("다운로드 및 설치") }
        SettingsHint("APK를 내려받은 뒤 안드로이드 설치 화면을 엽니다.")
    }
}

@Composable
private fun DownloadingContent(state: UpdateState.Downloading) {
    Text(
        "업데이트 파일을 내려받는 중… (${state.release.apkName ?: "APK"})",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    DownloadProgressView(state.progress)
}

@Composable
private fun ReadyContent(state: UpdateState.Ready, onInstall: () -> Unit) {
    Text(
        "다운로드 완료 · ${state.release.apkName ?: "APK"}",
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
    DownloadProgressView(state.progress)
    SettingsHint("설치 화면이 열리지 않았다면 아래 버튼을 눌러 주세요.")
    SlimOutlinedButton(onClick = onInstall) { Text("설치 화면 다시 열기") }
}

@Composable
private fun FailedContent(state: UpdateState.Failed, onRetry: () -> Unit) {
    Text(
        state.message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
    SlimOutlinedButton(onClick = onRetry) { Text("다시 확인") }
}

/**
 * Real download progress: a determinate bar with percent and received / total MB when the
 * total size is known, or an indeterminate bar with just the received amount otherwise.
 */
@Composable
private fun DownloadProgressView(progress: DownloadProgress) {
    val fraction = progress.fraction
    val barModifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .clip(RoundedCornerShape(50))
    if (fraction != null) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = barModifier,
        )
    } else {
        LinearProgressIndicator(modifier = barModifier)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        progress.percent?.let { percent ->
            Text(
                "$percent%",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = if (progress.hasTotal) {
                UpdateLogic.formatSize(progress.downloadedBytes, progress.totalBytes)
            } else {
                "받은 용량 ${UpdateLogic.formatBytes(progress.downloadedBytes)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
    }
}
