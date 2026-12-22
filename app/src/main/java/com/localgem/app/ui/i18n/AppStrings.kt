package com.localgem.app.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class AppLanguage {
    SYSTEM, TR, EN;

    fun resolveIsEnglish(): Boolean = when (this) {
        EN -> true
        TR -> false
        SYSTEM -> !Locale.getDefault().language.equals("tr", ignoreCase = true)
    }
}

data class PromptPreset(
    val label: String,
    val prompt: String
)

data class LocalGemStrings(
    val isEnglish: Boolean,
    // Common
    val ok: String,
    val cancel: String,
    val save: String,
    val close: String,
    val delete: String,
    val edit: String,
    val add: String,
    val back: String,
    val pause: String,
    val resume: String,
    val stop: String,
    val send: String,
    val download: String,
    val installedReady: String,

    // ChatScreen
    val autoAi: String,
    val greetingHello: String,
    val emptySubtitleNoModels: String,
    val emptySubtitleAuto: String,
    val emptySubtitlePinnedFormat: String,
    val ctaAddFreeApiTitle: String,
    val ctaAddFreeApiSub: String,
    val ctaDownloadLocalTitle: String,
    val ctaDownloadLocalSub: String,
    val composerPlaceholder: String,
    val autoLabel: String,
    val generatingReply: String,
    val preparingModel: String,
    val thinkingNow: String,
    val showThinking: String,
    val tokPerSecFormat: String,
    val webAutoShort: String,
    val webAlwaysShort: String,
    val webOffShort: String,
    val webAutoLabel: String,
    val webAlwaysLabel: String,
    val webOffLabel: String,
    val suggestions: List<Pair<String, String>>,

    // Model Switcher Sheet
    val aiSelectionTitle: String,
    val autoRouterOptionTitle: String,
    val autoRouterOptionSub: String,
    val sheetAddApiBtn: String,
    val sheetModelsNickBtn: String,

    // Drawer
    val newChat: String,
    val dreamStudioNav: String,
    val freeApiKeysNav: String,
    val modelsAndNicknamesFormat: String,
    val safetyPanelNav: String,
    val safetyPanelDefaultSub: String,
    val languageLabel: String,
    val recentChats: String,

    // ModelHubScreen
    val hubTitle: String,
    val hubSubtitle: String,
    val tabMyAisFormat: String,
    val tabApisFormat: String,
    val tabLocalGguf: String,
    val noAisYetTitle: String,
    val noAisYetSub: String,
    val savedApiKeysFormat: String,
    val addFreeApiHeader: String,
    val addFreeApiSub: String,
    val pickModelsBtn: String,
    val getFreeKeyBtn: String,
    val enterApiKeyBtn: String,
    val customUrlBtn: String,
    val importGgufBtn: String,
    val activeInRam: String,
    val missingFile: String,
    val editNicknameBtn: String,
    val cloneNicknameBtn: String,
    val unloadBtn: String,
    val apiDialogAddTitle: String,
    val apiDialogEditTitle: String,
    val apiLabelField: String,
    val showKeyLabel: String,
    val saveAndFetchBtn: String,
    val searchModelsHint: String,
    val onlyFreeFilter: String,
    val customModelIdHint: String,
    val nicknameDialogTitle: String,
    val nicknameFieldLabel: String,
    val emojiSelectLabel: String,
    val routingCategoriesLabel: String,
    val systemPromptLabel: String,
    val promptPresetsLabel: String,
    val temperatureLabelFormat: String,
    val cloneDialogTitle: String,
    val cloneDialogSubFormat: String,
    val createBtn: String,
    val cloudNicknameTitle: String,
    val addToAisBtn: String,

    // DreamStudioScreen
    val dreamSubtitle: String,
    val dreamTabCreate: String,
    val dreamTabGalleryFormat: String,
    val dreamTabSdModels: String,
    val dreamEmptyCanvas: String,
    val saveToGalleryBtn: String,
    val fullScreenBtn: String,
    val drawingEngineLabel: String,
    val backendLocalSd: String,
    val backendCloudFlux: String,
    val backendCloudTurbo: String,
    val noLocalSdTitle: String,
    val noLocalSdSub: String,
    val localSdModelLabel: String,
    val promptFieldLabel: String,
    val negativePromptLabel: String,
    val resolutionLabel: String,
    val stepsLabelFormat: String,
    val cfgLabelFormat: String,
    val seedFieldLabel: String,
    val stopGenBtn: String,
    val generateImageBtn: String,
    val noGalleryImages: String,
    val importSdModelBtn: String,
    val bgDownloadFormat: String,
    val offlineReady: String,

    // SafetyScreen
    val safetyTitle: String,
    val safetySubtitle: String,
    val languageCardTitle: String,
    val langSystem: String,
    val langTurkish: String,
    val langEnglish: String,
    val ramCardTitle: String,
    val ramSummaryFormat: String,
    val ramReserveSummaryFormat: String,
    val ramSafetyBullets: String,
    val unloadActiveModelBtn: String,
    val thermalCardTitle: String,
    val batteryTempFormat: String,
    val threadCooldownFormat: String,
    val tempRootCardTitle: String,
    val tempRootDesc: String,
    val tempRootSwitchLabel: String,
    val dropCacheBtn: String,
    val tuningCardTitle: String,
    val systemReserveSliderFormat: String,
    val maxThreadsSliderFormat: String,
    val thermalCapSliderFormat: String,
    val autoUnloadSliderFormat: String,
    val kvQuantTitle: String,
    val kvQuantSub: String,
    val darkThemeLabel: String,
    val nativeInfoTitle: String,

    // Safe Professional System Prompt Presets (non-adversarial)
    val promptPresets: List<PromptPreset>
)

val TurkishStrings = LocalGemStrings(
    isEnglish = false,
    ok = "Tamam",
    cancel = "İptal",
    save = "Kaydet",
    close = "Kapat",
    delete = "Sil",
    edit = "Düzenle",
    add = "Ekle",
    back = "Geri",
    pause = "Duraklat",
    resume = "Devam Et",
    stop = "Durdur",
    send = "Gönder",
    download = "İndir",
    installedReady = "✓ İndirildi ve Hazır",

    autoAi = "Otomatik AI",
    greetingHello = "Merhaba",
    emptySubtitleNoModels = "Ücretsiz API ekle veya yerel sansürsüz model indir",
    emptySubtitleAuto = "Sorunu yaz — Otomatik Yönlendirici en uygun AI'yi seçsin",
    emptySubtitlePinnedFormat = "%s %s ile sohbete hazırsın",
    ctaAddFreeApiTitle = "Ücretsiz API Anahtarı Ekle (Anında Başla)",
    ctaAddFreeApiSub = "Gemini, Groq, OpenRouter (:free), Cerebras — 0 MB RAM",
    ctaDownloadLocalTitle = "Yerel Sansürsüz Model İndir (Offline)",
    ctaDownloadLocalSub = "Mi 13 Pro 12 GB RAM uyumlu hazır GGUF linkleri",
    composerPlaceholder = "LocalGem'e sor, link yapıştır veya /ciz yaz...",
    autoLabel = "Otomatik",
    generatingReply = "Yanıt oluşturuluyor...",
    preparingModel = "Model hazırlanıyor...",
    thinkingNow = "Düşünüyor...",
    showThinking = "Düşünme sürecini göster",
    tokPerSecFormat = "%.1f tok/sn",
    webAutoShort = "Oto",
    webAlwaysShort = "Açık",
    webOffShort = "Kapalı",
    webAutoLabel = "Otomatik (Gerektiğinde)",
    webAlwaysLabel = "Her Zaman İnternet",
    webOffLabel = "Çevrimdışı (Kapalı)",
    suggestions = listOf(
        "💻 Kod Yaz" to "Python ile çok iş parçacıklı hızlı bir dosya tarayıcı yaz",
        "🧠 Derin Analiz" to "Android'de LMKD bellek yönetimini adım adım anlat",
        "✨ Yaratıcı" to "Siberpunk İstanbul'da geçen kısa bir gerilim hikayesi yaz",
        "🌐 Güncel" to "Bugün teknoloji dünyasındaki en güncel gelişmeleri özetle"
    ),

    aiSelectionTitle = "Yapay Zeka Seçimi",
    autoRouterOptionTitle = "Otomatik Yönlendirme (Önerilen)",
    autoRouterOptionSub = "Soruya göre (Kod, Mantık, Yaratıcı, Hızlı) en uygun API veya Yerel AI'yi seçer",
    sheetAddApiBtn = "API Ekle / Seç",
    sheetModelsNickBtn = "Modeller & Lakap",

    newChat = "Yeni sohbet",
    dreamStudioNav = "Görsel Stüdyo (Dream ✨)",
    freeApiKeysNav = "Ücretsiz API Anahtarları",
    modelsAndNicknamesFormat = "Modeller & Lakaplar (%d)",
    safetyPanelNav = "Mi 13 Pro Koruma & Ayarlar",
    safetyPanelDefaultSub = "RAM, Isı & Dil Ayarları",
    languageLabel = "Dil: Türkçe 🇹🇷 (EN geç)",
    recentChats = "Son Sohbetler",

    hubTitle = "Model & API Merkezi",
    hubSubtitle = "Ücretsiz Bulut API'ler + Yerel Sansürsüz GGUF'lar",
    tabMyAisFormat = "AI'larım (%d)",
    tabApisFormat = "API'ler (%d)",
    tabLocalGguf = "Yerel GGUF",
    noAisYetTitle = "Henüz ekli yapay zeka yok",
    noAisYetSub = "Ücretsiz API anahtarı ekleyerek 0 MB RAM ile hemen kod yazdırabilir veya Yerel GGUF indirebilirsiniz.",
    savedApiKeysFormat = "Kayıtlı API Anahtarlarım (%d)",
    addFreeApiHeader = "Ücretsiz API Sağlayıcısı Ekle (Birden Fazla Eklenebilir)",
    addFreeApiSub = "Kodlama ve sohbet için ücretsiz anahtarınızı ekleyin, canlı model listesinden istediğiniz modelleri seçip lakap verin.",
    pickModelsBtn = "Model Seç",
    getFreeKeyBtn = "Ücretsiz Key Al",
    enterApiKeyBtn = "API Anahtarı Gir",
    customUrlBtn = "Özel URL",
    importGgufBtn = ".gguf Ekle",
    activeInRam = "● RAM'de Aktif",
    missingFile = "Dosya Eksik",
    editNicknameBtn = "Lakap & Ayar",
    cloneNicknameBtn = "Yeni Lakap",
    unloadBtn = "Boşalt",
    apiDialogAddTitle = "API Anahtarı Ekle",
    apiDialogEditTitle = "API Düzenle",
    apiLabelField = "Etiket (ör. Gemini Anahtarım, Groq #2)",
    showKeyLabel = "Anahtarı göster",
    saveAndFetchBtn = "Kaydet & Modelleri Getir",
    searchModelsHint = "Model ara (coder, gemini, r1, llama...)",
    onlyFreeFilter = "Sadece Ücretsiz (:free) Modeller",
    customModelIdHint = "Veya özel model ID yaz...",
    nicknameDialogTitle = "AI Lakabı ve Kişilik Ayarı",
    nicknameFieldLabel = "Lakap (Ör: Kodçu, Bilge, Gemini Pro)",
    emojiSelectLabel = "Emoji Seç",
    routingCategoriesLabel = "Otomatik Yönlendirme Uzmanlıkları",
    systemPromptLabel = "Sistem İstemi (Kişilik / Kurallar)",
    promptPresetsLabel = "Hazır Sistem İstemi Şablonları",
    temperatureLabelFormat = "Yaratıcılık (Temperature): %.2f",
    cloneDialogTitle = "Aynı Modelden Yeni Lakap Oluştur",
    cloneDialogSubFormat = "%s altyapısını paylaşır — ek depolama kullanmaz!",
    createBtn = "Oluştur",
    cloudNicknameTitle = "API Modeline Lakap Ver",
    addToAisBtn = "AI'lara Ekle",

    dreamSubtitle = "Yerel Offline Stable Diffusion + Ücretsiz Bulut FLUX",
    dreamTabCreate = "✨ Oluştur",
    dreamTabGalleryFormat = "🖼️ Galeri (%d)",
    dreamTabSdModels = "📦 SD Modeller",
    dreamEmptyCanvas = "Hayal ettiğin sahneyi yaz, çizelim ✨",
    saveToGalleryBtn = "Galeriye Kaydet",
    fullScreenBtn = "Tam Ekran",
    drawingEngineLabel = "Çizim Motoru",
    backendLocalSd = "📱 Yerel Offline (SD.cpp)",
    backendCloudFlux = "☁️ Ücretsiz FLUX",
    backendCloudTurbo = "⚡ Ücretsiz Turbo",
    noLocalSdTitle = "Yerel SD modeli henüz indirilmemiş",
    noLocalSdSub = "SD Modeller sekmesinden SD-Turbo (2.19 GB) indirin veya şimdilik Bulut FLUX seçin.",
    localSdModelLabel = "Yerel SD Modeli",
    promptFieldLabel = "İstem (Ne çizilsin? İngilizce en iyi sonucu verir)",
    negativePromptLabel = "Negatif İstem (İstenmeyenler)",
    resolutionLabel = "Çözünürlük",
    stepsLabelFormat = "Adım Sayısı (Steps — Turbo: 2-4, SD1.5: 16-20): %d",
    cfgLabelFormat = "CFG Ölçeği (Turbo: 1.0, SD1.5: 7.0): %.1f",
    seedFieldLabel = "Tohum / Seed (-1 = Rastgele)",
    stopGenBtn = "Üretimi Durdur",
    generateImageBtn = "Görsel Oluştur ✨",
    noGalleryImages = "Henüz oluşturulan görsel yok ✨",
    importSdModelBtn = "Telefondan SD Modeli Ekle (.gguf / .safetensors / .ckpt)",
    bgDownloadFormat = "Arkaplanda İndir (%s)",
    offlineReady = "✓ İndirildi · Çevrimdışı Hazır",

    safetyTitle = "Mi 13 Pro Koruma & Ayarlar",
    safetySubtitle = "12 GB RAM · Snapdragon 8 Gen 2 · İzole Motorlar",
    languageCardTitle = "Uygulama Dili / App Language",
    langSystem = "Sistem",
    langTurkish = "Türkçe 🇹🇷",
    langEnglish = "English 🇬🇧",
    ramCardTitle = "Canlı RAM Bütçesi (Sistem Arayüzü Korumalı)",
    ramSummaryFormat = "Toplam: %.1f GB · Android/HyperOS: %.1f GB · Boş: %.1f GB",
    ramReserveSummaryFormat = "SystemUI Rezervi: %.1f GB  |  AI Güvenli Bütçe: %.1f GB",
    ramSafetyBullets = "• mmap aktif, mlock daima KAPALI (HyperOS SystemUI kilitlenmez)\n• LLM (:llm_engine) ve SD (:sd_engine) ayrı izole süreçlerde çalışır",
    unloadActiveModelBtn = "Aktif Modeli RAM'den Boşalt",
    thermalCardTitle = "Termal Bekçi (Cihaz Isınma Koruması)",
    batteryTempFormat = "Batarya: %.1f°C",
    threadCooldownFormat = "Aktif çekirdek hedefi: %d · Token soğutma beklemesi: %d ms",
    tempRootCardTitle = "Temp Root Güvenli Bellek Yardımcısı",
    tempRootDesc = "Sistem dosyalarına asla yazmaz. Yalnızca çalışma anında :llm_engine için oom_score_adj=+350 ayarlar ve büyük model yüklerken temiz önbelleği açar.",
    tempRootSwitchLabel = "Temp-Root Güvenli Korumaları",
    dropCacheBtn = "RAM Önbelleği Aç",
    tuningCardTitle = "İnce Ayarlar (HyperOS & SD 8 Gen 2)",
    systemReserveSliderFormat = "SystemUI RAM Rezervi: %.1f GB",
    maxThreadsSliderFormat = "Maksimum CPU Çekirdeği (SD 8 Gen 2 ideal: 4): %d",
    thermalCapSliderFormat = "Sıcaklık Koruması Limiti: %.1f°C",
    autoUnloadSliderFormat = "Boşta Otomatik RAM Boşaltma: %d dk",
    kvQuantTitle = "KV Cache Q8_0 Sıkıştırma",
    kvQuantSub = "Bağlam belleğini yarı yarıya azaltır (Önerilen)",
    darkThemeLabel = "Koyu Gemini Teması",
    nativeInfoTitle = "Yerel ARM64 Motor Bilgisi (llama.cpp)",

    promptPresets = listOf(
        PromptPreset(
            "💻 Kıdemli Yazılımcı",
            "You are a principal software and Android/Linux systems engineer. Provide clean, production-ready, complete code with concise explanations, edge-case handling, and zero filler."
        ),
        PromptPreset(
            "⚡ Doğrudan & Öz",
            "Answer directly, concisely, and objectively in the user's language. Skip unnecessary preambles, disclaimers, and fluff. Prioritize accuracy and actionable detail."
        ),
        PromptPreset(
            "🧠 Derin Analist",
            "Think step by step with rigorous logic. Break down complex engineering, scientific, or mathematical problems clearly, verify assumptions, and present a structured conclusion."
        ),
        PromptPreset(
            "✨ Yaratıcı Yazar",
            "You are an imaginative fiction writer and screenwriter. Craft vivid scenes, compelling dialogue, rich atmosphere, and engaging plot twists tailored to the user's tone and genre."
        )
    )
)

val EnglishStrings = LocalGemStrings(
    isEnglish = true,
    ok = "OK",
    cancel = "Cancel",
    save = "Save",
    close = "Close",
    delete = "Delete",
    edit = "Edit",
    add = "Add",
    back = "Back",
    pause = "Pause",
    resume = "Resume",
    stop = "Stop",
    send = "Send",
    download = "Download",
    installedReady = "✓ Downloaded & Ready",

    autoAi = "Auto AI",
    greetingHello = "Hello",
    emptySubtitleNoModels = "Add a free API key or download a local GGUF model",
    emptySubtitleAuto = "Ask anything — Auto-Router picks the best AI for your prompt",
    emptySubtitlePinnedFormat = "Ready to chat with %s %s",
    ctaAddFreeApiTitle = "Add Free API Key (Start Instantly)",
    ctaAddFreeApiSub = "Gemini, Groq, OpenRouter (:free), Cerebras — 0 MB local RAM",
    ctaDownloadLocalTitle = "Download Local Model (Offline)",
    ctaDownloadLocalSub = "Verified GGUF models tuned for 12 GB RAM devices",
    composerPlaceholder = "Ask LocalGem, paste a URL, or type /ciz...",
    autoLabel = "Auto",
    generatingReply = "Generating response...",
    preparingModel = "Preparing model...",
    thinkingNow = "Thinking...",
    showThinking = "Show thinking process",
    tokPerSecFormat = "%.1f tok/s",
    webAutoShort = "Auto",
    webAlwaysShort = "On",
    webOffShort = "Off",
    webAutoLabel = "Automatic (When needed)",
    webAlwaysLabel = "Always Web Search",
    webOffLabel = "Offline (Off)",
    suggestions = listOf(
        "💻 Write Code" to "Write a fast multi-threaded file scanner in Python with CLI flags",
        "🧠 Deep Dive" to "Explain how Android LMKD and mmap memory management work step by step",
        "✨ Creative" to "Write a short atmospheric cyberpunk mystery set in rainy Istanbul",
        "🌐 Live Web" to "Summarize the latest major breakthroughs in open-source AI today"
    ),

    aiSelectionTitle = "Choose AI",
    autoRouterOptionTitle = "Auto-Router (Recommended)",
    autoRouterOptionSub = "Picks the best Cloud API or Local AI per prompt (Code, Reasoning, Creative, Fast)",
    sheetAddApiBtn = "Add / Pick API",
    sheetModelsNickBtn = "Models & Nicknames",

    newChat = "New chat",
    dreamStudioNav = "Image Studio (Dream ✨)",
    freeApiKeysNav = "Free API Keys",
    modelsAndNicknamesFormat = "Models & Nicknames (%d)",
    safetyPanelNav = "Device Guard & Settings",
    safetyPanelDefaultSub = "RAM, Thermal & Language",
    languageLabel = "Language: English 🇬🇧 (Switch TR)",
    recentChats = "Recent Chats",

    hubTitle = "Model & API Hub",
    hubSubtitle = "Free Cloud APIs + Local Offline GGUF Models",
    tabMyAisFormat = "My AIs (%d)",
    tabApisFormat = "APIs (%d)",
    tabLocalGguf = "Local GGUF",
    noAisYetTitle = "No AI profiles yet",
    noAisYetSub = "Add a free API key to code immediately with 0 MB local RAM, or download an offline GGUF model.",
    savedApiKeysFormat = "Saved API Keys (%d)",
    addFreeApiHeader = "Add Free API Provider (Multiple Supported)",
    addFreeApiSub = "Paste your free API key, fetch live models, and assign custom nicknames & routing categories.",
    pickModelsBtn = "Pick Models",
    getFreeKeyBtn = "Get Free Key",
    enterApiKeyBtn = "Enter API Key",
    customUrlBtn = "Custom URL",
    importGgufBtn = "Import .gguf",
    activeInRam = "● Loaded in RAM",
    missingFile = "File Missing",
    editNicknameBtn = "Nickname & Tune",
    cloneNicknameBtn = "Clone Persona",
    unloadBtn = "Unload",
    apiDialogAddTitle = "Add API Key",
    apiDialogEditTitle = "Edit API Provider",
    apiLabelField = "Label (e.g. My Gemini Key, Groq #2)",
    showKeyLabel = "Show key",
    saveAndFetchBtn = "Save & Fetch Models",
    searchModelsHint = "Search models (coder, gemini, r1, llama...)",
    onlyFreeFilter = "Only Free (:free) Models",
    customModelIdHint = "Or enter custom model ID...",
    nicknameDialogTitle = "AI Nickname & Persona",
    nicknameFieldLabel = "Nickname (e.g. Coder, Sage, Gemini Pro)",
    emojiSelectLabel = "Choose Emoji",
    routingCategoriesLabel = "Auto-Router Specialties",
    systemPromptLabel = "System Prompt (Persona / Instructions)",
    promptPresetsLabel = "Quick System Prompt Presets",
    temperatureLabelFormat = "Creativity (Temperature): %.2f",
    cloneDialogTitle = "Create New Nickname from Model",
    cloneDialogSubFormat = "Shares %s weights — uses 0 MB extra storage!",
    createBtn = "Create",
    cloudNicknameTitle = "Nickname This API Model",
    addToAisBtn = "Add to My AIs",

    dreamSubtitle = "Local Offline Stable Diffusion + Free Cloud FLUX",
    dreamTabCreate = "✨ Create",
    dreamTabGalleryFormat = "🖼️ Gallery (%d)",
    dreamTabSdModels = "📦 SD Models",
    dreamEmptyCanvas = "Describe what you imagine to draw it ✨",
    saveToGalleryBtn = "Save to Gallery",
    fullScreenBtn = "Full Screen",
    drawingEngineLabel = "Image Engine",
    backendLocalSd = "📱 Local Offline (SD.cpp)",
    backendCloudFlux = "☁️ Free FLUX",
    backendCloudTurbo = "⚡ Free Turbo",
    noLocalSdTitle = "No local SD model downloaded yet",
    noLocalSdSub = "Download SD-Turbo (2.19 GB) from the SD Models tab, or use Free Cloud FLUX right now.",
    localSdModelLabel = "Local SD Model",
    promptFieldLabel = "Prompt (Describe your image in detail)",
    negativePromptLabel = "Negative Prompt (What to avoid)",
    resolutionLabel = "Resolution",
    stepsLabelFormat = "Steps (Turbo: 2-4, SD1.5: 16-20): %d",
    cfgLabelFormat = "CFG Scale (Turbo: 1.0, SD1.5: 7.0): %.1f",
    seedFieldLabel = "Seed (-1 = Random)",
    stopGenBtn = "Stop Generation",
    generateImageBtn = "Generate Image ✨",
    noGalleryImages = "No generated images yet ✨",
    importSdModelBtn = "Import Local SD Model (.gguf / .safetensors / .ckpt)",
    bgDownloadFormat = "Background Download (%s)",
    offlineReady = "✓ Downloaded · Offline Ready",

    safetyTitle = "Device Guard & Settings",
    safetySubtitle = "12 GB RAM · Snapdragon 8 Gen 2 · Isolated Engines",
    languageCardTitle = "App Language / Uygulama Dili",
    langSystem = "System",
    langTurkish = "Türkçe 🇹🇷",
    langEnglish = "English 🇬🇧",
    ramCardTitle = "Live RAM Budget (SystemUI Protected)",
    ramSummaryFormat = "Total: %.1f GB · Android/HyperOS: %.1f GB · Free: %.1f GB",
    ramReserveSummaryFormat = "SystemUI Reserve: %.1f GB  |  Safe AI Budget: %.1f GB",
    ramSafetyBullets = "• mmap enabled, mlock always OFF (HyperOS SystemUI never locks up)\n• LLM (:llm_engine) and SD (:sd_engine) run in separate isolated processes",
    unloadActiveModelBtn = "Unload Active Model from RAM",
    thermalCardTitle = "Thermal Watchdog (Overheat Protection)",
    batteryTempFormat = "Battery: %.1f°C",
    threadCooldownFormat = "Target CPU threads: %d · Inter-token cooldown: %d ms",
    tempRootCardTitle = "Safe Temp-Root Memory Helper",
    tempRootDesc = "Never modifies system files. Only applies runtime oom_score_adj=+350 to :llm_engine and optional clean page-cache flush before large model loads.",
    tempRootSwitchLabel = "Safe Temp-Root Guards",
    dropCacheBtn = "Flush Clean Cache",
    tuningCardTitle = "Fine-Tuning (HyperOS & SD 8 Gen 2)",
    systemReserveSliderFormat = "SystemUI RAM Reserve: %.1f GB",
    maxThreadsSliderFormat = "Max CPU Threads (SD 8 Gen 2 ideal: 4): %d",
    thermalCapSliderFormat = "Thermal Throttle Limit: %.1f°C",
    autoUnloadSliderFormat = "Idle Auto-Unload Timeout: %d min",
    kvQuantTitle = "KV Cache Q8_0 Quantization",
    kvQuantSub = "Cuts context memory usage in half (Recommended)",
    darkThemeLabel = "Dark Gemini Theme",
    nativeInfoTitle = "Native ARM64 Engine Info (llama.cpp)",

    promptPresets = listOf(
        PromptPreset(
            "💻 Principal Engineer",
            "You are a principal software and Android/Linux systems engineer. Provide clean, production-ready, complete code with concise explanations, edge-case handling, and zero filler."
        ),
        PromptPreset(
            "⚡ Direct & Concise",
            "Answer directly, concisely, and objectively in the user's language. Skip unnecessary preambles, disclaimers, and fluff. Prioritize accuracy and actionable detail."
        ),
        PromptPreset(
            "🧠 Deep Analyst",
            "Think step by step with rigorous logic. Break down complex engineering, scientific, or mathematical problems clearly, verify assumptions, and present a structured conclusion."
        ),
        PromptPreset(
            "✨ Creative Writer",
            "You are an imaginative fiction writer and screenwriter. Craft vivid scenes, compelling dialogue, rich atmosphere, and engaging plot twists tailored to the user's tone and genre."
        )
    )
)

fun stringsFor(language: AppLanguage): LocalGemStrings =
    if (language.resolveIsEnglish()) EnglishStrings else TurkishStrings

val LocalStrings = staticCompositionLocalOf { TurkishStrings }

fun com.localgem.app.models.RouteCategory.localizedShort(isEnglish: Boolean): String =
    if (!isEnglish) shortTr else when (this) {
        com.localgem.app.models.RouteCategory.GENERAL -> "General"
        com.localgem.app.models.RouteCategory.CODE -> "Coding"
        com.localgem.app.models.RouteCategory.REASONING -> "Reasoning"
        com.localgem.app.models.RouteCategory.CREATIVE -> "Creative"
        com.localgem.app.models.RouteCategory.FAST -> "Fast"
    }

fun com.localgem.app.models.RamFitTier.localizedLabel(isEnglish: Boolean): String =
    if (!isEnglish) labelTr else when (this) {
        com.localgem.app.models.RamFitTier.ULTRA_SAFE -> "Ultra Light · Zero Heat"
        com.localgem.app.models.RamFitTier.OPTIMAL_MI13PRO -> "Mi 13 Pro Optimal (12 GB)"
        com.localgem.app.models.RamFitTier.HIGH_QUALITY -> "High Quality · 4.9 GB"
    }

fun com.localgem.app.safety.ThermalState.localizedLabel(isEnglish: Boolean): String =
    if (!isEnglish) labelTr else when (this) {
        com.localgem.app.safety.ThermalState.COOL -> "Cool"
        com.localgem.app.safety.ThermalState.WARM -> "Warm"
        com.localgem.app.safety.ThermalState.HOT -> "Hot — Throttled"
        com.localgem.app.safety.ThermalState.CRITICAL -> "Overheat Guard"
    }

fun com.localgem.app.web.WebAccessMode.localizedShort(s: LocalGemStrings): String = when (this) {
    com.localgem.app.web.WebAccessMode.AUTO -> s.webAutoShort
    com.localgem.app.web.WebAccessMode.ALWAYS -> s.webAlwaysShort
    com.localgem.app.web.WebAccessMode.OFF -> s.webOffShort
}

fun com.localgem.app.web.WebAccessMode.localizedLabel(s: LocalGemStrings): String = when (this) {
    com.localgem.app.web.WebAccessMode.AUTO -> s.webAutoLabel
    com.localgem.app.web.WebAccessMode.ALWAYS -> s.webAlwaysLabel
    com.localgem.app.web.WebAccessMode.OFF -> s.webOffLabel
}

fun com.localgem.app.ui.DreamBackend.localizedLabel(s: LocalGemStrings): String = when (this) {
    com.localgem.app.ui.DreamBackend.LOCAL_SD -> s.backendLocalSd
    com.localgem.app.ui.DreamBackend.CLOUD_FLUX -> s.backendCloudFlux
    com.localgem.app.ui.DreamBackend.CLOUD_TURBO -> s.backendCloudTurbo
}

