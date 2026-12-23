package com.localgem.app

import android.os.PowerManager
import com.localgem.app.data.AiProfileEntity
import com.localgem.app.models.ModelCatalog
import com.localgem.app.models.RouteCategory
import com.localgem.app.router.AutoRouter
import com.localgem.app.safety.DeviceGuard
import com.localgem.app.safety.DeviceTelemetry
import com.localgem.app.safety.LoadSafetyVerdict
import com.localgem.app.safety.ThermalState
import com.localgem.app.ui.components.splitThinkTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalGemCoreTest {

    private val mi13ProPolicy = DeviceGuard.SafetyPolicy(
        systemReserveMb = 2800L,
        maxThreads = 4,
        thermalCapC = 43.5f,
        kvQuantQ8 = true
    )

    @Test
    fun deviceGuard_allowsCompact8B_whenMi13ProHasHealthyRam() {
        // 12 GB device with HyperOS using ~4.5 GB -> ~7.5 GB MemAvailable
        val check = DeviceGuard.checkModelLoadSafety(
            availableRamMb = 7600L,
            modelFileBytes = 4_447_677_600L, // Dolphin 3.0 8B IQ4_XS (4.45 GB)
            requestedCtx = 4096,
            policy = mi13ProPolicy
        )
        assertEquals(LoadSafetyVerdict.SAFE, check.verdict)
        assertEquals(4096, check.recommendedCtx)
    }

    @Test
    fun deviceGuard_reducesContext_whenRamIsTight() {
        // HyperOS + background apps leave ~6.7 GB free -> 3.9 GB budget after 2.8 GB SystemUI reserve
        val check = DeviceGuard.checkModelLoadSafety(
            availableRamMb = 6700L,
            modelFileBytes = 4_447_677_600L,
            requestedCtx = 4096,
            policy = mi13ProPolicy
        )
        assertEquals(LoadSafetyVerdict.TIGHT_REDUCE_CTX, check.verdict)
        assertEquals(2048, check.recommendedCtx)
    }

    @Test
    fun deviceGuard_blocksLargeModel_toProtectSystemUI() {
        // Heavy gaming/apps open -> only 4.5 GB available -> after 2.8 GB SystemUI reserve only 1.7 GB left
        val check = DeviceGuard.checkModelLoadSafety(
            availableRamMb = 4500L,
            modelFileBytes = 4_920_749_472L,
            requestedCtx = 4096,
            policy = mi13ProPolicy
        )
        assertEquals(LoadSafetyVerdict.BLOCKED_OOM_RISK, check.verdict)
    }

    @Test
    fun deviceGuard_thermalWatchdogScalesThreadsAndCooldown() {
        val cool = DeviceGuard.evaluateThermal(34.0f, PowerManager.THERMAL_STATUS_NONE, 5, 43.5f)
        assertEquals(ThermalState.COOL, cool.first)
        assertEquals(5, cool.second)
        assertEquals(0, cool.third)

        val hot = DeviceGuard.evaluateThermal(41.5f, PowerManager.THERMAL_STATUS_NONE, 5, 43.5f)
        assertEquals(ThermalState.HOT, hot.first)
        assertEquals(3, hot.second)
        assertTrue(hot.third >= 20)

        val critical = DeviceGuard.evaluateThermal(44.0f, PowerManager.THERMAL_STATUS_NONE, 5, 43.5f)
        assertEquals(ThermalState.CRITICAL, critical.first)
    }

    @Test
    fun autoRouter_routesTurkishPromptsToMatchingNicknamedProfiles() {
        val coder = fakeProfile("1", "Kodçu", 7.6f, 4_683_074_400L, "CODE")
        val thinker = fakeProfile("2", "Düşünür", 7.6f, 4_683_074_112L, "REASONING")
        val creative = fakeProfile("3", "İlham", 4.0f, 2_489_894_304L, "CREATIVE")
        val fast = fakeProfile("4", "Şimşek", 4.0f, 2_497_280_544L, "FAST,GENERAL")
        val all = listOf(coder, thinker, creative, fast)

        val coolTelemetry = DeviceTelemetry(
            totalRamMb = 12000L, availableRamMb = 7800L, usedByAndroidMb = 4200L,
            lowMemoryFlag = false, batteryTempC = 35.0f, socTempC = 42.0f,
            androidThermalStatus = 0, thermalState = ThermalState.COOL,
            recommendedThreads = 4, recommendedCooldownMs = 0
        )

        val codeDecision = AutoRouter.route("Kotlin ile RecyclerView kodu yaz, bug düzelt", all, coolTelemetry, 2800L)
        assertNotNull(codeDecision)
        assertEquals("Kodçu", codeDecision!!.selectedProfile.nickname)
        assertEquals(RouteCategory.CODE, codeDecision.detectedCategory)
        assertFalse(codeDecision.wasThermalOrRamDowngraded)

        val mathDecision = AutoRouter.route("Bu integral denklemini adım adım hesapla ve kanıtla: 25 * 4 + 12", all, coolTelemetry, 2800L)
        assertEquals("Düşünür", mathDecision!!.selectedProfile.nickname)

        val storyDecision = AutoRouter.route("Siberpunk bir şehirde geçen sürükleyici bir hikaye ve diyalog yaz", all, coolTelemetry, 2800L)
        assertEquals("İlham", storyDecision!!.selectedProfile.nickname)

        val fastDecision = AutoRouter.route("Selam naber?", all, coolTelemetry, 2800L)
        assertEquals("Şimşek", fastDecision!!.selectedProfile.nickname)
    }

    @Test
    fun autoRouter_downgradesToLightModelWhenPhoneIsHot() {
        val coder8B = fakeProfile("1", "Kodçu", 7.6f, 4_683_074_400L, "CODE")
        val light4B = fakeProfile("2", "Şimşek", 4.0f, 2_497_280_544L, "FAST,GENERAL")
        val hotTelemetry = DeviceTelemetry(
            totalRamMb = 12000L, availableRamMb = 7600L, usedByAndroidMb = 4400L,
            lowMemoryFlag = false, batteryTempC = 42.0f, socTempC = 58.0f,
            androidThermalStatus = 0, thermalState = ThermalState.HOT,
            recommendedThreads = 3, recommendedCooldownMs = 25
        )

        val decision = AutoRouter.route("Python ile hızlı bir script kodu yaz", listOf(coder8B, light4B), hotTelemetry, 2800L)
        assertNotNull(decision)
        assertEquals("Şimşek", decision!!.selectedProfile.nickname)
        assertTrue(decision.wasThermalOrRamDowngraded)
    }

    @Test
    fun curatedCatalog_allModelsAreVerifiedGgufAndFit12GbMi13Pro() {
        assertTrue(ModelCatalog.curatedModels.size >= 7)
        ModelCatalog.curatedModels.forEach { m ->
            assertTrue("Must be HuggingFace HTTPS: ${m.downloadUrl}", m.downloadUrl.startsWith("https://huggingface.co/"))
            assertTrue("Must be .gguf: ${m.downloadUrl}", m.downloadUrl.contains(".gguf"))
            assertTrue("Must fit safely in 12GB Mi 13 Pro (<5.2 GB): ${m.displayName}", m.fileSizeBytes < 5_200_000_000L)
            assertTrue(m.defaultNickname.isNotBlank())
            assertTrue(m.categories.isNotEmpty())
        }
    }

    @Test
    fun splitThinkTags_parsesStreamingAndCompletedReasoning() {
        val (t1, a1) = splitThinkTags("<think>adım 1 analiz")
        assertEquals("adım 1 analiz", t1)
        assertEquals("", a1)

        val (t2, a2) = splitThinkTags("<think>mantık yürütme</think>\nİşte net cevap!")
        assertEquals("mantık yürütme", t2)
        assertEquals("İşte net cevap!", a2)
    }

    @Test
    fun cloudApiClient_parsesModelsAndStripsGooglePrefix() {
        val sampleJson = """
            {
              "data": [
                {"id": "models/gemini-2.5-pro"},
                {"id": "qwen/qwen3-coder:free"},
                {"id": "meta-llama/llama-3.3-70b-instruct:free"},
                {"id": "random-model-x"}
              ]
            }
        """.trimIndent()
        val parsed = com.localgem.app.cloud.CloudApiClient.parseModelsResponse(sampleJson)
        assertEquals(4, parsed.size)
        assertTrue(parsed.contains("gemini-2.5-pro"))
        assertTrue(parsed.first().endsWith(":free"))
    }

    @Test
    fun cloudApiClient_parsesSseContentAndReasoningChunks() {
        val reasonChunk = """{"choices":[{"delta":{"reasoning_content":"adım 1"}}]}"""
        val contentChunk = """{"choices":[{"delta":{"content":"print('merhaba')"}}]}"""
        val errChunk = """{"error":{"message":"Quota exceeded"}}"""

        assertEquals("adım 1", com.localgem.app.cloud.CloudApiClient.parseSseDelta(reasonChunk).reasoning)
        assertEquals("print('merhaba')", com.localgem.app.cloud.CloudApiClient.parseSseDelta(contentChunk).content)
        assertTrue(com.localgem.app.cloud.CloudApiClient.parseSseDelta(errChunk).errorMessage!!.contains("Quota"))
    }

    @Test
    fun autoRouter_routesCodingToCloudApiAndStaysSafeWhenHot() {
        val cloudCoder = AiProfileEntity(
            id = "cloud1",
            catalogId = null,
            baseModelName = "Google Gemini · gemini-2.5-pro",
            nickname = "Gemini Kod",
            emoji = "💎",
            accentColorHex = 0xFF4285F4,
            localFilePath = "",
            fileSizeBytes = 0L,
            paramBillions = 70.0f,
            quantLabel = "API",
            systemPrompt = "Kod yaz",
            categoriesCsv = "CODE,REASONING",
            sourceType = AiProfileEntity.SOURCE_CLOUD_API,
            apiProviderId = "prov1",
            remoteModelId = "gemini-2.5-pro"
        )
        val localChat = fakeProfile("loc1", "Yunus", 8.0f, 4_447_677_600L, "GENERAL")

        val hotTelemetry = DeviceTelemetry(
            totalRamMb = 12000L, availableRamMb = 5200L, usedByAndroidMb = 6800L,
            lowMemoryFlag = false, batteryTempC = 42.5f, socTempC = 59.0f,
            androidThermalStatus = 0, thermalState = ThermalState.HOT,
            recommendedThreads = 3, recommendedCooldownMs = 25
        )

        val decision = AutoRouter.route(
            prompt = "Python FastAPI ile JWT auth kodu yaz",
            installedProfiles = listOf(cloudCoder, localChat),
            telemetry = hotTelemetry,
            systemReserveMb = 2800L
        )
        assertNotNull(decision)
        assertEquals("Gemini Kod", decision!!.selectedProfile.nickname)
        assertTrue(decision.selectedProfile.isCloudApi())
    }

    @Test
    fun webResearchEngine_detectsTurkishLiveQueriesAndUrls() {
        assertTrue(com.localgem.app.web.WebResearchEngine.shouldSearchWeb("Bugün dolar ve euro kaç TL?"))
        assertTrue(com.localgem.app.web.WebResearchEngine.shouldSearchWeb("Şu sayfayı özetle: https://github.com/ggml-org/llama.cpp"))
        assertTrue(com.localgem.app.web.WebResearchEngine.shouldSearchWeb("Son dakika haberler neler?"))
        assertFalse(com.localgem.app.web.WebResearchEngine.shouldSearchWeb("Selam naber?"))
        assertEquals(
            listOf("https://example.com/docs"),
            com.localgem.app.web.WebResearchEngine.extractUrls("Buna bak: https://example.com/docs.")
        )
    }

    @Test
    fun webResearchEngine_parsesDuckDuckGoHtmlAndRoundtripsSources() {
        val sampleHtml = """
            <div class="result">
              <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.org%2Fhaber&rut=abc">Güncel Haber Başlığı</a>
              <a class="result__snippet">Bu <b>canlı</b> bir test özetidir &amp; günceldir.</a>
            </div>
        """.trimIndent()
        val parsed = com.localgem.app.web.WebResearchEngine.parseDuckDuckGoHtml(sampleHtml, limit = 3)
        assertEquals(1, parsed.size)
        assertEquals("https://example.org/haber", parsed.first().url)
        assertEquals("Güncel Haber Başlığı", parsed.first().title)
        assertTrue(parsed.first().snippet.contains("canlı"))

        val json = com.localgem.app.web.WebResearchEngine.serializeSources(parsed)
        val restored = com.localgem.app.web.WebResearchEngine.deserializeSources(json)
        assertEquals(1, restored.size)
        assertEquals("https://example.org/haber", restored.first().url)
    }

    @Test
    fun webResearchEngine_stripsScriptsAndStylesCleanly() {
        val raw = "<html><head><style>body{color:red}</style></head><body><script>alert(1)</script><p>Merhaba Dünya &amp; AI</p></body></html>"
        val clean = com.localgem.app.web.WebResearchEngine.extractReadableTextFromHtml(raw)
        assertEquals("Merhaba Dünya & AI", clean)
    }

    @Test
    fun imageModelCatalog_allVerifiedAndFitMi13Pro() {
        val models = com.localgem.app.image.ImageModelCatalog.models
        assertTrue(models.size >= 4)
        models.forEach { m ->
            assertTrue(m.downloadUrl.startsWith("https://huggingface.co/"))
            assertTrue(m.downloadUrl.contains(".gguf"))
            assertTrue("SD model must fit comfortably in Mi 13 Pro RAM (<3.2 GB)", m.fileSizeBytes < 3_200_000_000L)
        }
    }

    @Test
    fun appStrings_supportsInstantTurkishAndEnglishSwitchingAndPromptPresets() {
        assertFalse(com.localgem.app.ui.i18n.AppLanguage.TR.resolveIsEnglish())
        assertTrue(com.localgem.app.ui.i18n.AppLanguage.EN.resolveIsEnglish())

        val en = com.localgem.app.ui.i18n.stringsFor(com.localgem.app.ui.i18n.AppLanguage.EN)
        val tr = com.localgem.app.ui.i18n.stringsFor(com.localgem.app.ui.i18n.AppLanguage.TR)

        assertTrue(en.isEnglish)
        assertFalse(tr.isEnglish)
        assertEquals("Hello", en.greetingHello)
        assertEquals("Merhaba", tr.greetingHello)
        assertEquals("Auto AI", en.autoAi)
        assertEquals("Otomatik AI", tr.autoAi)
        assertTrue(en.promptPresets.size >= 4)
        assertTrue(tr.promptPresets.size >= 4)
        en.promptPresets.forEach { preset ->
            assertTrue(preset.label.isNotBlank())
            assertTrue(preset.prompt.length >= 40)
        }
    }

    @Test
    fun uncensoredApiPresets_supportKeylessAndBulkModelAutoProfiling() {
        val pollinations = com.localgem.app.cloud.ApiProviderPresets.byId("pollinations")
        assertFalse(pollinations.requiresApiKey)
        assertTrue(pollinations.isUncensoredFocus)

        val arli = com.localgem.app.cloud.ApiProviderPresets.byId("arliai")
        val venice = com.localgem.app.cloud.ApiProviderPresets.byId("venice")
        val openUncensored = com.localgem.app.cloud.ApiProviderPresets.byId("openuncensored")
        assertTrue(arli.isUncensoredFocus)
        assertTrue(venice.isUncensoredFocus)
        assertTrue(openUncensored.isUncensoredFocus)

        val keylessProvider = com.localgem.app.data.ApiProviderEntity(
            id = "p_free",
            presetId = "pollinations",
            displayName = "Pollinations AI",
            baseUrl = pollinations.baseUrl,
            apiKey = "",
            enabled = true
        )
        assertTrue(keylessProvider.isReadyToUse())

        val keyRequiredProvider = com.localgem.app.data.ApiProviderEntity(
            id = "p_groq",
            presetId = "groq",
            displayName = "Groq",
            baseUrl = "https://api.groq.com/openai/v1",
            apiKey = "",
            enabled = true
        )
        assertFalse(keyRequiredProvider.isReadyToUse())

        assertTrue(com.localgem.app.cloud.ApiProviderPresets.isChatModelCandidate("venice-uncensored-1-2"))
        assertTrue(com.localgem.app.cloud.ApiProviderPresets.isChatModelCandidate("qwen/qwen3-coder:free"))
        assertFalse(com.localgem.app.cloud.ApiProviderPresets.isChatModelCandidate("whisper-large-v3"))
        assertFalse(com.localgem.app.cloud.ApiProviderPresets.isChatModelCandidate("text-embedding-3-large"))

        val autoCoder = com.localgem.app.cloud.ApiProviderPresets.buildAutoProfileForModel(
            provider = keylessProvider,
            remoteModelId = "qwen/qwen3-coder:free",
            isEnglish = true
        )
        assertTrue(RouteCategory.CODE in autoCoder.categories())
        assertTrue(autoCoder.isCloudApi())

        // Verify bare JSON array /models parsing (e.g. Pollinations community /models endpoint)
        val bareArrayJson = """[{"name":"mistral"},{"name":"evil"},{"name":"qwen-coder"}]"""
        val parsed = com.localgem.app.cloud.CloudApiClient.parseModelsResponse(bareArrayJson)
        assertEquals(3, parsed.size)
        assertTrue("evil" in parsed)
        assertTrue("qwen-coder" in parsed)
    }

    @Test
    fun aiProfileOrganizer_filtersByQuerySourceAndAdvancedCategories() {
        val localUncensored = fakeProfile("u1", "Yunus", 8.0f, 4_447_677_600L, "UNCENSORED,GENERAL")
        val cloudCoder = AiProfileEntity(
            id = "c1",
            catalogId = null,
            baseModelName = "OpenRouter · qwen3-coder",
            nickname = "Kod Ustası",
            emoji = "💻",
            accentColorHex = 0xFF4285F4,
            localFilePath = "",
            fileSizeBytes = 0L,
            paramBillions = 70.0f,
            quantLabel = "API",
            systemPrompt = "Code",
            categoriesCsv = "CODE,REASONING",
            sourceType = AiProfileEntity.SOURCE_CLOUD_API,
            apiProviderId = "or",
            remoteModelId = "qwen/qwen3-coder:free"
        )
        val cloudResearch = AiProfileEntity(
            id = "r1",
            catalogId = null,
            baseModelName = "Google Gemini · gemini-2.5-pro",
            nickname = "Araştırmacı",
            emoji = "🌐",
            accentColorHex = 0xFF4285F4,
            localFilePath = "",
            fileSizeBytes = 0L,
            paramBillions = 70.0f,
            quantLabel = "API",
            systemPrompt = "Research",
            categoriesCsv = "RESEARCH,GENERAL",
            sourceType = AiProfileEntity.SOURCE_CLOUD_API,
            apiProviderId = "gem",
            remoteModelId = "gemini-2.5-pro"
        )
        val all = listOf(localUncensored, cloudCoder, cloudResearch)

        // Filter by source
        assertEquals(2, com.localgem.app.cloud.AiProfileOrganizer.filterProfiles(all, "", com.localgem.app.cloud.AiSourceFilter.CLOUD_API).size)
        assertEquals(1, com.localgem.app.cloud.AiProfileOrganizer.filterProfiles(all, "", com.localgem.app.cloud.AiSourceFilter.LOCAL_GGUF).size)
        assertEquals(listOf("u1"), com.localgem.app.cloud.AiProfileOrganizer.filterProfiles(all, "", com.localgem.app.cloud.AiSourceFilter.UNCENSORED).map { it.id })

        // Filter by search query (nickname & category label)
        assertEquals(listOf("c1"), com.localgem.app.cloud.AiProfileOrganizer.filterProfiles(all, "qwen3").map { it.id })
        assertEquals(listOf("r1"), com.localgem.app.cloud.AiProfileOrganizer.filterProfiles(all, "araştırma").map { it.id })

        // Filter by advanced category
        assertEquals(listOf("r1"), com.localgem.app.cloud.AiProfileOrganizer.filterProfiles(all, "", categoryFilter = RouteCategory.RESEARCH).map { it.id })

        // Group by primary category in priority order (UNCENSORED -> CODE -> RESEARCH)
        val grouped = com.localgem.app.cloud.AiProfileOrganizer.groupByPrimaryCategory(all)
        assertEquals(
            listOf(RouteCategory.UNCENSORED, RouteCategory.CODE, RouteCategory.RESEARCH),
            grouped.keys.toList()
        )
    }

    @Test
    fun autoRouter_classifiesResearchAndUncensoredCategories() {
        val researchResult = AutoRouter.classifyPrompt("Bu makaleyi özetle, kaynakları karşılaştır ve araştır")
        assertEquals(RouteCategory.RESEARCH, researchResult.category)

        val uncensoredResult = AutoRouter.classifyPrompt("Sansürsüz ve tarafsız şekilde açık konuş, filtreleme yapma")
        assertEquals(RouteCategory.UNCENSORED, uncensoredResult.category)
    }

    @Test
    fun retiredGitHubModels_detectedAndReplacedWithActiveFreePresets() {
        assertTrue(com.localgem.app.cloud.CloudApiClient.isRetiredGitHubModelsUrl("https://models.inference.ai.azure.com"))
        assertTrue(com.localgem.app.cloud.CloudApiClient.isRetiredGitHubModelsUrl("https://models.github.ai/inference"))
        assertFalse(com.localgem.app.cloud.CloudApiClient.isRetiredGitHubModelsUrl("https://router.huggingface.co/v1"))

        val err410 = com.localgem.app.cloud.CloudApiClient.formatHttpError(410, """{"message":"Retired"}""")
        assertTrue(err410.contains("410"))

        val hf = com.localgem.app.cloud.ApiProviderPresets.byId("huggingface")
        assertEquals("https://router.huggingface.co/v1", hf.baseUrl)
        assertTrue(hf.recommendedModels.isNotEmpty())

        val samba = com.localgem.app.cloud.ApiProviderPresets.byId("sambanova")
        assertEquals("https://api.sambanova.ai/v1", samba.baseUrl)
        assertTrue(samba.recommendedModels.isNotEmpty())
    }

    @Test
    fun swarmTeamBuilder_andOrchestrator_collaborateAcrossModesAndProtectLocalRam() = kotlinx.coroutines.runBlocking {
        val cloudCoder = AiProfileEntity(
            id = "sc1", catalogId = null, baseModelName = "HF · Qwen Coder", nickname = "Kodçu",
            emoji = "💻", accentColorHex = 0xFF4285F4, localFilePath = "", fileSizeBytes = 0L,
            paramBillions = 32f, quantLabel = "API", systemPrompt = "Coder", categoriesCsv = "CODE",
            sourceType = AiProfileEntity.SOURCE_CLOUD_API, apiProviderId = "hf", remoteModelId = "qwen-coder"
        )
        val cloudReasoner = AiProfileEntity(
            id = "sc2", catalogId = null, baseModelName = "HF · DeepSeek R1", nickname = "Düşünür",
            emoji = "🧠", accentColorHex = 0xFF4285F4, localFilePath = "", fileSizeBytes = 0L,
            paramBillions = 70f, quantLabel = "API", systemPrompt = "Reasoner", categoriesCsv = "REASONING,RESEARCH",
            sourceType = AiProfileEntity.SOURCE_CLOUD_API, apiProviderId = "hf", remoteModelId = "deepseek-r1"
        )
        val localModelA = fakeProfile("sl1", "Yerel A", 4.0f, 2_500_000_000L, "GENERAL,FAST")
        val localModelB = fakeProfile("sl2", "Yerel B", 8.0f, 4_400_000_000L, "UNCENSORED,CREATIVE")
        val profiles = listOf(cloudCoder, cloudReasoner, localModelA, localModelB)
        val byId = profiles.associateBy { it.id }

        val team = com.localgem.app.swarm.SwarmTeamBuilder.autoBuildTeam(
            preset = com.localgem.app.swarm.SwarmPreset.CODING_SQUAD,
            installedProfiles = profiles,
            isEnglish = true
        )
        assertEquals(4, team.size)
        assertEquals(1, team.count { it.isCoordinator })

        // Verify local GGUF mutex serialization even in PARALLEL_COUNCIL mode
        val activeLocal = java.util.concurrent.atomic.AtomicInteger(0)
        val maxConcurrentLocal = java.util.concurrent.atomic.AtomicInteger(0)
        val seenPrompts = java.util.Collections.synchronizedList(mutableListOf<Pair<String, String>>())

        val orchestrator = com.localgem.app.swarm.SwarmOrchestrator { profile, _, userPrompt, onToken ->
            seenPrompts.add(profile.id to userPrompt)
            if (!profile.isCloudApi()) {
                val cur = activeLocal.incrementAndGet()
                maxConcurrentLocal.accumulateAndGet(cur, Math::max)
                kotlinx.coroutines.delay(25)
                activeLocal.decrementAndGet()
            } else {
                kotlinx.coroutines.delay(10)
            }
            val reply = "Contribution from ${profile.nickname}"
            onToken(reply)
            Result.success(com.localgem.app.swarm.SwarmAgentRunResult(reply, 20L, 50f))
        }

        val listener = object : com.localgem.app.swarm.SwarmProgressListener {
            override fun onPhaseChanged(phaseLabel: String) = Unit
            override fun onEntryUpserted(entry: com.localgem.app.swarm.SwarmBoardEntry) = Unit
        }

        // 1) Parallel Council with 2 local GGUF workers + 1 cloud worker + 1 cloud coordinator
        val mixedMembers = listOf(
            com.localgem.app.swarm.SwarmMemberConfig(profileId = localModelA.id, roleTitle = "Local 1", roleEmoji = "📱", roleInstruction = "L1"),
            com.localgem.app.swarm.SwarmMemberConfig(profileId = localModelB.id, roleTitle = "Local 2", roleEmoji = "🐬", roleInstruction = "L2"),
            com.localgem.app.swarm.SwarmMemberConfig(profileId = cloudCoder.id, roleTitle = "Cloud", roleEmoji = "💻", roleInstruction = "C1"),
            com.localgem.app.swarm.SwarmMemberConfig(profileId = cloudReasoner.id, roleTitle = "Coord", roleEmoji = "👑", roleInstruction = "Synth", isCoordinator = true)
        )
        val parallelEntries = orchestrator.executeSwarm(
            taskPrompt = "Build a cache module",
            mode = com.localgem.app.swarm.SwarmMode.PARALLEL_COUNCIL,
            members = mixedMembers,
            profilesById = byId,
            webContext = null,
            isEnglish = true,
            listener = listener
        )
        assertEquals(4, parallelEntries.size)
        assertTrue(parallelEntries.last().isFinalSynthesis)
        assertEquals("Local GGUF models must never load concurrently", 1, maxConcurrentLocal.get())
        // Coordinator prompt must contain teammates' contributions
        assertTrue(seenPrompts.last().second.contains("Contribution from"))

        // 2) Debate Consensus runs 2 worker rounds + 1 coordinator synthesis
        val debateMembers = listOf(
            com.localgem.app.swarm.SwarmMemberConfig(profileId = cloudCoder.id, roleTitle = "A", roleEmoji = "💻", roleInstruction = "A"),
            com.localgem.app.swarm.SwarmMemberConfig(profileId = cloudReasoner.id, roleTitle = "B", roleEmoji = "🧠", roleInstruction = "B"),
            com.localgem.app.swarm.SwarmMemberConfig(profileId = cloudReasoner.id, roleTitle = "Coord", roleEmoji = "👑", roleInstruction = "Synth", isCoordinator = true)
        )
        val debateEntries = orchestrator.executeSwarm(
            taskPrompt = "Compare architectures",
            mode = com.localgem.app.swarm.SwarmMode.DEBATE_CONSENSUS,
            members = debateMembers,
            profilesById = byId,
            webContext = null,
            isEnglish = true,
            listener = listener
        )
        // 2 workers * 2 rounds + 1 coordinator = 5 entries
        assertEquals(5, debateEntries.size)
        assertEquals(3, debateEntries.last().round)
        assertTrue(debateEntries.last().isFinalSynthesis)
    }

    @Test
    fun deviceGuard_adaptsAcrossAllAndroidRamAndCpuTiers() {
        assertEquals(1024L, DeviceGuard.recommendedReserveMbForTotalRam(4096L))
        assertEquals(1536L, DeviceGuard.recommendedReserveMbForTotalRam(6144L))
        assertEquals(2048L, DeviceGuard.recommendedReserveMbForTotalRam(8192L))
        assertEquals(2560L, DeviceGuard.recommendedReserveMbForTotalRam(12288L))
        assertEquals(2560L, DeviceGuard.recommendedReserveMbForTotalRam(16384L))

        assertEquals(2, DeviceGuard.recommendedThreadsForDevice(4))
        assertEquals(4, DeviceGuard.recommendedThreadsForDevice(8))
        assertEquals(6, DeviceGuard.recommendedThreadsForDevice(12))

        // Verify a 6 GB phone with 1.5 GB adaptive reserve can safely run a 3B Q4 model (~2.24 GB)
        val midRangePolicy = DeviceGuard.SafetyPolicy(systemReserveMb = 1536L, maxThreads = 4)
        val check = DeviceGuard.checkModelLoadSafety(
            availableRamMb = 4200L,
            modelFileBytes = 2_241_003_904L,
            requestedCtx = 4096,
            policy = midRangePolicy
        )
        assertEquals(LoadSafetyVerdict.SAFE, check.verdict)
    }

    @Test
    fun npuHardwareDetector_andNpuCatalog_classifyChipsAndBuildVerifiedQnnUrls() {
        val sd8Gen2 = com.localgem.app.image.NpuHardwareDetector.classifyHardware(
            socManufacturer = "Qualcomm",
            socModel = "SM8550",
            hardware = "qcom",
            board = "kalama"
        )
        assertTrue(sd8Gen2.isQualcommSnapdragon)
        assertEquals(com.localgem.app.image.QnnChipTier.GEN2_PLUS, sd8Gen2.recommendedTier)

        val sd8Gen1 = com.localgem.app.image.NpuHardwareDetector.classifyHardware(
            socManufacturer = "Qualcomm",
            socModel = "SM8450",
            hardware = "qcom",
            board = "taro"
        )
        assertTrue(sd8Gen1.isQualcommSnapdragon)
        assertEquals(com.localgem.app.image.QnnChipTier.GEN1, sd8Gen1.recommendedTier)

        val dimensity = com.localgem.app.image.NpuHardwareDetector.classifyHardware(
            socManufacturer = "MediaTek",
            socModel = "MT6989",
            hardware = "mt6989",
            board = "mt6989"
        )
        assertFalse(dimensity.isQualcommSnapdragon)

        // Verify CPU GGUF catalog includes DreamShaper 7 LCM and DreamShaper XL v2 Turbo
        val cpuIds = com.localgem.app.image.ImageModelCatalog.models.map { it.id }
        assertTrue("dreamshaper7_lcm_q4" in cpuIds)
        assertTrue("dreamshaper_xl_v2_turbo_q4" in cpuIds)

        // Verify NPU QNN catalog builds valid Local Dream xororz/sd-qnn URLs per chip tier
        val gen2NpuModels = com.localgem.app.image.ImageModelCatalog.npuModelsForTier(
            com.localgem.app.image.QnnChipTier.GEN2_PLUS
        )
        assertEquals(8, gen2NpuModels.size)
        gen2NpuModels.forEach { m ->
            assertEquals(com.localgem.app.image.ImageAccelerator.NPU_QNN, m.accelerator)
            assertTrue(m.downloadUrl.startsWith("https://huggingface.co/xororz/sd-qnn/resolve/main/"))
            assertTrue(m.downloadUrl.endsWith("8gen2.zip?download=true"))
            assertEquals(m.id, com.localgem.app.image.ImageModelCatalog.findById(m.id)?.id)
        }
        assertEquals(
            "dreamshaper7_lcm_q4",
            com.localgem.app.image.ImageModelCatalog.findById("dreamshaper7_lcm_q4")?.id
        )
    }

    @Test
    fun aiProfileOrganizer_filtersFavoritesAndSortsFavoritesFirst() {
        val olderFav = fakeProfile("f1", "Eski Favori", 4.0f, 2_000_000_000L, "CODE")
            .copy(isFavorite = true, createdAt = 100L)
        val newerNonFav = fakeProfile("n1", "Yeni Normal", 4.0f, 2_000_000_000L, "CODE")
            .copy(isFavorite = false, createdAt = 500L)
        val newestFav = fakeProfile("f2", "Yeni Favori", 7.0f, 4_000_000_000L, "GENERAL")
            .copy(isFavorite = true, createdAt = 900L)

        val all = listOf(newerNonFav, olderFav, newestFav)

        // FAVORITES filter returns only favorited profiles sorted by newest first
        val onlyFavs = com.localgem.app.cloud.AiProfileOrganizer.filterProfiles(
            profiles = all,
            query = "",
            sourceFilter = com.localgem.app.cloud.AiSourceFilter.FAVORITES
        )
        assertEquals(listOf("f2", "f1"), onlyFavs.map { it.id })

        // ALL filter places favorites before newer non-favorites
        val allOrdered = com.localgem.app.cloud.AiProfileOrganizer.filterProfiles(
            profiles = all,
            query = "",
            sourceFilter = com.localgem.app.cloud.AiSourceFilter.ALL
        )
        assertEquals(listOf("f2", "f1", "n1"), allOrdered.map { it.id })

        // Within the same category group (CODE), favorite comes before newer non-favorite
        val grouped = com.localgem.app.cloud.AiProfileOrganizer.groupByPrimaryCategory(all)
        assertEquals(listOf("f1", "n1"), grouped[RouteCategory.CODE]?.map { it.id })
    }

    @Test
    fun newCompletelyFreeApiPresets_andKeylessAuthResolution_areConfigured() {
        val expectedIds = listOf("kilo", "llm7", "zai", "clod", "cohere", "cloudflare")
        expectedIds.forEach { id ->
            val preset = com.localgem.app.cloud.ApiProviderPresets.byId(id)
            assertEquals(id, preset.id)
            assertTrue("Preset $id must have recommended models", preset.recommendedModels.isNotEmpty())
            assertTrue("Preset $id must have https baseUrl", preset.baseUrl.startsWith("https://"))
        }

        // Kilo and LLM7 work completely keyless with zero account
        assertFalse(com.localgem.app.cloud.ApiProviderPresets.byId("kilo").requiresApiKey)
        assertFalse(com.localgem.app.cloud.ApiProviderPresets.byId("llm7").requiresApiKey)

        val keylessKilo = com.localgem.app.data.ApiProviderEntity(
            id = "p_kilo", presetId = "kilo", displayName = "Kilo",
            baseUrl = "https://api.kilo.ai/api/gateway", apiKey = "", enabled = true
        )
        assertTrue(keylessKilo.isReadyToUse())

        // LLM7 resolves blank key to literal "unused" Bearer token
        assertEquals("unused", com.localgem.app.cloud.CloudApiClient.resolveAuthToken("https://api.llm7.io/v1", ""))
        assertEquals("my-key", com.localgem.app.cloud.CloudApiClient.resolveAuthToken("https://api.llm7.io/v1", "my-key"))
        assertNull(com.localgem.app.cloud.CloudApiClient.resolveAuthToken("https://api.kilo.ai/api/gateway", ""))
    }

    @Test
    fun gitHubRepoClient_parsesUrlsSelectsRelevantFilesAndExtractsPrEdits() {
        assertEquals("ParongUs/LocalGem", com.localgem.app.swarm.GitHubRepoClient.parseOwnerRepo("ParongUs/LocalGem"))
        assertEquals("ParongUs/LocalGem", com.localgem.app.swarm.GitHubRepoClient.parseOwnerRepo("https://github.com/ParongUs/LocalGem.git"))
        assertEquals("ParongUs/LocalGem", com.localgem.app.swarm.GitHubRepoClient.parseOwnerRepo("https://github.com/ParongUs/LocalGem/tree/main"))
        assertNull(com.localgem.app.swarm.GitHubRepoClient.parseOwnerRepo("invalid-repo-name"))

        assertTrue(com.localgem.app.swarm.GitHubRepoClient.isTextCodePath("app/src/main/Main.kt"))
        assertFalse(com.localgem.app.swarm.GitHubRepoClient.isTextCodePath("node_modules/pkg/index.js"))
        assertFalse(com.localgem.app.swarm.GitHubRepoClient.isTextCodePath("assets/logo.png"))

        val paths = listOf(
            "README.md",
            "app/build.gradle.kts",
            "app/src/main/AuthManager.kt",
            "app/src/main/Theme.kt",
            "docs/notes.txt"
        )
        val selected = com.localgem.app.swarm.GitHubRepoClient.selectRelevantFiles(paths, "Fix bug in AuthManager token refresh", maxFiles = 3)
        assertEquals("app/src/main/AuthManager.kt", selected.first())

        val markdown = """
            Here are the updated files:
            ```file:app/src/main/AuthManager.kt
            class AuthManager { fun ok() = true }
            ```
            ```file:README.md
            # Updated
            ```
        """.trimIndent()
        val edits = com.localgem.app.swarm.GitHubRepoClient.parseProposedFileEdits(markdown)
        assertEquals(2, edits.size)
        assertEquals("app/src/main/AuthManager.kt", edits[0].path)
        assertTrue(edits[0].content.contains("fun ok() = true"))
        assertEquals("README.md", edits[1].path)

        val ctx = com.localgem.app.swarm.GitHubRepoClient.buildRepoContextBlock(
            ownerRepo = "ParongUs/LocalGem",
            branch = "main",
            allPaths = paths,
            fileContents = mapOf("README.md" to "# Hello"),
            isEnglish = true
        )
        assertTrue(ctx.contains("ParongUs/LocalGem"))
        assertTrue(ctx.contains("```file:"))
    }

    @Test
    fun aiFailoverPlanner_prioritizesDistinctProvidersFavoritesAndOfflineFallback() {
        val primary = AiProfileEntity(
            id = "p1", catalogId = null, baseModelName = "Groq 70B", nickname = "Groq 70B",
            emoji = "⚡", accentColorHex = 0xFF4285F4, localFilePath = "", fileSizeBytes = 0L,
            paramBillions = 70f, quantLabel = "API", systemPrompt = "", categoriesCsv = "CODE",
            sourceType = AiProfileEntity.SOURCE_CLOUD_API, apiProviderId = "groq", remoteModelId = "llama-70b"
        )
        val sameProviderBackup = primary.copy(id = "p2", nickname = "Groq 8B", remoteModelId = "llama-8b")
        val otherProviderFav = primary.copy(
            id = "p3", nickname = "Kilo Fav", apiProviderId = "kilo",
            remoteModelId = "kilo-auto/free", isFavorite = true
        )
        val otherProviderNormal = primary.copy(
            id = "p4", nickname = "Z.ai GLM", apiProviderId = "zai",
            remoteModelId = "glm-4.7-flash", isFavorite = false
        )
        val localOffline = fakeProfile("l1", "Local Qwen", 4.0f, 2_400_000_000L, "CODE")

        val chain = com.localgem.app.cloud.AiFailoverPlanner.buildFallbackChain(
            primary = primary,
            allUsable = listOf(primary, sameProviderBackup, localOffline, otherProviderNormal, otherProviderFav),
            maxAttempts = 4
        )
        assertEquals(listOf("p1", "p3", "p4", "p2"), chain.map { it.id })
    }

    private fun fakeProfile(
        id: String,
        nickname: String,
        paramsB: Float,
        sizeBytes: Long,
        cats: String
    ) = AiProfileEntity(
        id = id,
        catalogId = null,
        baseModelName = "TestModel",
        nickname = nickname,
        emoji = "🤖",
        accentColorHex = 0xFF4285F4,
        localFilePath = "/tmp/$id.gguf",
        fileSizeBytes = sizeBytes,
        paramBillions = paramsB,
        quantLabel = "Q4_K_M",
        systemPrompt = "Test",
        categoriesCsv = cats
    )
}
