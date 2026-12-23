package com.pzlab.dualappinstaller

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pzlab.dualappinstaller.ui.DualAppTheme
import com.pzlab.dualappinstaller.ui.HomeScreen

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DualAppTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                HomeScreen(
                    state = state,
                    onRefresh = viewModel::refreshAll,
                    onRequestPermission = viewModel::requestShizukuPermission,
                    onSelectUser = viewModel::selectUser,
                    onQueryChange = viewModel::setQuery,
                    onCopyInstall = viewModel::copyInstall,
                    onLaunch = viewModel::launchApp,
                    onDelete = viewModel::deleteApp,
                    onDismissSsaid = viewModel::clearSsaidWarning,
                    onDismissMessage = viewModel::clearMessage,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}
