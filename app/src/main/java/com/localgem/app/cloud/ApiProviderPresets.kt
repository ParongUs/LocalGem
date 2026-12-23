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
            id = "kilo",
            name = "Kilo AI Gateway (Anahtarsız · Ücretsiz)",
            emoji = "🚀",
            baseUrl = "https://api.kilo.ai/api/gateway",
            freeKeyUrl = "https://kilo.ai/gateway",
            badgeTr = "Tamamen Ücretsiz · Anahtar & Kart Yok · 200 İstek/Saat",
            descriptionTr = "Hesap açmadan veya API anahtarı girmeden doğrudan çalışır! kilo-auto/free ve openrouter/free üzerinden 200K–256K bağlamlı ücretsiz kodlama ve sohbet havuzu.",
            badgeEn = "100% Free · No Key & No Card · 200 Req/Hr",
            descriptionEn = "Works immediately with zero signup and no API key! Access 200K–256K context free coding & chat pools via kilo-auto/free and openrouter/free.",
            keyHint = "Opsiyonel (boş bırakılabilir)",
            requiresApiKey = false,
            supportsFreeFilter = true,
            recommendedModels = listOf(
                PresetCloudModel("kilo-auto/free", "Kilo Auto Free", "🚀", listOf(RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.GENERAL), isReasoning = true),
                PresetCloudModel("openrouter/free", "Kilo OR Free", "🌐", listOf(RouteCategory.GENERAL, RouteCategory.CODE, RouteCategory.RESEARCH))
            )
        ),
        ApiProviderPreset(
            id = "llm7",
            name = "LLM7.io (Anahtarsız · Hesap Yok)",
            emoji = "🆓",
            baseUrl = "https://api.llm7.io/v1",
            freeKeyUrl = "https://token.llm7.io/",
            badgeTr = "Tamamen Ücretsiz · Hesap & Anahtar Yok · 30 RPM",
            descriptionTr = "Hiç kayıt veya API anahtarı gerektirmeden anında çalışır (isteğe bağlı ücretsiz token ile 120 RPM). Hızlı sohbet, kodlama ve genel görevler için açık topluluk ağ geçidi.",
            badgeEn = "100% Free · No Account & No Key · 30 RPM",
            descriptionEn = "Works out of the box with zero registration or API key (optional free token boosts to 120 RPM). Open community gateway for chat & coding.",
            keyHint = "Opsiyonel (boş bırakılabilir)",
            requiresApiKey = false,
            recommendedModels = listOf(
                PresetCloudModel("default", "LLM7 Default", "🆓", listOf(RouteCategory.GENERAL, RouteCategory.CODE)),
                PresetCloudModel("fast", "LLM7 Fast", "⚡", listOf(RouteCategory.FAST, RouteCategory.GENERAL)),
                PresetCloudModel("pro", "LLM7 Pro", "🧠", listOf(RouteCategory.REASONING, RouteCategory.CODE), isReasoning = true),
                PresetCloudModel("mistral-small-2503", "LLM7 Mistral Small", "🌪️", listOf(RouteCategory.GENERAL, RouteCategory.CREATIVE))
            )
        ),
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
            badgeTr = "Ücretsiz Katman · Kartsız · Kodlama & Uzun Bağlam",
            descriptionTr = "Google AI Studio ücretsiz API anahtarı ile Gemini 2.5 Flash / Pro modellerini telefondan doğrudan çalıştırın.",
            badgeEn = "Free Tier · No Card · Coding & Long Context",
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
            badgeTr = "Ücretsiz · Kartsız · Saniyede 300+ Token",
            descriptionTr = "LPU hızlandırmasıyla dünyanın en hızlı ücretsiz API'si. Llama 3.3 70B, Qwen3 32B ve Kimi K2 destekli.",
            badgeEn = "Free · No Card · 300+ Tokens/sec LPU Speed",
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
            badgeTr = "Ücretsiz :free Modeller · Gemma 4, DeepSeek & Qwen",
            descriptionTr = "Tek anahtarla onlarca ücretsiz (:free) kodlama, sohbet ve açık ağırlık modeline erişin. Canlı model listesinde ':free' filtresi ve tek tıkla toplu ekleme içerir.",
            badgeEn = "Free :free Models · Gemma 4, DeepSeek & Qwen",
            descriptionEn = "Access dozens of free (:free) coding, reasoning, and open-weight models with a single key, ':free' filter, and 1-tap bulk import.",
            keyHint = "sk-or-v1-...",
            supportsFreeFilter = true,
            recommendedModels = listOf(
                PresetCloudModel("openrouter/free", "OR Auto Free", "🌐", listOf(RouteCategory.GENERAL, RouteCategory.CODE, RouteCategory.FAST)),
                PresetCloudModel("google/gemma-4-31b-it:free", "OR Gemma 4 31B", "✨", listOf(RouteCategory.GENERAL, RouteCategory.CODE, RouteCategory.CREATIVE)),
                PresetCloudModel("qwen/qwen3-coder:free", "OR Qwen Coder", "💻", listOf(RouteCategory.CODE)),
                PresetCloudModel("deepseek/deepseek-r1:free", "OR DeepSeek R1", "🔮", listOf(RouteCategory.REASONING, RouteCategory.CODE), isReasoning = true),
                PresetCloudModel("meta-llama/llama-3.3-70b-instruct:free", "OR Llama 70B", "🦙", listOf(RouteCategory.GENERAL, RouteCategory.CREATIVE))
            )
        ),
        ApiProviderPreset(
            id = "zai",
            name = "Z.ai / Zhipu GLM (Ücretsiz Flash)",
            emoji = "⚡",
            baseUrl = "https://api.z.ai/api/paas/v4",
            freeKeyUrl = "https://z.ai/manage-apikey/apikey-list",
            badgeTr = "Kalıcı $0 Ücretsiz · Kartsız · 128K Bağlam & Kodlama",
            descriptionTr = "GLM-4.7-Flash, GLM-4.5-Flash ve GLM-4.6V-Flash modelleri kalıcı olarak %100 ücretsiz ($0)! 128K bağlam, akıl yürütme ve Swarm kodlama görevleri için birebir.",
            badgeEn = "Permanent $0 Free · No Card · 128K Context & Coding",
            descriptionEn = "GLM-4.7-Flash, GLM-4.5-Flash, and GLM-4.6V-Flash are permanently $0 free! Great 128K context for reasoning, agents, and Swarm coding.",
            keyHint = "Z.ai API Key",
            recommendedModels = listOf(
                PresetCloudModel("glm-4.7-flash", "Z.ai GLM 4.7 Flash", "⚡", listOf(RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.GENERAL), isReasoning = true),
                PresetCloudModel("glm-4.5-flash", "Z.ai GLM 4.5 Flash", "💻", listOf(RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.FAST), isReasoning = true),
                PresetCloudModel("glm-4.6v-flash", "Z.ai GLM 4.6V Flash", "✨", listOf(RouteCategory.GENERAL, RouteCategory.RESEARCH))
            )
        ),
        ApiProviderPreset(
            id = "clod",
            name = "CLōD AI (Ücretsiz · 200K Token/Gün)",
            emoji = "☁️",
            baseUrl = "https://api.clod.io/v1",
            freeKeyUrl = "https://app.clod.io/",
            badgeTr = "Kartsız Ücretsiz · 50 İstek & 200K Token/Gün",
            descriptionTr = "Kredi kartı gerektirmeyen ücretsiz katman: günde 50 istek ve 200.000 token ücretsiz. Gemma 4 31B, Qwen 3.5 ve Trinity Mini modelleri doğrudan hazır.",
            badgeEn = "No-Card Free Tier · 50 Req & 200K Tokens/Day",
            descriptionEn = "Zero credit card required: 50 free requests and 200K tokens daily across Gemma 4 31B, Qwen 3.5, and Trinity Mini.",
            keyHint = "CLōD API Key",
            recommendedModels = listOf(
                PresetCloudModel("clod/gemma-4-31b-it", "CLōD Gemma 4 31B", "☁️", listOf(RouteCategory.GENERAL, RouteCategory.CODE, RouteCategory.RESEARCH)),
                PresetCloudModel("clod/qwen3p5-9b", "CLōD Qwen 3.5 9B", "💻", listOf(RouteCategory.CODE, RouteCategory.FAST)),
                PresetCloudModel("clod/trinity-mini", "CLōD Trinity Mini", "⚡", listOf(RouteCategory.FAST, RouteCategory.GENERAL))
            )
        ),
        ApiProviderPreset(
            id = "cohere",
            name = "Cohere (Ücretsiz Trial · Command A)",
            emoji = "🌿",
            baseUrl = "https://api.cohere.ai/compatibility/v1",
            freeKeyUrl = "https://dashboard.cohere.com/api-keys",
            badgeTr = "Kartsız Ücretsiz Trial · 20 RPM · 1.000 Çağrı/Ay",
            descriptionTr = "Cohere ücretsiz Trial anahtarıyla güçlü Command A ve Command A Reasoning modellerini OpenAI uyumlu uç noktadan kartsız kullanın (araştırma & Türkçe'de çok güçlü).",
            badgeEn = "No-Card Free Trial · 20 RPM · 1,000 Calls/Mo",
            descriptionEn = "Use Cohere's flagship Command A & Command A Reasoning models free via the OpenAI compatibility endpoint with a no-card Trial key.",
            keyHint = "Cohere Trial Key",
            recommendedModels = listOf(
                PresetCloudModel("command-a-03-2025", "Cohere Command A", "🌿", listOf(RouteCategory.RESEARCH, RouteCategory.CODE, RouteCategory.GENERAL)),
                PresetCloudModel("command-a-reasoning-08-2025", "Cohere Reasoning", "🧠", listOf(RouteCategory.REASONING, RouteCategory.CODE, RouteCategory.RESEARCH), isReasoning = true),
                PresetCloudModel("command-r-plus-08-2024", "Cohere Command R+", "📚", listOf(RouteCategory.RESEARCH, RouteCategory.GENERAL))
            )
        ),
        ApiProviderPreset(
            id = "cloudflare",
            name = "Cloudflare Workers AI (10K Neuron/Gün)",
            emoji = "🟠",
            baseUrl = "https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/v1",
            freeKeyUrl = "https://dash.cloudflare.com/?to=/:account/ai/workers-ai",
            badgeTr = "Kalıcı Ücretsiz · Günde 10.000 Neuron · Kartsız",
            descriptionTr = "Her Cloudflare hesabında günde 10.000 ücretsiz Neuron! Base URL içindeki ACCOUNT_ID kısmına kendi Cloudflare Hesap ID'nizi yazıp Workers AI tokenınızı yapıştırın.",
            badgeEn = "Permanent Free · 10,000 Neurons/Day · No Card",
            descriptionEn = "Every Cloudflare account includes 10,000 free Neurons daily! Replace ACCOUNT_ID in Base URL with your Cloudflare Account ID and paste your Workers AI token.",
            keyHint = "Cloudflare Workers AI Token",
            recommendedModels = listOf(
                PresetCloudModel("@cf/meta/llama-3.3-70b-instruct-fp8-fast", "CF Llama 3.3 70B", "🟠", listOf(RouteCategory.GENERAL, RouteCategory.CODE, RouteCategory.CREATIVE)),
                PresetCloudModel("@cf/qwen/qwen2.5-coder-32b-instruct", "CF Qwen Coder 32B", "💻", listOf(RouteCategory.CODE)),
                PresetCloudModel("@cf/deepseek-ai/deepseek-r1-distill-qwen-32b", "CF DeepSeek R1", "🧠", listOf(RouteCategory.REASONING, RouteCategory.CODE), isReasoning = true)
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

/**
 * Builds an ordered automatic failover chain when an AI model fails to respond
 * (rate limit, timeout, provider outage, empty output, or local RAM limit).
 */
object AiFailoverPlanner {
    fun buildFallbackChain(
        primary: AiProfileEntity,
        allUsable: List<AiProfileEntity>,
        maxAttempts: Int = 4
    ): List<AiProfileEntity> {
        val others = allUsable.filter { it.id != primary.id }
        val primaryCats = primary.categories()
        val rankedOthers = others.sortedWith(
            compareByDescending<AiProfileEntity> { candidate ->
                var score = 0
                // Prefer a different cloud provider first so a 429/outage on one API fails over cleanly
                if (candidate.isCloudApi() && candidate.apiProviderId != primary.apiProviderId) score += 45
                // Prioritize user's favorite models
                if (candidate.isFavorite) score += 30
                // Prefer zero-RAM cloud APIs before loading heavy local GGUF models
                if (candidate.isCloudApi()) score += 20
                // Prefer matching specialty categories
                score += candidate.categories().count { it in primaryCats } * 12
                score
            }.thenByDescending { it.createdAt }
        )
        return (listOf(primary) + rankedOthers).take(maxAttempts.coerceAtLeast(1))
    }
}

