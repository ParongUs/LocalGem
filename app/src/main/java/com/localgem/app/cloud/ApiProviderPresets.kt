package com.localgem.app.cloud

import com.localgem.app.models.RouteCategory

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
    val keyHint: String,
    val supportsFreeFilter: Boolean = false,
    val recommendedModels: List<PresetCloudModel>
)

/**
 * Curated Free-Tier & Developer API Providers (all OpenAI-compatible endpoints)
 * so users can paste multiple free API keys, fetch live model lists, and code/chat
 * at lightning speed from their phone with 0 MB local RAM usage.
 */
object ApiProviderPresets {

    val presets: List<ApiProviderPreset> = listOf(
        ApiProviderPreset(
            id = "gemini",
            name = "Google Gemini (AI Studio)",
            emoji = "💎",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            freeKeyUrl = "https://aistudio.google.com/apikey",
            badgeTr = "Ücretsiz Katman · Kodlama & Uzun Bağlam",
            descriptionTr = "Google AI Studio ücretsiz API anahtarı ile Gemini 2.5 Flash / Pro modellerini telefondan doğrudan çalıştırın.",
            keyHint = "AIzaSy...",
            recommendedModels = listOf(
                PresetCloudModel("gemini-2.5-flash", "Gemini Flash", "💎", listOf(RouteCategory.GENERAL, RouteCategory.CODE, RouteCategory.FAST), isReasoning = true),
                PresetCloudModel("gemini-2.5-pro", "Gemini Pro Kod", "🧠", listOf(RouteCategory.CODE, RouteCategory.REASONING), isReasoning = true),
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
            badgeTr = "Ücretsiz :free Modeller · DeepSeek & Qwen",
            descriptionTr = "Tek anahtarla onlarca ücretsiz (:free) kodlama ve sohbet modeline erişin. Canlı model listesinde ':free' filtresi içerir.",
            keyHint = "sk-or-v1-...",
            supportsFreeFilter = true,
            recommendedModels = listOf(
                PresetCloudModel("qwen/qwen3-coder:free", "OR Qwen Coder", "💻", listOf(RouteCategory.CODE)),
                PresetCloudModel("deepseek/deepseek-r1:free", "OR DeepSeek R1", "🔮", listOf(RouteCategory.REASONING, RouteCategory.CODE), isReasoning = true),
                PresetCloudModel("meta-llama/llama-3.3-70b-instruct:free", "OR Llama 70B", "🦙", listOf(RouteCategory.GENERAL, RouteCategory.CREATIVE)),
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
            keyHint = "Mistral API Key",
            recommendedModels = listOf(
                PresetCloudModel("codestral-latest", "Codestral", "💻", listOf(RouteCategory.CODE)),
                PresetCloudModel("mistral-large-latest", "Mistral Large", "🌪️", listOf(RouteCategory.GENERAL, RouteCategory.REASONING)),
                PresetCloudModel("mistral-small-latest", "Mistral Small", "⚡", listOf(RouteCategory.FAST, RouteCategory.GENERAL))
            )
        ),
        ApiProviderPreset(
            id = "github",
            name = "GitHub Models",
            emoji = "🐙",
            baseUrl = "https://models.inference.ai.azure.com",
            freeKeyUrl = "https://github.com/settings/tokens",
            badgeTr = "GitHub Token ile Ücretsiz GPT & R1",
            descriptionTr = "GitHub Personal Access Token (PAT) ile ücretsiz GPT-4o, DeepSeek-R1 ve Codestral modellerini çalıştırın.",
            keyHint = "ghp_... veya github_pat_...",
            recommendedModels = listOf(
                PresetCloudModel("gpt-4o", "GitHub GPT-4o", "🐙", listOf(RouteCategory.CODE, RouteCategory.GENERAL)),
                PresetCloudModel("DeepSeek-R1", "GitHub R1", "🔮", listOf(RouteCategory.REASONING, RouteCategory.CODE), isReasoning = true),
                PresetCloudModel("Codestral-2501", "GitHub Codestral", "💻", listOf(RouteCategory.CODE))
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
            descriptionTr = "Kendi sunucunuz (Ollama, vLLM, LM Studio) veya başka bir OpenAI uyumlu API anahtarını ekleyin.",
            keyHint = "sk-...",
            recommendedModels = emptyList()
        )
    )

    fun byId(id: String): ApiProviderPreset =
        presets.find { it.id == id } ?: presets.last()
}
