package com.localgem.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.localgem.app.ui.AppScreen
import com.localgem.app.ui.MainViewModel
import com.localgem.app.ui.screens.ChatScreen
import com.localgem.app.ui.screens.ModelHubScreen
import com.localgem.app.ui.screens.SafetyScreen
import com.localgem.app.ui.theme.LocalGemTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            val settings by viewModel.settings.collectAsState()
            val messages by viewModel.activeMessages.collectAsState()
            val sessions by viewModel.sessions.collectAsState()
            val profiles by viewModel.installedProfiles.collectAsState()
            val downloads by viewModel.downloads.collectAsState()
            val engineState by viewModel.engineState.collectAsState()

            LocalGemTheme(darkTheme = settings.darkTheme) {
                when (uiState.currentScreen) {
                    AppScreen.CHAT -> ChatScreen(
                        uiState = uiState,
                        messages = messages,
                        sessions = sessions,
                        installedProfiles = profiles,
                        loadedModelPath = engineState.loadedModelPath,
                        onSendMessage = viewModel::sendMessage,
                        onStopGeneration = viewModel::stopGeneration,
                        onNewChat = viewModel::startNewChat,
                        onSelectSession = viewModel::selectSession,
                        onDeleteSession = viewModel::deleteSession,
                        onSelectPinnedProfile = viewModel::selectPinnedProfile,
                        onNavigate = viewModel::navigateTo,
                        onDismissBanner = viewModel::dismissBanner
                    )

                    AppScreen.MODEL_HUB -> ModelHubScreen(
                        installedProfiles = profiles,
                        downloads = downloads,
                        loadedModelPath = engineState.loadedModelPath,
                        onBack = { viewModel.navigateTo(AppScreen.CHAT) },
                        onStartCatalogDownload = viewModel::startCatalogDownload,
                        onPauseDownload = viewModel::pauseDownload,
                        onStartCustomUrlDownload = viewModel::startCustomUrlDownload,
                        onImportLocalGguf = viewModel::importLocalGguf,
                        onUpdateProfile = viewModel::updateProfile,
                        onCloneProfile = viewModel::cloneProfileWithNickname,
                        onDeleteProfile = viewModel::deleteProfile,
                        onUnloadModel = viewModel::unloadModelNow
                    )

                    AppScreen.SAFETY -> SafetyScreen(
                        telemetry = uiState.telemetry,
                        settings = settings,
                        tempRootStatus = uiState.tempRootStatus,
                        engineState = engineState,
                        onBack = { viewModel.navigateTo(AppScreen.CHAT) },
                        onReserveChange = viewModel::setSystemReserveMb,
                        onThreadsChange = viewModel::setMaxThreads,
                        onThermalCapChange = viewModel::setThermalCapC,
                        onKvQuantChange = viewModel::setKvQuantQ8,
                        onAutoUnloadChange = viewModel::setAutoUnloadMinutes,
                        onTempRootGuardsChange = viewModel::setTempRootGuards,
                        onDarkThemeChange = viewModel::setDarkTheme,
                        onDropCacheClick = viewModel::triggerManualCacheDrop,
                        onRecheckRoot = viewModel::recheckTempRoot,
                        onUnloadModelNow = viewModel::unloadModelNow
                    )
                }
            }
        }
    }
}
