package com.pzlab.dualappinstaller

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pzlab.dualappinstaller.ui.DualAppTheme
import com.pzlab.dualappinstaller.ui.HomeScreen
import com.pzlab.dualappinstaller.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /** System work profile provisioning screen: RESULT_OK once the user approved and it finished. */
    private val provisionProfileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onWorkProfileProvisioningResult(result.resultCode == RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DualAppTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                when (state.screen) {
                    AppScreen.HOME -> HomeScreen(
                        state = state,
                        onRefresh = viewModel::refreshAll,
                        onRequestPermission = viewModel::requestShizukuPermission,
                        onSelectUser = viewModel::selectUser,
                        onQueryChange = viewModel::setQuery,
                        onCopyInstall = viewModel::copyInstall,
                        onLaunch = viewModel::launchApp,
                        onDelete = viewModel::deleteApp,
                        onTogglePin = viewModel::togglePinned,
                        onMovePinnedUp = viewModel::movePinnedUp,
                        onMovePinnedDown = viewModel::movePinnedDown,
                        onOpenDualMessengerSettings = ::openDualMessengerSettings,
                        onOpenSettings = viewModel::openSettings,
                        onDismissSsaid = viewModel::clearSsaidWarning,
                        onDismissMessage = viewModel::clearMessage,
                        onRunCommand = viewModel::runConsoleCommand,
                        onClearLog = viewModel::clearLog,
                    )
                    AppScreen.SETTINGS -> SettingsScreen(
                        state = state,
                        onBack = viewModel::closeSettings,
                        onAutoPinOnInstallChange = viewModel::setAutoPinOnInstall,
                        onAutoUnpinOnDeleteChange = viewModel::setAutoUnpinOnDelete,
                        onShowLogPanelChange = viewModel::setShowLogPanel,
                        onCheckUpdate = viewModel::checkForUpdate,
                        onDownloadUpdate = viewModel::downloadUpdate,
                        onInstallDownloaded = viewModel::installDownloaded,
                        onDismissMessage = viewModel::clearMessage,
                        onCreateWorkProfile = ::startWorkProfileProvisioning,
                        onDeleteWorkProfile = viewModel::deleteOwnWorkProfile,
                        onOpenAccountSettings = ::openAccountSettings,
                    )
                }
            }
        }
        // App Link (https://pzsx.github.io/open/dualapp?user=96) also works when it cold-starts the app.
        viewModel.handleDeepLink(intent?.dataString)
    }

    /** App Link while the app is already on top (singleTop): deliver the new intent to the view model. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleDeepLink(intent.dataString)
    }

    /**
     * Opens Samsung's Dual Messenger screen. Tries the known Samsung components first and
     * falls back to the general Settings screens, so it never crashes on any One UI version.
     */
    private fun openDualMessengerSettings() {
        val attempts = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.android.settings",
                    "com.samsung.android.settings.dualapp.DualAppSettingsActivity",
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.samsung.android.da.daagent",
                    "com.samsung.android.da.daagent.activity.DualAppActivity",
                )
            ),
            Intent(Settings.ACTION_APPLICATION_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in attempts) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            } catch (_: Throwable) {
                // Try the next candidate.
            }
        }
        Toast.makeText(this, "삼성 설정 화면을 열 수 없습니다.", Toast.LENGTH_SHORT).show()
    }

    /** Launches DevicePolicyManager's work profile provisioning screen (user approves once). */
    private fun startWorkProfileProvisioning() {
        val intent = viewModel.requestWorkProfileProvisioning() ?: return
        try {
            provisionProfileLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            viewModel.onWorkProfileLaunchFailed("업무 프로필 설정 화면을 찾을 수 없습니다.")
        } catch (t: Throwable) {
            viewModel.onWorkProfileLaunchFailed(t.message ?: t.javaClass.simpleName)
        }
    }

    /** Best-effort shortcut to the Accounts screen, where a work profile can be removed. */
    private fun openAccountSettings() {
        val attempts = listOf(
            Intent(Settings.ACTION_SYNC_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in attempts) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            } catch (_: Throwable) {
                // Try the next candidate.
            }
        }
        Toast.makeText(this, "설정 화면을 열 수 없습니다.", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}
