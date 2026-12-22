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
