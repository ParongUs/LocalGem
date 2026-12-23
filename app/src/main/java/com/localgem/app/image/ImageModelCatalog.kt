package com.localgem.app.image

enum class ImageAccelerator(val badgeTr: String, val badgeEn: String) {
    CPU_GGUF("💻 CPU (GGUF)", "💻 CPU (GGUF)"),
    NPU_QNN("⚡ NPU (QNN)", "⚡ NPU (QNN)");

    fun badge(isEnglish: Boolean): String = if (isEnglish) badgeEn else badgeTr
}

data class ImageCatalogModel(
    val id: String,
    val displayName: String,
    val emoji: String,
    val quantLabel: String,
    val fileSizeBytes: Long,
    val fileName: String,
    val downloadUrl: String,
    val huggingFaceRepo: String,
    val summaryTr: String,
    val summaryEn: String = summaryTr,
    val defaultSteps: Int,
    val defaultCfg: Float,
    val defaultWidth: Int = 512,
    val defaultHeight: Int = 512,
    val defaultSampler: String = "euler_a",
    val accelerator: ImageAccelerator = ImageAccelerator.CPU_GGUF,
    val npuTierSuffix: String? = null
) {
    fun sizeGbFormatted(): String = if (fileSizeBytes >= 1_000_000_000L) {
        String.format("%.2f GB", fileSizeBytes / 1_000_000_000.0)
    } else {
        String.format("%d MB", (fileSizeBytes / 1_000_000L).coerceAtLeast(1L))
    }

    fun summary(isEnglish: Boolean): String = if (isEnglish) summaryEn else summaryTr
}

/**
 * Curated On-Device Stable Diffusion Model Catalog organized like Local Dream ✨:
 * 1. CPU Models (Universal GGUF for stable-diffusion.cpp — works directly on ALL Android devices)
 * 2. NPU Models (Qualcomm Hexagon QNN 2.28 packs from xororz/sd-qnn — 8gen2 / 8gen1 / min variants)
 */
object ImageModelCatalog {

    /**
     * Universal CPU GGUF models runnable directly inside LocalGem's built-in stable-diffusion.cpp engine
     * on every 64-bit Android phone (Snapdragon, MediaTek Dimensity, Samsung Exynos, Google Tensor).
     */
    val models: List<ImageCatalogModel> = listOf(
        ImageCatalogModel(
            id = "dreamshaper7_lcm_q4",
            displayName = "DreamShaper 7 LCM (Hızlı · 6 Adım)",
            emoji = "🌟",
            quantLabel = "Q4_0 · LCM",
            fileSizeBytes = 1_630_000_000L,
            fileName = "dreamshaper-7-lcm-q4_0.gguf",
            downloadUrl = "https://huggingface.co/darkmaniac7/TokForge-DreamShaper-LCM-GGUF-q4/resolve/main/dreamshaper-7-lcm-q4_0.gguf?download=true",
            huggingFaceRepo = "darkmaniac7/TokForge-DreamShaper-LCM-GGUF-q4",
            summaryTr = "Local Dream favorisi DreamShaper'ın tek dosyalı LCM-GGUF sürümü! Sadece 1.63 GB ve 4–6 adımda keskin, gerçekçi ve sanatsal çizimler (6 GB+ tüm telefonlar).",
            summaryEn = "Single-file LCM-fused DreamShaper GGUF! Only 1.63 GB and 4–6 steps for crisp realistic & artistic renders on any 6 GB+ Android device.",
            defaultSteps = 6,
            defaultCfg = 1.5f,
            defaultSampler = "lcm",
            accelerator = ImageAccelerator.CPU_GGUF
        ),
        ImageCatalogModel(
            id = "sd_v21_turbo_q4",
            displayName = "SD 2.1 Turbo (Ultra Hızlı)",
            emoji = "⚡",
            quantLabel = "Q4_0",
            fileSizeBytes = 2_185_459_424L,
            fileName = "stable-diffusion-v2-1-turbo-Q4_0.gguf",
            downloadUrl = "https://huggingface.co/gpustack/stable-diffusion-v2-1-turbo-GGUF/resolve/main/stable-diffusion-v2-1-turbo-Q4_0.gguf?download=true",
            huggingFaceRepo = "gpustack/stable-diffusion-v2-1-turbo-GGUF",
            summaryTr = "Başlangıç için en hızlı yerel görsel modeli! Sadece 2–4 adımda, 512×512 çözünürlükte çevrimdışı ve sansürsüz çizim.",
            summaryEn = "Fastest starter local image model! Offline 512×512 generation in just 2–4 steps.",
            defaultSteps = 4,
            defaultCfg = 1.0f,
            defaultSampler = "euler_a",
            accelerator = ImageAccelerator.CPU_GGUF
        ),
        ImageCatalogModel(
            id = "dreamshaper_xl_v2_turbo_q4",
            displayName = "DreamShaper XL v2 Turbo (SDXL)",
            emoji = "💎",
            quantLabel = "Q4_K_S · SDXL",
            fileSizeBytes = 2_800_000_000L,
            fileName = "dreamshaper-xl-v2-turbo-Q4_K_S.gguf",
            downloadUrl = "https://huggingface.co/off-grid-ai/dreamshaper-xl-v2-turbo-GGUF/resolve/main/dreamshaper-xl-v2-turbo-Q4_K_S.gguf?download=true",
            huggingFaceRepo = "off-grid-ai/dreamshaper-xl-v2-turbo-GGUF",
            summaryTr = "Yüksek detaylı SDXL Turbo kalitesi (2.80 GB)! 5–6 adımda sinematik, fotogerçekçi görseller (8 GB+ RAM cihazlar önerilir).",
            summaryEn = "High-detail SDXL Turbo quality (2.80 GB)! Cinematic photorealistic renders in 5–6 steps (8 GB+ RAM recommended).",
            defaultSteps = 6,
            defaultCfg = 1.5f,
            defaultSampler = "euler",
            accelerator = ImageAccelerator.CPU_GGUF
        ),
        ImageCatalogModel(
            id = "sdxl_turbo_q4",
            displayName = "SDXL Turbo (2 Adım · Yüksek Kalite)",
            emoji = "✨",
            quantLabel = "Q4_0 · SDXL",
            fileSizeBytes = 2_710_150_176L,
            fileName = "sdxl_turbo-q4_0.gguf",
            downloadUrl = "https://huggingface.co/FraserB-dev/sdxl-turbo-gguf/resolve/main/sdxl_turbo-q4_0.gguf?download=true",
            huggingFaceRepo = "FraserB-dev/sdxl-turbo-gguf",
            summaryTr = "8 GB+ RAM'li Android cihazlarda ~2.1 GB bellek ile çalışan SDXL Turbo! 1–4 adımda yüksek kaliteli offline görseller.",
            summaryEn = "SDXL Turbo running at ~2.1 GB active RAM on 8 GB+ Android devices! High-quality offline renders in 1–4 steps.",
            defaultSteps = 2,
            defaultCfg = 1.0f,
            defaultSampler = "euler_a",
            accelerator = ImageAccelerator.CPU_GGUF
        ),
        ImageCatalogModel(
            id = "sd_v15_q4",
            displayName = "Stable Diffusion 1.5 (Ultra Hafif)",
            emoji = "🎨",
            quantLabel = "Q4_0",
            fileSizeBytes = 1_566_768_416L,
            fileName = "stable-diffusion-v1-5-pruned-emaonly-Q4_0.gguf",
            downloadUrl = "https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF/resolve/main/stable-diffusion-v1-5-pruned-emaonly-Q4_0.gguf?download=true",
            huggingFaceRepo = "second-state/stable-diffusion-v1-5-GGUF",
            summaryTr = "En hafif offline SD 1.5 (sadece 1.57 GB). Negatif istem ve klasik CFG 7.0 ile tam kontrol (6 GB+ RAM).",
            summaryEn = "Lightest offline SD 1.5 (1.57 GB). Full control with negative prompts and classic CFG 7.0 (6 GB+ RAM).",
            defaultSteps = 16,
            defaultCfg = 7.0f,
            defaultSampler = "euler_a",
            accelerator = ImageAccelerator.CPU_GGUF
        ),
        ImageCatalogModel(
            id = "sd_v15_q8",
            displayName = "Stable Diffusion 1.5 (Q8 Keskin)",
            emoji = "🖼️",
            quantLabel = "Q8_0",
            fileSizeBytes = 1_763_578_176L,
            fileName = "stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf",
            downloadUrl = "https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF/resolve/main/stable-diffusion-v1-5-pruned-emaonly-Q8_0.gguf?download=true",
            huggingFaceRepo = "second-state/stable-diffusion-v1-5-GGUF",
            summaryTr = "Q8_0 hassasiyetinde daha keskin dokulu SD 1.5 (1.76 GB).",
            summaryEn = "Higher-precision Q8_0 SD 1.5 with sharper textures (1.76 GB).",
            defaultSteps = 18,
            defaultCfg = 7.0f,
            defaultSampler = "euler_a",
            accelerator = ImageAccelerator.CPU_GGUF
        )
    )

    private data class NpuBlueprint(
        val idPrefix: String,
        val displayName: String,
        val emoji: String,
        val filePrefix: String,
        val approxBytes: Long,
        val steps: Int,
        val cfg: Float,
        val summaryTr: String,
        val summaryEn: String
    )

    private val npuBlueprints = listOf(
        NpuBlueprint(
            idPrefix = "npu_dreamshaper_v8",
            displayName = "DreamShaper V8 (NPU)",
            emoji = "⚡",
            filePrefix = "DreamShaperV8_qnn2.28_",
            approxBytes = 985_000_000L,
            steps = 20,
            cfg = 7.0f,
            summaryTr = "Local Dream'in en popüler çok amaçlı NPU modeli! Fotogerçekçilik, fantastik sanat ve portrelerde ultra dengeli (~985 MB · QNN 2.28).",
            summaryEn = "Local Dream's most popular all-around NPU model! Balanced photorealism, fantasy art, and portraits (~985 MB · QNN 2.28)."
        ),
        NpuBlueprint(
            idPrefix = "npu_absolute_reality",
            displayName = "AbsoluteReality (NPU)",
            emoji = "📸",
            filePrefix = "AbsoluteReality_qnn2.28_",
            approxBytes = 980_000_000L,
            steps = 20,
            cfg = 7.0f,
            summaryTr = "Fotoğraf gerçekliğinde portre, manzara ve sinematik sahneler için Snapdragon Hexagon NPU paketi (~980 MB).",
            summaryEn = "Snapdragon Hexagon NPU package tuned for photorealistic portraits, landscapes, and cinematic lighting (~980 MB)."
        ),
        NpuBlueprint(
            idPrefix = "npu_realistic_vision_hyper",
            displayName = "RealisticVision Hyper (NPU · Hızlı)",
            emoji = "🚀",
            filePrefix = "RealisticVisionHyper_qnn2.28_models_",
            approxBytes = 990_000_000L,
            steps = 6,
            cfg = 2.0f,
            summaryTr = "Hyper hızlandırmalı fotogerçekçi NPU modeli! Sadece 4–8 adımda yüksek kaliteli gerçekçi sonuçlar (~990 MB).",
            summaryEn = "Hyper-distilled photorealistic NPU model! High-detail realistic images in just 4–8 steps (~990 MB)."
        ),
        NpuBlueprint(
            idPrefix = "npu_majicmix_v7",
            displayName = "MajicmixRealistic V7 (NPU)",
            emoji = "🎬",
            filePrefix = "MajicmixRealisticV7_qnn2.28_",
            approxBytes = 976_000_000L,
            steps = 20,
            cfg = 7.0f,
            summaryTr = "Stüdyo ışıklı gerçekçi portre ve sinematik karakter çizimleri için optimize edilmiş NPU paketi (~976 MB).",
            summaryEn = "NPU package optimized for studio-lit photorealistic portraits and cinematic character renders (~976 MB)."
        ),
        NpuBlueprint(
            idPrefix = "npu_anything_v5",
            displayName = "Anything V5 (NPU · Anime)",
            emoji = "🌸",
            filePrefix = "AnythingV5_qnn2.28_",
            approxBytes = 980_000_000L,
            steps = 20,
            cfg = 7.0f,
            summaryTr = "Klasik anime, manga ve canlı illüstrasyonlar için Snapdragon NPU QNN paketi (~980 MB).",
            summaryEn = "Snapdragon NPU QNN package for classic anime, manga, and vibrant illustrations (~980 MB)."
        ),
        NpuBlueprint(
            idPrefix = "npu_meinamix_v12",
            displayName = "MeinaMix V12 (NPU · Anime)",
            emoji = "🎨",
            filePrefix = "MeinaMixV12_qnn2.28_",
            approxBytes = 980_000_000L,
            steps = 20,
            cfg = 7.0f,
            summaryTr = "Zengin renkli, yüksek detaylı modern anime illüstrasyon NPU paketi (~980 MB).",
            summaryEn = "Modern high-detail vibrant anime illustration NPU package (~980 MB)."
        ),
        NpuBlueprint(
            idPrefix = "npu_chilloutmix",
            displayName = "ChilloutMix (NPU)",
            emoji = "🌅",
            filePrefix = "ChilloutMix_qnn2.28_",
            approxBytes = 980_000_000L,
            steps = 20,
            cfg = 7.0f,
            summaryTr = "Yumuşak ışıklı doğal portre ve sahne üretimi için NPU QNN paketi (~980 MB).",
            summaryEn = "Soft-lit natural portrait and scene generation NPU QNN package (~980 MB)."
        ),
        NpuBlueprint(
            idPrefix = "npu_darksushi_v4",
            displayName = "DarkSushi V4 (NPU · Fantastik)",
            emoji = "🐉",
            filePrefix = "DarkSushiV4_qnn2.28_",
            approxBytes = 980_000_000L,
            steps = 20,
            cfg = 7.0f,
            summaryTr = "Karanlık fantezi, neon atmosfer ve stilize sanat için Snapdragon NPU paketi (~980 MB).",
            summaryEn = "Snapdragon NPU package for dark fantasy, moody neon atmosphere, and stylized art (~980 MB)."
        )
    )

    /**
     * Returns verified Local Dream-compatible Qualcomm QNN NPU model packages from xororz/sd-qnn
     * tailored to the selected Snapdragon Hexagon NPU tier (8gen2 / 8gen1 / min).
     */
    fun npuModelsForTier(tier: QnnChipTier): List<ImageCatalogModel> = npuBlueprints.map { bp ->
        val fileName = "${bp.filePrefix}${tier.suffix}.zip"
        ImageCatalogModel(
            id = "${bp.idPrefix}_${tier.suffix}",
            displayName = bp.displayName,
            emoji = bp.emoji,
            quantLabel = "QNN 2.28 · ${tier.suffix}",
            fileSizeBytes = bp.approxBytes,
            fileName = fileName,
            downloadUrl = "https://huggingface.co/xororz/sd-qnn/resolve/main/$fileName?download=true",
            huggingFaceRepo = "xororz/sd-qnn",
            summaryTr = bp.summaryTr,
            summaryEn = bp.summaryEn,
            defaultSteps = bp.steps,
            defaultCfg = bp.cfg,
            defaultSampler = "dpm++2m",
            accelerator = ImageAccelerator.NPU_QNN,
            npuTierSuffix = tier.suffix
        )
    }

    fun findById(id: String?): ImageCatalogModel? {
        if (id.isNullOrBlank()) return null
        models.find { it.id == id }?.let { return it }
        QnnChipTier.entries.forEach { tier ->
            npuModelsForTier(tier).find { it.id == id }?.let { return it }
        }
        return null
    }
}
