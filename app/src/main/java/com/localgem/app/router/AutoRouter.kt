package com.localgem.app.router

import com.localgem.app.data.AiProfileEntity
import com.localgem.app.models.RouteCategory
import com.localgem.app.safety.DeviceTelemetry
import com.localgem.app.safety.ThermalState

data class ClassificationResult(
    val category: RouteCategory,
    val confidencePercent: Int,
    val reasonTr: String
)

data class RoutingDecision(
    val selectedProfile: AiProfileEntity,
    val detectedCategory: RouteCategory,
    val wasThermalOrRamDowngraded: Boolean,
    val badgeTextTr: String
)

/**
 * Zero-RAM-overhead Turkish & English Intent Router.
 *
 * Classifies each user message in <1 ms (no extra router model needed in RAM!)
 * and selects the best installed nicknamed AI profile, automatically downgrading to a
 * cool 3B/4B profile when Mi 13 Pro is warm or RAM is tight.
 */
object AutoRouter {

    private val codeKeywords = listOf(
        "kod", "kodu", "yazılım", "python", "kotlin", "java", "c++", "cpp", "rust", "javascript",
        "typescript", "html", "css", "sql", "bash", "shell", "linux", "android", "gradle",
        "hata", "bug", "debug", "stacktrace", "exception", "api", "json", "regex", "fonksiyon",
        "script", "betik", "derle", "compile", "docker", "git", "algoritma", "class ", "fun ",
        "def ", "import ", "const ", "select ", "chmod", "adb", "magisk", "root", "kernel"
    )

    private val reasoningKeywords = listOf(
        "hesapla", "matematik", "denklem", "integral", "türev", "olasılık", "mantık", "kanıtla",
        "ispat", "analiz et", "karşılaştır", "adım adım", "neden", "felsefe", "strateji",
        "problem", "çöz", "formül", "fizik", "kimya", "ekonomi", "teorem", "calculate",
        "prove", "solve", "equation", "reasoning", "step by step", "compare", "tradeoff",
        "optimize", "karmaşıklık", "big o"
    )

    private val creativeKeywords = listOf(
        "hikaye", "öykü", "roman", "senaryo", "şiir", "şarkı", "masal", "karakter", "diyalog",
        "rol yap", "roleplay", "yazı yaz", "makale", "kompozisyon", "kurgu", "hayal et",
        "betimle", "espri", "fıkra", "yaratıcı", "story", "poem", "script", "novel",
        "creative", "write a", "imagine", "fiction", "dialogue", "fantasy"
    )

    private val fastKeywords = listOf(
        "kısaca", "özetle", "çevir", "tercüme", "türkçesi", "ingilizcesi", "nedir", "kimdir",
        "kaçtır", "ne zaman", "selam", "merhaba", "naber", "günaydın", "iyi geceler",
        "teşekkür", "sağol", "translate", "summarize", "tldr", "hello", "hi", "hey", "define"
    )

    private val researchKeywords = listOf(
        "araştır", "kaynak", "detaylı rapor", "haber", "güncel", "makale özet", "wikipedia",
        "karşılaştırma tablosu", "literatür", "belge", "research", "sources", "deep dive",
        "latest news", "report", "citations", "http://", "https://"
    )

    private val uncensoredKeywords = listOf(
        "sansürsüz", "filtresiz", "kısıtlamasız", "açık açık", "uncensored", "unfiltered"
    )

    fun classifyPrompt(prompt: String): ClassificationResult {
        val text = prompt.trim()
        val lower = text.lowercase()

        var codeScore = 0
        var reasonScore = 0
        var creativeScore = 0
        var fastScore = 0
        var researchScore = 0
        var uncensoredScore = 0

        // Strong structural signals for code
        if (text.contains("```") || text.contains("->") || text.contains("::") ||
            Regex("""[{};]\s*$""").containsMatchIn(text) ||
            Regex("""\b(fun|def|func|class|struct|SELECT|INSERT|curl|sudo|adb)\b""").containsMatchIn(text)
        ) {
            codeScore += 5
        }

        // Math / formula signals
        if (Regex("""\d+\s*[\+\-\*/\^=]\s*\d+""").containsMatchIn(text) ||
            text.contains("∑") || text.contains("∫") || text.contains("√")
        ) {
            reasonScore += 4
        }

        for (kw in codeKeywords) if (lower.contains(kw)) codeScore += 2
        for (kw in reasoningKeywords) if (lower.contains(kw)) reasonScore += 2
        for (kw in creativeKeywords) if (lower.contains(kw)) creativeScore += 2
        for (kw in fastKeywords) if (lower.contains(kw)) fastScore += 2
        for (kw in researchKeywords) if (lower.contains(kw)) researchScore += 2
        for (kw in uncensoredKeywords) if (lower.contains(kw)) uncensoredScore += 3

        // Short casual prompts favor FAST unless technical/math/research/uncensored
        if (text.length <= 42 && codeScore == 0 && reasonScore == 0 && creativeScore == 0 && researchScore == 0 && uncensoredScore == 0) {
            fastScore += 3
        }

        val scores = listOf(
            RouteCategory.CODE to codeScore,
            RouteCategory.REASONING to reasonScore,
            RouteCategory.UNCENSORED to uncensoredScore,
            RouteCategory.CREATIVE to creativeScore,
            RouteCategory.RESEARCH to researchScore,
            RouteCategory.FAST to fastScore
        ).sortedByDescending { it.second }

        val top = scores.first()
        val total = scores.sumOf { it.second }.coerceAtLeast(1)

        if (top.second < 2) {
            return ClassificationResult(
                category = RouteCategory.GENERAL,
                confidencePercent = 80,
                reasonTr = "Genel sohbet"
            )
        }

        val confidence = ((top.second.toFloat() / total.toFloat()) * 100f).toInt().coerceIn(55, 98)
        return ClassificationResult(
            category = top.first,
            confidencePercent = confidence,
            reasonTr = top.first.shortTr
        )
    }

    /**
     * Picks the best installed nicknamed AI profile for the prompt, respecting Mi 13 Pro
     * live thermal and RAM headroom so the phone never overheats or crashes SystemUI.
     */
    fun route(
        prompt: String,
        installedProfiles: List<AiProfileEntity>,
        telemetry: DeviceTelemetry?,
        systemReserveMb: Long,
        currentlyLoadedPath: String? = null
    ): RoutingDecision? {
        if (installedProfiles.isEmpty()) return null

        val classification = classifyPrompt(prompt)
        val isHot = telemetry != null &&
            (telemetry.thermalState == ThermalState.HOT || telemetry.thermalState == ThermalState.CRITICAL)
        val freeForModelMb = telemetry?.let { (it.availableRamMb - systemReserveMb).coerceAtLeast(0L) }
        val isRamTight = freeForModelMb != null && freeForModelMb < 4200L

        val matching = installedProfiles.filter { classification.category in it.categories() }
        val candidates = matching.ifEmpty {
            installedProfiles.filter { RouteCategory.GENERAL in it.categories() }
                .ifEmpty { installedProfiles }
        }

        // Prefer lighter model if thermal or RAM pressure is elevated
        if (isHot || isRamTight) {
            val lightMatch = candidates.filter { it.isLightweight() }
                .ifEmpty { installedProfiles.filter { it.isLightweight() } }
            if (lightMatch.isNotEmpty()) {
                val chosen = preferLoadedOrBest(lightMatch, currentlyLoadedPath, preferLargest = false)
                val guardWhy = if (isHot) "Sıcaklık koruması" else "RAM koruması"
                return RoutingDecision(
                    selectedProfile = chosen,
                    detectedCategory = classification.category,
                    wasThermalOrRamDowngraded = true,
                    badgeTextTr = "Otomatik ($guardWhy) → ${chosen.nickname}"
                )
            }
        }

        // Normal routing: for FAST pick lightest; for CODE/REASONING/CREATIVE/GENERAL pick strongest match
        val preferLargest = classification.category != RouteCategory.FAST
        val chosen = preferLoadedOrBest(candidates, currentlyLoadedPath, preferLargest)

        return RoutingDecision(
            selectedProfile = chosen,
            detectedCategory = classification.category,
            wasThermalOrRamDowngraded = false,
            badgeTextTr = "Otomatik → ${chosen.nickname} · ${classification.reasonTr}"
        )
    }

    private fun preferLoadedOrBest(
        pool: List<AiProfileEntity>,
        currentlyLoadedPath: String?,
        preferLargest: Boolean
    ): AiProfileEntity {
        if (pool.size == 1) return pool.first()
        // If an equally suitable model is already loaded in RAM, keep it to avoid reload delay!
        val sorted = if (preferLargest) {
            pool.sortedByDescending { it.paramBillions }
        } else {
            pool.sortedBy { it.paramBillions }
        }
        val best = sorted.first()
        if (!currentlyLoadedPath.isNullOrBlank()) {
            val alreadyLoaded = pool.firstOrNull {
                !it.isCloudApi() &&
                    it.localFilePath == currentlyLoadedPath &&
                    kotlin.math.abs(it.paramBillions - best.paramBillions) <= 1.2f
            }
            if (alreadyLoaded != null) return alreadyLoaded
        }
        return best
    }
}
