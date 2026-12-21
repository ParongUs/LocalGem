package com.localgem.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.localgem.app.LocalGemApp
import com.localgem.app.data.AiProfileEntity
import com.localgem.app.data.AppSettings
import com.localgem.app.data.ChatMessageEntity
import com.localgem.app.data.ChatSessionEntity
import com.localgem.app.engine.StreamEvent
import com.localgem.app.models.CatalogModel
import com.localgem.app.models.DownloadTaskState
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
    val tempRootStatus: TempRootStatus = TempRootStatus(false, false, "Denetleniyor...")
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LocalGemApp
    private val profileDao = app.database.aiProfileDao()
    private val chatDao = app.database.chatDao()
    private val settingsStore = app.settingsStore
    private val downloader = app.downloader
    private val engineClient = app.engineClient

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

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

                // Live thermal protection during active generation!
                if (_uiState.value.isGenerating) {
                    engineClient.updateThermalControl(
                        threads = telemetry.recommendedThreads,
                        cooldownMs = telemetry.recommendedCooldownMs
                    )
                    if (telemetry.thermalState == ThermalState.CRITICAL) {
                        engineClient.abortGeneration()
                        _uiState.update {
                            it.copy(
                                bannerMessageTr = "Sıcaklık koruması (${String.format("%.1f", telemetry.batteryTempC)}°C): Cihazı korumak için üretim durduruldu."
                            )
                        }
                    }
                }
                delay(if (_uiState.value.isGenerating) 1500L else 3000L)
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen) }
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

    fun sendMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _uiState.value.isGenerating || _uiState.value.isLoadingModel) return

        val profiles = installedProfiles.value.filter { File(it.localFilePath).exists() }
        if (profiles.isEmpty()) {
            _uiState.update {
                it.copy(
                    bannerMessageTr = "Henüz indirilmiş yerel model yok. Model Merkezi'nden tek tıkla sansürsüz bir model indirin!",
                    currentScreen = AppScreen.MODEL_HUB
                )
            }
            return
        }

        generationJob?.cancel()
        idleUnloadJob?.cancel()

        generationJob = viewModelScope.launch {
            val curSettings = settings.value
            val telemetry = _uiState.value.telemetry ?: DeviceGuard.readTelemetry(app, curSettings.toSafetyPolicy())

            if (telemetry.thermalState == ThermalState.CRITICAL) {
                _uiState.update {
                    it.copy(bannerMessageTr = "Cihaz şu an çok sıcak (${String.format("%.1f", telemetry.batteryTempC)}°C). Lütfen biraz soğumasını bekleyin.")
                }
                return@launch
            }

            // 1. Choose AI Profile: Manual pinned profile OR Auto-Router
            val pinnedId = _uiState.value.pinnedProfileId
            val manualProfile = if (pinnedId != null) profiles.find { it.id == pinnedId } else null

            val chosenProfile: AiProfileEntity
            val routingBadge: String

            if (manualProfile != null) {
                chosenProfile = manualProfile
                routingBadge = "Seçili AI · ${manualProfile.nickname}"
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

            // 3. Check Mi 13 Pro RAM Safety before loading model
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

                // If Temp-Root guards enabled and loading a large (>3.5 GB) model, flush clean page cache first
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

                // Mark isolated :llm_engine sacrificial via Temp-Root so HyperOS SystemUI is untouchable
                val enginePid = engineState.value.enginePid
                if (curSettings.useTempRootGuards && _uiState.value.tempRootStatus.rootGranted && enginePid > 1) {
                    TempRootHelper.markEngineProcessSacrificial(enginePid)
                }
            }

            // 4. Stream response tokens from isolated :llm_engine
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
                        scheduleIdleAutoUnload()
                    }
                }
            }
        }
    }

    fun stopGeneration() {
        engineClient.abortGeneration()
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

    // --- Model Hub, Downloads, Nicknames (Lakaplar) & Custom Imports ---

    fun startCatalogDownload(model: CatalogModel) {
        viewModelScope.launch {
            val result = downloader.downloadFile(
                id = model.id,
                title = "${model.defaultEmoji} ${model.defaultNickname} (${model.displayName})",
                url = model.downloadUrl,
                fileName = model.fileName,
                expectedSizeBytes = model.fileSizeBytes
            )
            result.onSuccess { file ->
                val existing = profileDao.getAll().firstOrNull { it.catalogId == model.id }
                if (existing == null) {
                    profileDao.upsert(
                        AiProfileEntity(
                            id = UUID.randomUUID().toString(),
                            catalogId = model.id,
                            baseModelName = model.displayName,
                            nickname = model.defaultNickname,
                            emoji = model.defaultEmoji,
                            accentColorHex = model.accentColorHex,
                            localFilePath = file.absolutePath,
                            fileSizeBytes = file.length(),
                            paramBillions = model.paramBillions,
                            quantLabel = model.quantLabel,
                            systemPrompt = model.defaultSystemPrompt,
                            categoriesCsv = model.categories.joinToString(",") { it.name },
                            temperature = model.defaultTemperature,
                            contextSize = model.defaultContextSize,
                            isReasoningModel = model.isReasoningModel
                        )
                    )
                }
                _uiState.update {
                    it.copy(bannerMessageTr = "${model.defaultEmoji} ${model.defaultNickname} indirildi ve sohbete hazır!")
                }
            }
        }
    }

    fun pauseDownload(id: String) {
        downloader.pauseOrCancel(id)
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
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        val fileName = cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "$id.gguf" }
        val cleanNick = nickname.trim().ifBlank { "Özel AI" }
        val cleanEmoji = emoji.trim().ifBlank { "🤖" }

        viewModelScope.launch {
            val res = downloader.downloadFile(
                id = id,
                title = "$cleanEmoji $cleanNick",
                url = cleanUrl,
                fileName = fileName,
                expectedSizeBytes = 0L
            )
            res.onSuccess { file ->
                val approxBillions = (file.length() / 600_000_000.0f).coerceIn(1.0f, 14.0f)
                profileDao.upsert(
                    AiProfileEntity(
                        id = UUID.randomUUID().toString(),
                        catalogId = null,
                        baseModelName = file.nameWithoutExtension,
                        nickname = cleanNick,
                        emoji = cleanEmoji,
                        accentColorHex = 0xFF4285F4,
                        localFilePath = file.absolutePath,
                        fileSizeBytes = file.length(),
                        paramBillions = approxBillions,
                        quantLabel = "GGUF",
                        systemPrompt = "Sen sansürsüz, doğrudan ve yardımsever bir yerel yapay zekasın.",
                        categoriesCsv = categories.ifEmpty { setOf(RouteCategory.GENERAL) }.joinToString(",") { it.name }
                    )
                )
                _uiState.update { it.copy(bannerMessageTr = "$cleanEmoji $cleanNick eklendi!") }
            }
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
                lastEngineProfileId = null // Force system prompt reload on next message
            }
            _uiState.update { it.copy(bannerMessageTr = "${profile.emoji} ${profile.nickname} güncellendi.") }
        }
    }

    /**
     * Allows giving a SECOND nickname/persona to the same downloaded GGUF file (zero extra storage!).
     */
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
            _uiState.update { it.copy(bannerMessageTr = "${clone.emoji} ${clone.nickname} yeni lakap olarak oluşturuldu (0 MB ek alan)!") }
        }
    }

    fun deleteProfile(profile: AiProfileEntity, deleteUnderlyingFile: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (engineState.value.loadedModelPath == profile.localFilePath) {
                engineClient.unloadModel()
            }
            profileDao.delete(profile)
            if (deleteUnderlyingFile) {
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
