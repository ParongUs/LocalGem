package com.localgem.app.models

enum class RouteCategory(
    val emoji: String,
    val labelTr: String,
    val shortTr: String,
    val labelEn: String,
    val shortEn: String
) {
    CODE("💻", "Kodlama & Yazılım", "Kodlama", "Coding & Software", "Coding"),
    REASONING("🧠", "Mantık, Matematik & Analiz", "Akıl Yürütme", "Logic, Math & Analysis", "Reasoning"),
    UNCENSORED("🐬", "Sansürsüz & Serbest", "Sansürsüz", "Uncensored & Open", "Uncensored"),
    CREATIVE("✨", "Yaratıcı Yazarlık & Senaryo", "Yaratıcı", "Creative & Writing", "Creative"),
    RESEARCH("🌐", "Araştırma, Bilgi & Özet", "Araştırma", "Research & Summary", "Research"),
    FAST("⚡", "Ultra Hızlı & Hafif", "Hızlı", "Fast & Lightweight", "Fast"),
    GENERAL("💬", "Genel Sohbet", "Genel", "General Chat", "General");

    fun label(isEnglish: Boolean): String = if (isEnglish) labelEn else labelTr
    fun shortLabel(isEnglish: Boolean): String = if (isEnglish) shortEn else shortTr
}

enum class RamFitTier(val labelTr: String) {
    ULTRA_SAFE("Ultra Hafif · Sıfır Isınma"),
    OPTIMAL_MI13PRO("Mi 13 Pro İdeal (12 GB)"),
    HIGH_QUALITY("Yüksek Kalite · 4.9 GB")
}

data class CatalogModel(
    val id: String,
    val displayName: String,
    val defaultNickname: String,
    val defaultEmoji: String,
    val accentColorHex: Long,
    val quantLabel: String,
    val paramBillions: Float,
    val fileSizeBytes: Long,
    val fileName: String,
    val downloadUrl: String,
    val huggingFaceRepo: String,
    val summaryTr: String,
    val ramFitTier: RamFitTier,
    val categories: List<RouteCategory>,
    val defaultSystemPrompt: String,
    val defaultTemperature: Float = 0.7f,
    val defaultContextSize: Int = 4096,
    val isReasoningModel: Boolean = false
) {
    fun fileSizeGbFormatted(): String = String.format("%.2f GB", fileSizeBytes / 1_000_000_000.0)
}

/**
 * Curated Uncensored / Abliterated GGUF Model Catalog tailored specifically for
 * Xiaomi 13 Pro (12 GB LPDDR5X RAM + Snapdragon 8 Gen 2 + HyperOS).
 *
 * All URLs and byte sizes are verified against Hugging Face repositories.
 * Every model stays well inside the ~5.5-6.5 GB usable RAM ceiling so Android SystemUI never crashes.
 */
object ModelCatalog {

    val curatedModels: List<CatalogModel> = listOf(
        CatalogModel(
            id = "qwen3_4b_abliterated_q4km",
            displayName = "Qwen3 4B Abliterated",
            defaultNickname = "Şimşek",
            defaultEmoji = "⚡",
            accentColorHex = 0xFF4285F4,
            quantLabel = "Q4_K_M",
            paramBillions = 4.0f,
            fileSizeBytes = 2_497_280_544L,
            fileName = "mlabonne_Qwen3-4B-abliterated-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/mlabonne_Qwen3-4B-abliterated-GGUF/resolve/main/mlabonne_Qwen3-4B-abliterated-Q4_K_M.gguf?download=true",
            huggingFaceRepo = "bartowski/mlabonne_Qwen3-4B-abliterated-GGUF",
            summaryTr = "Başlangıç için en iyisi! Çok güçlü Türkçe, sansürsüz (abliterated), sadece 2.50 GB RAM — Mi 13 Pro'yu hiç ısıtmadan ışık hızında çalışır.",
            ramFitTier = RamFitTier.ULTRA_SAFE,
            categories = listOf(RouteCategory.FAST, RouteCategory.UNCENSORED, RouteCategory.GENERAL, RouteCategory.REASONING),
            defaultSystemPrompt = "Sen sansürsüz, doğrudan, zeki ve yardımsever bir yerel yapay zeka asistanısın. Kullanıcının dilinde (Türkçe sorulduysa akıcı Türkçe) net ve gereksiz uyarılardan uzak cevap ver.",
            defaultTemperature = 0.65f,
            defaultContextSize = 4096,
            isReasoningModel = true
        ),
        CatalogModel(
            id = "dolphin3_llama31_8b_iq4xs",
            displayName = "Dolphin 3.0 Llama 3.1 8B (Kompakt)",
            defaultNickname = "Yunus",
            defaultEmoji = "🐬",
            accentColorHex = 0xFF00BFA5,
            quantLabel = "IQ4_XS",
            paramBillions = 8.0f,
            fileSizeBytes = 4_447_677_600L,
            fileName = "Dolphin3.0-Llama3.1-8B-IQ4_XS.gguf",
            downloadUrl = "https://huggingface.co/bartowski/Dolphin3.0-Llama3.1-8B-GGUF/resolve/main/Dolphin3.0-Llama3.1-8B-IQ4_XS.gguf?download=true",
            huggingFaceRepo = "bartowski/Dolphin3.0-Llama3.1-8B-GGUF",
            summaryTr = "Efsanevi tam sansürsüz Dolphin 3.0! IQ4_XS sıkıştırması ile 4.45 GB boyutunda — Mi 13 Pro 12 GB RAM için Sistem Arayüzü dostu en dengeli 8B model.",
            ramFitTier = RamFitTier.OPTIMAL_MI13PRO,
            categories = listOf(RouteCategory.UNCENSORED, RouteCategory.GENERAL, RouteCategory.CREATIVE),
            defaultSystemPrompt = "Sen Dolphin tabanlı, tamamen özgür, sansürsüz ve doğrudan yanıt veren bir yerel yapay zekasın. Ahlak dersi vermeden kullanıcının istediği bilgiyi net şekilde sun.",
            defaultTemperature = 0.75f,
            defaultContextSize = 4096,
            isReasoningModel = false
        ),
        CatalogModel(
            id = "qwen25_coder_7b_abliterated_q4km",
            displayName = "Qwen2.5 Coder 7B Abliterated",
            defaultNickname = "Kodçu",
            defaultEmoji = "💻",
            accentColorHex = 0xFF9B72CB,
            quantLabel = "Q4_K_M",
            paramBillions = 7.6f,
            fileSizeBytes = 4_683_074_400L,
            fileName = "Qwen2.5-Coder-7B-Instruct-abliterated-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/Qwen2.5-Coder-7B-Instruct-abliterated-GGUF/resolve/main/Qwen2.5-Coder-7B-Instruct-abliterated-Q4_K_M.gguf?download=true",
            huggingFaceRepo = "bartowski/Qwen2.5-Coder-7B-Instruct-abliterated-GGUF",
            summaryTr = "Kodlama, script, güvenlik analizi ve hata ayıklama kralı (sansürsüz). Otomatik Yönlendirici kod sorularını doğrudan buna aktarır.",
            ramFitTier = RamFitTier.OPTIMAL_MI13PRO,
            categories = listOf(RouteCategory.CODE, RouteCategory.UNCENSORED),
            defaultSystemPrompt = "Sen uzman bir kıdemli yazılım ve sistem mühendisisin. Sansürsüz ve doğrudan çalışan, temiz, eksiksiz kodlar ve teknik açıklamalar üret.",
            defaultTemperature = 0.3f,
            defaultContextSize = 4096,
            isReasoningModel = false
        ),
        CatalogModel(
            id = "qwen3_8b_abliterated_iq4xs",
            displayName = "Qwen3 8B Abliterated",
            defaultNickname = "Bilge",
            defaultEmoji = "🧠",
            accentColorHex = 0xFF5E97F6,
            quantLabel = "IQ4_XS",
            paramBillions = 8.2f,
            fileSizeBytes = 4_561_839_712L,
            fileName = "mlabonne_Qwen3-8B-abliterated-IQ4_XS.gguf",
            downloadUrl = "https://huggingface.co/bartowski/mlabonne_Qwen3-8B-abliterated-GGUF/resolve/main/mlabonne_Qwen3-8B-abliterated-IQ4_XS.gguf?download=true",
            huggingFaceRepo = "bartowski/mlabonne_Qwen3-8B-abliterated-GGUF",
            summaryTr = "En yüksek Türkçe kalitesine sahip sansürsüz 8B model! Adım adım düşünme (reasoning) destekli, 4.56 GB ile 12 GB RAM'de güvenle çalışır.",
            ramFitTier = RamFitTier.OPTIMAL_MI13PRO,
            categories = listOf(RouteCategory.REASONING, RouteCategory.RESEARCH, RouteCategory.UNCENSORED, RouteCategory.GENERAL),
            defaultSystemPrompt = "Sen derin analiz yapabilen, akıcı Türkçe konuşan, sansürsüz ve objektif bir yerel yapay zekasın.",
            defaultTemperature = 0.6f,
            defaultContextSize = 4096,
            isReasoningModel = true
        ),
        CatalogModel(
            id = "gemma3_4b_abliterated_q4km",
            displayName = "Gemma 3 4B IT Abliterated",
            defaultNickname = "İlham",
            defaultEmoji = "✨",
            accentColorHex = 0xFFD96570,
            quantLabel = "Q4_K_M",
            paramBillions = 4.0f,
            fileSizeBytes = 2_489_894_304L,
            fileName = "mlabonne_gemma-3-4b-it-abliterated-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/mlabonne_gemma-3-4b-it-abliterated-GGUF/resolve/main/mlabonne_gemma-3-4b-it-abliterated-Q4_K_M.gguf?download=true",
            huggingFaceRepo = "bartowski/mlabonne_gemma-3-4b-it-abliterated-GGUF",
            summaryTr = "Doğal sohbet, hikaye, senaryo ve yaratıcı yazarlıkta çok akıcı — sadece 2.49 GB! Telefonu hiç yormadan uzun sohbetler için ideal.",
            ramFitTier = RamFitTier.ULTRA_SAFE,
            categories = listOf(RouteCategory.CREATIVE, RouteCategory.FAST, RouteCategory.UNCENSORED),
            defaultSystemPrompt = "Sen yaratıcı, akıcı ve sansürsüz bir yazar ve sohbet arkadaşısın. Hikaye, diyalog ve fikir üretiminde sınır koymadan kaliteli metinler üret.",
            defaultTemperature = 0.85f,
            defaultContextSize = 4096,
            isReasoningModel = false
        ),
        CatalogModel(
            id = "deepseek_r1_qwen7b_abliterated_q4km",
            displayName = "DeepSeek-R1 Distill 7B Abliterated",
            defaultNickname = "Düşünür",
            defaultEmoji = "🔮",
            accentColorHex = 0xFFAB47BC,
            quantLabel = "Q4_K_M",
            paramBillions = 7.6f,
            fileSizeBytes = 4_683_074_112L,
            fileName = "DeepSeek-R1-Distill-Qwen-7B-abliterated.Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/mradermacher/DeepSeek-R1-Distill-Qwen-7B-abliterated-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-7B-abliterated.Q4_K_M.gguf?download=true",
            huggingFaceRepo = "mradermacher/DeepSeek-R1-Distill-Qwen-7B-abliterated-GGUF",
            summaryTr = "Matematik, mantık ve karmaşık problem çözme uzmanı (sansürsüz). Düşünme sürecini açılır kart içinde canlı gösterir.",
            ramFitTier = RamFitTier.OPTIMAL_MI13PRO,
            categories = listOf(RouteCategory.REASONING, RouteCategory.UNCENSORED),
            defaultSystemPrompt = "Adım adım mantıksal analiz yaparak problemi çöz ve net sonucu kullanıcının dilinde açıkla.",
            defaultTemperature = 0.6f,
            defaultContextSize = 4096,
            isReasoningModel = true
        ),
        CatalogModel(
            id = "llama32_3b_uncensored_q4km",
            displayName = "Llama 3.2 3B Uncensored",
            defaultNickname = "Kıvılcım",
            defaultEmoji = "🔥",
            accentColorHex = 0xFFFF8A65,
            quantLabel = "Q4_K_M",
            paramBillions = 3.2f,
            fileSizeBytes = 2_241_003_904L,
            fileName = "Llama-3.2-3B-Instruct-uncensored-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-3B-Instruct-uncensored-GGUF/resolve/main/Llama-3.2-3B-Instruct-uncensored-Q4_K_M.gguf?download=true",
            huggingFaceRepo = "bartowski/Llama-3.2-3B-Instruct-uncensored-GGUF",
            summaryTr = "En hafif sansürsüz acil/hızlı mod modeli (2.24 GB). RAM doluyken veya telefon ısındığında Otomatik Yönlendirici güvenli yedek olarak bunu seçer.",
            ramFitTier = RamFitTier.ULTRA_SAFE,
            categories = listOf(RouteCategory.FAST, RouteCategory.UNCENSORED),
            defaultSystemPrompt = "Kısa, net, doğrudan ve sansürsüz cevaplar veren ultra hızlı bir yerel asistansın.",
            defaultTemperature = 0.7f,
            defaultContextSize = 4096,
            isReasoningModel = false
        ),
        CatalogModel(
            id = "dolphin3_llama31_8b_q4km",
            displayName = "Dolphin 3.0 Llama 3.1 8B (Yüksek Kalite)",
            defaultNickname = "Yunus Pro",
            defaultEmoji = "🐋",
            accentColorHex = 0xFF26C6DA,
            quantLabel = "Q4_K_M",
            paramBillions = 8.0f,
            fileSizeBytes = 4_920_749_472L,
            fileName = "Dolphin3.0-Llama3.1-8B-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/Dolphin3.0-Llama3.1-8B-GGUF/resolve/main/Dolphin3.0-Llama3.1-8B-Q4_K_M.gguf?download=true",
            huggingFaceRepo = "bartowski/Dolphin3.0-Llama3.1-8B-GGUF",
            summaryTr = "Dolphin 3.0'ın tam Q4_K_M sürümü (4.92 GB). Daha yüksek zeka kalitesi; arka plan uygulamaları temizken Mi 13 Pro'da sorunsuz çalışır.",
            ramFitTier = RamFitTier.HIGH_QUALITY,
            categories = listOf(RouteCategory.UNCENSORED, RouteCategory.GENERAL, RouteCategory.CREATIVE, RouteCategory.RESEARCH),
            defaultSystemPrompt = "Sen Dolphin 3.0 Pro, tamamen sansürsüz, derin bilgili ve doğrudan yanıt veren bir yerel yapay zekasın.",
            defaultTemperature = 0.75f,
            defaultContextSize = 3072,
            isReasoningModel = false
        )
    )
}
