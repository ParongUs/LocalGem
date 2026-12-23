package com.localgem.app.swarm

import com.localgem.app.data.AiProfileEntity
import com.localgem.app.ui.components.splitThinkTags
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

data class SwarmAgentRunResult(
    val fullText: String,
    val elapsedMs: Long,
    val tokensPerSec: Float,
    val fallbackNickname: String? = null,
    val fallbackModelLabel: String? = null
)

interface SwarmProgressListener {
    fun onPhaseChanged(phaseLabel: String)
    fun onEntryUpserted(entry: SwarmBoardEntry)
}

/**
 * Multi-AI Swarm Orchestrator.
 *
 * - Runs Cloud API agents truly in parallel during PARALLEL_COUNCIL and DEBATE_CONSENSUS modes.
 * - Serializes Local GGUF agents strictly via a Mutex so devices NEVER load two local
 *   GGUF models into RAM simultaneously (protecting Android SystemUI from OOM).
 * - Supports 3 collaboration modes: PARALLEL_COUNCIL, SEQUENTIAL_PIPELINE, DEBATE_CONSENSUS.
 */
class SwarmOrchestrator(
    private val runAgent: suspend (
        profile: AiProfileEntity,
        systemPrompt: String,
        userPrompt: String,
        onToken: (String) -> Unit
    ) -> Result<SwarmAgentRunResult>
) {

    private val localEngineMutex = Mutex()

    suspend fun executeSwarm(
        taskPrompt: String,
        mode: SwarmMode,
        members: List<SwarmMemberConfig>,
        profilesById: Map<String, AiProfileEntity>,
        webContext: String?,
        isEnglish: Boolean,
        listener: SwarmProgressListener,
        repoContext: String? = null
    ): List<SwarmBoardEntry> = coroutineScope {
        val resolvedMembers = members.filter { profilesById.containsKey(it.profileId) }
        if (resolvedMembers.isEmpty()) return@coroutineScope emptyList()

        val coordinator = resolvedMembers.firstOrNull { it.isCoordinator } ?: resolvedMembers.last()
        val workers = resolvedMembers.filter { it.id != coordinator.id }
            .ifEmpty { listOf(coordinator) }

        val completedPosts = mutableListOf<SwarmBoardEntry>()
        val postsMutex = Mutex()

        suspend fun runSingleMember(
            member: SwarmMemberConfig,
            round: Int,
            priorPosts: List<SwarmBoardEntry>,
            isFinalSynthesis: Boolean
        ): SwarmBoardEntry {
            val profile = profilesById.getValue(member.profileId)
            val entryId = UUID.randomUUID().toString()
            val modelLabel = if (profile.isCloudApi()) {
                profile.remoteModelId ?: profile.baseModelName
            } else {
                profile.baseModelName
            }

            var currentEntry = SwarmBoardEntry(
                entryId = entryId,
                memberId = member.id,
                nickname = profile.nickname,
                emoji = profile.emoji,
                roleTitle = member.roleTitle,
                roleEmoji = member.roleEmoji,
                modelLabel = modelLabel,
                isCloud = profile.isCloudApi(),
                round = round,
                isFinalSynthesis = isFinalSynthesis,
                status = SwarmAgentStatus.WAITING
            )
            listener.onEntryUpserted(currentEntry)

            val sysPrompt = if (isFinalSynthesis) {
                SwarmTeamBuilder.buildCoordinatorSystemPrompt(profile.systemPrompt, member, isEnglish)
            } else {
                SwarmTeamBuilder.buildWorkerSystemPrompt(profile.systemPrompt, member, isEnglish)
            }
            val usrPrompt = if (isFinalSynthesis) {
                SwarmTeamBuilder.buildCoordinatorUserPrompt(taskPrompt, webContext, priorPosts, isEnglish, repoContext)
            } else {
                SwarmTeamBuilder.buildWorkerUserPrompt(taskPrompt, webContext, priorPosts, round, mode, isEnglish, repoContext)
            }

            val executeBlock: suspend () -> SwarmBoardEntry = {
                currentEntry = currentEntry.copy(status = SwarmAgentStatus.RUNNING)
                listener.onEntryUpserted(currentEntry)

                val buffer = StringBuilder()
                var lastEmitTime = 0L
                val startMs = System.currentTimeMillis()

                val result = runAgent(profile, sysPrompt, usrPrompt) { chunk ->
                    buffer.append(chunk)
                    val now = System.currentTimeMillis()
                    // Throttle UI updates slightly to keep 120Hz scrolling buttery smooth during parallel streams
                    if (now - lastEmitTime >= 65L) {
                        lastEmitTime = now
                        currentEntry = currentEntry.copy(
                            status = SwarmAgentStatus.RUNNING,
                            rawText = buffer.toString(),
                            elapsedMs = now - startMs
                        )
                        listener.onEntryUpserted(currentEntry)
                    }
                }

                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                result.fold(
                    onSuccess = { res ->
                        val finalRaw = res.fullText.ifBlank { buffer.toString() }
                        currentEntry = currentEntry.copy(
                            status = SwarmAgentStatus.DONE,
                            nickname = res.fallbackNickname?.let { "🔄 $it" } ?: currentEntry.nickname,
                            modelLabel = res.fallbackModelLabel ?: currentEntry.modelLabel,
                            rawText = finalRaw,
                            elapsedMs = res.elapsedMs.coerceAtLeast(elapsed),
                            tokensPerSec = res.tokensPerSec
                        )
                        listener.onEntryUpserted(currentEntry)
                        currentEntry
                    },
                    onFailure = { err ->
                        currentEntry = currentEntry.copy(
                            status = SwarmAgentStatus.ERROR,
                            rawText = buffer.toString(),
                            errorMessage = err.message ?: if (isEnglish) "Unknown error" else "Bilinmeyen hata",
                            elapsedMs = elapsed
                        )
                        listener.onEntryUpserted(currentEntry)
                        currentEntry
                    }
                )
            }

            // CRITICAL MI 13 PRO SAFETY: Local GGUF models ALWAYS run sequentially behind Mutex;
            // Cloud API models run freely in parallel with 0 MB local RAM overhead.
            val finished = if (profile.isCloudApi()) {
                executeBlock()
            } else {
                localEngineMutex.withLock {
                    executeBlock()
                }
            }

            // Strip raw <think> tags when sharing with downstream agents so context stays sharp & compact
            val (_, cleanAnswer) = splitThinkTags(finished.rawText)
            val boardShareEntry = finished.copy(rawText = cleanAnswer.ifBlank { finished.rawText })
            postsMutex.withLock {
                completedPosts.add(boardShareEntry)
            }
            return finished
        }

        val allFinalEntries = mutableListOf<SwarmBoardEntry>()

        when (mode) {
            SwarmMode.PARALLEL_COUNCIL -> {
                listener.onPhaseChanged(
                    if (isEnglish) "Round 1: ${workers.size} specialists working on the Swarm Board..."
                    else "Tur 1: ${workers.size} uzman Swarm Panosunda paralel çalışıyor..."
                )
                val round1Results = workers.map { worker ->
                    async { runSingleMember(worker, round = 1, priorPosts = emptyList(), isFinalSynthesis = false) }
                }.awaitAll()
                allFinalEntries.addAll(round1Results)
            }

            SwarmMode.SEQUENTIAL_PIPELINE -> {
                workers.forEachIndexed { idx, worker ->
                    val prof = profilesById[worker.profileId]
                    listener.onPhaseChanged(
                        if (isEnglish) "Step ${idx + 1}/${workers.size}: ${worker.roleEmoji} ${worker.roleTitle} (${prof?.nickname.orEmpty()})..."
                        else "Adım ${idx + 1}/${workers.size}: ${worker.roleEmoji} ${worker.roleTitle} (${prof?.nickname.orEmpty()})..."
                    )
                    val snapshot = postsMutex.withLock { completedPosts.toList() }
                    val res = runSingleMember(worker, round = 1, priorPosts = snapshot, isFinalSynthesis = false)
                    allFinalEntries.add(res)
                }
            }

            SwarmMode.DEBATE_CONSENSUS -> {
                listener.onPhaseChanged(
                    if (isEnglish) "Round 1/2: ${workers.size} specialists drafting independent views..."
                    else "Tur 1/2: ${workers.size} uzman bağımsız görüşlerini yazıyor..."
                )
                val round1Results = workers.map { worker ->
                    async { runSingleMember(worker, round = 1, priorPosts = emptyList(), isFinalSynthesis = false) }
                }.awaitAll()
                allFinalEntries.addAll(round1Results)

                val round1Snapshot = postsMutex.withLock { completedPosts.toList() }
                listener.onPhaseChanged(
                    if (isEnglish) "Round 2/2: Specialists critiquing & refining each other's board posts..."
                    else "Tur 2/2: Uzmanlar birbirlerinin pano yanıtlarını eleştirip geliştiriyor..."
                )
                val round2Results = workers.map { worker ->
                    // Show teammates' posts (excluding own Round 1 or showing all with clear labels)
                    val peerPosts = round1Snapshot.filter { it.status == SwarmAgentStatus.DONE }
                    async { runSingleMember(worker, round = 2, priorPosts = peerPosts, isFinalSynthesis = false) }
                }.awaitAll()
                allFinalEntries.addAll(round2Results)
            }
        }

        // Final Coordinator Synthesis
        val coordProfile = profilesById[coordinator.profileId]
        listener.onPhaseChanged(
            if (isEnglish) "Final Synthesis: ${coordinator.roleEmoji} ${coordinator.roleTitle} (${coordProfile?.nickname.orEmpty()}) uniting all answers..."
            else "Nihai Sentez: ${coordinator.roleEmoji} ${coordinator.roleTitle} (${coordProfile?.nickname.orEmpty()}) tüm çıktıları birleştiriyor..."
        )
        val allWorkerPosts = postsMutex.withLock { completedPosts.toList() }
        val finalRoundNum = if (mode == SwarmMode.DEBATE_CONSENSUS) 3 else 2
        val synthesisEntry = runSingleMember(
            member = coordinator,
            round = finalRoundNum,
            priorPosts = allWorkerPosts,
            isFinalSynthesis = true
        )
        allFinalEntries.add(synthesisEntry)
        allFinalEntries
    }
}
