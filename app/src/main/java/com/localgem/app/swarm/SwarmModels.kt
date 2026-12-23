package com.localgem.app.swarm

import com.localgem.app.cloud.AiProfileOrganizer
import com.localgem.app.data.AiProfileEntity
import com.localgem.app.models.RouteCategory
import com.localgem.app.web.WebSource
import java.util.UUID

enum class SwarmMode(
    val emoji: String,
    val titleTr: String,
    val titleEn: String,
    val descTr: String,
    val descEn: String
) {
    PARALLEL_COUNCIL(
        emoji = "⚡",
        titleTr = "Paralel Konsey",
        titleEn = "Parallel Council",
        descTr = "Tüm uzman AI'lar aynı anda çalışıp panoya yazar, Koordinatör en iyi ortak yanıtı sentezler.",
        descEn = "All specialist AIs work simultaneously on the board, then the Coordinator synthesizes the best unified answer."
    ),
    SEQUENTIAL_PIPELINE(
        emoji = "🔗",
        titleTr = "Sıralı Zincir",
        titleEn = "Relay Pipeline",
        descTr = "Her AI kendisinden önceki ajanın çıktısını okuyarak adım adım geliştirir (Planla → Üret → Denetle → Final).",
        descEn = "Each AI reads prior agents' outputs and builds upon them step by step (Plan → Build → Review → Final)."
    ),
    DEBATE_CONSENSUS(
        emoji = "⚖️",
        titleTr = "Tartışma (2 Tur)",
        titleEn = "2-Round Debate",
        descTr = "1. Turda bağımsız fikirler, 2. Turda birbirlerinin yanıtlarını eleştirip geliştirme, finalde ortak karar.",
        descEn = "Round 1: independent takes; Round 2: peers critique & refine each other's posts; Final: Coordinator verdict."
    );

    fun title(isEnglish: Boolean): String = if (isEnglish) titleEn else titleTr
    fun desc(isEnglish: Boolean): String = if (isEnglish) descEn else descTr
}

enum class SwarmPreset(
    val emoji: String,
    val titleTr: String,
    val titleEn: String,
    val descTr: String,
    val descEn: String,
    val defaultMode: SwarmMode
) {
    CODING_SQUAD(
        emoji = "💻",
        titleTr = "Yazılım Takımı",
        titleEn = "Coding Squad",
        descTr = "Mimar + Kodlayıcı + Hata Denetçisi + Baş Koordinatör",
        descEn = "Architect + Coder + Bug Reviewer + Coordinator",
        defaultMode = SwarmMode.SEQUENTIAL_PIPELINE
    ),
    RESEARCH_COUNCIL(
        emoji = "🌐",
        titleTr = "Araştırma Konseyi",
        titleEn = "Research Council",
        descTr = "Araştırmacı + Eleştirmen + Stratejist + Baş Koordinatör",
        descEn = "Researcher + Critic + Strategist + Coordinator",
        defaultMode = SwarmMode.PARALLEL_COUNCIL
    ),
    CREATIVE_STUDIO(
        emoji = "✨",
        titleTr = "Yaratıcı & Serbest",
        titleEn = "Creative & Open",
        descTr = "Fikir Üretici + Yazar + Editör + Baş Koordinatör",
        descEn = "Ideator + Writer + Editor + Coordinator",
        defaultMode = SwarmMode.DEBATE_CONSENSUS
    ),
    CUSTOM_TEAM(
        emoji = "🛠️",
        titleTr = "Özel Takım",
        titleEn = "Custom Team",
        descTr = "Kendi AI'larını ve özel rollerini özgürce seç",
        descEn = "Pick your own AIs and custom agent roles freely",
        defaultMode = SwarmMode.PARALLEL_COUNCIL
    );

    fun title(isEnglish: Boolean): String = if (isEnglish) titleEn else titleTr
    fun desc(isEnglish: Boolean): String = if (isEnglish) descEn else descTr
}

enum class SwarmAgentStatus {
    WAITING,
    RUNNING,
    DONE,
    ERROR
}

data class SwarmMemberConfig(
    val id: String = UUID.randomUUID().toString(),
    val profileId: String,
    val roleTitle: String,
    val roleEmoji: String,
    val roleInstruction: String,
    val isCoordinator: Boolean = false
)

data class SwarmBoardEntry(
    val entryId: String = UUID.randomUUID().toString(),
    val memberId: String,
    val nickname: String,
    val emoji: String,
    val roleTitle: String,
    val roleEmoji: String,
    val modelLabel: String,
    val isCloud: Boolean,
    val round: Int,
    val isFinalSynthesis: Boolean = false,
    val status: SwarmAgentStatus = SwarmAgentStatus.WAITING,
    val rawText: String = "",
    val errorMessage: String? = null,
    val elapsedMs: Long = 0L,
    val tokensPerSec: Float = 0f
)

data class SwarmUiState(
    val selectedPreset: SwarmPreset = SwarmPreset.CODING_SQUAD,
    val mode: SwarmMode = SwarmMode.PARALLEL_COUNCIL,
    val members: List<SwarmMemberConfig> = emptyList(),
    val useWebResearch: Boolean = false,
    val isRunning: Boolean = false,
    val phaseLabel: String? = null,
    val webSources: List<WebSource> = emptyList(),
    val boardEntries: List<SwarmBoardEntry> = emptyList(),
    val lastTaskPrompt: String = "",
    val errorText: String? = null,
    // Off-device GitHub Repository Workspace
    val githubUsername: String = "",
    val hasGitHubToken: Boolean = false,
    val githubRepos: List<GitHubRepoSummary> = emptyList(),
    val attachedRepo: String = "",
    val attachedBranch: String = "",
    val availableBranches: List<String> = emptyList(),
    val repoDescription: String = "",
    val repoIsPrivate: Boolean = false,
    val repoFilePaths: List<String> = emptyList(),
    val selectedRepoFiles: Set<String> = emptySet(),
    val lastRunFetchedFiles: List<String> = emptyList(),
    val isLoadingGitHub: Boolean = false,
    val githubError: String? = null,
    val proposedEdits: List<GitHubProposedFileEdit> = emptyList(),
    val isPushingPr: Boolean = false,
    val lastPrResult: GitHubPrResult? = null
)

/**
 * Automatic Swarm team builder & collaborative Swarm Board prompt formatter.
 */
object SwarmTeamBuilder {

    private data class RoleSlot(
        val emoji: String,
        val titleTr: String,
        val titleEn: String,
        val instructionTr: String,
        val instructionEn: String,
        val preferredCategories: List<RouteCategory>,
        val isCoordinator: Boolean = false
    )

    private fun slotsForPreset(preset: SwarmPreset): List<RoleSlot> = when (preset) {
        SwarmPreset.CODING_SQUAD -> listOf(
            RoleSlot(
                emoji = "📐",
                titleTr = "Sistem Mimarı",
                titleEn = "System Architect",
                instructionTr = "Görevi net mimari adımlara, veri yapılarına, kenar durumlara ve tasarım kararlarına böl. Kısa ve somut plan üret.",
                instructionEn = "Break the task into a clear architecture, data structures, edge cases, and concrete design plan.",
                preferredCategories = listOf(RouteCategory.REASONING, RouteCategory.CODE)
            ),
            RoleSlot(
                emoji = "💻",
                titleTr = "Kıdemli Kodlayıcı",
                titleEn = "Senior Coder",
                instructionTr = "Temiz, eksiksiz, doğrudan çalışan ve üretime hazır kod yaz. Yer tutucu bırakma.",
                instructionEn = "Write clean, complete, production-ready code with no placeholders.",
                preferredCategories = listOf(RouteCategory.CODE, RouteCategory.REASONING)
            ),
            RoleSlot(
                emoji = "🔍",
                titleTr = "Denetçi & Testçi",
                titleEn = "Reviewer & Debugger",
                instructionTr = "Önerilen çözümü hata, performans, güvenlik ve bellek açısından incele; somut düzeltmeler ve test senaryoları ekle.",
                instructionEn = "Audit the solution for bugs, edge cases, performance, and security; provide concrete fixes and test cases.",
                preferredCategories = listOf(RouteCategory.REASONING, RouteCategory.CODE, RouteCategory.FAST)
            ),
            RoleSlot(
                emoji = "👑",
                titleTr = "Baş Koordinatör",
                titleEn = "Lead Coordinator",
                instructionTr = "Takımdaki tüm uzmanların çıktılarını birleştirerek çelişkileri gider ve kullanıcıya tek, kusursuz, eksiksiz nihai çözümü sun.",
                instructionEn = "Synthesize all specialists' outputs, resolve any contradictions, and deliver one cohesive, complete final solution.",
                preferredCategories = listOf(RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.RESEARCH),
                isCoordinator = true
            )
        )

        SwarmPreset.RESEARCH_COUNCIL -> listOf(
            RoleSlot(
                emoji = "🌐",
                titleTr = "Araştırmacı",
                titleEn = "Deep Researcher",
                instructionTr = "Konuyu kapsamlı veriler, olgular, örnekler ve varsa web kaynaklarıyla derinlemesine incele.",
                instructionEn = "Investigate the topic thoroughly with facts, concrete details, and available web sources.",
                preferredCategories = listOf(RouteCategory.RESEARCH, RouteCategory.REASONING, RouteCategory.GENERAL)
            ),
            RoleSlot(
                emoji = "⚖️",
                titleTr = "Eleştirmen",
                titleEn = "Critical Analyst",
                instructionTr = "Karşıt görüşleri, gizli riskleri, eksik varsayımları ve alternatif yaklaşımları açıkça ortaya koy.",
                instructionEn = "Surface counterarguments, hidden risks, missing assumptions, and alternative viewpoints objectively.",
                preferredCategories = listOf(RouteCategory.REASONING, RouteCategory.UNCENSORED)
            ),
            RoleSlot(
                emoji = "🧭",
                titleTr = "Stratejist",
                titleEn = "Strategist",
                instructionTr = "Pratik, uygulanabilir eylem adımları ve net öneriler çıkar.",
                instructionEn = "Distill practical, actionable recommendations and clear next steps.",
                preferredCategories = listOf(RouteCategory.GENERAL, RouteCategory.FAST, RouteCategory.RESEARCH)
            ),
            RoleSlot(
                emoji = "👑",
                titleTr = "Baş Koordinatör",
                titleEn = "Chief Synthesizer",
                instructionTr = "Araştırma, eleştiri ve strateji notlarını tek bir net, dengeli ve iyi yapılandırılmış nihai raporda birleştir.",
                instructionEn = "Unify research, critique, and strategy into one crisp, balanced, well-structured final report.",
                preferredCategories = listOf(RouteCategory.RESEARCH, RouteCategory.REASONING, RouteCategory.GENERAL),
                isCoordinator = true
            )
        )

        SwarmPreset.CREATIVE_STUDIO -> listOf(
            RoleSlot(
                emoji = "💡",
                titleTr = "Fikir Üretici",
                titleEn = "Idea Spark",
                instructionTr = "Sıradışı, çarpıcı ve özgün fikirler, konseptler veya olay örgüleri üret.",
                instructionEn = "Generate original, vivid, and unexpected concepts, hooks, and angles.",
                preferredCategories = listOf(RouteCategory.CREATIVE, RouteCategory.UNCENSORED)
            ),
            RoleSlot(
                emoji = "✍️",
                titleTr = "Ana Yazar",
                titleEn = "Lead Writer",
                instructionTr = "Güçlü üslup, akıcı anlatım ve zengin detaylarla metni oluştur.",
                instructionEn = "Craft compelling, expressive prose with strong voice and vivid detail.",
                preferredCategories = listOf(RouteCategory.UNCENSORED, RouteCategory.CREATIVE, RouteCategory.GENERAL)
            ),
            RoleSlot(
                emoji = "🎬",
                titleTr = "Editör",
                titleEn = "Editor",
                instructionTr = "Akıcılığı, tempoyu ve tutarlılığı iyileştir; zayıf bölümleri güçlendir.",
                instructionEn = "Sharpen pacing, clarity, and impact; strengthen any weak spots.",
                preferredCategories = listOf(RouteCategory.CREATIVE, RouteCategory.FAST, RouteCategory.GENERAL)
            ),
            RoleSlot(
                emoji = "👑",
                titleTr = "Baş Koordinatör",
                titleEn = "Creative Director",
                instructionTr = "En güçlü fikirleri ve düzenlemeleri tek bir cilalanmış, akıcı nihai eserde birleştir.",
                instructionEn = "Combine the strongest ideas and edits into one polished, cohesive final piece.",
                preferredCategories = listOf(RouteCategory.CREATIVE, RouteCategory.UNCENSORED, RouteCategory.GENERAL),
                isCoordinator = true
            )
        )

        SwarmPreset.CUSTOM_TEAM -> listOf(
            RoleSlot(
                emoji = "⚡",
                titleTr = "Uzman 1",
                titleEn = "Specialist 1",
                instructionTr = "Görevi kendi güçlü yönlerinle analiz edip net bir çözüm sun.",
                instructionEn = "Analyze the task using your strengths and propose a clear solution.",
                preferredCategories = listOf(RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.GENERAL)
            ),
            RoleSlot(
                emoji = "🔍",
                titleTr = "Uzman 2",
                titleEn = "Specialist 2",
                instructionTr = "Farklı bir açıdan yaklaşarak alternatifler, eksikler ve geliştirmeler öner.",
                instructionEn = "Approach from a fresh angle, surfacing alternatives, gaps, and improvements.",
                preferredCategories = listOf(RouteCategory.UNCENSORED, RouteCategory.CREATIVE, RouteCategory.RESEARCH)
            ),
            RoleSlot(
                emoji = "👑",
                titleTr = "Baş Koordinatör",
                titleEn = "Lead Coordinator",
                instructionTr = "Tüm uzman katkılarını birleştirip tek, eksiksiz ve net nihai yanıtı üret.",
                instructionEn = "Merge all specialist contributions into one complete, decisive final answer.",
                preferredCategories = listOf(RouteCategory.REASONING, RouteCategory.GENERAL, RouteCategory.CODE),
                isCoordinator = true
            )
        )
    }

    /**
     * Automatically picks the best installed AI profiles for each role in the preset.
     * Prefers distinct profiles across roles and prioritizes Cloud API profiles for fast parallel execution.
     */
    fun autoBuildTeam(
        preset: SwarmPreset,
        installedProfiles: List<AiProfileEntity>,
        isEnglish: Boolean = false
    ): List<SwarmMemberConfig> {
        if (installedProfiles.isEmpty()) return emptyList()
        val slots = slotsForPreset(preset)
        val usedIds = mutableSetOf<String>()

        return slots.map { slot ->
            val picked = pickBestProfile(installedProfiles, slot.preferredCategories, usedIds)
            usedIds.add(picked.id)
            SwarmMemberConfig(
                id = UUID.randomUUID().toString(),
                profileId = picked.id,
                roleTitle = if (isEnglish) slot.titleEn else slot.titleTr,
                roleEmoji = slot.emoji,
                roleInstruction = if (isEnglish) slot.instructionEn else slot.instructionTr,
                isCoordinator = slot.isCoordinator
            )
        }
    }

    private fun pickBestProfile(
        profiles: List<AiProfileEntity>,
        preferredCategories: List<RouteCategory>,
        usedIds: Set<String>
    ): AiProfileEntity {
        return profiles.maxBy { profile ->
            val cats = profile.categories()
            var score = 0
            preferredCategories.forEachIndexed { idx, cat ->
                val matches = cat in cats || (cat == RouteCategory.UNCENSORED && AiProfileOrganizer.isUncensoredProfile(profile))
                if (matches) {
                    score += (preferredCategories.size - idx) * 20
                }
            }
            // Prefer variety so different AIs collaborate rather than duplicating the same model
            if (profile.id !in usedIds) score += 25
            // Cloud APIs run in parallel with 0 local RAM usage, great for multi-AI Swarm
            if (profile.isCloudApi()) score += 8
            score
        }
    }

    fun buildWorkerSystemPrompt(
        baseSystemPrompt: String,
        member: SwarmMemberConfig,
        isEnglish: Boolean
    ): String {
        val roleBlock = if (isEnglish) {
            """
            You are collaborating inside a multi-AI Swarm team as: ${member.roleEmoji} ${member.roleTitle}.
            Your role objective: ${member.roleInstruction}
            Rules:
            - Respond in the same language as the user's task.
            - Be concise, structured, and high-signal so your teammates and the Coordinator can build on your work.
            - Focus specifically on your assigned role rather than repeating everything generically.
            """.trimIndent()
        } else {
            """
            Bir çoklu-AI Swarm (takım) çalışmasında şu roldesin: ${member.roleEmoji} ${member.roleTitle}.
            Rol görevin: ${member.roleInstruction}
            Kurallar:
            - Kullanıcının görev diliyle aynı dilde yanıt ver.
            - Takım arkadaşlarının ve Koordinatörün faydalanabilmesi için net, yapılandırılmış ve yüksek değerli katkı sun.
            - Genel tekrar yerine özellikle kendi rolünün uzmanlığına odaklan.
            """.trimIndent()
        }
        return if (baseSystemPrompt.isBlank()) roleBlock else "$baseSystemPrompt\n\n$roleBlock"
    }

    fun buildWorkerUserPrompt(
        taskPrompt: String,
        webContext: String?,
        priorBoardPosts: List<SwarmBoardEntry>,
        round: Int,
        mode: SwarmMode,
        isEnglish: Boolean,
        repoContext: String? = null
    ): String {
        val sb = StringBuilder()
        sb.append(if (isEnglish) "### USER TASK\n" else "### KULLANICI GÖREVİ\n")
        sb.append(taskPrompt.trim()).append("\n")

        if (!repoContext.isNullOrBlank()) {
            sb.append("\n").append(repoContext.trim()).append("\n")
        }

        if (!webContext.isNullOrBlank()) {
            sb.append("\n").append(webContext.trim()).append("\n")
        }

        if (priorBoardPosts.isNotEmpty()) {
            sb.append(
                if (isEnglish) "\n### SHARED SWARM BOARD (TEAMMATES' OUTPUTS)\n"
                else "\n### ORTAK SWARM PANOSU (TAKIM ARKADAŞLARININ ÇIKTILARI)\n"
            )
            priorBoardPosts.forEach { post ->
                val clean = post.rawText.trim().take(2800)
                if (clean.isNotBlank()) {
                    sb.append("\n[${post.roleEmoji} ${post.roleTitle} — ${post.nickname} (Tur ${post.round})]:\n")
                    sb.append(clean).append("\n")
                }
            }
            sb.append("\n")
            sb.append(
                when {
                    mode == SwarmMode.DEBATE_CONSENSUS && round >= 2 -> if (isEnglish) {
                        "### ROUND $round DEBATE INSTRUCTION\nReview your teammates' Round 1 posts above. Point out any flaws or blind spots, adopt strong points you agree with, and present your refined contribution."
                    } else {
                        "### TUR $round TARTIŞMA YÖNERGESİ\nYukarıdaki 1. Tur takım çıktılarını incele. Hataları veya eksik noktaları belirt, katıldığın güçlü fikirleri geliştirerek güncellenmiş katkını sun."
                    }
                    else -> if (isEnglish) {
                        "### COLLABORATION INSTRUCTION\nBuild directly upon the Swarm Board outputs above according to your role."
                    } else {
                        "### İŞ BİRLİĞİ YÖNERGESİ\nYukarıdaki ortak pano çıktılarını temel alarak kendi rolüne göre çözümü bir sonraki aşamaya taşı."
                    }
                }
            )
        }
        return sb.toString()
    }

    fun buildCoordinatorSystemPrompt(
        baseSystemPrompt: String,
        coordinator: SwarmMemberConfig,
        isEnglish: Boolean
    ): String {
        val synthBlock = if (isEnglish) {
            """
            You are the ${coordinator.roleEmoji} ${coordinator.roleTitle} (Lead Coordinator) of a multi-AI Swarm team.
            Objective: ${coordinator.roleInstruction}
            Rules:
            - Read every specialist's post from the Swarm Board carefully.
            - Combine the strongest insights, resolve any contradictions, fix errors spotted by reviewers, and produce ONE authoritative, ready-to-use final answer.
            - If a remote GitHub repository is attached and code edits are required, include the final complete updated files inside ```file:<relative/path> ... ``` blocks so they can be pushed as a Pull Request.
            - Write in the user's language using clean Markdown. Do not say "As an AI"; speak directly as the unified team answer.
            """.trimIndent()
        } else {
            """
            Bir çoklu-AI Swarm takımının ${coordinator.roleEmoji} ${coordinator.roleTitle} (Baş Koordinatör) rolündesin.
            Görevin: ${coordinator.roleInstruction}
            Kurallar:
            - Ortak Swarm Panosundaki tüm uzmanların çıktılarını dikkatle değerlendir.
            - En güçlü fikirleri birleştir, çelişkileri çöz, denetçinin bulduğu hataları düzelt ve kullanıcıya TEK, eksiksiz, doğrudan kullanılabilir nihai cevabı üret.
            - Uzak bir GitHub reposu bağlıysa ve kod değişikliği gerekiyorsa, son güncel dosyaların tam içeriğini ```file:<goreli/yol> ... ``` blokları içinde ver (böylece tek tıkla Pull Request açılabilir).
            - Kullanıcının dilinde temiz Markdown ile yanıt ver.
            """.trimIndent()
        }
        return if (baseSystemPrompt.isBlank()) synthBlock else "$baseSystemPrompt\n\n$synthBlock"
    }

    fun buildCoordinatorUserPrompt(
        taskPrompt: String,
        webContext: String?,
        allWorkerPosts: List<SwarmBoardEntry>,
        isEnglish: Boolean,
        repoContext: String? = null
    ): String {
        val sb = StringBuilder()
        sb.append(if (isEnglish) "### ORIGINAL USER TASK\n" else "### ASIL KULLANICI GÖREVİ\n")
        sb.append(taskPrompt.trim()).append("\n")

        if (!repoContext.isNullOrBlank()) {
            sb.append("\n").append(repoContext.trim()).append("\n")
        }

        if (!webContext.isNullOrBlank()) {
            sb.append("\n").append(webContext.trim()).append("\n")
        }

        sb.append(
            if (isEnglish) "\n### SWARM BOARD CONTRIBUTIONS\n"
            else "\n### SWARM PANOSU UZMAN KATKILARI\n"
        )
        allWorkerPosts.forEach { post ->
            if (post.status == SwarmAgentStatus.DONE && post.rawText.isNotBlank()) {
                val clean = post.rawText.trim().take(3200)
                sb.append("\n---\n[${post.roleEmoji} ${post.roleTitle} · ${post.nickname} · Tur ${post.round}]\n")
                sb.append(clean).append("\n")
            }
        }
        sb.append(
            if (isEnglish) "\n---\nNow synthesize the final, complete, cohesive answer for the user."
            else "\n---\nŞimdi yukarıdaki tüm takım çıktılarını sentezleyerek kullanıcı için tek, kusursuz nihai yanıtı yaz."
        )
        return sb.toString()
    }

    fun buildFullTranscriptMarkdown(
        taskPrompt: String,
        entries: List<SwarmBoardEntry>,
        isEnglish: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append(if (isEnglish) "# 🐝 LocalGem Swarm Report\n\n" else "# 🐝 LocalGem Swarm Raporu\n\n")
        sb.append(if (isEnglish) "**Task:** " else "**Görev:** ").append(taskPrompt.trim()).append("\n\n")
        entries.forEach { e ->
            val badge = if (e.isFinalSynthesis) {
                if (isEnglish) "FINAL SYNTHESIS" else "NİHAİ SENTEZ"
            } else {
                if (isEnglish) "Round ${e.round}" else "Tur ${e.round}"
            }
            sb.append("## ${e.roleEmoji} ${e.roleTitle} (${e.emoji} ${e.nickname}) — $badge\n\n")
            if (e.status == SwarmAgentStatus.ERROR) {
                sb.append("_Hata: ${e.errorMessage ?: "Bilinmeyen hata"}_\n\n")
            } else {
                sb.append(e.rawText.trim()).append("\n\n")
            }
        }
        return sb.toString().trim()
    }
}
