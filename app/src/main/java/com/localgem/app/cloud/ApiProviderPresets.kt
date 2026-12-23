package com.localgem.app.cloud

import com.localgem.app.data.AiProfileEntity
import com.localgem.app.data.ApiProviderEntity
import com.localgem.app.models.RouteCategory
import java.util.UUID

data class PresetCloudModel(
    val modelId: String,
    val suggestedNickname: String,
    val emoji: String,
    val categories: List<RouteCategory>,
    val isReasoning: Boolean = false
)

data class ApiProviderPreset(
    val id: String,
    val name: String,
    val emoji: String,
    val baseUrl: String,
    val freeKeyUrl: String,
    val badgeTr: String,
    val descriptionTr: String,
    val badgeEn: String = badgeTr,
    val descriptionEn: String = descriptionTr,
    val keyHint: String,
    val supportsFreeFilter: Boolean = false,
    val requiresApiKey: Boolean = true,
    val isUncensoredFocus: Boolean = false,
    val recommendedModels: List<PresetCloudModel>
) {
    fun badge(isEnglish: Boolean): String = if (isEnglish) badgeEn else badgeTr
    fun description(isEnglish: Boolean): String = if (isEnglish) descriptionEn else descriptionTr
}

/**
 * Curated Free-Tier, Uncensored Open-Weights & Developer API Providers
 * (all OpenAI-compatible endpoints) so users can add multiple free APIs,
 * fetch live model lists, or bulk-import all models from a provider in 1 tap
 * with 0 MB local RAM usage.
 */
object ApiProviderPresets {

    val presets: List<ApiProviderPreset> = listOf(
        ApiProviderPreset(
            id = "pollinations",
            name = "Pollinations AI (Ücretsiz · Anahtarsız)",
            emoji = "🌸",
            baseUrl = "https://gen.pollinations.ai/v1",
            freeKeyUrl = "https://enter.pollinations.ai/",
            badgeTr = "Ücretsiz · Anahtar Opsiyonel · Sansürsüz & Açık Modeller",
            descriptionTr = "API anahtarı olmadan bile doğrudan çalışır (isteğe bağlı ücretsiz Pollen anahtarıyla daha yüksek limit). Mistral, DeepSeek, Qwen Coder ve sansürsüz topluluk modelleri.",
            badgeEn = "Free · Key Optional · Open & Uncensored Models",
            descriptionEn = "Works right away even without an API key (optional free Pollen key for higher limits). Supports Mistral, DeepSeek, Qwen Coder, and uncensored community models.",
            keyHint = "Opsiyonel (boş bırakılabilir) veya pk_/sk_...",
            requiresApiKey = false,
            isUncensoredFocus = true,
            recommendedModels = listOf(
                PresetCloudModel("mistral", "Pollinations Mistral", "🌸", listOf(RouteCategory.GENERAL, RouteCategory.CREATIVE, RouteCategory.UNCENSORED)),
                PresetCloudModel("evil", "Pollinations Uncensored", "🐬", listOf(RouteCategory.UNCENSORED, RouteCategory.GENERAL, RouteCategory.CREATIVE)),
                PresetCloudModel("qwen-coder", "Pollinations Coder", "💻", listOf(RouteCategory.CODE)),
                PresetCloudModel("deepseek", "Pollinations DeepSeek", "🧠", listOf(RouteCategory.REASONING, RouteCategory.RESEARCH, RouteCategory.CODE), isReasoning = true),
                PresetCloudModel("openai", "Pollinations Fast", "⚡", listOf(RouteCategory.FAST, RouteCategory.GENERAL))
            )
        ),
        ApiProviderPreset(
            id = "arliai",
            name = "Arli AI (Sansürsüz · Zero-Log)",
            emoji = "🐬",
            baseUrl = "https://api.arliai.com/v1",
            freeKeyUrl = "https://www.arliai.com/",
            badgeTr = "Sansürsüz · Ücretsiz Plan · Zero-Log Gizlilik",
            descriptionTr = "Kısıtlamasız (Derestricted) açık ağırlık modelleri ve Zero-Log gizlilik politikası. Ücretsiz hesap anahtarıyla canlı /models listesinden tüm sansürsüz modelleri tek tıkla ekleyin.",
            badgeEn = "Uncensored · Free Tier · Zero-Log Privacy",
            descriptionEn = "Derestricted open-weight models with a strict zero-log policy. Paste your free account key and bulk-add all live uncensored models in one tap.",
            keyHint = "Arli AI API Key",
            isUncensoredFocus = true,
            recommendedModels = listOf(
                PresetCloudModel("Mistral-Nemo-12B-Instruct-2407", "Arli Nemo 12B", "🐬", listOf(RouteCategory.UNCENSORED, RouteCategory.GENERAL, RouteCategory.CREATIVE)),
                PresetCloudModel("GLM-4.6-Derestricted", "Arli GLM Derestricted", "🔓", listOf(RouteCategory.UNCENSORED, RouteCategory.CODE, RouteCategory.REASONING)),
                PresetCloudModel("DeepSeek-V4.1-Flash-1017", "Arli DeepSeek", "🧠", listOf(RouteCategory.UNCENSORED, RouteCategory.CODE, RouteCategory.REASONING), isReasoning = true)
            )
        ),
        ApiProviderPreset(
            id = "venice",
            name = "Venice AI (Sansürsüz · Private)",
            emoji = "🎭",
            baseUrl = "https://api.venice.ai/api/v1",
            freeKeyUrl = "https://venice.ai/settings/api",
            badgeTr = "Sansürsüz Dolphin 24B · Zero Data Retention",
            descriptionTr = "Venice Uncensored 1.2 (Apache-2.0 Dolphin Mistral 24B), Qwen ve DeepSeek modellerini sıfır veri kaydıyla OpenAI uyumlu API üzerinden çalıştırın.",
            badgeEn = "Uncensored Dolphin 24B · Zero Data Retention",
            descriptionEn = "Run Venice Uncensored 1.2 (Apache-2.0 Dolphin Mistral 24B), Qwen, and DeepSeek privately with zero data retention via OpenAI-compatible API.",
            keyHint = "Venice API Key",
            isUncensoredFocus = true,
            recommendedModels = listOf(
                PresetCloudModel("venice-uncensored-1-2", "Venice Uncensored 1.2", "🎭", listOf(RouteCategory.UNCENSORED, RouteCategory.GENERAL, RouteCategory.CREATIVE)),
                PresetCloudModel("venice-uncensored", "Venice Uncensored", "🐬", listOf(RouteCategory.UNCENSORED, RouteCategory.GENERAL, RouteCategory.CREATIVE)),
                PresetCloudModel("qwen3-235b", "Venice Qwen3 235B", "🧠", listOf(RouteCategory.UNCENSORED, RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.RESEARCH), isReasoning = true)
            )
        ),
        ApiProviderPreset(
            id = "openuncensored",
            name = "OpenUncensored API",
            emoji = "🔓",
            baseUrl = "https://api.openuncensored.com/v1",
            freeKeyUrl = "https://openuncensored.com/credits",
            badgeTr = "58+ Sansürsüz Açık Ağırlık Model · Kayıt Yok",
            descriptionTr = "Tek anahtarla 58+ sansürsüz/abliterated açık ağırlık modeline erişim. Canlı model listesini çekip tüm modelleri tek seferde ekleyebilirsiniz.",
            badgeEn = "58+ Uncensored Open-Weight Models · No Account",
            descriptionEn = "Access 58+ uncensored/abliterated open-weight models behind one OpenAI-compatible endpoint. Fetch live models and bulk-add them in one tap.",
            keyHint = "ou-...",
            isUncensoredFocus = true,
            recommendedModels = listOf(
                PresetCloudModel("deepseek-v4.1-flash-1017-uncensored", "OU DeepSeek Uncensored", "🔓", listOf(RouteCategory.UNCENSORED, RouteCategory.CODE, RouteCategory.REASONING)),
                PresetCloudModel("muse-glimmer-1.5-30b-uncensored", "OU Muse 30B", "✨", listOf(RouteCategory.UNCENSORED, RouteCategory.CREATIVE, RouteCategory.GENERAL))
            )
        ),
        ApiProviderPreset(
            id = "gemini",
            name = "Google Gemini (AI Studio)",
            emoji = "💎",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            freeKeyUrl = "https://aistudio.google.com/apikey",
            badgeTr = "Ücretsiz Katman · Kodlama & Uzun Bağlam",
            descriptionTr = "Google AI Studio ücretsiz API anahtarı ile Gemini 2.5 Flash / Pro modellerini telefondan doğrudan çalıştırın.",
            badgeEn = "Free Tier · Coding & Long Context",
            descriptionEn = "Run Gemini 2.5 Flash & Pro directly from your phone with a free Google AI Studio API key.",
            keyHint = "AIzaSy...",
            recommendedModels = listOf(
                PresetCloudModel("gemini-2.5-flash", "Gemini Flash", "💎", listOf(RouteCategory.GENERAL, RouteCategory.CODE, RouteCategory.RESEARCH, RouteCategory.FAST), isReasoning = true),
                PresetCloudModel("gemini-2.5-pro", "Gemini Pro Kod", "🧠", listOf(RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.RESEARCH), isReasoning = true),
                PresetCloudModel("gemini-2.5-flash-lite", "Gemini Lite", "⚡", listOf(RouteCategory.FAST, RouteCategory.GENERAL))
            )
        ),
        ApiProviderPreset(
            id = "groq",
            name = "Groq Cloud",
            emoji = "⚡",
            baseUrl = "https://api.groq.com/openai/v1",
            freeKeyUrl = "https://console.groq.com/keys",
            badgeTr = "Ücretsiz · Saniyede 300+ Token",
            descriptionTr = "LPU hızlandırmasıyla dünyanın en hızlı ücretsiz API'si. Llama 3.3 70B, Qwen3 32B ve Kimi K2 destekli.",
            badgeEn = "Free · 300+ Tokens/sec LPU Speed",
            descriptionEn = "Blazing-fast free LPU inference supporting Llama 3.3 70B, Qwen3 32B, and fast 8B models.",
            keyHint = "gsk_...",
            recommendedModels = listOf(
                PresetCloudModel("llama-3.3-70b-versatile", "Groq 70B", "⚡", listOf(RouteCategory.GENERAL, RouteCategory.CODE, RouteCategory.CREATIVE)),
                PresetCloudModel("qwen/qwen3-32b", "Groq Qwen3", "🧠", listOf(RouteCategory.CODE, RouteCategory.REASONING), isReasoning = true),
                PresetCloudModel("llama-3.1-8b-instant", "Groq Hızlı", "🚀", listOf(RouteCategory.FAST))
            )
        ),
        ApiProviderPreset(
            id = "openrouter",
            name = "OpenRouter (:free Modeller)",
            emoji = "🌐",
            baseUrl = "https://openrouter.ai/api/v1",
            freeKeyUrl = "https://openrouter.ai/keys",
            badgeTr = "Ücretsiz :free Modeller · DeepSeek, Qwen & Dolphin",
            descriptionTr = "Tek anahtarla onlarca ücretsiz (:free) kodlama, sohbet ve açık ağırlık modeline erişin. Canlı model listesinde ':free' filtresi ve tek tıkla toplu ekleme içerir.",
            badgeEn = "Free :free Models · DeepSeek, Qwen & Dolphin",
            descriptionEn = "Access dozens of free (:free) coding, reasoning, and open-weight models with a single key, ':free' filter, and 1-tap bulk import.",
            keyHint = "sk-or-v1-...",
            supportsFreeFilter = true,
            recommendedModels = listOf(
                PresetCloudModel("qwen/qwen3-coder:free", "OR Qwen Coder", "💻", listOf(RouteCategory.CODE)),
                PresetCloudModel("deepseek/deepseek-r1:free", "OR DeepSeek R1", "🔮", listOf(RouteCategory.REASONING, RouteCategory.CODE), isReasoning = true),
                PresetCloudModel("meta-llama/llama-3.3-70b-instruct:free", "OR Llama 70B", "🦙", listOf(RouteCategory.GENERAL, RouteCategory.CREATIVE)),
                PresetCloudModel("mistralai/mistral-small-3.2-24b-instruct:free", "OR Mistral 24B", "🌪️", listOf(RouteCategory.GENERAL, RouteCategory.CREATIVE)),
                PresetCloudModel("google/gemma-3-27b-it:free", "OR Gemma 27B", "✨", listOf(RouteCategory.CREATIVE, RouteCategory.GENERAL))
            )
        ),
        ApiProviderPreset(
            id = "cerebras",
            name = "Cerebras Inference",
            emoji = "🔥",
            baseUrl = "https://api.cerebras.ai/v1",
            freeKeyUrl = "https://cloud.cerebras.ai/",
            badgeTr = "Ücretsiz · Ultra Hızlı Kodlama",
            descriptionTr = "Günlük yüksek ücretsiz token kotası ile Qwen3 32B ve Llama 3.3 70B modellerinde anında yanıt.",
            badgeEn = "Free · Ultra-Fast Coding Inference",
            descriptionEn = "Generous daily free token quota for instant Qwen3 32B and Llama 3.3 70B responses.",
            keyHint = "csk-...",
            recommendedModels = listOf(
                PresetCloudModel("qwen-3-32b", "Cerebras Qwen3", "🔥", listOf(RouteCategory.CODE, RouteCategory.REASONING), isReasoning = true),
                PresetCloudModel("llama-3.3-70b", "Cerebras 70B", "⚡", listOf(RouteCategory.GENERAL, RouteCategory.CODE)),
                PresetCloudModel("llama3.1-8b", "Cerebras 8B", "💨", listOf(RouteCategory.FAST))
            )
        ),
        ApiProviderPreset(
            id = "mistral",
            name = "Mistral AI (Codestral)",
            emoji = "🌪️",
            baseUrl = "https://api.mistral.ai/v1",
            freeKeyUrl = "https://console.mistral.ai/api-keys",
            badgeTr = "Ücretsiz Experiment · Codestral",
            descriptionTr = "Kodlama için özel Codestral ve Mistral Large/Small modellerini ücretsiz deneme katmanıyla kullanın.",
            badgeEn = "Free Experiment Tier · Codestral",
            descriptionEn = "Use specialized Codestral coding models and Mistral Large/Small on the free experiment tier.",
            keyHint = "Mistral API Key",
            recommendedModels = listOf(
                PresetCloudModel("codestral-latest", "Codestral", "💻", listOf(RouteCategory.CODE)),
                PresetCloudModel("mistral-large-latest", "Mistral Large", "🌪️", listOf(RouteCategory.GENERAL, RouteCategory.REASONING)),
                PresetCloudModel("mistral-small-latest", "Mistral Small", "⚡", listOf(RouteCategory.FAST, RouteCategory.GENERAL))
            )
        ),
        ApiProviderPreset(
            id = "huggingface",
            name = "Hugging Face Router (Ücretsiz)",
            emoji = "🤗",
            baseUrl = "https://router.huggingface.co/v1",
            freeKeyUrl = "https://huggingface.co/settings/tokens",
            badgeTr = "Ücretsiz Token · Yüzlerce Açık Model (DeepSeek, Qwen, Llama)",
            descriptionTr = "Ücretsiz Hugging Face token (Inference Providers izniyle) kullanarak DeepSeek, Qwen3 ve Llama modellerini tek OpenAI uyumlu uç noktadan çalıştırın. (Kapatılan GitHub Models için en güçlü ücretsiz alternatif.)",
            badgeEn = "Free Token · Hundreds of Open Models (DeepSeek, Qwen, Llama)",
            descriptionEn = "Run DeepSeek, Qwen3, and Llama models via a single OpenAI-compatible router using a free Hugging Face token (with Inference Providers permission). Ideal replacement for retired GitHub Models.",
            keyHint = "hf_...",
            recommendedModels = listOf(
                PresetCloudModel("deepseek-ai/DeepSeek-R1:fastest", "HF DeepSeek R1", "🔮", listOf(RouteCategory.REASONING, RouteCategory.CODE, RouteCategory.RESEARCH), isReasoning = true),
                PresetCloudModel("Qwen/Qwen2.5-Coder-32B-Instruct:fastest", "HF Qwen Coder", "💻", listOf(RouteCategory.CODE)),
                PresetCloudModel("meta-llama/Llama-3.3-70B-Instruct:fastest", "HF Llama 70B", "🦙", listOf(RouteCategory.GENERAL, RouteCategory.CREATIVE))
            )
        ),
        ApiProviderPreset(
            id = "sambanova",
            name = "SambaNova Cloud (Ücretsiz)",
            emoji = "⚡",
            baseUrl = "https://api.sambanova.ai/v1",
            freeKeyUrl = "https://cloud.sambanova.ai/",
            badgeTr = "Kartsız Ücretsiz Katman · Ultra Hızlı Büyük Modeller",
            descriptionTr = "Kredi kartı gerekmeden ücretsiz hesap anahtarıyla Gemma 4, GPT-OSS 120B ve GLM akıl yürütme modellerini saniyeler içinde çalıştırın.",
            badgeEn = "No-Card Free Tier · Ultra-Fast Large Models",
            descriptionEn = "Run Gemma 4, GPT-OSS 120B, and GLM reasoning models at blazing speed on the free evaluation tier with no credit card required.",
            keyHint = "SambaNova API Key",
            recommendedModels = listOf(
                PresetCloudModel("gpt-oss-120b", "Samba GPT-OSS 120B", "🧠", listOf(RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.RESEARCH), isReasoning = true),
                PresetCloudModel("gemma-4-31B-it", "Samba Gemma 4 31B", "✨", listOf(RouteCategory.GENERAL, RouteCategory.CREATIVE, RouteCategory.CODE)),
                PresetCloudModel("GLM-5.3", "Samba GLM 5.3", "⚡", listOf(RouteCategory.REASONING, RouteCategory.CODE), isReasoning = true)
            )
        ),
        ApiProviderPreset(
            id = "nvidia",
            name = "NVIDIA NIM (Build)",
            emoji = "🟢",
            baseUrl = "https://integrate.api.nvidia.com/v1",
            freeKeyUrl = "https://build.nvidia.com/",
            badgeTr = "Ücretsiz Krediler · DeepSeek & Qwen",
            descriptionTr = "NVIDIA Build ücretsiz API anahtarı ile devasa kodlama ve akıl yürütme modelleri.",
            badgeEn = "Free Credits · DeepSeek & Qwen",
            descriptionEn = "Run massive coding and reasoning models using free NVIDIA Build API credits.",
            keyHint = "nvapi-...",
            recommendedModels = listOf(
                PresetCloudModel("deepseek-ai/deepseek-r1", "NIM DeepSeek R1", "🟢", listOf(RouteCategory.REASONING, RouteCategory.CODE), isReasoning = true),
                PresetCloudModel("qwen/qwen2.5-coder-32b-instruct", "NIM Coder 32B", "💻", listOf(RouteCategory.CODE))
            )
        ),
        ApiProviderPreset(
            id = "custom",
            name = "Özel OpenAI-Uyumlu API",
            emoji = "🔌",
            baseUrl = "https://api.openai.com/v1",
            freeKeyUrl = "",
            badgeTr = "Herhangi Bir OpenAI / Ollama / LM Studio",
            descriptionTr = "Kendi sunucunuz (Ollama, vLLM, LM Studio — anahtarsız destekli) veya herhangi bir OpenAI uyumlu API ekleyin.",
            badgeEn = "Any OpenAI / Ollama / LM Studio Server",
            descriptionEn = "Connect your own Ollama, vLLM, LM Studio server (key optional) or any OpenAI-compatible API.",
            keyHint = "sk-... (yerel sunucuda opsiyonel)",
            requiresApiKey = false,
            recommendedModels = emptyList()
        )
    )

    fun byId(id: String): ApiProviderPreset =
        presets.find { it.id == id } ?: presets.last()

    /**
     * Filters out non-chat models (embeddings, TTS, Whisper, image/video generators, moderation)
     * when bulk-adding all models from an API provider so chat profiles stay clean and usable.
     */
    fun isChatModelCandidate(modelId: String): Boolean {
        val lower = modelId.trim().lowercase()
        if (lower.isEmpty()) return false
        val excludedTokens = listOf(
            "embedding", "embed-", "text-embed",
            "whisper", "tts", "speech", "audio-transcri", "transcribe",
            "dall-e", "imagen", "veo", "flux", "sdxl", "stable-diffusion", "midjourney", "sora", "seedance", "wan-",
            "moderation", "omni-moderation", "rerank", "bge-", "e5-", "guard-4", "llama-guard", "shieldgemma"
        )
        return excludedTokens.none { it in lower }
    }

    /**
     * Builds a smartly nicknamed, auto-categorized AiProfileEntity for a remote model ID.
     * Used during 1-tap bulk model import ("Add All Models from API").
     */
    fun buildAutoProfileForModel(
        provider: ApiProviderEntity,
        remoteModelId: String,
        isEnglish: Boolean = false
    ): AiProfileEntity {
        val cleanId = remoteModelId.trim()
        val preset = byId(provider.presetId)
        val presetMatch = preset.recommendedModels.find { it.modelId.equals(cleanId, ignoreCase = true) }
        val lower = cleanId.lowercase()

        val isCoder = presetMatch?.categories?.contains(RouteCategory.CODE) == true ||
            listOf("coder", "codestral", "code", "devstral", "starcoder").any { it in lower }
        val isReasoning = presetMatch?.isReasoning == true ||
            listOf("-r1", "/r1", "thinking", "reason", "qwq", "o1", "o3", "qwen3", "pro").any { it in lower }
        val isUncensored = preset.isUncensoredFocus ||
            listOf("uncensored", "dolphin", "abliterated", "derestricted", "evil", "venice", "heretic").any { it in lower }
        val isFast = presetMatch?.categories?.contains(RouteCategory.FAST) == true ||
            listOf("flash", "lite", "instant", "mini", "nano", "8b", "3b", "4b", "small", "haiku").any { it in lower }
        val isResearch = presetMatch?.categories?.contains(RouteCategory.RESEARCH) == true ||
            listOf("gemini", "pro", "large", "70b", "235b", "671b", "sonar", "perplexity", "search", "deepseek").any { it in lower }

        val categories = presetMatch?.categories?.toSet() ?: buildSet {
            if (isUncensored) add(RouteCategory.UNCENSORED)
            if (isCoder) add(RouteCategory.CODE)
            if (isReasoning) add(RouteCategory.REASONING)
            if (isResearch) add(RouteCategory.RESEARCH)
            if (isUncensored) add(RouteCategory.CREATIVE)
            if (isFast) add(RouteCategory.FAST)
            if (isEmpty() || isUncensored) add(RouteCategory.GENERAL)
        }

        val nickname = presetMatch?.suggestedNickname ?: formatShortNickname(cleanId)
        val emoji = presetMatch?.emoji ?: when {
            isUncensored -> "🐬"
            isCoder -> "💻"
            isReasoning -> "🧠"
            isResearch -> "🌐"
            isFast -> "⚡"
            else -> preset.emoji
        }

        val systemPrompt = when {
            isCoder -> if (isEnglish) {
                "You are a principal software engineer. Provide clean, complete, production-ready code with concise explanations."
            } else {
                "Sen kıdemli bir yazılım mühendisisin. Temiz, eksiksiz ve doğrudan çalışan kodlar üret; kısa ve net açıkla."
            }
            isUncensored -> if (isEnglish) {
                "You are a direct, objective, and helpful AI assistant. Answer clearly in the user's language without unnecessary filler."
            } else {
                "Doğrudan, nesnel ve yardımsever bir yapay zeka asistanısın. Kullanıcının dilinde gereksiz uzatma olmadan net yanıt ver."
            }
            else -> if (isEnglish) {
                "You are a smart, fast, and helpful AI assistant. Respond clearly in the user's language."
            } else {
                "Sen hızlı, zeki ve yardımsever bir yapay zeka asistanısın. Kullanıcının dilinde net ve yardımcı cevaplar ver."
            }
        }

        return AiProfileEntity(
            id = UUID.randomUUID().toString(),
            catalogId = null,
            baseModelName = "${provider.displayName} · $cleanId",
            nickname = nickname,
            emoji = emoji,
            accentColorHex = if (isUncensored) 0xFF9B72CB else 0xFF4285F4,
            localFilePath = "",
            fileSizeBytes = 0L,
            paramBillions = if (isCoder || isReasoning) 70.0f else if (isFast) 8.0f else 32.0f,
            quantLabel = "API",
            systemPrompt = systemPrompt,
            categoriesCsv = categories.joinToString(",") { it.name },
            temperature = if (isCoder) 0.3f else 0.7f,
            contextSize = 32768,
            maxTokens = 4096,
            isReasoningModel = isReasoning,
            sourceType = AiProfileEntity.SOURCE_CLOUD_API,
            apiProviderId = provider.id,
            remoteModelId = cleanId
        )
    }

    fun formatShortNickname(remoteModelId: String): String {
        val tail = remoteModelId
            .substringAfterLast('/')
            .removeSuffix(":free")
            .removeSuffix("-instruct")
            .removeSuffix("-Instruct")
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        if (tail.isBlank()) return remoteModelId.take(24)
        return tail.split(Regex("\\s+"))
            .joinToString(" ") { w ->
                if (w.length <= 3 && w.any { it.isDigit() }) w.uppercase()
                else w.replaceFirstChar { it.uppercaseChar() }
            }
            .take(24)
    }
}

enum class AiSourceFilter(val labelTr: String, val labelEn: String) {
    ALL("Tümü", "All"),
    FAVORITES("⭐ Favoriler", "⭐ Favorites"),
    CLOUD_API("☁️ API", "☁️ API"),
    LOCAL_GGUF("📱 Yerel", "📱 Local"),
    UNCENSORED("🐬 Sansürsüz", "🐬 Uncensored");

    fun label(isEnglish: Boolean): String = if (isEnglish) labelEn else labelTr
}

/**
 * Advanced search, filtering, and category grouping engine for installed AI profiles
 * (both Cloud API and Local GGUF). Shared across ModelHubScreen & ChatScreen model picker.
 */
object AiProfileOrganizer {

    private val categoryPriorityOrder = listOf(
        RouteCategory.UNCENSORED,
        RouteCategory.CODE,
        RouteCategory.REASONING,
        RouteCategory.CREATIVE,
        RouteCategory.RESEARCH,
        RouteCategory.FAST,
        RouteCategory.GENERAL
    )

    fun isUncensoredProfile(profile: AiProfileEntity): Boolean {
        if (RouteCategory.UNCENSORED in profile.categories()) return true
        val haystack = "${profile.nickname} ${profile.baseModelName} ${profile.remoteModelId.orEmpty()}".lowercase()
        return listOf("uncensored", "abliterated", "dolphin", "derestricted", "venice", "evil", "heretic", "sansürsüz").any { it in haystack }
    }

    fun primaryCategory(profile: AiProfileEntity): RouteCategory {
        val cats = profile.categories()
        if (cats.size == 1) return cats.first()
        // Prioritize concrete specialties first so Coding/Reasoning/Uncensored stand out cleanly
        val specialtyOrder = listOf(
            RouteCategory.CODE,
            RouteCategory.REASONING,
            RouteCategory.UNCENSORED,
            RouteCategory.CREATIVE,
            RouteCategory.RESEARCH,
            RouteCategory.FAST,
            RouteCategory.GENERAL
        )
        return specialtyOrder.firstOrNull { it in cats } ?: RouteCategory.GENERAL
    }

    fun filterProfiles(
        profiles: List<AiProfileEntity>,
        query: String,
        sourceFilter: AiSourceFilter = AiSourceFilter.ALL,
        categoryFilter: RouteCategory? = null
    ): List<AiProfileEntity> {
        val q = query.trim().lowercase()
        return profiles.filter { p ->
            val matchesSource = when (sourceFilter) {
                AiSourceFilter.ALL -> true
                AiSourceFilter.FAVORITES -> p.isFavorite
                AiSourceFilter.CLOUD_API -> p.isCloudApi()
                AiSourceFilter.LOCAL_GGUF -> !p.isCloudApi()
                AiSourceFilter.UNCENSORED -> isUncensoredProfile(p)
            }
            if (!matchesSource) return@filter false

            val cats = p.categories()
            val matchesCat = categoryFilter == null ||
                categoryFilter in cats ||
                (categoryFilter == RouteCategory.UNCENSORED && isUncensoredProfile(p))
            if (!matchesCat) return@filter false

            if (q.isEmpty()) return@filter true
            p.nickname.lowercase().contains(q) ||
                p.baseModelName.lowercase().contains(q) ||
                p.remoteModelId.orEmpty().lowercase().contains(q) ||
                p.quantLabel.lowercase().contains(q) ||
                cats.any { it.labelTr.lowercase().contains(q) || it.labelEn.lowercase().contains(q) }
        }.sortedWith(
            compareByDescending<AiProfileEntity> { it.isFavorite }
                .thenByDescending { it.createdAt }
        )
    }

    fun groupByPrimaryCategory(profiles: List<AiProfileEntity>): LinkedHashMap<RouteCategory, List<AiProfileEntity>> {
        val buckets = mutableMapOf<RouteCategory, MutableList<AiProfileEntity>>()
        profiles.forEach { profile ->
            val primary = primaryCategory(profile)
            buckets.getOrPut(primary) { mutableListOf() }.add(profile)
        }
        val ordered = LinkedHashMap<RouteCategory, List<AiProfileEntity>>()
        categoryPriorityOrder.forEach { cat ->
            val list = buckets[cat]
            if (!list.isNullOrEmpty()) {
                ordered[cat] = list.sortedWith(
                    compareByDescending<AiProfileEntity> { it.isFavorite }
                        .thenByDescending { it.createdAt }
                )
            }
        }
        return ordered
    }
}

