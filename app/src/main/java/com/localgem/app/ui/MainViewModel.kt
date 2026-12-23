package com.localgem.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.localgem.app.LocalGemApp
import com.localgem.app.cloud.ApiProviderPresets
import com.localgem.app.data.AiProfileEntity
import com.localgem.app.data.ApiProviderEntity
import com.localgem.app.data.AppSettings
import com.localgem.app.data.ChatMessageEntity
import com.localgem.app.data.ChatSessionEntity
import com.localgem.app.engine.StreamEvent
import com.localgem.app.models.CatalogModel
import com.localgem.app.models.DownloadTaskState
import com.localgem.app.models.ModelDownloadService
import com.localgem.app.models.RouteCategory
import com.localgem.app.router.AutoRouter
import com.localgem.app.safety.DeviceGuard
import com.localgem.app.safety.DeviceTelemetry
import com.localgem.app.safety.LoadSafetyVerdict
import com.localgem.app.safety.TempRootHelper
import com.localgem.app.safety.TempRootStatus
import com.localgem.app.safety.ThermalState
import com.localgem.app.ui.components.splitThinkTags
import com.localgem.app.web.WebAccessMode
import com.localgem.app.web.WebResearchEngine
import com.localgem.app.web.WebSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class AppScreen {
    CHAT, SWARM, MODEL_HUB, DREAM_STUDIO, SAFETY
}

enum class DreamBackend(val labelTr: String) {
    LOCAL_SD("📱 Yerel Offline (SD.cpp)"),
    CLOUD_FLUX("☁️ Ücretsiz FLUX"),
    CLOUD_TURBO("⚡ Ücretsiz Turbo")
}

data class DreamUiState(
    val selectedBackend: DreamBackend = DreamBackend.CLOUD_FLUX,
    val localSdModels: List<File> = emptyList(),
    val localNpuPacks: List<File> = emptyList(),
    val selectedLocalModelPath: String? = null,
    val isGenerating: Boolean = false,
    val currentStep: Int = 0,
    val totalSteps: Int = 0,
    val statusTextTr: String? = null,
    val previewImagePath: String? = null,
    val previewTick: Long = 0L,
    val currentImagePath: String? = null,
    val lastPrompt: String = "",
    val savedImages: List<File> = emptyList()
)

data class ChatUiState(
    val currentScreen: AppScreen = AppScreen.CHAT,
    val modelHubInitialTab: Int = 0, // 0 = AI'larım, 1 = Ücretsiz API'ler, 2 = Yerel Katalog
    val activeSessionId: String? = null,
    val pinnedProfileId: String? = null, // null => Otomatik Yönlendirme (Auto-Router)
    val isLoadingModel: Boolean = false,
    val isGenerating: Boolean = false,
    val statusTextTr: String? = null,
    val streamingRawText: String = "",
    val activeGeneratingProfile: AiProfileEntity? = null,
    val activeRoutingBadge: String? = null,
    val activeWebSources: List<WebSource> = emptyList(),
    val bannerMessageTr: String? = null,
    val telemetry: DeviceTelemetry? = null,
    val tempRootStatus: TempRootStatus = TempRootStatus(false, false, "Denetleniyor..."),
    val fetchingModelsProviderId: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LocalGemApp
    private val apiProviderDao = app.database.apiProviderDao()
    private val profileDao = app.database.aiProfileDao()
    private val chatDao = app.database.chatDao()
    private val settingsStore = app.settingsStore
    private val downloader = app.downloader
    private val engineClient = app.engineClient
    private val cloudApiClient = app.cloudApiClient
    private val webResearchEngine = app.webResearchEngine
    private val sdEngineClient = app.sdEngineClient
    private val cloudImageClient = app.cloudImageClient

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _dreamState = MutableStateFlow(DreamUiState())
    val dreamState: StateFlow<DreamUiState> = _dreamState.asStateFlow()

    private val _swarmState = MutableStateFlow(com.localgem.app.swarm.SwarmUiState())
    val swarmState: StateFlow<com.localgem.app.swarm.SwarmUiState> = _swarmState.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val apiProviders: StateFlow<List<ApiProviderEntity>> = apiProviderDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val installedProfiles: StateFlow<List<AiProfileEntity>> = profileDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sessions: StateFlow<List<ChatSessionEntity>> = chatDao.observeSessions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val downloads: StateFlow<Map<String, DownloadTaskState>> = downloader.downloads

    val engineState = engineClient.state

    val activeMessages: StateFlow<List<ChatMessageEntity>> = _uiState
        .flatMapLatest { state ->
            val sid = state.activeSessionId
            if (sid == null) flowOf(emptyList()) else chatDao.observeMessages(sid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var generationJob: Job? = null
    private var dreamJob: Job? = null
    private var swarmJob: Job? = null
    private var idleUnloadJob: Job? = null
    private var lastEngineSessionId: String? = null
    private var lastEngineProfileId: String? = null

    init {
        startTelemetryLoop()
        probeTempRoot()
        observeEngineRecovery()
        refreshDreamAssets()
        viewModelScope.launch {
            downloads.collect { map ->
                if (map.values.any { it.status == com.localgem.app.models.DownloadStatus.COMPLETED }) {
                    refreshDreamAssets()
                }
            }
        }
        viewModelScope.launch {
            installedProfiles.collect { ensureSwarmTeamReady() }
        }
        viewModelScope.launch {
            apiProviders.collect { ensureSwarmTeamReady() }
        }
    }

    private fun probeTempRoot() {
        viewModelScope.launch {
            val status = TempRootHelper.probeTempRoot()
            _uiState.update { it.copy(tempRootStatus = status) }
        }
    }

    private fun observeEngineRecovery() {
        viewModelScope.launch {
            engineState.collect { st ->
                if (st.recoveredFromOom) {
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            isLoadingModel = false,
                            statusTextTr = null,
                            bannerMessageTr = "Bellek koruması: İzole AI motoru sıfırlandı, Sistem Arayüzü korundu."
                        )
                    }
                    engineClient.clearOomRecoveryFlag()
                }
            }
        }
    }

    private fun startTelemetryLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val curSettings = settings.value
                val allowRoot = curSettings.useTempRootGuards && _uiState.value.tempRootStatus.rootGranted
                val socTemp = TempRootHelper.readSocTempC(allowRoot)
                val telemetry = DeviceGuard.readTelemetry(
                    context = app,
                    policy = curSettings.toSafetyPolicy(),
                    socTempOverrideC = socTemp
                )
                _uiState.update { it.copy(telemetry = telemetry) }

                // Live thermal protection during local CPU generation (cloud APIs don't heat CPU)
                val activeProf = _uiState.value.activeGeneratingProfile
                if (_uiState.value.isGenerating && activeProf != null && !activeProf.isCloudApi()) {
                    engineClient.updateThermalControl(
                        threads = telemetry.recommendedThreads,
                        cooldownMs = telemetry.recommendedCooldownMs
                    )
                    if (telemetry.thermalState == ThermalState.CRITICAL) {
                        engineClient.abortGeneration()
                        _uiState.update {
                            it.copy(
                                bannerMessageTr = "Sıcaklık koruması (${String.format("%.1f", telemetry.batteryTempC)}°C): Cihazı korumak için yerel üretim durduruldu."
                            )
                        }
                    }
                }
                delay(if (_uiState.value.isGenerating) 1500L else 3000L)
            }
        }
    }

    fun navigateTo(screen: AppScreen, modelHubTab: Int? = null) {
        _uiState.update {
            it.copy(
                currentScreen = screen,
                modelHubInitialTab = modelHubTab ?: it.modelHubInitialTab
            )
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessageTr = null) }
    }

    fun selectSession(sessionId: String) {
        viewModelScope.launch {
            val session = chatDao.getSession(sessionId)
            _uiState.update {
                it.copy(
                    activeSessionId = sessionId,
                    pinnedProfileId = session?.pinnedProfileId,
                    currentScreen = AppScreen.CHAT
                )
            }
        }
    }

    fun startNewChat() {
        generationJob?.cancel()
        engineClient.abortGeneration()
        cloudApiClient.abortCurrentRequest()
        lastEngineSessionId = null
        _uiState.update {
            it.copy(
                activeSessionId = null,
                isGenerating = false,
                streamingRawText = "",
                statusTextTr = null,
                currentScreen = AppScreen.CHAT
            )
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            chatDao.deleteSession(sessionId)
            if (_uiState.value.activeSessionId == sessionId) {
                startNewChat()
            }
        }
    }

    fun selectPinnedProfile(profileId: String?) {
        _uiState.update { it.copy(pinnedProfileId = profileId) }
        val sid = _uiState.value.activeSessionId
        if (sid != null) {
            viewModelScope.launch {
                chatDao.updatePinnedProfile(sid, profileId, System.currentTimeMillis())
            }
        }
    }

    private fun getUsableProfiles(): List<AiProfileEntity> {
        val enabledProviderIds = apiProviders.value.filter { it.isReadyToUse() }.map { it.id }.toSet()
        return installedProfiles.value.filter { p ->
            if (p.isCloudApi()) {
                p.apiProviderId in enabledProviderIds
            } else {
                p.localFilePath.isNotBlank() && File(p.localFilePath).exists()
            }
        }
    }

    fun sendMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _uiState.value.isGenerating || _uiState.value.isLoadingModel) return

        // Quick slash shortcut to jump into Dream Studio ✨ directly from chat!
        if (prompt.startsWith("/ciz ", ignoreCase = true) || prompt.startsWith("/resim ", ignoreCase = true)) {
            val imgPrompt = prompt.substringAfter(' ').trim()
            if (imgPrompt.isNotEmpty()) {
                _dreamState.update { it.copy(lastPrompt = imgPrompt) }
                navigateTo(AppScreen.DREAM_STUDIO)
                generateDreamImage(imgPrompt, "blurry, low quality, deformed, watermark", 512, 512, 4, 1.0f, -1L, "euler_a")
                return
            }
        }

        val profiles = getUsableProfiles()
        if (profiles.isEmpty()) {
            _uiState.update {
                it.copy(
                    bannerMessageTr = "Henüz aktif AI yok. Ücretsiz bir API anahtarı ekleyebilir veya yerel sansürsüz model indirebilirsiniz!",
                    currentScreen = AppScreen.MODEL_HUB,
                    modelHubInitialTab = 1
                )
            }
            return
        }

        generationJob?.cancel()
        idleUnloadJob?.cancel()

        generationJob = viewModelScope.launch {
            val curSettings = settings.value
            val telemetry = _uiState.value.telemetry ?: DeviceGuard.readTelemetry(app, curSettings.toSafetyPolicy())

            // 1. Choose AI Profile: Manual pinned profile OR Hybrid Auto-Router
            val pinnedId = _uiState.value.pinnedProfileId
            val manualProfile = if (pinnedId != null) profiles.find { it.id == pinnedId } else null

            val chosenProfile: AiProfileEntity
            val routingBadge: String

            if (manualProfile != null) {
                chosenProfile = manualProfile
                val tag = if (manualProfile.isCloudApi()) "API" else "Yerel"
                routingBadge = "Seçili $tag · ${manualProfile.nickname}"
            } else {
                val decision = AutoRouter.route(
                    prompt = prompt,
                    installedProfiles = profiles,
                    telemetry = telemetry,
                    systemReserveMb = curSettings.systemReserveMb,
                    currentlyLoadedPath = engineState.value.loadedModelPath
                ) ?: return@launch
                chosenProfile = decision.selectedProfile
                routingBadge = decision.badgeTextTr
            }

            if (!chosenProfile.isCloudApi() && telemetry.thermalState == ThermalState.CRITICAL) {
                _uiState.update {
                    it.copy(bannerMessageTr = "Cihaz şu an çok sıcak (${String.format("%.1f", telemetry.batteryTempC)}°C). Yerel model yerine Bulut API seçebilir veya soğumasını bekleyebilirsiniz.")
                }
                return@launch
            }

            // 2. Ensure chat session exists and save user message
            val now = System.currentTimeMillis()
            val sessionId = _uiState.value.activeSessionId ?: UUID.randomUUID().toString().also { newId ->
                val title = prompt.take(44) + if (prompt.length > 44) "…" else ""
                chatDao.upsertSession(
                    ChatSessionEntity(
                        id = newId,
                        title = title,
                        pinnedProfileId = pinnedId,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                _uiState.update { it.copy(activeSessionId = newId) }
            }

            val historyBefore = chatDao.getMessages(sessionId)

            chatDao.upsertMessage(
                ChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    role = "user",
                    content = prompt,
                    timestamp = now
                )
            )
            chatDao.updateSessionTitle(
                id = sessionId,
                title = chatDao.getSession(sessionId)?.title ?: prompt.take(44),
                updatedAt = now
            )

            // 2.5. Live Internet Research (works for BOTH Cloud APIs and Local GGUF models!)
            val webMode = curSettings.webAccessMode
            var effectiveUserPrompt = prompt
            var webSources: List<WebSource> = emptyList()
            var effectiveRoutingBadge = routingBadge

            if (webMode != WebAccessMode.OFF) {
                val shouldCheck = webMode == WebAccessMode.ALWAYS || WebResearchEngine.shouldSearchWeb(prompt)
                if (shouldCheck) {
                    _uiState.update {
                        it.copy(
                            isLoadingModel = true,
                            activeGeneratingProfile = chosenProfile,
                            activeRoutingBadge = routingBadge,
                            activeWebSources = emptyList(),
                            statusTextTr = "🌐 İnternette güncel bilgiler araştırılıyor..."
                        )
                    }
                    val research = webResearchEngine.researchForPrompt(
                        userPrompt = prompt,
                        mode = webMode,
                        isCloudApi = chosenProfile.isCloudApi()
                    )
                    if (research != null && research.sources.isNotEmpty()) {
                        webSources = research.sources
                        effectiveUserPrompt = "${research.contextBlock}\n\nKullanıcı sorusu:\n$prompt"
                        effectiveRoutingBadge = "$routingBadge · 🌐 ${webSources.size} kaynak"
                    }
                }
            }
            val webSourcesJson = if (webSources.isNotEmpty()) WebResearchEngine.serializeSources(webSources) else null

            // 3A. Branch: CLOUD API STREAMING (0 MB local RAM, instant response!)
            if (chosenProfile.isCloudApi()) {
                val provider = apiProviders.value.find { it.id == chosenProfile.apiProviderId }
                if (provider == null || !provider.isReadyToUse()) {
                    _uiState.update {
                        it.copy(
                            isLoadingModel = false,
                            statusTextTr = null,
                            bannerMessageTr = "${chosenProfile.nickname} için bağlı API sağlayıcısı aktif değil."
                        )
                    }
                    return@launch
                }

                val cloudBadge = "$effectiveRoutingBadge · ${provider.displayName}"
                _uiState.update {
                    it.copy(
                        isLoadingModel = false,
                        isGenerating = true,
                        statusTextTr = null,
                        streamingRawText = "",
                        activeGeneratingProfile = chosenProfile,
                        activeRoutingBadge = cloudBadge,
                        activeWebSources = webSources
                    )
                }

                val rawBuffer = StringBuilder()
                cloudApiClient.streamChat(
                    provider = provider,
                    modelId = chosenProfile.remoteModelId.orEmpty(),
                    systemPrompt = chosenProfile.systemPrompt,
                    history = historyBefore,
                    userPrompt = effectiveUserPrompt,
                    temperature = chosenProfile.temperature,
                    topP = chosenProfile.topP,
                    maxTokens = chosenProfile.maxTokens.coerceAtLeast(2048)
                ).collect { event ->
                    handleStreamEvent(
                        event = event,
                        rawBuffer = rawBuffer,
                        sessionId = sessionId,
                        chosenProfile = chosenProfile,
                        routingBadge = cloudBadge,
                        webSourcesJson = webSourcesJson
                    )
                }
                return@launch
            }

            // 3B. Branch: LOCAL GGUF ON-DEVICE ENGINE (with Mi 13 Pro SystemUI RAM protection)
            val needsLoad = engineState.value.loadedModelPath != chosenProfile.localFilePath
            if (needsLoad) {
                _uiState.update {
                    it.copy(
                        isLoadingModel = true,
                        activeGeneratingProfile = chosenProfile,
                        activeRoutingBadge = effectiveRoutingBadge,
                        activeWebSources = webSources,
                        statusTextTr = "${chosenProfile.emoji} ${chosenProfile.nickname} güvenli bellek kontrolü yapılıyor..."
                    )
                }

                if (curSettings.useTempRootGuards && _uiState.value.tempRootStatus.rootGranted && chosenProfile.fileSizeBytes > 3_500_000_000L) {
                    TempRootHelper.dropCleanPageCaches()
                }

                val freshTelemetry = DeviceGuard.readTelemetry(app, curSettings.toSafetyPolicy())
                val memCheck = DeviceGuard.checkModelLoadSafety(
                    availableRamMb = freshTelemetry.availableRamMb,
                    modelFileBytes = chosenProfile.fileSizeBytes,
                    requestedCtx = chosenProfile.contextSize,
                    policy = curSettings.toSafetyPolicy()
                )

                if (memCheck.verdict == LoadSafetyVerdict.BLOCKED_OOM_RISK) {
                    _uiState.update {
                        it.copy(
                            isLoadingModel = false,
                            statusTextTr = null,
                            activeWebSources = emptyList(),
                            bannerMessageTr = memCheck.reasonTr
                        )
                    }
                    return@launch
                }

                if (memCheck.verdict == LoadSafetyVerdict.TIGHT_REDUCE_CTX) {
                    _uiState.update { it.copy(bannerMessageTr = memCheck.reasonTr) }
                }

                _uiState.update {
                    it.copy(statusTextTr = "${chosenProfile.emoji} ${chosenProfile.nickname} belleğe yükleniyor (${memCheck.recommendedCtx} ctx)...")
                }

                val rc = engineClient.loadModel(
                    modelPath = chosenProfile.localFilePath,
                    nCtx = memCheck.recommendedCtx,
                    nBatch = 256,
                    nThreads = freshTelemetry.recommendedThreads,
                    kvQuantQ8 = curSettings.kvQuantQ8,
                    useMmap = true
                )

                if (rc != 0) {
                    _uiState.update {
                        it.copy(
                            isLoadingModel = false,
                            statusTextTr = null,
                            activeWebSources = emptyList(),
                            bannerMessageTr = "Model yüklenemedi (kod: $rc). Dosya bozuk veya RAM yetersiz olabilir."
                        )
                    }
                    return@launch
                }

                val enginePid = engineState.value.enginePid
                if (curSettings.useTempRootGuards && _uiState.value.tempRootStatus.rootGranted && enginePid > 1) {
                    TempRootHelper.markEngineProcessSacrificial(enginePid)
                }
            }

            val shouldResetEngineContext = (lastEngineSessionId != sessionId) || (lastEngineProfileId != chosenProfile.id)
            lastEngineSessionId = sessionId
            lastEngineProfileId = chosenProfile.id

            _uiState.update {
                it.copy(
                    isLoadingModel = false,
                    isGenerating = true,
                    statusTextTr = null,
                    streamingRawText = "",
                    activeGeneratingProfile = chosenProfile,
                    activeRoutingBadge = effectiveRoutingBadge,
                    activeWebSources = webSources
                )
            }

            val rawBuffer = StringBuilder()
            engineClient.streamReply(
                systemPrompt = chosenProfile.systemPrompt,
                userPrompt = effectiveUserPrompt,
                temperature = chosenProfile.temperature,
                topP = chosenProfile.topP,
                repeatPenalty = chosenProfile.repeatPenalty,
                maxTokens = chosenProfile.maxTokens,
                resetSessionFirst = shouldResetEngineContext
            ).collect { event ->
                handleStreamEvent(
                    event = event,
                    rawBuffer = rawBuffer,
                    sessionId = sessionId,
                    chosenProfile = chosenProfile,
                    routingBadge = effectiveRoutingBadge,
                    webSourcesJson = webSourcesJson
                )
            }
        }
    }

    private suspend fun handleStreamEvent(
        event: StreamEvent,
        rawBuffer: StringBuilder,
        sessionId: String,
        chosenProfile: AiProfileEntity,
        routingBadge: String,
        webSourcesJson: String?
    ) {
        when (event) {
            is StreamEvent.Token -> {
                rawBuffer.append(event.chunk)
                _uiState.update { it.copy(streamingRawText = rawBuffer.toString()) }
            }
            is StreamEvent.ThermalNotice -> {
                _uiState.update { it.copy(bannerMessageTr = event.notice) }
            }
            is StreamEvent.Error -> {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingRawText = "",
                        activeGeneratingProfile = null,
                        activeRoutingBadge = null,
                        activeWebSources = emptyList(),
                        bannerMessageTr = event.message
                    )
                }
            }
            is StreamEvent.Completed -> {
                val (thinking, answer) = splitThinkTags(rawBuffer.toString())
                val finalAnswer = answer.ifBlank {
                    if (event.wasAborted) "(Üretim durduruldu)" else "(Boş yanıt)"
                }
                chatDao.upsertMessage(
                    ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        sessionId = sessionId,
                        role = "assistant",
                        content = finalAnswer,
                        thinkingContent = thinking.ifBlank { null },
                        profileId = chosenProfile.id,
                        modelNickname = chosenProfile.nickname,
                        modelEmoji = chosenProfile.emoji,
                        routingBadge = routingBadge,
                        tokensPerSec = event.tokensPerSec,
                        timestamp = System.currentTimeMillis(),
                        webSourcesJson = webSourcesJson
                    )
                )
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingRawText = "",
                        activeGeneratingProfile = null,
                        activeRoutingBadge = null,
                        activeWebSources = emptyList()
                    )
                }
                if (!chosenProfile.isCloudApi()) {
                    scheduleIdleAutoUnload()
                }
            }
        }
    }

    fun stopGeneration() {
        engineClient.abortGeneration()
        cloudApiClient.abortCurrentRequest()
    }

    private fun scheduleIdleAutoUnload() {
        idleUnloadJob?.cancel()
        val minutes = settings.value.autoUnloadMinutes
        idleUnloadJob = viewModelScope.launch {
            delay(minutes * 60_000L)
            if (!_uiState.value.isGenerating && engineState.value.loadedModelPath != null) {
                engineClient.unloadModel()
                lastEngineProfileId = null
            }
        }
    }

    fun unloadModelNow() {
        viewModelScope.launch {
            engineClient.unloadModel()
            lastEngineProfileId = null
            _uiState.update { it.copy(bannerMessageTr = "Model bellekten boşaltıldı — RAM sisteme iade edildi.") }
        }
    }

    // --- Multi-API Provider Management & Live Model Selection ---

    fun saveApiProvider(
        existingId: String?,
        presetId: String,
        displayName: String,
        baseUrl: String,
        apiKey: String,
        autoFetchModels: Boolean = true
    ) {
        val preset = ApiProviderPresets.byId(presetId)
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val cleanKey = apiKey.trim()
        val isEn = settings.value.appLanguage.resolveIsEnglish()
        if (!cleanUrl.startsWith("http") || (preset.requiresApiKey && cleanKey.isEmpty())) {
            _uiState.update {
                it.copy(
                    bannerMessageTr = if (isEn) {
                        "Please enter a valid Base URL and API key."
                    } else {
                        "Geçerli bir Base URL ve API anahtarı girin."
                    }
                )
            }
            return
        }
        viewModelScope.launch {
            val existing = existingId?.let { apiProviderDao.getById(it) }
            val id = existing?.id ?: UUID.randomUUID().toString()
            val provider = ApiProviderEntity(
                id = id,
                presetId = presetId,
                displayName = displayName.trim().ifBlank { preset.name },
                baseUrl = cleanUrl,
                apiKey = cleanKey,
                enabled = existing?.enabled ?: true,
                cachedModelsCsv = existing?.cachedModelsCsv ?: "",
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            apiProviderDao.upsert(provider)
            _uiState.update {
                it.copy(
                    bannerMessageTr = if (isEn) {
                        "${provider.displayName} saved! Fetching live models..."
                    } else {
                        "${provider.displayName} kaydedildi! Modeller çekiliyor..."
                    }
                )
            }
            if (autoFetchModels) {
                fetchModelsForProvider(provider)
            }
        }
    }

    fun fetchModelsForProvider(provider: ApiProviderEntity) {
        viewModelScope.launch {
            val isEn = settings.value.appLanguage.resolveIsEnglish()
            _uiState.update { it.copy(fetchingModelsProviderId = provider.id) }
            val result = cloudApiClient.fetchModels(provider.baseUrl, provider.apiKey)
            result.onSuccess { models ->
                apiProviderDao.update(provider.copy(cachedModelsCsv = models.joinToString("\n")))
                _uiState.update {
                    it.copy(
                        fetchingModelsProviderId = null,
                        bannerMessageTr = if (isEn) {
                            "${provider.displayName}: ${models.size} live models ready! Pick one or tap 'Add All'."
                        } else {
                            "${provider.displayName}: ${models.size} canlı model listelendi! Tek tek seçebilir veya 'Tümünü Ekle' diyebilirsiniz."
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        fetchingModelsProviderId = null,
                        bannerMessageTr = err.message ?: if (isEn) "Could not fetch models." else "Modeller getirilemedi."
                    )
                }
            }
        }
    }

    fun toggleApiProviderEnabled(provider: ApiProviderEntity, enabled: Boolean) {
        viewModelScope.launch {
            apiProviderDao.update(provider.copy(enabled = enabled))
        }
    }

    fun deleteApiProvider(provider: ApiProviderEntity) {
        viewModelScope.launch {
            val isEn = settings.value.appLanguage.resolveIsEnglish()
            profileDao.deleteByProviderId(provider.id)
            apiProviderDao.delete(provider)
            _uiState.update {
                it.copy(
                    bannerMessageTr = if (isEn) {
                        "${provider.displayName} and linked API profiles deleted."
                    } else {
                        "${provider.displayName} ve bağlı API profilleri silindi."
                    }
                )
            }
        }
    }

    fun addCloudModelProfile(
        provider: ApiProviderEntity,
        remoteModelId: String,
        nickname: String,
        emoji: String,
        systemPrompt: String,
        categories: Set<RouteCategory>
    ) {
        val cleanModelId = remoteModelId.trim()
        if (cleanModelId.isEmpty()) return
        val preset = ApiProviderPresets.byId(provider.presetId)
        val isCoder = cleanModelId.contains("coder", ignoreCase = true) ||
            cleanModelId.contains("codestral", ignoreCase = true) ||
            RouteCategory.CODE in categories
        val isReasoning = cleanModelId.contains("r1", ignoreCase = true) ||
            cleanModelId.contains("qwen3", ignoreCase = true) ||
            cleanModelId.contains("pro", ignoreCase = true) ||
            cleanModelId.contains("o1", ignoreCase = true) ||
            cleanModelId.contains("o3", ignoreCase = true)
        val cleanNick = nickname.trim().ifBlank {
            ApiProviderPresets.formatShortNickname(cleanModelId)
        }
        val cleanEmoji = emoji.trim().ifBlank { preset.emoji }
        val defaultSys = systemPrompt.trim().ifBlank {
            if (isCoder) {
                "Sen uzman bir kıdemli yazılım mühendisisin. Temiz, eksiksiz, doğrudan çalışan kodlar ve net teknik açıklamalar üret."
            } else {
                "Sen zeki, hızlı ve doğrudan yanıt veren bir yapay zeka asistanısın. Kullanıcının dilinde net ve yardımcı cevaplar ver."
            }
        }
        viewModelScope.launch {
            val profile = AiProfileEntity(
                id = UUID.randomUUID().toString(),
                catalogId = null,
                baseModelName = "${provider.displayName} · $cleanModelId",
                nickname = cleanNick,
                emoji = cleanEmoji,
                accentColorHex = 0xFF4285F4,
                localFilePath = "",
                fileSizeBytes = 0L,
                paramBillions = if (isCoder || isReasoning) 70.0f else 32.0f,
                quantLabel = "API",
                systemPrompt = defaultSys,
                categoriesCsv = categories.ifEmpty { setOf(RouteCategory.CODE, RouteCategory.GENERAL) }.joinToString(",") { it.name },
                temperature = if (isCoder) 0.3f else 0.7f,
                contextSize = 32768,
                maxTokens = 4096,
                isReasoningModel = isReasoning,
                sourceType = AiProfileEntity.SOURCE_CLOUD_API,
                apiProviderId = provider.id,
                remoteModelId = cleanModelId
            )
            profileDao.upsert(profile)
            _uiState.update {
                it.copy(bannerMessageTr = "$cleanEmoji $cleanNick (${provider.displayName}) eklendi ve sohbete hazır!")
            }
        }
    }

    /**
     * Bulk-adds all eligible chat models from a given API provider in a single tap.
     * - If [explicitModelIds] is provided (e.g. from the filtered Model Picker dialog), uses that list.
     * - Otherwise fetches live `/models` if not yet cached, combines with preset models,
     *   auto-filters `:free` on OpenRouter for safety, skips non-chat models (embeddings/TTS/Whisper/image),
     *   deduplicates existing profiles, and batch-inserts everything in one Room call.
     */
    fun addAllCloudModelsForProvider(
        provider: ApiProviderEntity,
        explicitModelIds: List<String>? = null
    ) {
        viewModelScope.launch {
            val isEn = settings.value.appLanguage.resolveIsEnglish()
            val preset = ApiProviderPresets.byId(provider.presetId)
            var activeProvider = provider

            val candidateIds: List<String> = if (explicitModelIds != null) {
                explicitModelIds
            } else {
                var liveModels = activeProvider.cachedModels()
                if (liveModels.isEmpty()) {
                    _uiState.update { it.copy(fetchingModelsProviderId = activeProvider.id) }
                    val fetched = cloudApiClient.fetchModels(activeProvider.baseUrl, activeProvider.apiKey)
                    fetched.onSuccess { list ->
                        liveModels = list
                        activeProvider = activeProvider.copy(cachedModelsCsv = list.joinToString("\n"))
                        apiProviderDao.update(activeProvider)
                    }
                    _uiState.update { it.copy(fetchingModelsProviderId = null) }
                }
                val presetIds = preset.recommendedModels.map { it.modelId }
                val combined = (presetIds + liveModels).distinct()
                if (preset.supportsFreeFilter) {
                    combined.filter { it.endsWith(":free", ignoreCase = true) || it in presetIds }
                } else {
                    combined
                }
            }

            val chatCandidates = candidateIds.filter { ApiProviderPresets.isChatModelCandidate(it) }
                .ifEmpty { candidateIds }
                .distinct()

            val existingIds = profileDao.getAll()
                .filter { it.apiProviderId == activeProvider.id }
                .mapNotNull { it.remoteModelId?.trim()?.lowercase() }
                .toSet()

            val toInsert = chatCandidates
                .filter { it.trim().lowercase() !in existingIds }
                .map { modelId ->
                    ApiProviderPresets.buildAutoProfileForModel(
                        provider = activeProvider,
                        remoteModelId = modelId,
                        isEnglish = isEn
                    )
                }

            if (toInsert.isEmpty()) {
                _uiState.update {
                    it.copy(
                        bannerMessageTr = if (isEn) {
                            "${activeProvider.displayName}: All eligible models are already added."
                        } else {
                            "${activeProvider.displayName}: Tüm uygun modeller zaten ekli."
                        }
                    )
                }
                return@launch
            }

            profileDao.upsertAll(toInsert)
            _uiState.update {
                it.copy(
                    bannerMessageTr = if (isEn) {
                        "${preset.emoji} ${activeProvider.displayName}: ${toInsert.size} models added in one tap!"
                    } else {
                        "${preset.emoji} ${activeProvider.displayName}: ${toInsert.size} model tek seferde eklendi!"
                    }
                )
            }
        }
    }

    // --- Local GGUF Downloads, Nicknames (Lakaplar) & Custom Imports ---

    fun startCatalogDownload(model: CatalogModel) {
        ModelDownloadService.startCatalogDownload(app, model.id)
        _uiState.update {
            it.copy(bannerMessageTr = "${model.defaultEmoji} ${model.defaultNickname} arkaplanda indiriliyor — bildirim çubuğundan takip edebilirsiniz.")
        }
    }

    fun pauseDownload(id: String) {
        ModelDownloadService.pauseDownload(app, id)
    }

    fun startCustomUrlDownload(
        url: String,
        nickname: String,
        emoji: String,
        categories: Set<RouteCategory>
    ) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http")) {
            _uiState.update { it.copy(bannerMessageTr = "Geçerli bir https:// .gguf indirme linki girin.") }
            return
        }
        val cleanNick = nickname.trim().ifBlank { "Özel AI" }
        val cleanEmoji = emoji.trim().ifBlank { "🤖" }
        val catsCsv = categories.ifEmpty { setOf(RouteCategory.GENERAL) }.joinToString(",") { it.name }
        ModelDownloadService.startCustomDownload(
            context = app,
            url = cleanUrl,
            nickname = cleanNick,
            emoji = cleanEmoji,
            categoriesCsv = catsCsv
        )
        _uiState.update {
            it.copy(bannerMessageTr = "$cleanEmoji $cleanNick arkaplanda indiriliyor — uygulamadan çıksanız da devam eder.")
        }
    }

    fun importLocalGguf(uri: Uri, displayFileName: String, nickname: String, emoji: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(bannerMessageTr = "GGUF dosyası içe aktarılıyor...") }
            val res = downloader.importLocalUri(uri, displayFileName)
            res.onSuccess { file ->
                val approxBillions = (file.length() / 600_000_000.0f).coerceIn(1.0f, 14.0f)
                val cleanNick = nickname.trim().ifBlank { file.nameWithoutExtension.take(18) }
                val cleanEmoji = emoji.trim().ifBlank { "🧩" }
                profileDao.upsert(
                    AiProfileEntity(
                        id = UUID.randomUUID().toString(),
                        catalogId = null,
                        baseModelName = file.nameWithoutExtension,
                        nickname = cleanNick,
                        emoji = cleanEmoji,
                        accentColorHex = 0xFF9B72CB,
                        localFilePath = file.absolutePath,
                        fileSizeBytes = file.length(),
                        paramBillions = approxBillions,
                        quantLabel = "Yerel GGUF",
                        systemPrompt = "Sen sansürsüz, doğrudan ve yardımsever bir yerel yapay zekasın.",
                        categoriesCsv = RouteCategory.GENERAL.name
                    )
                )
                _uiState.update { it.copy(bannerMessageTr = "$cleanEmoji $cleanNick yerel dosyadan eklendi!") }
            }.onFailure { err ->
                _uiState.update { it.copy(bannerMessageTr = err.message ?: "Dosya içe aktarılamadı") }
            }
        }
    }

    fun updateProfile(profile: AiProfileEntity) {
        viewModelScope.launch {
            profileDao.update(profile)
            if (lastEngineProfileId == profile.id) {
                lastEngineProfileId = null
            }
            _uiState.update { it.copy(bannerMessageTr = "${profile.emoji} ${profile.nickname} güncellendi.") }
        }
    }

    fun toggleProfileFavorite(profile: AiProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextFav = !profile.isFavorite
            profileDao.setFavorite(profile.id, nextFav)
            val isEn = settings.value.appLanguage.resolveIsEnglish()
            _uiState.update {
                it.copy(
                    bannerMessageTr = if (nextFav) {
                        if (isEn) "⭐ ${profile.nickname} added to favorites."
                        else "⭐ ${profile.nickname} favorilere eklendi."
                    } else {
                        if (isEn) "☆ ${profile.nickname} removed from favorites."
                        else "☆ ${profile.nickname} favorilerden çıkarıldı."
                    }
                )
            }
        }
    }

    fun cloneProfileWithNickname(
        source: AiProfileEntity,
        newNickname: String,
        newEmoji: String,
        newSystemPrompt: String,
        newCategories: Set<RouteCategory>
    ) {
        viewModelScope.launch {
            val clone = source.copy(
                id = UUID.randomUUID().toString(),
                nickname = newNickname.trim().ifBlank { "${source.nickname} 2" },
                emoji = newEmoji.trim().ifBlank { source.emoji },
                systemPrompt = newSystemPrompt.trim().ifBlank { source.systemPrompt },
                categoriesCsv = newCategories.ifEmpty { source.categories() }.joinToString(",") { it.name },
                createdAt = System.currentTimeMillis()
            )
            profileDao.upsert(clone)
            _uiState.update { it.copy(bannerMessageTr = "${clone.emoji} ${clone.nickname} yeni lakap olarak oluşturuldu!") }
        }
    }

    fun deleteProfile(profile: AiProfileEntity, deleteUnderlyingFile: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val isEn = settings.value.appLanguage.resolveIsEnglish()
            if (!profile.isCloudApi() && engineState.value.loadedModelPath == profile.localFilePath) {
                engineClient.unloadModel()
                lastEngineProfileId = null
            }
            profileDao.delete(profile)
            if (deleteUnderlyingFile && !profile.isCloudApi() && profile.localFilePath.isNotBlank()) {
                val remaining = profileDao.countByFilePath(profile.localFilePath)
                if (remaining == 0) {
                    File(profile.localFilePath).delete()
                }
            }
            if (_uiState.value.pinnedProfileId == profile.id) {
                _uiState.update { it.copy(pinnedProfileId = null) }
            }
            _uiState.update {
                it.copy(
                    bannerMessageTr = if (isEn) {
                        "${profile.emoji} ${profile.nickname} removed."
                    } else {
                        "${profile.emoji} ${profile.nickname} kaldırıldı."
                    }
                )
            }
        }
    }

    fun deleteProfiles(profiles: List<AiProfileEntity>, deleteUnderlyingFiles: Boolean) {
        if (profiles.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val isEn = settings.value.appLanguage.resolveIsEnglish()
            val pinnedId = _uiState.value.pinnedProfileId
            var clearedPinned = false
            profiles.forEach { profile ->
                if (!profile.isCloudApi() && engineState.value.loadedModelPath == profile.localFilePath) {
                    engineClient.unloadModel()
                    lastEngineProfileId = null
                }
                profileDao.delete(profile)
                if (deleteUnderlyingFiles && !profile.isCloudApi() && profile.localFilePath.isNotBlank()) {
                    val remaining = profileDao.countByFilePath(profile.localFilePath)
                    if (remaining == 0) {
                        File(profile.localFilePath).delete()
                    }
                }
                if (pinnedId == profile.id) clearedPinned = true
            }
            _uiState.update {
                it.copy(
                    pinnedProfileId = if (clearedPinned) null else it.pinnedProfileId,
                    bannerMessageTr = if (isEn) {
                        "${profiles.size} AI profiles removed."
                    } else {
                        "${profiles.size} yapay zeka kaldırıldı."
                    }
                )
            }
        }
    }

    // --- Mi 13 Pro Safety & Temp-Root Settings ---

    fun setSystemReserveMb(mb: Long) = viewModelScope.launch { settingsStore.updateSystemReserveMb(mb) }
    fun setMaxThreads(threads: Int) = viewModelScope.launch { settingsStore.updateMaxThreads(threads) }
    fun setThermalCapC(tempC: Float) = viewModelScope.launch { settingsStore.updateThermalCapC(tempC) }
    fun setKvQuantQ8(enabled: Boolean) = viewModelScope.launch { settingsStore.updateKvQuantQ8(enabled) }
    fun setAutoUnloadMinutes(min: Int) = viewModelScope.launch { settingsStore.updateAutoUnloadMinutes(min) }
    fun setTempRootGuards(enabled: Boolean) = viewModelScope.launch { settingsStore.updateTempRootGuards(enabled) }
    fun setDarkTheme(dark: Boolean) = viewModelScope.launch { settingsStore.updateDarkTheme(dark) }
    fun setAppLanguage(language: com.localgem.app.ui.i18n.AppLanguage) = viewModelScope.launch {
        settingsStore.updateAppLanguage(language)
    }

    fun toggleQuickLanguage() = viewModelScope.launch {
        val currentlyEn = settings.value.appLanguage.resolveIsEnglish()
        val next = if (currentlyEn) com.localgem.app.ui.i18n.AppLanguage.TR else com.localgem.app.ui.i18n.AppLanguage.EN
        settingsStore.updateAppLanguage(next)
    }

    fun cycleWebAccessMode() = viewModelScope.launch {
        val next = settings.value.webAccessMode.next()
        settingsStore.updateWebAccessMode(next)
        val isEn = settings.value.appLanguage.resolveIsEnglish()
        val s = com.localgem.app.ui.i18n.stringsFor(settings.value.appLanguage)
        val label = when (next) {
            WebAccessMode.AUTO -> s.webAutoLabel
            WebAccessMode.ALWAYS -> s.webAlwaysLabel
            WebAccessMode.OFF -> s.webOffLabel
        }
        _uiState.update {
            it.copy(bannerMessageTr = if (isEn) "Web access: $label" else "İnternet erişimi: $label")
        }
    }

    fun triggerManualCacheDrop() {
        viewModelScope.launch {
            val ok = TempRootHelper.dropCleanPageCaches()
            _uiState.update {
                it.copy(
                    bannerMessageTr = if (ok) {
                        "Linux önbelleği güvenle temizlendi — RAM açıldı!"
                    } else {
                        "Önbellek temizleme için Temp Root (su) izni gerekli."
                    }
                )
            }
        }
    }

    fun recheckTempRoot() = probeTempRoot()

    // --- LocalGem Dream ✨ (Local Stable Diffusion + Cloud FLUX Image Studio) ---

    fun refreshDreamAssets() {
        viewModelScope.launch(Dispatchers.IO) {
            val sdFiles = cloudImageClient.listLocalSdModels()
            val npuFiles = cloudImageClient.listLocalNpuModels()
            val images = cloudImageClient.listSavedImages()
            _dreamState.update { cur ->
                val chosenPath = cur.selectedLocalModelPath?.takeIf { File(it).exists() }
                    ?: sdFiles.firstOrNull()?.absolutePath
                val autoBackend = if (cur.selectedBackend == DreamBackend.CLOUD_FLUX && sdFiles.isNotEmpty() && cur.currentImagePath == null) {
                    DreamBackend.LOCAL_SD
                } else {
                    cur.selectedBackend
                }
                cur.copy(
                    localSdModels = sdFiles,
                    localNpuPacks = npuFiles,
                    selectedLocalModelPath = chosenPath,
                    selectedBackend = autoBackend,
                    savedImages = images,
                    currentImagePath = cur.currentImagePath?.takeIf { File(it).exists() } ?: images.firstOrNull()?.absolutePath
                )
            }
        }
    }

    fun selectDreamBackend(backend: DreamBackend) {
        _dreamState.update { it.copy(selectedBackend = backend) }
    }

    fun selectDreamLocalModel(path: String) {
        _dreamState.update { it.copy(selectedLocalModelPath = path) }
    }

    fun downloadSdModel(model: com.localgem.app.image.ImageCatalogModel) {
        ModelDownloadService.startSdCatalogDownload(app, model.id)
        _uiState.update {
            it.copy(bannerMessageTr = "${model.emoji} ${model.displayName} arkaplanda indiriliyor — bildirimden takip edebilirsiniz.")
        }
    }

    fun deleteSdModelFile(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            val name = file.name
            runCatching { file.delete() }
            refreshDreamAssets()
            _uiState.update {
                it.copy(bannerMessageTr = "$name cihazdan kaldırıldı.")
            }
        }
    }

    fun importLocalSdModel(uri: Uri, displayFileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(bannerMessageTr = "SD görsel modeli içe aktarılıyor...") }
            try {
                val safeName = displayFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val dest = File(cloudImageClient.sdModelsDir(), safeName)
                app.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
                }
                refreshDreamAssets()
                val isNpuArchive = safeName.endsWith(".zip", ignoreCase = true) || safeName.endsWith(".bin", ignoreCase = true)
                if (!isNpuArchive) {
                    _dreamState.update {
                        it.copy(selectedLocalModelPath = dest.absolutePath, selectedBackend = DreamBackend.LOCAL_SD)
                    }
                }
                _uiState.update {
                    it.copy(
                        bannerMessageTr = if (isNpuArchive) {
                            "${dest.name} NPU paketi olarak içe aktarıldı!"
                        } else {
                            "${dest.name} eklendi ve yerel çizime hazır!"
                        }
                    )
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(bannerMessageTr = "SD modeli aktarılamadı: ${t.message}") }
            }
        }
    }

    fun generateDreamImage(
        prompt: String,
        negativePrompt: String,
        width: Int,
        height: Int,
        steps: Int,
        cfgScale: Float,
        seed: Long,
        sampler: String
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || _dreamState.value.isGenerating) return

        dreamJob?.cancel()
        dreamJob = viewModelScope.launch {
            val backend = _dreamState.value.selectedBackend
            _dreamState.update {
                it.copy(
                    isGenerating = true,
                    lastPrompt = cleanPrompt,
                    currentStep = 0,
                    totalSteps = if (backend == DreamBackend.LOCAL_SD) steps else 0,
                    previewImagePath = null,
                    statusTextTr = if (backend == DreamBackend.LOCAL_SD) "Yerel SD motoru hazırlanıyor..." else "Ücretsiz bulut modeli görseli çiziyor..."
                )
            }

            if (backend != DreamBackend.LOCAL_SD) {
                val cloudModel = if (backend == DreamBackend.CLOUD_FLUX) "flux" else "turbo"
                val res = cloudImageClient.generatePollinations(cleanPrompt, cloudModel, width, height, seed)
                res.onSuccess { file ->
                    refreshDreamAssets()
                    _dreamState.update {
                        it.copy(
                            isGenerating = false,
                            statusTextTr = null,
                            currentImagePath = file.absolutePath
                        )
                    }
                }.onFailure { err ->
                    _dreamState.update { it.copy(isGenerating = false, statusTextTr = null) }
                    _uiState.update { it.copy(bannerMessageTr = err.message ?: "Bulut görsel üretilemedi.") }
                }
                return@launch
            }

            // LOCAL OFFLINE STABLE DIFFUSION (.gguf / .safetensors) WITH MI 13 PRO SAFETY:
            val modelPath = _dreamState.value.selectedLocalModelPath
            if (modelPath.isNullOrBlank() || !File(modelPath).exists()) {
                _dreamState.update { it.copy(isGenerating = false, statusTextTr = null) }
                _uiState.update { it.copy(bannerMessageTr = "Lütfen önce SD Modeller sekmesinden bir yerel SD modeli indirin veya Bulut FLUX seçin.") }
                return@launch
            }

            val curSettings = settings.value
            val telemetry = DeviceGuard.readTelemetry(app, curSettings.toSafetyPolicy())
            if (telemetry.thermalState == ThermalState.CRITICAL) {
                _dreamState.update { it.copy(isGenerating = false, statusTextTr = null) }
                _uiState.update { it.copy(bannerMessageTr = "Cihaz sıcaklığı yüksek (${String.format("%.1f", telemetry.batteryTempC)}°C). Lütfen soğumasını bekleyin veya Bulut FLUX seçin.") }
                return@launch
            }

            // CRITICAL FOR MI 13 PRO 12 GB RAM: Unload local LLM first so LLM + SD never stack in RAM!
            if (engineState.value.loadedModelPath != null) {
                _dreamState.update { it.copy(statusTextTr = "RAM korunuyor: Sohbet modeli boşaltılıyor...") }
                engineClient.unloadModel()
                lastEngineProfileId = null
                delay(350L)
            }

            if (curSettings.useTempRootGuards && _uiState.value.tempRootStatus.rootGranted) {
                TempRootHelper.dropCleanPageCaches()
            }

            val outFile = File(cloudImageClient.generatedImagesDir(), "dream_local_${System.currentTimeMillis()}.png")
            val previewFile = File(cloudImageClient.generatedImagesDir(), "preview_live.png")

            sdEngineClient.generateLocalImage(
                modelPath = modelPath,
                prompt = cleanPrompt,
                negativePrompt = negativePrompt,
                width = width,
                height = height,
                steps = steps,
                cfgScale = cfgScale,
                seed = seed,
                sampler = sampler,
                nThreads = telemetry.recommendedThreads,
                outputPngPath = outFile.absolutePath,
                previewPngPath = previewFile.absolutePath
            ).collect { ev ->
                when (ev) {
                    is com.localgem.app.image.SdEvent.Progress -> {
                        val stageTr = when (ev.stage) {
                            "loading" -> "Model ağırlıkları yükleniyor..."
                            "sampling" -> "Adım ${ev.step} / ${ev.totalSteps.coerceAtLeast(steps)} çiziliyor..."
                            "decoding" -> "Son görüntü (VAE) işleniyor..."
                            else -> "İşleniyor (${ev.stage})..."
                        }
                        _dreamState.update {
                            it.copy(
                                currentStep = ev.step,
                                totalSteps = ev.totalSteps.coerceAtLeast(steps),
                                statusTextTr = stageTr,
                                previewImagePath = ev.previewPath ?: it.previewImagePath,
                                previewTick = ev.tick
                            )
                        }
                    }
                    is com.localgem.app.image.SdEvent.Completed -> {
                        refreshDreamAssets()
                        val sec = String.format("%.1f sn", ev.elapsedMs / 1000.0)
                        _dreamState.update {
                            it.copy(
                                isGenerating = false,
                                statusTextTr = null,
                                previewImagePath = null,
                                currentImagePath = ev.imagePath
                            )
                        }
                        _uiState.update { it.copy(bannerMessageTr = "Görsel çevrimdışı üretildi ($sec · ${ev.width}×${ev.height}) ✨") }
                    }
                    is com.localgem.app.image.SdEvent.Error -> {
                        _dreamState.update { it.copy(isGenerating = false, statusTextTr = null, previewImagePath = null) }
                        _uiState.update { it.copy(bannerMessageTr = ev.message) }
                    }
                }
            }
        }
    }

    fun cancelDreamGeneration() {
        sdEngineClient.cancelGeneration()
        dreamJob?.cancel()
        _dreamState.update { it.copy(isGenerating = false, statusTextTr = null) }
    }

    fun saveDreamToGallery(file: File) {
        viewModelScope.launch {
            val res = cloudImageClient.saveToPhoneGallery(file)
            _uiState.update {
                it.copy(bannerMessageTr = res.getOrElse { e -> e.message ?: "Kaydedilemedi" })
            }
        }
    }

    fun deleteDreamImage(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            file.delete()
            refreshDreamAssets()
        }
    }

    // ==================== AI SWARM (MULTI-AI COLLABORATION) ====================

    private fun validUsableProfiles(): List<AiProfileEntity> {
        val enabledApiIds = apiProviders.value.filter { it.isReadyToUse() }.map { it.id }.toSet()
        return installedProfiles.value.filter { p ->
            if (p.isCloudApi()) p.apiProviderId in enabledApiIds
            else p.localFilePath.isNotBlank() && File(p.localFilePath).exists()
        }
    }

    fun ensureSwarmTeamReady() {
        val usable = validUsableProfiles()
        val isEn = settings.value.appLanguage.resolveIsEnglish()
        val cur = _swarmState.value
        val validIds = usable.map { it.id }.toSet()
        val stillValid = cur.members.filter { it.profileId in validIds }
        if (usable.isEmpty()) {
            if (cur.members.isNotEmpty()) {
                _swarmState.update { it.copy(members = emptyList()) }
            }
            return
        }
        if (stillValid.size < 2 || stillValid.size != cur.members.size) {
            val rebuilt = com.localgem.app.swarm.SwarmTeamBuilder.autoBuildTeam(
                preset = cur.selectedPreset,
                installedProfiles = usable,
                isEnglish = isEn
            )
            _swarmState.update { it.copy(members = rebuilt) }
        }
    }

    fun selectSwarmPreset(preset: com.localgem.app.swarm.SwarmPreset) {
        val usable = validUsableProfiles()
        val isEn = settings.value.appLanguage.resolveIsEnglish()
        val team = com.localgem.app.swarm.SwarmTeamBuilder.autoBuildTeam(preset, usable, isEn)
        _swarmState.update {
            it.copy(
                selectedPreset = preset,
                mode = preset.defaultMode,
                members = team,
                errorText = null
            )
        }
    }

    fun selectSwarmMode(mode: com.localgem.app.swarm.SwarmMode) {
        _swarmState.update { it.copy(mode = mode) }
    }

    fun toggleSwarmWebResearch() {
        _swarmState.update { it.copy(useWebResearch = !it.useWebResearch) }
    }

    fun autoRebuildSwarmTeam() {
        val usable = validUsableProfiles()
        val isEn = settings.value.appLanguage.resolveIsEnglish()
        val team = com.localgem.app.swarm.SwarmTeamBuilder.autoBuildTeam(_swarmState.value.selectedPreset, usable, isEn)
        _swarmState.update { it.copy(members = team, errorText = null) }
    }

    fun updateSwarmMember(updated: com.localgem.app.swarm.SwarmMemberConfig) {
        _swarmState.update { st ->
            st.copy(members = st.members.map { if (it.id == updated.id) updated else it })
        }
    }

    fun setSwarmCoordinator(memberId: String) {
        _swarmState.update { st ->
            st.copy(members = st.members.map { it.copy(isCoordinator = it.id == memberId) })
        }
    }

    fun addSwarmMember() {
        val usable = validUsableProfiles()
        if (usable.isEmpty()) return
        val cur = _swarmState.value.members
        if (cur.size >= 6) return
        val usedIds = cur.map { it.profileId }.toSet()
        val nextProfile = usable.firstOrNull { it.id !in usedIds } ?: usable.first()
        val isEn = settings.value.appLanguage.resolveIsEnglish()
        val workerCount = cur.count { !it.isCoordinator } + 1
        val newMember = com.localgem.app.swarm.SwarmMemberConfig(
            profileId = nextProfile.id,
            roleTitle = if (isEn) "Specialist $workerCount" else "Uzman $workerCount",
            roleEmoji = "🤖",
            roleInstruction = if (isEn) {
                "Contribute an independent perspective, spot missing details, and propose concrete improvements."
            } else {
                "Bağımsız bir bakış açısı sun, eksik noktaları yakala ve somut iyileştirmeler öner."
            },
            isCoordinator = false
        )
        // Keep coordinator at the end for clear visual hierarchy
        val workers = cur.filter { !it.isCoordinator } + newMember
        val coords = cur.filter { it.isCoordinator }
        _swarmState.update { it.copy(members = workers + coords) }
    }

    fun removeSwarmMember(memberId: String) {
        _swarmState.update { st ->
            if (st.members.size <= 2) return@update st
            val remaining = st.members.filter { it.id != memberId }
            val hasCoord = remaining.any { it.isCoordinator }
            val normalized = if (hasCoord) remaining else remaining.mapIndexed { idx, m ->
                m.copy(isCoordinator = idx == remaining.lastIndex)
            }
            st.copy(members = normalized)
        }
    }

    fun clearSwarmBoard() {
        if (_swarmState.value.isRunning) return
        _swarmState.update {
            it.copy(
                boardEntries = emptyList(),
                webSources = emptyList(),
                phaseLabel = null,
                errorText = null
            )
        }
    }

    fun stopSwarm() {
        swarmJob?.cancel()
        swarmJob = null
        cloudApiClient.abortCurrentRequest()
        engineClient.abortGeneration()
        val isEn = settings.value.appLanguage.resolveIsEnglish()
        _swarmState.update { st ->
            st.copy(
                isRunning = false,
                phaseLabel = if (isEn) "Swarm stopped by user." else "Swarm kullanıcı tarafından durduruldu.",
                boardEntries = st.boardEntries.map { entry ->
                    if (entry.status == com.localgem.app.swarm.SwarmAgentStatus.RUNNING ||
                        entry.status == com.localgem.app.swarm.SwarmAgentStatus.WAITING
                    ) {
                        entry.copy(
                            status = com.localgem.app.swarm.SwarmAgentStatus.ERROR,
                            errorMessage = if (isEn) "Stopped" else "Durduruldu"
                        )
                    } else entry
                }
            )
        }
    }

    fun runSwarmTask(rawPrompt: String) {
        val taskPrompt = rawPrompt.trim()
        if (taskPrompt.isBlank() || _swarmState.value.isRunning) return

        val isEn = settings.value.appLanguage.resolveIsEnglish()
        val usable = validUsableProfiles()
        if (usable.isEmpty()) {
            _uiState.update {
                it.copy(
                    bannerMessageTr = if (isEn) {
                        "Add at least one Free API or Local GGUF AI first to start a Swarm."
                    } else {
                        "Swarm başlatmak için önce en az bir Ücretsiz API veya Yerel GGUF AI ekleyin."
                    }
                )
            }
            return
        }

        ensureSwarmTeamReady()
        val snapshot = _swarmState.value
        val members = snapshot.members.ifEmpty {
            com.localgem.app.swarm.SwarmTeamBuilder.autoBuildTeam(snapshot.selectedPreset, usable, isEn)
        }
        val profilesById = usable.associateBy { it.id }

        swarmJob?.cancel()
        swarmJob = viewModelScope.launch {
            _swarmState.update {
                it.copy(
                    members = members,
                    isRunning = true,
                    lastTaskPrompt = taskPrompt,
                    boardEntries = emptyList(),
                    webSources = emptyList(),
                    errorText = null,
                    phaseLabel = if (isEn) "Initializing Swarm Board..." else "Swarm Panosu hazırlanıyor..."
                )
            }

            try {
                // Optional shared live Web Research for the entire Swarm team
                var webContext: String? = null
                if (snapshot.useWebResearch) {
                    _swarmState.update {
                        it.copy(
                            phaseLabel = if (isEn) "🌐 Gathering live web sources for the Swarm..."
                            else "🌐 Swarm takımı için canlı internet araştırması yapılıyor..."
                        )
                    }
                    val research = webResearchEngine.researchForPrompt(
                        userPrompt = taskPrompt,
                        mode = WebAccessMode.ALWAYS,
                        isCloudApi = members.all { profilesById[it.profileId]?.isCloudApi() == true }
                    )
                    if (research != null && research.sources.isNotEmpty()) {
                        webContext = research.contextBlock
                        _swarmState.update { it.copy(webSources = research.sources) }
                    }
                }

                val orchestrator = com.localgem.app.swarm.SwarmOrchestrator { profile, sysPrompt, usrPrompt, onToken ->
                    runSwarmAgent(profile, sysPrompt, usrPrompt, onToken)
                }

                val listener = object : com.localgem.app.swarm.SwarmProgressListener {
                    override fun onPhaseChanged(phaseLabel: String) {
                        _swarmState.update { it.copy(phaseLabel = phaseLabel) }
                    }

                    override fun onEntryUpserted(entry: com.localgem.app.swarm.SwarmBoardEntry) {
                        _swarmState.update { st ->
                            val idx = st.boardEntries.indexOfFirst { it.entryId == entry.entryId }
                            val nextList = if (idx >= 0) {
                                st.boardEntries.toMutableList().apply { set(idx, entry) }
                            } else {
                                st.boardEntries + entry
                            }
                            st.copy(boardEntries = nextList)
                        }
                    }
                }

                orchestrator.executeSwarm(
                    taskPrompt = taskPrompt,
                    mode = snapshot.mode,
                    members = members,
                    profilesById = profilesById,
                    webContext = webContext,
                    isEnglish = isEn,
                    listener = listener
                )

                _swarmState.update {
                    it.copy(
                        isRunning = false,
                        phaseLabel = if (isEn) "✅ Swarm completed!" else "✅ Swarm iş birliği tamamlandı!"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _swarmState.update {
                    it.copy(
                        isRunning = false,
                        phaseLabel = null,
                        errorText = t.message ?: if (isEn) "Swarm failed." else "Swarm yürütülürken hata oluştu."
                    )
                }
            }
        }
    }

    private suspend fun runSwarmAgent(
        profile: AiProfileEntity,
        systemPrompt: String,
        userPrompt: String,
        onToken: (String) -> Unit
    ): Result<com.localgem.app.swarm.SwarmAgentRunResult> {
        val startMs = System.currentTimeMillis()
        val buf = StringBuilder()
        var finalTps = 0f
        var streamError: String? = null

        if (profile.isCloudApi()) {
            val provider = apiProviders.value.find { it.id == profile.apiProviderId && it.isReadyToUse() }
                ?: return Result.failure(IllegalStateException("${profile.nickname} için bağlı API sağlayıcısı aktif değil."))

            cloudApiClient.streamChat(
                provider = provider,
                modelId = profile.remoteModelId.orEmpty(),
                systemPrompt = systemPrompt,
                history = emptyList(),
                userPrompt = userPrompt,
                temperature = profile.temperature,
                topP = profile.topP,
                maxTokens = profile.maxTokens.coerceIn(1024, 4096)
            ).collect { ev ->
                when (ev) {
                    is StreamEvent.Token -> {
                        buf.append(ev.chunk)
                        onToken(ev.chunk)
                    }
                    is StreamEvent.Completed -> finalTps = ev.tokensPerSec
                    is StreamEvent.Error -> streamError = ev.message
                    is StreamEvent.ThermalNotice -> Unit
                }
            }
        } else {
            // Local GGUF execution (already serialized by SwarmOrchestrator's localEngineMutex)
            val curSettings = settings.value
            val needsLoad = engineState.value.loadedModelPath != profile.localFilePath
            if (needsLoad) {
                if (curSettings.useTempRootGuards && _uiState.value.tempRootStatus.rootGranted && profile.fileSizeBytes > 3_500_000_000L) {
                    TempRootHelper.dropCleanPageCaches()
                }
                val freshTelemetry = DeviceGuard.readTelemetry(app, curSettings.toSafetyPolicy())
                val memCheck = DeviceGuard.checkModelLoadSafety(
                    availableRamMb = freshTelemetry.availableRamMb,
                    modelFileBytes = profile.fileSizeBytes,
                    requestedCtx = profile.contextSize,
                    policy = curSettings.toSafetyPolicy()
                )
                if (memCheck.verdict == LoadSafetyVerdict.BLOCKED_OOM_RISK) {
                    return Result.failure(IllegalStateException(memCheck.reasonTr))
                }
                val rc = engineClient.loadModel(
                    modelPath = profile.localFilePath,
                    nCtx = memCheck.recommendedCtx,
                    nBatch = 256,
                    nThreads = freshTelemetry.recommendedThreads,
                    kvQuantQ8 = curSettings.kvQuantQ8,
                    useMmap = true
                )
                if (rc != 0) {
                    return Result.failure(IllegalStateException("Yerel model yüklenemedi (kod: $rc)."))
                }
                val enginePid = engineState.value.enginePid
                if (curSettings.useTempRootGuards && _uiState.value.tempRootStatus.rootGranted && enginePid > 1) {
                    TempRootHelper.markEngineProcessSacrificial(enginePid)
                }
            }

            // Force fresh KV cache for each Swarm turn and invalidate ChatSession cache
            lastEngineSessionId = null
            lastEngineProfileId = profile.id

            engineClient.streamReply(
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                temperature = profile.temperature,
                topP = profile.topP,
                repeatPenalty = profile.repeatPenalty,
                maxTokens = profile.maxTokens.coerceAtMost(2048),
                resetSessionFirst = true
            ).collect { ev ->
                when (ev) {
                    is StreamEvent.Token -> {
                        buf.append(ev.chunk)
                        onToken(ev.chunk)
                    }
                    is StreamEvent.Completed -> finalTps = ev.tokensPerSec
                    is StreamEvent.Error -> streamError = ev.message
                    is StreamEvent.ThermalNotice -> Unit
                }
            }
            scheduleIdleAutoUnload()
        }

        if (streamError != null && buf.isBlank()) {
            return Result.failure(IllegalStateException(streamError))
        }
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        return Result.success(
            com.localgem.app.swarm.SwarmAgentRunResult(
                fullText = buf.toString(),
                elapsedMs = elapsed,
                tokensPerSec = finalTps
            )
        )
    }

    fun exportSwarmToChat() {
        val st = _swarmState.value
        val synth = st.boardEntries.lastOrNull { it.isFinalSynthesis && it.rawText.isNotBlank() }
            ?: st.boardEntries.lastOrNull { it.rawText.isNotBlank() }
            ?: return
        val isEn = settings.value.appLanguage.resolveIsEnglish()
        val task = st.lastTaskPrompt.ifBlank { if (isEn) "Swarm Task" else "Swarm Görevi" }

        viewModelScope.launch {
            val sessionId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val title = "🐝 ${task.take(36)}"
            chatDao.upsertSession(
                ChatSessionEntity(
                    id = sessionId,
                    title = title,
                    createdAt = now,
                    updatedAt = now,
                    pinnedProfileId = null
                )
            )
            chatDao.upsertMessage(
                ChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    role = "user",
                    content = task,
                    timestamp = now
                )
            )
            val (thinking, cleanAnswer) = splitThinkTags(synth.rawText)
            val workersSummary = st.boardEntries
                .filter { !it.isFinalSynthesis && it.status == com.localgem.app.swarm.SwarmAgentStatus.DONE }
                .joinToString("\n\n") { entry ->
                    val (_, wClean) = splitThinkTags(entry.rawText)
                    "【${entry.roleEmoji} ${entry.roleTitle} · ${entry.nickname}】\n${wClean.take(500)}"
                }
            val combinedThinking = listOf(workersSummary, thinking)
                .filter { it.isNotBlank() }
                .joinToString("\n\n---\n\n")
                .ifBlank { null }

            chatDao.upsertMessage(
                ChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    role = "assistant",
                    content = cleanAnswer.ifBlank { synth.rawText },
                    thinkingContent = combinedThinking,
                    modelNickname = "Swarm · ${synth.nickname}",
                    modelEmoji = "🐝",
                    routingBadge = "${st.mode.emoji} ${st.mode.title(isEn)} (${st.members.size} AI)",
                    tokensPerSec = synth.tokensPerSec,
                    timestamp = now + 10L,
                    webSourcesJson = WebResearchEngine.serializeSources(st.webSources)
                )
            )
            _uiState.update {
                it.copy(
                    activeSessionId = sessionId,
                    currentScreen = AppScreen.CHAT,
                    bannerMessageTr = if (isEn) "Swarm report saved to chat!" else "Swarm çıktısı sohbete aktarıldı!"
                )
            }
        }
    }
}
