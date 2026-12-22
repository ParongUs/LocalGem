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
    CHAT, MODEL_HUB, SAFETY
}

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

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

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
    private var idleUnloadJob: Job? = null
    private var lastEngineSessionId: String? = null
    private var lastEngineProfileId: String? = null

    init {
        startTelemetryLoop()
        probeTempRoot()
        observeEngineRecovery()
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
        val enabledProviderIds = apiProviders.value.filter { it.enabled && it.apiKey.isNotBlank() }.map { it.id }.toSet()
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

            // 3A. Branch: CLOUD API STREAMING (0 MB local RAM, instant response!)
            if (chosenProfile.isCloudApi()) {
                val provider = apiProviders.value.find { it.id == chosenProfile.apiProviderId }
                if (provider == null || provider.apiKey.isBlank()) {
                    _uiState.update {
                        it.copy(bannerMessageTr = "${chosenProfile.nickname} için bağlı API anahtarı bulunamadı.")
                    }
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        isLoadingModel = false,
                        isGenerating = true,
                        statusTextTr = null,
                        streamingRawText = "",
                        activeGeneratingProfile = chosenProfile,
                        activeRoutingBadge = "$routingBadge · ${provider.displayName}"
                    )
                }

                val rawBuffer = StringBuilder()
                cloudApiClient.streamChat(
                    provider = provider,
                    modelId = chosenProfile.remoteModelId.orEmpty(),
                    systemPrompt = chosenProfile.systemPrompt,
                    history = historyBefore,
                    userPrompt = prompt,
                    temperature = chosenProfile.temperature,
                    topP = chosenProfile.topP,
                    maxTokens = chosenProfile.maxTokens.coerceAtLeast(2048)
                ).collect { event ->
                    handleStreamEvent(
                        event = event,
                        rawBuffer = rawBuffer,
                        sessionId = sessionId,
                        chosenProfile = chosenProfile,
                        routingBadge = "$routingBadge · ${provider.displayName}"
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
                        activeRoutingBadge = routingBadge,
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
                    activeRoutingBadge = routingBadge
                )
            }

            val rawBuffer = StringBuilder()
            engineClient.streamReply(
                systemPrompt = chosenProfile.systemPrompt,
                userPrompt = prompt,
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
                    routingBadge = routingBadge
                )
            }
        }
    }

    private suspend fun handleStreamEvent(
        event: StreamEvent,
        rawBuffer: StringBuilder,
        sessionId: String,
        chosenProfile: AiProfileEntity,
        routingBadge: String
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
                        timestamp = System.currentTimeMillis()
                    )
                )
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingRawText = "",
                        activeGeneratingProfile = null,
                        activeRoutingBadge = null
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
            _uiState.update { it.copy(bannerMessageTr = "Model bellekten boşaltıldı — RAM HyperOS'a iade edildi.") }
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
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val cleanKey = apiKey.trim()
        if (!cleanUrl.startsWith("http") || cleanKey.isEmpty()) {
            _uiState.update { it.copy(bannerMessageTr = "Geçerli bir Base URL ve API anahtarı girin.") }
            return
        }
        viewModelScope.launch {
            val existing = existingId?.let { apiProviderDao.getById(it) }
            val id = existing?.id ?: UUID.randomUUID().toString()
            val provider = ApiProviderEntity(
                id = id,
                presetId = presetId,
                displayName = displayName.trim().ifBlank { ApiProviderPresets.byId(presetId).name },
                baseUrl = cleanUrl,
                apiKey = cleanKey,
                enabled = existing?.enabled ?: true,
                cachedModelsCsv = existing?.cachedModelsCsv ?: "",
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            apiProviderDao.upsert(provider)
            _uiState.update {
                it.copy(bannerMessageTr = "${provider.displayName} kaydedildi! Modeller çekiliyor...")
            }
            if (autoFetchModels) {
                fetchModelsForProvider(provider)
            }
        }
    }

    fun fetchModelsForProvider(provider: ApiProviderEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(fetchingModelsProviderId = provider.id) }
            val result = cloudApiClient.fetchModels(provider.baseUrl, provider.apiKey)
            result.onSuccess { models ->
                apiProviderDao.update(provider.copy(cachedModelsCsv = models.joinToString("\n")))
                _uiState.update {
                    it.copy(
                        fetchingModelsProviderId = null,
                        bannerMessageTr = "${provider.displayName}: ${models.size} canlı model listelendi! İstediğiniz modeli seçip ekleyebilirsiniz."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        fetchingModelsProviderId = null,
                        bannerMessageTr = err.message ?: "Modeller getirilemedi."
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
            profileDao.deleteByProviderId(provider.id)
            apiProviderDao.delete(provider)
            _uiState.update { it.copy(bannerMessageTr = "${provider.displayName} ve bağlı API profilleri silindi.") }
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
            cleanModelId.substringAfterLast('/').removeSuffix(":free").take(22)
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
            if (!profile.isCloudApi() && engineState.value.loadedModelPath == profile.localFilePath) {
                engineClient.unloadModel()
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
}
