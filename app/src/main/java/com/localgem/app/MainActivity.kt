package com.localgem.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.localgem.app.ui.AppScreen
import com.localgem.app.ui.MainViewModel
import com.localgem.app.ui.screens.ChatScreen
import com.localgem.app.ui.screens.DreamStudioScreen
import com.localgem.app.ui.screens.ModelHubScreen
import com.localgem.app.ui.screens.SafetyScreen
import com.localgem.app.ui.screens.SwarmScreen
import com.localgem.app.ui.theme.LocalGemTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional notification permission for background download tray */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            val dreamState by viewModel.dreamState.collectAsState()
            val swarmState by viewModel.swarmState.collectAsState()
            val settings by viewModel.settings.collectAsState()
            val messages by viewModel.activeMessages.collectAsState()
            val sessions by viewModel.sessions.collectAsState()
            val profiles by viewModel.installedProfiles.collectAsState()
            val apiProviders by viewModel.apiProviders.collectAsState()
            val downloads by viewModel.downloads.collectAsState()
            val engineState by viewModel.engineState.collectAsState()

            LaunchedEffect(settings.darkTheme) {
                if (settings.darkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                }
            }

            BackHandler(enabled = uiState.currentScreen != AppScreen.CHAT) {
                viewModel.navigateTo(AppScreen.CHAT)
            }

            LocalGemTheme(
                darkTheme = settings.darkTheme,
                appLanguage = settings.appLanguage
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    AnimatedContent(
                        targetState = uiState.currentScreen,
                        transitionSpec = {
                            val enteringSubScreen = targetState != AppScreen.CHAT
                            val animMs = 240
                            if (enteringSubScreen) {
                                (slideInHorizontally(tween(animMs, easing = FastOutSlowInEasing)) { it / 6 } +
                                    fadeIn(tween(animMs))) togetherWith
                                    (slideOutHorizontally(tween(animMs, easing = FastOutSlowInEasing)) { -it / 10 } +
                                        fadeOut(tween(180)))
                            } else {
                                (slideInHorizontally(tween(animMs, easing = FastOutSlowInEasing)) { -it / 6 } +
                                    fadeIn(tween(animMs))) togetherWith
                                    (slideOutHorizontally(tween(animMs, easing = FastOutSlowInEasing)) { it / 6 } +
                                        fadeOut(tween(180)))
                            }
                        },
                        label = "screen_transition"
                    ) { screen ->
                        when (screen) {
                            AppScreen.CHAT -> ChatScreen(
                                uiState = uiState,
                                messages = messages,
                                sessions = sessions,
                                installedProfiles = profiles,
                                apiProviders = apiProviders,
                                loadedModelPath = engineState.loadedModelPath,
                                webAccessMode = settings.webAccessMode,
                                onCycleWebMode = viewModel::cycleWebAccessMode,
                                onToggleQuickLanguage = viewModel::toggleQuickLanguage,
                                onSendMessage = viewModel::sendMessage,
                                onStopGeneration = viewModel::stopGeneration,
                                onNewChat = viewModel::startNewChat,
                                onSelectSession = viewModel::selectSession,
                                onDeleteSession = viewModel::deleteSession,
                                onSelectPinnedProfile = viewModel::selectPinnedProfile,
                                onToggleFavoriteProfile = viewModel::toggleProfileFavorite,
                                onDeleteProfile = { prof -> viewModel.deleteProfile(prof, true) },
                                onNavigate = viewModel::navigateTo,
                                onDismissBanner = viewModel::dismissBanner
                            )

                            AppScreen.SWARM -> SwarmScreen(
                                swarmState = swarmState,
                                installedProfiles = profiles,
                                apiProviders = apiProviders,
                                bannerMessageTr = uiState.bannerMessageTr,
                                onDismissBanner = viewModel::dismissBanner,
                                onBack = { viewModel.navigateTo(AppScreen.CHAT) },
                                onOpenFreeApis = { viewModel.navigateTo(AppScreen.MODEL_HUB, 1) },
                                onSelectPreset = viewModel::selectSwarmPreset,
                                onSelectMode = viewModel::selectSwarmMode,
                                onToggleWebResearch = viewModel::toggleSwarmWebResearch,
                                onAutoRebuildTeam = viewModel::autoRebuildSwarmTeam,
                                onUpdateMember = viewModel::updateSwarmMember,
                                onSetCoordinator = viewModel::setSwarmCoordinator,
                                onAddMember = viewModel::addSwarmMember,
                                onRemoveMember = viewModel::removeSwarmMember,
                                onRunSwarm = viewModel::runSwarmTask,
                                onStopSwarm = viewModel::stopSwarm,
                                onClearBoard = viewModel::clearSwarmBoard,
                                onExportToChat = viewModel::exportSwarmToChat,
                                onConnectGitHubToken = viewModel::connectGitHubToken,
                                onRefreshGitHubRepos = viewModel::refreshGitHubRepos,
                                onDisconnectGitHub = viewModel::disconnectGitHub,
                                onAttachGitHubRepo = viewModel::attachGitHubRepo,
                                onDetachGitHubRepo = viewModel::detachGitHubRepo,
                                onToggleGitHubFile = viewModel::toggleGitHubFileSelection,
                                onClearGitHubFiles = viewModel::clearGitHubFileSelection,
                                onPushSwarmPr = viewModel::pushSwarmEditsToGitHubPr
                            )

                            AppScreen.MODEL_HUB -> ModelHubScreen(
                                initialTab = uiState.modelHubInitialTab,
                                installedProfiles = profiles,
                                apiProviders = apiProviders,
                                fetchingModelsProviderId = uiState.fetchingModelsProviderId,
                                downloads = downloads,
                                loadedModelPath = engineState.loadedModelPath,
                                bannerMessageTr = uiState.bannerMessageTr,
                                onDismissBanner = viewModel::dismissBanner,
                                onBack = { viewModel.navigateTo(AppScreen.CHAT) },
                                onStartCatalogDownload = viewModel::startCatalogDownload,
                                onPauseDownload = viewModel::pauseDownload,
                                onStartCustomUrlDownload = viewModel::startCustomUrlDownload,
                                onImportLocalGguf = viewModel::importLocalGguf,
                                onSaveApiProvider = viewModel::saveApiProvider,
                                onFetchProviderModels = viewModel::fetchModelsForProvider,
                                onToggleApiProvider = viewModel::toggleApiProviderEnabled,
                                onDeleteApiProvider = viewModel::deleteApiProvider,
                                onAddCloudModelProfile = viewModel::addCloudModelProfile,
                                onAddAllCloudModels = viewModel::addAllCloudModelsForProvider,
                                onUpdateProfile = viewModel::updateProfile,
                                onToggleFavoriteProfile = viewModel::toggleProfileFavorite,
                                onCloneProfile = viewModel::cloneProfileWithNickname,
                                onDeleteProfile = viewModel::deleteProfile,
                                onDeleteProfiles = viewModel::deleteProfiles,
                                onUnloadModel = viewModel::unloadModelNow
                            )

                            AppScreen.DREAM_STUDIO -> DreamStudioScreen(
                                dreamState = dreamState,
                                downloads = downloads,
                                bannerMessageTr = uiState.bannerMessageTr,
                                onDismissBanner = viewModel::dismissBanner,
                                onBack = { viewModel.navigateTo(AppScreen.CHAT) },
                                onSelectBackend = viewModel::selectDreamBackend,
                                onSelectLocalModelPath = viewModel::selectDreamLocalModel,
                                onGenerate = viewModel::generateDreamImage,
                                onCancelGeneration = viewModel::cancelDreamGeneration,
                                onDownloadSdModel = viewModel::downloadSdModel,
                                onDeleteSdModel = viewModel::deleteSdModelFile,
                                onPauseDownload = viewModel::pauseDownload,
                                onImportLocalSdModel = viewModel::importLocalSdModel,
                                onSaveToGallery = viewModel::saveDreamToGallery,
                                onDeleteImage = viewModel::deleteDreamImage
                            )

                            AppScreen.SAFETY -> SafetyScreen(
                                telemetry = uiState.telemetry,
                                settings = settings,
                                tempRootStatus = uiState.tempRootStatus,
                                engineState = engineState,
                                onBack = { viewModel.navigateTo(AppScreen.CHAT) },
                                onLanguageChange = viewModel::setAppLanguage,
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
    }
}
