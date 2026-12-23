package com.localgem.app.image

import android.os.Build

/**
 * Qualcomm QNN Hexagon NPU package tiers matching Local Dream (xororz/sd-qnn):
 * - GEN2_PLUS ("8gen2"): Snapdragon 8 Gen 2 / 8 Gen 3 / 8 Elite / 8 Gen 5 (Hexagon v73+)
 * - GEN1 ("8gen1"): Snapdragon 8 Gen 1 / 8+ Gen 1 (Hexagon v69)
 * - MIN ("min"): Snapdragon 865 / 870 / 888 / 7+ Gen 2 & 3 (Hexagon v68)
 */
enum class QnnChipTier(
    val suffix: String,
    val labelTr: String,
    val labelEn: String
) {
    GEN2_PLUS("8gen2", "8 Gen 2 / 3 / Elite (v73+)", "8 Gen 2 / 3 / Elite (v73+)"),
    GEN1("8gen1", "8 Gen 1 / 8+ Gen 1 (v69)", "8 Gen 1 / 8+ Gen 1 (v69)"),
    MIN("min", "SD 865–888 / 7+ Gen (v68)", "SD 865–888 / 7+ Gen (v68)");

    fun label(isEnglish: Boolean): String = if (isEnglish) labelEn else labelTr
}

data class NpuHardwareInfo(
    val socLabel: String,
    val isQualcommSnapdragon: Boolean,
    val recommendedTier: QnnChipTier,
    val statusTr: String,
    val statusEn: String
) {
    fun status(isEnglish: Boolean): String = if (isEnglish) statusEn else statusTr
}

/**
 * Detects Android SoC / NPU capabilities at runtime to recommend the right
 * Local Dream-compatible Qualcomm QNN NPU tier or universal CPU GGUF models.
 */
object NpuHardwareDetector {

    fun detectCurrentDevice(): NpuHardwareInfo {
        val socMfg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.orEmpty()
        } else ""
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else ""
        val hardware = Build.HARDWARE.orEmpty()
        val board = Build.BOARD.orEmpty()
        return classifyHardware(socMfg, socModel, hardware, board)
    }

    /**
     * Pure classifier for unit testing across Qualcomm, MediaTek, Exynos, and Tensor SoCs.
     */
    fun classifyHardware(
        socManufacturer: String,
        socModel: String,
        hardware: String,
        board: String
    ): NpuHardwareInfo {
        val combined = "$socManufacturer $socModel $hardware $board".lowercase()
        val prettySoc = listOf(socManufacturer.trim(), socModel.trim())
            .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            .joinToString(" ")
            .ifBlank { hardware.ifBlank { "ARM64" } }

        val isSnapdragon = listOf("qualcomm", "qti", "qcom", "snapdragon", "sm8", "sm7", "sdm", "kalama", "pineapple", "sun", "taro", "lahaina", "kona")
            .any { it in combined }

        if (!isSnapdragon) {
            return NpuHardwareInfo(
                socLabel = prettySoc,
                isQualcommSnapdragon = false,
                recommendedTier = QnnChipTier.MIN,
                statusTr = "Snapdragon dışı çip algılandı ($prettySoc) — Tüm cihazlarda çalışan CPU (GGUF) modelleri önerilir.",
                statusEn = "Non-Snapdragon SoC detected ($prettySoc) — Universal CPU (GGUF) models are recommended."
            )
        }

        // Snapdragon 8 Gen 2 (SM8550/kalama), 8 Gen 3 (SM8650/pineapple), 8s Gen 3 (SM8635),
        // 8 Elite (SM8750/sun), 8 Gen 5 / 8 Elite Gen 5/6 (SM8850/SM8950)
        val isGen2Plus = listOf(
            "sm8550", "sm8650", "sm8635", "sm8750", "sm8735", "sm8850", "sm8950", "sm8975",
            "kalama", "pineapple", "sun", "pakala", "canoe", "8 gen 2", "8 gen 3", "8 elite", "8 gen 5"
        ).any { it in combined }

        val isGen1 = listOf("sm8450", "sm8475", "taro", "cape", "8 gen 1", "8+ gen 1").any { it in combined }

        return when {
            isGen2Plus -> NpuHardwareInfo(
                socLabel = prettySoc,
                isQualcommSnapdragon = true,
                recommendedTier = QnnChipTier.GEN2_PLUS,
                statusTr = "Qualcomm Hexagon NPU (v73+) uyumlu! Önerilen QNN paketi: 8gen2 ($prettySoc).",
                statusEn = "Qualcomm Hexagon NPU (v73+) compatible! Recommended QNN tier: 8gen2 ($prettySoc)."
            )
            isGen1 -> NpuHardwareInfo(
                socLabel = prettySoc,
                isQualcommSnapdragon = true,
                recommendedTier = QnnChipTier.GEN1,
                statusTr = "Qualcomm Hexagon NPU (v69) uyumlu! Önerilen QNN paketi: 8gen1 ($prettySoc).",
                statusEn = "Qualcomm Hexagon NPU (v69) compatible! Recommended QNN tier: 8gen1 ($prettySoc)."
            )
            else -> NpuHardwareInfo(
                socLabel = prettySoc,
                isQualcommSnapdragon = true,
                recommendedTier = QnnChipTier.MIN,
                statusTr = "Qualcomm Snapdragon NPU algılandı ($prettySoc). Önerilen QNN paketi: min (v68).",
                statusEn = "Qualcomm Snapdragon NPU detected ($prettySoc). Recommended QNN tier: min (v68)."
            )
        }
    }
}
