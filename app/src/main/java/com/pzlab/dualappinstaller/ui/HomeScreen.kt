package com.pzlab.dualappinstaller.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pzlab.dualappinstaller.BuildConfig
import com.pzlab.dualappinstaller.R
import com.pzlab.dualappinstaller.UiState
import com.pzlab.dualappinstaller.core.AppEntry
import com.pzlab.dualappinstaller.core.CommandConsoleLogic
import com.pzlab.dualappinstaller.core.GuestModeLogic
import com.pzlab.dualappinstaller.core.SSAID_NOTICE
import com.pzlab.dualappinstaller.core.ShizukuStatus
import com.pzlab.dualappinstaller.core.ShizukuStatusText
import com.pzlab.dualappinstaller.core.WorkProfileLogic
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onSelectUser: (Int) -> Unit,
    onQueryChange: (String) -> Unit,
    onCopyInstall: (String) -> Unit,
    onLaunch: (String) -> Unit,
    onDelete: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onMovePinnedUp: (String) -> Unit,
    onMovePinnedDown: (String) -> Unit,
    onOpenDualMessengerSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSsaid: () -> Unit,
    onDismissMessage: () -> Unit,
    onRunCommand: (String) -> Unit,
    onClearLog: () -> Unit,
) {
    var deleteCandidate by remember { mutableStateOf<AppEntry?>(null) }
    var showHelp by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("듀얼앱 설치기", fontWeight = FontWeight.Bold)
                        Text(
                            "v${BuildConfig.VERSION_NAME}-${BuildConfig.BUILD_DATE}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "설정")
                    }
                    IconButton(onClick = { showHelp = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_help_outline),
                            contentDescription = "도움말",
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = state.busyPackage == null) {
                        Icon(Icons.Default.Refresh, contentDescription = "새로고침")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
        ) {
            StatusBar(state, onRequestPermission)
            Spacer(Modifier.height(8.dp))
            TargetProfileCard(state, onRefresh, onSelectUser, onOpenDualMessengerSettings)
            if (state.ssaidWarning) {
                Spacer(Modifier.height(8.dp))
                SsaidWarningCard(onDismissSsaid)
            }
            state.message?.let { msg ->
                Spacer(Modifier.height(8.dp))
                MessageCard(msg, onDismissMessage)
            }
            Spacer(Modifier.height(8.dp))
            SearchField(state.query, onQueryChange)
            if (state.busyLabel != null) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                val pinnedSet = state.pinnedPackages.toSet()
                val pinnedApps = state.filteredApps.filter { it.packageName in pinnedSet }
                val regularApps = state.filteredApps.filter { it.packageName !in pinnedSet }
                when {
                    state.apps.isEmpty() -> item { EmptyAppsHint() }
                    state.filteredApps.isEmpty() -> item { Text("검색 결과가 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    else -> {
                        if (pinnedApps.isNotEmpty()) {
                            item(key = "header-pinned") { SectionHeader("상단 고정") }
                            items(pinnedApps, key = { "app-${it.packageName}" }) { app ->
                                AppRow(
                                    app = app,
                                    installed = state.installedPackages.contains(app.packageName),
                                    enabled = state.serviceReady && state.selectedUserId != null && state.busyPackage == null,
                                    busy = state.busyPackage == app.packageName,
                                    targetUserId = state.selectedUserId,
                                    isGuest = state.selectedIsGuest,
                                    pinned = true,
                                    showReorder = state.pinnedPackages.size > 1,
                                    canMoveUp = state.pinnedPackages.indexOf(app.packageName) > 0,
                                    canMoveDown = state.pinnedPackages.indexOf(app.packageName) < state.pinnedPackages.size - 1,
                                    onCopyInstall = { onCopyInstall(app.packageName) },
                                    onLaunch = { onLaunch(app.packageName) },
                                    onDelete = { deleteCandidate = app },
                                    onTogglePin = { onTogglePin(app.packageName) },
                                    onMoveUp = { onMovePinnedUp(app.packageName) },
                                    onMoveDown = { onMovePinnedDown(app.packageName) },
                                )
                            }
                        }
                        if (regularApps.isNotEmpty()) {
                            if (pinnedApps.isNotEmpty()) {
                                item(key = "header-regular") { SectionHeader("전체 앱") }
                            }
                            items(regularApps, key = { "app-${it.packageName}" }) { app ->
                                AppRow(
                                    app = app,
                                    installed = state.installedPackages.contains(app.packageName),
                                    enabled = state.serviceReady && state.selectedUserId != null && state.busyPackage == null,
                                    busy = state.busyPackage == app.packageName,
                                    targetUserId = state.selectedUserId,
                                    isGuest = state.selectedIsGuest,
                                    pinned = false,
                                    showReorder = false,
                                    canMoveUp = false,
                                    canMoveDown = false,
                                    onCopyInstall = { onCopyInstall(app.packageName) },
                                    onLaunch = { onLaunch(app.packageName) },
                                    onDelete = { deleteCandidate = app },
                                    onTogglePin = { onTogglePin(app.packageName) },
                                    onMoveUp = { onMovePinnedUp(app.packageName) },
                                    onMoveDown = { onMovePinnedDown(app.packageName) },
                                )
                            }
                        }
                    }
                }
            }
            if (state.settings.showLogPanel) {
                LogPanel(state = state, onRunCommand = onRunCommand, onClearLog = onClearLog)
            }
        }
    }

    deleteCandidate?.let { app ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("프로필에서 삭제") },
            text = {
                Text("${app.label} (${app.packageName})을(를) 프로필 ${state.selectedUserId ?: 0}에서 삭제할까요?\n메인 프로필의 앱은 그대로 유지됩니다.")
            },
            confirmButton = {
                SlimTextButton(
                    onClick = {
                        onDelete(app.packageName)
                        deleteCandidate = null
                    },
                ) {
                    Text("삭제", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                SlimTextButton(onClick = { deleteCandidate = null }) { Text("취소") }
            },
        )
    }

    if (showHelp) {
        HelpDialog(onDismiss = { showHelp = false })
    }
}

@Composable
private fun StatusBar(state: UiState, onRequestPermission: () -> Unit) {
    val (dot, title, hint) = when (state.shizukuStatus) {
        ShizukuStatus.NOT_INSTALLED -> Triple(
            MaterialTheme.colorScheme.error,
            ShizukuStatusText.title(ShizukuStatus.NOT_INSTALLED),
            ShizukuStatusText.hint(ShizukuStatus.NOT_INSTALLED, state.serviceReady),
        )
        ShizukuStatus.NOT_RUNNING -> Triple(
            MaterialTheme.colorScheme.error,
            ShizukuStatusText.title(ShizukuStatus.NOT_RUNNING),
            ShizukuStatusText.hint(ShizukuStatus.NOT_RUNNING, state.serviceReady),
        )
        ShizukuStatus.PERMISSION_REQUIRED -> Triple(
            Color(0xFFE59A00),
            ShizukuStatusText.title(ShizukuStatus.PERMISSION_REQUIRED),
            ShizukuStatusText.hint(ShizukuStatus.PERMISSION_REQUIRED, state.serviceReady),
        )
        ShizukuStatus.READY -> Triple(
            Color(0xFF2E9E5B),
            ShizukuStatusText.title(ShizukuStatus.READY, state.uid),
            ShizukuStatusText.hint(ShizukuStatus.READY, state.serviceReady),
        )
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dot),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED) {
                SlimButton(onClick = onRequestPermission) {
                    Text("권한 요청")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetProfileCard(
    state: UiState,
    onRefresh: () -> Unit,
    onSelectUser: (Int) -> Unit,
    onOpenDualMessengerSettings: () -> Unit,
) {
    Card {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("대상 프로필", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                SlimOutlinedButton(
                    onClick = onRefresh,
                    enabled = state.busyPackage == null,
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("새로고침")
                }
            }
            Spacer(Modifier.height(4.dp))
            if (state.users.isEmpty()) {
                Text(
                    "DUAL_APP 프로필이 아직 감지되지 않았습니다.\n삼성 설정 → 듀얼 메신저에서 앱을 하나 켜면 프로필이 생성됩니다.\n⚙ 설정의 [업무 프로필]에서 업무 프로필을 직접 만들 수도 있습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                SlimButton(
                    onClick = onOpenDualMessengerSettings,
                    modifier = Modifier.fillMaxWidth(),
                    wide = true,
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("듀얼 메신저 설정 열기")
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    state.users.forEach { user ->
                        FilterChip(
                            selected = user.id == state.selectedUserId,
                            onClick = { onSelectUser(user.id) },
                            modifier = Modifier.height(SlimButtonDefaults.ChipHeight),
                            label = {
                                Text(
                                    WorkProfileLogic.chipLabel(user),
                                    style = SlimButtonDefaults.SmallLabelStyle,
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }
                if (state.selectedIsGuest) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        GuestModeLogic.GUEST_NOTICE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                SlimOutlinedButton(onClick = onOpenDualMessengerSettings) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("듀얼 메신저 설정 열기")
                }
            }
        }
    }
}

@Composable
private fun SsaidWarningCard(onDismiss: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(8.dp))
            Text(
                SSAID_NOTICE,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            SlimTextButton(onClick = onDismiss) { Text("닫기") }
        }
    }
}

@Composable
private fun MessageCard(message: String, onDismiss: () -> Unit) {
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
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("앱 이름 · 패키지 검색") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        shape = RoundedCornerShape(12.dp),
    )
}

@Composable
private fun EmptyAppsHint() {
    Text(
        "표시할 사용자 앱이 없습니다.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppRow(
    app: AppEntry,
    installed: Boolean,
    enabled: Boolean,
    busy: Boolean,
    targetUserId: Int?,
    isGuest: Boolean,
    pinned: Boolean,
    showReorder: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onCopyInstall: () -> Unit,
    onLaunch: () -> Unit,
    onDelete: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (pinned) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (pinned) {
                            Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    "상단 고정",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            app.label,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    StatusBadge(installed, targetUserId)
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = if (pinned) "상단 고정 해제" else "상단 고정",
                        tint = if (pinned) Color(0xFFE59A00) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SlimTonalButton(onClick = onCopyInstall, enabled = enabled) {
                    Text("복사 설치")
                }
                if (installed) {
                    if (GuestModeLogic.showLaunchButton(installed, isGuest)) {
                        SlimTonalButton(onClick = onLaunch, enabled = enabled) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("실행")
                        }
                    }
                    SlimOutlinedButton(onClick = onDelete, enabled = enabled) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("삭제")
                    }
                }
                if (pinned && showReorder) {
                    SlimOutlinedButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text("위로")
                    }
                    SlimOutlinedButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text("아래로")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(installed: Boolean, targetUserId: Int?) {
    val text = when {
        targetUserId == null -> "프로필 미선택"
        installed -> "설치됨 · ${targetUserId}"
        else -> "미설치 · ${targetUserId}"
    }
    val background = if (installed) Color(0xFF2E9E5B).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
    val foreground = if (installed) Color(0xFF2E9E5B) else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(color = background, shape = RoundedCornerShape(50)) {
        Text(
            text,
            color = foreground,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun LogPanel(state: UiState, onRunCommand: (String) -> Unit, onClearLog: () -> Unit) {
    // Collapsed by default so the app list gets the whole screen; tap the header to expand.
    var expanded by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val clipboard = LocalClipboardManager.current
    val canRun = state.serviceReady && !state.commandRunning
    val suggestions = CommandConsoleLogic.suggestions(state.commandHistory)

    LaunchedEffect(state.logText, expanded) {
        if (expanded) scroll.scrollTo(scroll.maxValue)
    }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    fun submit() {
        val cmd = CommandConsoleLogic.normalize(command) ?: return
        if (state.commandRunning) return
        onRunCommand(cmd)
        // Keep the text when Shizuku is not ready so it can be retried after connecting.
        if (state.serviceReady) command = ""
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "실행 로그",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (state.logTitle.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        state.logTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "실행 로그 접기" else "실행 로그 펼치기",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BasicTextField(
                        value = command,
                        onValueChange = { command = it.replace("\n", " ") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !state.commandRunning,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        RoundedCornerShape(9.dp),
                                    )
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (command.isEmpty()) {
                                    Text(
                                        "셸 명령어 입력 (예: pm list users)",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    SlimButton(onClick = { submit() }, enabled = canRun && command.isNotBlank()) {
                        if (state.commandRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("실행 중")
                        } else {
                            Text("실행")
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    suggestions.forEach { item ->
                        CommandChip(
                            text = item,
                            enabled = !state.commandRunning,
                            onClick = { command = item },
                        )
                    }
                }
                if (!state.serviceReady) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Shizuku 셸 서비스가 연결되면 명령을 실행할 수 있습니다.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 130.dp)
                        .verticalScroll(scroll),
                ) {
                    Text(
                        state.logText.ifBlank { "명령을 실행하면 여기에 출력이 표시됩니다." },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (copied) {
                        Text(
                            "복사됨",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    SlimTextButton(
                        onClick = {
                            if (state.logText.isNotBlank()) {
                                clipboard.setText(AnnotatedString(state.logText))
                                copied = true
                            }
                        },
                        enabled = state.logText.isNotBlank(),
                    ) {
                        Text("복사")
                    }
                    SlimTextButton(
                        onClick = onClearLog,
                        enabled = state.logText.isNotBlank() || state.logTitle.isNotBlank(),
                    ) {
                        Text("지우기")
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandChip(text: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_help_outline),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("도움말", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HelpSection(
                    heading = "1. 사전 준비",
                    body = "무선 디버깅 ON → Shizuku 앱 실행 → 이 앱에서 Shizuku 권한 허용.\n설치·실행을 끝낸 뒤에는 무선 디버깅을 꺼도 그대로 유지됩니다.",
                )
                HelpSection(
                    heading = "2. DUAL_APP 유저 자동 탐지",
                    body = "삼성 듀얼 메신저로 만든 공간(95, 96, 97…)을 자동으로 선택합니다.\n" +
                        "프로필이 아직 없으면 [듀얼 메신저 설정 열기] 버튼으로 삼성 듀얼 메신저 설정을 엽니다.\n" +
                        "다른 프로필(10 Island 등)도 칩을 눌러 전환할 수 있습니다.",
                )
                HelpSection(
                    heading = "3. 복사 설치 / 실행 / 삭제",
                    body = "• 복사 설치 — 메인(0)에 깔린 앱을 선택한 공간에 그대로 복사 (pm install-existing)\n" +
                        "• 실행 — 해당 공간의 앱을 바로 실행\n" +
                        "• 삭제 — 선택한 공간의 앱만 제거 (메인 앱은 유지)\n" +
                        "• 게스트는 설치·삭제만 가능(전환·실행은 User-Hopper 등 사용)",
                )
                HelpSection(
                    heading = "4. 상단 고정 · 순서",
                    body = "• 앱 오른쪽 별(★)을 눌러 고정/해제\n" +
                        "• 복사 설치하면 자동으로 상단 고정(⚙ 설정에서 끌 수 있음)\n" +
                        "• 삭제 시 자동 해제는 기본 꺼짐(⚙ 설정에서 켤 수 있음)\n" +
                        "• 고정 앱이 2개 이상이면 [위로]·[아래로]로 순서를 바꿉니다\n" +
                        "• 처음 설치할 때는 Pickle가 고정되어 있습니다",
                )
                HelpSection(
                    heading = "5. 0.1초 튕김(SSAID 크래시) 대처",
                    body = "삼성 설정 → 유용한 기능 → 듀얼 메신저 전부 OFF → 재부팅 → 메신저 1개만 ON으로 새 번호(96, 97…) 생성 후 다시 복사 설치.",
                )
                HelpSection(
                    heading = "6. 업무 프로필 만들기",
                    body = "• ⚙ 설정 → [업무 프로필]에서 상태를 확인하고 [업무 프로필 만들기] — Island나 ADB 없이 안드로이드 표준 업무 프로필(관리 프로필)을 만듭니다. 확인 화면에서 한 번 허용하면 됩니다\n" +
                        "• 만든 프로필은 대상 프로필 칩 [업무 프로필 (10)]에 나타나 바로 복사 설치할 수 있습니다\n" +
                        "• 기기당 하나만 만들 수 있고, 이미 다른 앱(Island 등)이 만든 업무 프로필이 있으면 그것이 표시됩니다\n" +
                        "• 지우기 — 이 앱이 만든 업무 프로필은 [업무 프로필 삭제], 다른 앱(Island 등)이 만든 프로필은 설정 → 계정 및 백업 → 계정 관리 → 업무 탭 → 업무 프로필 삭제\n" +
                        "• 이 앱을 삭제해도 업무 프로필이 남아 있을 수 있으니 지우기는 위 경로를 이용하세요",
                )
                HelpSection(
                    heading = "7. 설정(⚙) · 앱 업데이트",
                    body = "• ⚙ 설정 — 업무 프로필 · 설치 시 자동 고정 · 삭제 시 자동 해제 · 실행 로그 표시\n" +
                        "• 앱 업데이트 — [업데이트 확인]으로 GitHub Releases 최신 버전을 확인하고 [다운로드 및 설치]\n" +
                        "• 최신 버전일 때도 [최신 버전 다시 받기]로 재설치할 수 있습니다\n" +
                        "• 처음 설치할 때는 ‘앱 설치 허용’을 켜야 설치 화면이 열립니다",
                )
                HelpSection(
                    heading = "8. 실행 로그 명령어 입력",
                    body = "⚙ 설정에서 실행 로그 표시를 켜고 로그 패널을 펼치면 셸 명령어를 한 번씩 실행할 수 있습니다(단발성 uid=2000, 대화형 터미널 미지원, 15초 타임아웃).",
                )
                HelpSection(
                    heading = "9. 재발 방지 팁",
                    body = "• 기준 메신저 OFF 금지\n• vending 등 불필요한 시스템 앱 추가 금지\n• 업데이트는 메인(0)에서만 진행",
                )
            }
        },
        confirmButton = {
            SlimTextButton(onClick = onDismiss) { Text("닫기") }
        },
    )
}

@Composable
private fun HelpSection(heading: String, body: String) {
    Column {
        Text(heading, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(2.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
