package com.localgem.app.image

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
    val defaultSteps: Int,
    val defaultCfg: Float,
    val defaultWidth: Int = 512,
    val defaultHeight: Int = 512,
    val defaultSampler: String = "euler_a"
) {
    fun sizeGbFormatted(): String = String.format("%.2f GB", fileSizeBytes / 1_000_000_000.0)
}

/**
 * Curated On-Device Stable Diffusion GGUF Models verified on Hugging Face
 * and tuned for Xiaomi 13 Pro (Snapdragon 8 Gen 2, 12 GB RAM).
 */
object ImageModelCatalog {

    val models: List<ImageCatalogModel> = listOf(
        ImageCatalogModel(
            id = "sd_v21_turbo_q4",
            displayName = "SD 2.1 Turbo (Hızlı)",
            emoji = "⚡",
            quantLabel = "Q4_0",
            fileSizeBytes = 2_185_459_424L,
            fileName = "stable-diffusion-v2-1-turbo-Q4_0.gguf",
            downloadUrl = "https://huggingface.co/gpustack/stable-diffusion-v2-1-turbo-GGUF/resolve/main/stable-diffusion-v2-1-turbo-Q4_0.gguf?download=true",
            huggingFaceRepo = "gpustack/stable-diffusion-v2-1-turbo-GGUF",
            summaryTr = "Başlangıç için en hızlı yerel görsel modeli! Sadece 2-4 adımda, 512×512 çözünürlükte çevrimdışı ve sansürsüz çizim.",
            defaultSteps = 4,
            defaultCfg = 1.0f,
            defaultSampler = "euler_a"
        ),
        ImageCatalogModel(
            id = "sdxl_turbo_q4",
            displayName = "SDXL Turbo (Yüksek Kalite)",
            emoji = "✨",
            quantLabel = "Q4_0",
            fileSizeBytes = 2_710_150_176L,
            fileName = "sdxl_turbo-q4_0.gguf",
            downloadUrl = "https://huggingface.co/FraserB-dev/sdxl-turbo-gguf/resolve/main/sdxl_turbo-q4_0.gguf?download=true",
            huggingFaceRepo = "FraserB-dev/sdxl-turbo-gguf",
            summaryTr = "Snapdragon 8 Gen 2 üzerinde ~2.1 GB RAM ile test edilmiş SDXL Turbo! 1-4 adımda yüksek kaliteli offline görseller.",
            defaultSteps = 2,
            defaultCfg = 1.0f,
            defaultSampler = "euler_a"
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
            summaryTr = "En hafif offline SD 1.5 (sadece 1.57 GB). Negatif istem ve klasik CFG 7.0 ile tam kontrol.",
            defaultSteps = 16,
            defaultCfg = 7.0f,
            defaultSampler = "euler_a"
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
            defaultSteps = 18,
            defaultCfg = 7.0f,
            defaultSampler = "euler_a"
        )
    )
}
