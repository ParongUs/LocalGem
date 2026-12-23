package com.localgem.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localgem.app.data.AiProfileEntity
import com.localgem.app.data.ApiProviderEntity
import com.localgem.app.swarm.SwarmAgentStatus
import com.localgem.app.swarm.SwarmBoardEntry
import com.localgem.app.swarm.SwarmMemberConfig
import com.localgem.app.swarm.SwarmMode
import com.localgem.app.swarm.SwarmPreset
import com.localgem.app.swarm.SwarmTeamBuilder
import com.localgem.app.swarm.SwarmUiState
import com.localgem.app.ui.components.GeminiSparkle
import com.localgem.app.ui.components.MarkdownMessageText
import com.localgem.app.ui.components.PulsingTypingDots
import com.localgem.app.ui.components.ThinkingAccordion
import com.localgem.app.ui.components.splitThinkTags
import com.localgem.app.ui.i18n.LocalStrings
import com.localgem.app.ui.theme.GeminiColors
import java.io.File

@Composable
fun SwarmScreen(
    swarmState: SwarmUiState,
    installedProfiles: List<AiProfileEntity>,
    apiProviders: List<ApiProviderEntity>,
    bannerMessageTr: String?,
    onDismissBanner: () -> Unit,
    onBack: () -> Unit,
    onOpenFreeApis: () -> Unit,
    onSelectPreset: (SwarmPreset) -> Unit,
    onSelectMode: (SwarmMode) -> Unit,
    onToggleWebResearch: () -> Unit,
    onAutoRebuildTeam: () -> Unit,
    onUpdateMember: (SwarmMemberConfig) -> Unit,
    onSetCoordinator: (String) -> Unit,
    onAddMember: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onRunSwarm: (String) -> Unit,
    onStopSwarm: () -> Unit,
    onClearBoard: () -> Unit,
    onExportToChat: () -> Unit,
    onConnectGitHubToken: (String) -> Unit,
    onRefreshGitHubRepos: () -> Unit,
    onDisconnectGitHub: () -> Unit,
    onAttachGitHubRepo: (String, String?) -> Unit,
    onDetachGitHubRepo: () -> Unit,
    onToggleGitHubFile: (String) -> Unit,
    onClearGitHubFiles: () -> Unit,
    onPushSwarmPr: (String, String, String) -> Unit
) {
    val s = LocalStrings.current
    val isEn = s.isEnglish
    var selectedTab by remember { mutableIntStateOf(0) }
    var taskInput by remember { mutableStateOf("") }
    var editingMember by remember { mutableStateOf<SwarmMemberConfig?>(null) }

    val usableProfiles = remember(installedProfiles, apiProviders) {
        val enabledApiIds = apiProviders.filter { it.isReadyToUse() }.map { it.id }.toSet()
        installedProfiles.filter { p ->
            if (p.isCloudApi()) p.apiProviderId in enabledApiIds
            else p.localFilePath.isNotBlank() && File(p.localFilePath).exists()
        }
    }
    val profilesById = remember(usableProfiles) { usableProfiles.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = s.back,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isEn) "🐝 AI Swarm" else "🐝 AI Swarm (Takım)",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${swarmState.members.size} AI",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = if (swarmState.attachedRepo.isNotBlank()) {
                        "🐙 ${swarmState.attachedRepo} (${swarmState.attachedBranch.ifBlank { "main" }})"
                    } else if (isEn) {
                        "Multi-AI Board · Auto-Failover · Off-Device GitHub"
                    } else {
                        "Çoklu AI Pano · Oto-Yedek · Cihaz Dışı GitHub"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (swarmState.attachedRepo.isNotBlank()) GeminiColors.SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (swarmState.boardEntries.isNotEmpty() && !swarmState.isRunning) {
                IconButton(onClick = onClearBoard) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = if (isEn) "Clear board" else "Panoyu temizle",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Animated Banner
        AnimatedVisibility(
            visible = !bannerMessageTr.isNullOrBlank(),
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(160))
        ) {
            val msg = bannerMessageTr.orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismissBanner, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = s.close,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // 3-Tab Navigation: Board | Off-Device GitHub Repo | Team & Roles
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        text = if (isEn) "🐝 Board" else "🐝 Pano",
                        fontWeight = if (selectedTab == 0) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Text(
                        text = if (swarmState.attachedRepo.isNotBlank()) "🐙 Repo ●" else "🐙 GitHub",
                        fontWeight = if (selectedTab == 1) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = {
                    Text(
                        text = if (isEn) "👥 Team (${swarmState.members.size})" else "👥 Takım (${swarmState.members.size})",
                        fontWeight = if (selectedTab == 2) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "swarm_tab_anim",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                0 -> SwarmBoardTab(
                    swarmState = swarmState,
                    usableProfiles = usableProfiles,
                    profilesById = profilesById,
                    taskInput = taskInput,
                    onTaskInputChange = { taskInput = it },
                    onOpenFreeApis = onOpenFreeApis,
                    onEditTeamClick = { selectedTab = 2 },
                    onOpenGitHubTab = { selectedTab = 1 },
                    onSelectPreset = onSelectPreset,
                    onSelectMode = onSelectMode,
                    onToggleWebResearch = onToggleWebResearch,
                    onRunSwarm = { prompt ->
                        onRunSwarm(prompt)
                        taskInput = ""
                    },
                    onStopSwarm = onStopSwarm,
                    onExportToChat = onExportToChat,
                    onPushSwarmPr = onPushSwarmPr
                )

                1 -> SwarmGitHubRepoTab(
                    swarmState = swarmState,
                    onConnectToken = onConnectGitHubToken,
                    onRefreshRepos = onRefreshGitHubRepos,
                    onDisconnect = onDisconnectGitHub,
                    onAttachRepo = onAttachGitHubRepo,
                    onDetachRepo = onDetachGitHubRepo,
                    onToggleFile = onToggleGitHubFile,
                    onClearFiles = onClearGitHubFiles,
                    onGoToBoard = { selectedTab = 0 }
                )

                2 -> SwarmTeamSetupTab(
                    swarmState = swarmState,
                    usableProfiles = usableProfiles,
                    profilesById = profilesById,
                    onSelectPreset = onSelectPreset,
                    onAutoRebuildTeam = onAutoRebuildTeam,
                    onEditMember = { editingMember = it },
                    onSetCoordinator = onSetCoordinator,
                    onAddMember = onAddMember,
                    onRemoveMember = onRemoveMember,
                    onOpenFreeApis = onOpenFreeApis
                )
            }
        }
    }

    if (editingMember != null) {
        EditSwarmMemberDialog(
            member = editingMember!!,
            usableProfiles = usableProfiles,
            onDismiss = { editingMember = null },
            onSave = { updated ->
                onUpdateMember(updated)
                editingMember = null
            }
        )
    }
}

@Composable
private fun SwarmBoardTab(
    swarmState: SwarmUiState,
    usableProfiles: List<AiProfileEntity>,
    profilesById: Map<String, AiProfileEntity>,
    taskInput: String,
    onTaskInputChange: (String) -> Unit,
    onOpenFreeApis: () -> Unit,
    onEditTeamClick: () -> Unit,
    onOpenGitHubTab: () -> Unit,
    onSelectPreset: (SwarmPreset) -> Unit,
    onSelectMode: (SwarmMode) -> Unit,
    onToggleWebResearch: () -> Unit,
    onRunSwarm: (String) -> Unit,
    onStopSwarm: () -> Unit,
    onExportToChat: () -> Unit,
    onPushSwarmPr: (String, String, String) -> Unit
) {
    val s = LocalStrings.current
    val isEn = s.isEnglish
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(swarmState.boardEntries.size) {
        if (swarmState.boardEntries.isNotEmpty() && swarmState.isRunning) {
            val total = listState.layoutInfo.totalItemsCount
            if (total > 0) {
                listState.animateScrollToItem(total - 1)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Preset & Mode compact controls
            item(key = "swarm_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SwarmPreset.entries) { preset ->
                            FilterChip(
                                selected = swarmState.selectedPreset == preset,
                                onClick = { if (!swarmState.isRunning) onSelectPreset(preset) },
                                enabled = !swarmState.isRunning,
                                label = {
                                    Text(
                                        text = "${preset.emoji} ${preset.title(isEn)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SwarmMode.entries) { mode ->
                            FilterChip(
                                selected = swarmState.mode == mode,
                                onClick = { if (!swarmState.isRunning) onSelectMode(mode) },
                                enabled = !swarmState.isRunning,
                                label = {
                                    Text(
                                        text = "${mode.emoji} ${mode.title(isEn)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }

                    // Active Team Strip
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .clickable(enabled = !swarmState.isRunning) { onEditTeamClick() }
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = swarmState.mode.desc(isEn),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isEn) "Edit Team ›" else "Takımı Düzenle ›",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (swarmState.members.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(swarmState.members, key = { it.id }) { m ->
                                        val prof = profilesById[m.profileId]
                                        val bg = if (m.isCoordinator) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .widthIn(max = 185.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(bg)
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(text = m.roleEmoji, fontSize = 12.sp)
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${m.roleTitle}: ${prof?.nickname ?: "?"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Phase Status Banner
            if (!swarmState.phaseLabel.isNullOrBlank() || swarmState.isRunning) {
                item(key = "swarm_phase_banner") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GeminiSparkle(size = 18.dp, animated = swarmState.isRunning)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = swarmState.phaseLabel.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (swarmState.isRunning) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }

            // Error notice
            if (!swarmState.errorText.isNullOrBlank()) {
                item(key = "swarm_error") {
                    Text(
                        text = "⚠️ ${swarmState.errorText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GeminiColors.DangerRed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(GeminiColors.DangerRed.copy(alpha = 0.12f))
                            .padding(12.dp)
                    )
                }
            }

            // Shared Web Sources
            if (swarmState.webSources.isNotEmpty()) {
                item(key = "swarm_web_sources") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(swarmState.webSources) { src ->
                            val host = remember(src.url) {
                                runCatching { Uri.parse(src.url).host?.removePrefix("www.") ?: src.url }.getOrDefault(src.url)
                            }
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, GeminiColors.SparkleBlue.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url))) }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Language, contentDescription = null, tint = GeminiColors.SparkleBlue, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(src.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(host, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Empty Welcome State OR Live Board Entries
            if (usableProfiles.isEmpty()) {
                item(key = "swarm_no_profiles") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isEn) "No active AIs yet" else "Henüz aktif AI eklenmemiş",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isEn) {
                                "Add at least one Free Cloud API (e.g. Pollinations, Gemini, Groq, OpenRouter, Hugging Face) or download a local GGUF model to run a multi-AI Swarm."
                            } else {
                                "Çoklu AI Swarm çalıştırmak için en az bir Ücretsiz Bulut API (Pollinations, Gemini, Groq, OpenRouter, Hugging Face vb.) veya yerel GGUF model ekleyin."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onOpenFreeApis) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isEn) "Add Free APIs" else "Ücretsiz API Ekle")
                        }
                    }
                }
            } else if (swarmState.boardEntries.isEmpty()) {
                item(key = "swarm_empty_ideas") {
                    val sampleTasks = remember(isEn) {
                        if (isEn) listOf(
                            "💻 Full-Stack App Architecture" to "Design a clean offline-first Android note-taking app with Room, sync conflict resolution, and Kotlin sample code.",
                            "⚖️ Tech Decision Debate" to "Compare Jetpack Compose vs Flutter for a high-performance AI utility app in 2026 — pros, cons, and final recommendation.",
                            "✨ Creative Concept" to "Brainstorm a gripping sci-fi short story set in Istanbul 2090 and write the opening scene."
                        ) else listOf(
                            "💻 Uygulama Mimarisi & Kod" to "Kotlin + Jetpack Compose + Room ile çevrimdışı çalışan akıllı not uygulamasının mimarisini tasarla ve temel kodlarını yaz.",
                            "⚖️ Derin Karşılaştırma & Tartışma" to "Android telefonlarda 4B vs 8B yerel AI modellerini hız, kalite ve batarya açısından tartışıp net öneri çıkar.",
                            "✨ Yaratıcı Senaryo Takımı" to "2090 İstanbul'unda geçen siberpunk bir kısa film konsepti geliştirip açılış sahnesini yaz."
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isEn) "Try a collaborative Swarm task:" else "Örnek bir Swarm görevi dene:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                        sampleTasks.forEach { (title, prompt) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                    .clickable { onRunSwarm(prompt) }
                                    .padding(14.dp)
                            ) {
                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(prompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            } else {
                // Show user's active Swarm task prompt at the top of the board
                if (swarmState.lastTaskPrompt.isNotBlank()) {
                    item(key = "swarm_task_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isEn) "🎯 SWARM TASK" else "🎯 SWARM GÖREVİ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = swarmState.lastTaskPrompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (swarmState.attachedRepo.isNotBlank() && swarmState.lastRunFetchedFiles.isNotEmpty()) {
                                Text(
                                    text = "🐙 ${swarmState.attachedRepo} (${swarmState.attachedBranch.ifBlank { "main" }}) · ${swarmState.lastRunFetchedFiles.size} " +
                                        if (isEn) "remote files loaded" else "uzak dosya okundu",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GeminiColors.SafeGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                items(swarmState.boardEntries, key = { it.entryId }) { entry ->
                    SwarmBoardEntryCard(
                        entry = entry,
                        isEnglish = isEn,
                        modifier = Modifier.animateItem(),
                        onCopyEntry = { text -> clipboard.setText(AnnotatedString(text)) },
                        onCopyFullReport = {
                            val full = SwarmTeamBuilder.buildFullTranscriptMarkdown(
                                taskPrompt = swarmState.lastTaskPrompt,
                                entries = swarmState.boardEntries,
                                isEnglish = isEn
                            )
                            clipboard.setText(AnnotatedString(full))
                        },
                        onExportToChat = onExportToChat
                    )
                }

                // 1-Tap GitHub Branch + Pull Request Card when Swarm generated ```file:path``` edits
                if (swarmState.attachedRepo.isNotBlank() && swarmState.proposedEdits.isNotEmpty() && !swarmState.isRunning) {
                    item(key = "swarm_github_pr_card") {
                        SwarmGitHubPrPushCard(
                            swarmState = swarmState,
                            isEnglish = isEn,
                            onOpenGitHubTab = onOpenGitHubTab,
                            onPushPr = onPushSwarmPr
                        )
                    }
                }
            }
        }

        // Compact GitHub Off-Device Repo Strip right above Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (swarmState.attachedRepo.isNotBlank()) GeminiColors.SafeGreen.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                )
                .border(
                    1.dp,
                    if (swarmState.attachedRepo.isNotBlank()) GeminiColors.SafeGreen.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    RoundedCornerShape(14.dp)
                )
                .clickable(enabled = !swarmState.isRunning) { onOpenGitHubTab() }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "🐙", fontSize = 14.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (swarmState.attachedRepo.isNotBlank()) {
                    val fileMode = if (swarmState.selectedRepoFiles.isNotEmpty()) {
                        if (isEn) "${swarmState.selectedRepoFiles.size} pinned" else "${swarmState.selectedRepoFiles.size} seçili"
                    } else {
                        if (isEn) "Auto files" else "Oto dosya"
                    }
                    "${swarmState.attachedRepo} @ ${swarmState.attachedBranch.ifBlank { "main" }} · $fileMode"
                } else {
                    if (isEn) "Connect an off-device GitHub Repo for Swarm..." else "Swarm için cihaz dışı GitHub Repo bağla..."
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (swarmState.attachedRepo.isNotBlank()) {
                    if (isEn) "Manage ›" else "Yönet ›"
                } else {
                    if (isEn) "Connect ›" else "Bağla ›"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (swarmState.attachedRepo.isNotBlank()) GeminiColors.SafeGreen else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
        }

        // Bottom Swarm Task Composer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(26.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                BasicTextField(
                    value = taskInput,
                    onValueChange = onTaskInputChange,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        lineHeight = 21.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    decorationBox = { inner ->
                        if (taskInput.isEmpty()) {
                            Text(
                                text = if (isEn) "Give your AI Swarm a goal..." else "AI Swarm takımına bir görev ver...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        inner()
                    }
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val webTint by animateColorAsState(
                        targetValue = if (swarmState.useWebResearch) GeminiColors.SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(200),
                        label = "swarm_web_tint"
                    )
                    val webBg by animateColorAsState(
                        targetValue = if (swarmState.useWebResearch) GeminiColors.SafeGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        animationSpec = tween(200),
                        label = "swarm_web_bg"
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(webBg)
                            .border(1.dp, webTint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable(enabled = !swarmState.isRunning) { onToggleWebResearch() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = webTint, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (swarmState.useWebResearch) {
                                if (isEn) "Web: On" else "Web: Açık"
                            } else {
                                if (isEn) "Web: Off" else "Web: Kapalı"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = webTint
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    if (swarmState.isRunning) {
                        IconButton(
                            onClick = onStopSwarm,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(GeminiColors.DangerRed)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = s.stop, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    } else {
                        val canRun = taskInput.isNotBlank() && usableProfiles.isNotEmpty()
                        val runBg by animateColorAsState(
                            targetValue = if (canRun) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            animationSpec = tween(180),
                            label = "swarm_run_bg"
                        )
                        IconButton(
                            onClick = { onRunSwarm(taskInput) },
                            enabled = canRun,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(runBg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = if (isEn) "Run Swarm" else "Swarm Başlat",
                                tint = if (canRun) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwarmBoardEntryCard(
    entry: SwarmBoardEntry,
    isEnglish: Boolean,
    modifier: Modifier = Modifier,
    onCopyEntry: (String) -> Unit,
    onCopyFullReport: () -> Unit,
    onExportToChat: () -> Unit
) {
    var expanded by remember(entry.entryId) { mutableStateOf(entry.isFinalSynthesis || entry.status == SwarmAgentStatus.RUNNING) }
    LaunchedEffect(entry.status, entry.isFinalSynthesis) {
        if (entry.isFinalSynthesis || entry.status == SwarmAgentStatus.RUNNING) {
            expanded = true
        }
    }

    val (thinking, answer) = remember(entry.rawText) { splitThinkTags(entry.rawText) }
    val borderColor by animateColorAsState(
        targetValue = when {
            entry.isFinalSynthesis -> GeminiColors.SparkleBlue.copy(alpha = 0.85f)
            entry.status == SwarmAgentStatus.RUNNING -> GeminiColors.SparklePurple.copy(alpha = 0.7f)
            entry.status == SwarmAgentStatus.ERROR -> GeminiColors.DangerRed.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        },
        animationSpec = tween(220),
        label = "board_card_border"
    )
    val cardBg = if (entry.isFinalSynthesis) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(tween(220))
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(if (entry.isFinalSynthesis) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = entry.roleEmoji, fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.roleTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (entry.isFinalSynthesis) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (entry.isFinalSynthesis) {
                                if (isEnglish) "FINAL" else "NİHAİ SENTEZ"
                            } else {
                                if (isEnglish) "R${entry.round}" else "Tur ${entry.round}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            color = if (entry.isFinalSynthesis) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "${entry.emoji} ${entry.nickname} · ${if (entry.isCloud) "☁️ API" else "📱 Yerel"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Live status indicator
            when (entry.status) {
                SwarmAgentStatus.WAITING -> Text("⏳", fontSize = 14.sp)
                SwarmAgentStatus.RUNNING -> PulsingTypingDots()
                SwarmAgentStatus.DONE -> {
                    val secStr = String.format("%.1fs", entry.elapsedMs / 1000f)
                    Text(
                        text = "✅ $secStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = GeminiColors.SafeGreen
                    )
                }
                SwarmAgentStatus.ERROR -> Text("❌", fontSize = 14.sp)
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }

        if (expanded) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            if (entry.status == SwarmAgentStatus.ERROR && !entry.errorMessage.isNullOrBlank()) {
                Text(
                    text = entry.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = GeminiColors.DangerRed
                )
            }
            if (thinking.isNotBlank()) {
                ThinkingAccordion(
                    thinkingText = thinking,
                    isStreaming = entry.status == SwarmAgentStatus.RUNNING && answer.isBlank()
                )
            }
            if (answer.isNotBlank()) {
                MarkdownMessageText(markdown = answer)
            } else if (entry.status == SwarmAgentStatus.RUNNING && thinking.isBlank()) {
                Text(
                    text = if (isEnglish) "Agent is drafting contribution..." else "Ajan katkısını hazırlıyor...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (entry.status == SwarmAgentStatus.WAITING) {
                Text(
                    text = if (isEnglish) "Waiting for turn (RAM-safe queue)..." else "Sırasını bekliyor (RAM güvenli kuyruk)...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (entry.status == SwarmAgentStatus.DONE && answer.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onCopyEntry(answer) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isEnglish) "Copy" else "Kopyala", style = MaterialTheme.typography.labelSmall)
                    }
                    if (entry.isFinalSynthesis) {
                        OutlinedButton(
                            onClick = onCopyFullReport,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (isEnglish) "Full Report" else "Tüm Rapor", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = onExportToChat,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (isEnText(isEnglish)) "To Chat" else "Sohbete Aktar", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

private fun isEnText(isEnglish: Boolean): Boolean = isEnglish

@Composable
private fun SwarmTeamSetupTab(
    swarmState: SwarmUiState,
    usableProfiles: List<AiProfileEntity>,
    profilesById: Map<String, AiProfileEntity>,
    onSelectPreset: (SwarmPreset) -> Unit,
    onAutoRebuildTeam: () -> Unit,
    onEditMember: (SwarmMemberConfig) -> Unit,
    onSetCoordinator: (String) -> Unit,
    onAddMember: () -> Unit,
    onRemoveMember: (String) -> Unit,
    onOpenFreeApis: () -> Unit
) {
    val isEn = LocalStrings.current.isEnglish

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "team_actions_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAutoRebuildTeam,
                        enabled = !swarmState.isRunning && usableProfiles.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEn) "Auto-Build Best Team" else "Otomatik Takım Kur", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onAddMember,
                        enabled = !swarmState.isRunning && usableProfiles.isNotEmpty() && swarmState.members.size < 6
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isEn) "Add AI" else "AI Ekle")
                    }
                }

                // Universal Android RAM safety guarantee card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GeminiColors.SafeGreen.copy(alpha = 0.12f))
                        .border(1.dp, GeminiColors.SafeGreen.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = GeminiColors.SafeGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isEn) {
                            "Device RAM Safety: Cloud API agents run in parallel (0 MB RAM); Local GGUF agents run strictly one-by-one to keep Android SystemUI smooth."
                        } else {
                            "Cihaz RAM Koruması: Bulut API ajanları aynı anda paralel çalışır (0 MB RAM); Yerel GGUF ajanları Android sistemini korumak için sırayla tek tek yüklenir."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = if (isEn) "Swarm Presets" else "Hazır Swarm Şablonları",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SwarmPreset.entries) { preset ->
                        val selected = swarmState.selectedPreset == preset
                        Column(
                            modifier = Modifier
                                .width(170.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable(enabled = !swarmState.isRunning) { onSelectPreset(preset) }
                                .padding(10.dp)
                        ) {
                            Text("${preset.emoji} ${preset.title(isEn)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(3.dp))
                            Text(preset.desc(isEn), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        if (usableProfiles.isEmpty()) {
            item(key = "team_empty_cta") {
                Button(onClick = onOpenFreeApis, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isEn) "Add Free APIs or Models First" else "Önce Ücretsiz API veya Model Ekle")
                }
            }
        } else {
            items(swarmState.members, key = { it.id }) { member ->
                val profile = profilesById[member.profileId]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (member.isCoordinator) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            1.dp,
                            if (member.isCoordinator) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(member.roleEmoji, fontSize = 22.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = member.roleTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (member.isCoordinator) {
                                    Text(
                                        text = if (isEn) "👑 Coordinator" else "👑 Koordinatör",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Text(
                                text = if (profile != null) {
                                    "${profile.emoji} ${profile.nickname} · ${if (profile.isCloudApi()) "☁️ API" else "📱 GGUF"}"
                                } else {
                                    if (isEn) "No AI assigned" else "AI atanmadı"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onSetCoordinator(member.id) },
                            enabled = !swarmState.isRunning,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (member.isCoordinator) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = if (isEn) "Set Coordinator" else "Koordinatör Yap",
                                tint = if (member.isCoordinator) GeminiColors.WarnAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { onEditMember(member) },
                            enabled = !swarmState.isRunning,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = if (isEn) "Edit role" else "Rolü düzenle",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (swarmState.members.size > 2) {
                            IconButton(
                                onClick = { onRemoveMember(member.id) },
                                enabled = !swarmState.isRunning,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = if (isEn) "Remove member" else "Üyeyi çıkar",
                                    tint = GeminiColors.DangerRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = member.roleInstruction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EditSwarmMemberDialog(
    member: SwarmMemberConfig,
    usableProfiles: List<AiProfileEntity>,
    onDismiss: () -> Unit,
    onSave: (SwarmMemberConfig) -> Unit
) {
    val s = LocalStrings.current
    val isEn = s.isEnglish
    var selectedProfileId by remember { mutableStateOf(member.profileId) }
    var roleTitle by remember { mutableStateOf(member.roleTitle) }
    var roleEmoji by remember { mutableStateOf(member.roleEmoji) }
    var roleInstruction by remember { mutableStateOf(member.roleInstruction) }
    var aiSearch by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }

    val roleEmojis = listOf("👑", "📐", "💻", "🔍", "🌐", "⚖️", "🧭", "💡", "✍️", "🎬", "🐬", "⚡", "🧠", "🤖")
    val hasFavorites = remember(usableProfiles) { usableProfiles.any { it.isFavorite } }
    val filteredAis = remember(usableProfiles, aiSearch, favoritesOnly) {
        val q = aiSearch.trim().lowercase()
        usableProfiles
            .filter { p ->
                (!favoritesOnly || p.isFavorite) &&
                    (q.isEmpty() || p.nickname.lowercase().contains(q) || p.baseModelName.lowercase().contains(q))
            }
            .sortedWith(compareByDescending<AiProfileEntity> { it.isFavorite }.thenByDescending { it.createdAt })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEn) "Edit Swarm Agent" else "Swarm Ajanını Düzenle",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = roleTitle,
                    onValueChange = { roleTitle = it },
                    label = { Text(if (isEn) "Role Title" else "Rol Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(roleEmojis) { em ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (roleEmoji == em) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { roleEmoji = em },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(em, fontSize = 16.sp)
                        }
                    }
                }
                OutlinedTextField(
                    value = roleInstruction,
                    onValueChange = { roleInstruction = it },
                    label = { Text(if (isEn) "Role Instructions" else "Rol Görevi / Talimatı") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isEn) "Assigned AI Model" else "Atanan AI Modeli",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (hasFavorites) {
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = {
                                Text(
                                    text = if (isEn) "⭐ Favorites" else "⭐ Favoriler",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }
                if (usableProfiles.size > 4) {
                    OutlinedTextField(
                        value = aiSearch,
                        onValueChange = { aiSearch = it },
                        placeholder = { Text(if (isEn) "Search AI..." else "AI ara...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    filteredAis.forEach { prof ->
                        val picked = prof.id == selectedProfileId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (picked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                )
                                .clickable { selectedProfileId = prof.id }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(prof.emoji, fontSize = 16.sp)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = prof.nickname,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (prof.isFavorite) {
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = GeminiColors.WarnAmber,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (prof.isCloudApi()) "☁️ ${prof.baseModelName}" else "📱 ${prof.baseModelName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (picked) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        member.copy(
                            profileId = selectedProfileId,
                            roleTitle = roleTitle.trim().ifBlank { member.roleTitle },
                            roleEmoji = roleEmoji,
                            roleInstruction = roleInstruction.trim().ifBlank { member.roleInstruction }
                        )
                    )
                }
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel)
            }
        }
    )
}

@Composable
private fun SwarmGitHubRepoTab(
    swarmState: SwarmUiState,
    onConnectToken: (String) -> Unit,
    onRefreshRepos: () -> Unit,
    onDisconnect: () -> Unit,
    onAttachRepo: (String, String?) -> Unit,
    onDetachRepo: () -> Unit,
    onToggleFile: (String) -> Unit,
    onClearFiles: () -> Unit,
    onGoToBoard: () -> Unit
) {
    val s = LocalStrings.current
    val isEn = s.isEnglish
    val context = LocalContext.current

    var tokenInput by remember { mutableStateOf("") }
    var repoInput by remember(swarmState.attachedRepo) { mutableStateOf(swarmState.attachedRepo) }
    var repoSearch by remember { mutableStateOf("") }
    var fileSearch by remember { mutableStateOf("") }

    val filteredRepos = remember(swarmState.githubRepos, repoSearch) {
        val q = repoSearch.trim().lowercase()
        if (q.isEmpty()) swarmState.githubRepos
        else swarmState.githubRepos.filter {
            it.fullName.lowercase().contains(q) || it.description.lowercase().contains(q)
        }
    }
    val filteredFiles = remember(swarmState.repoFilePaths, fileSearch) {
        val q = fileSearch.trim().lowercase()
        val list = if (q.isEmpty()) swarmState.repoFilePaths
        else swarmState.repoFilePaths.filter { it.lowercase().contains(q) }
        list.take(80)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. GitHub Account / Token Card
        item(key = "gh_auth_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        1.dp,
                        if (swarmState.hasGitHubToken) GeminiColors.SafeGreen.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        RoundedCornerShape(18.dp)
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "🐙", fontSize = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEn) "GitHub Account Connection" else "GitHub Hesap Bağlantısı",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (swarmState.hasGitHubToken) {
                                val user = swarmState.githubUsername.ifBlank { "GitHub" }
                                if (isEn) "Connected as @$user · Private repos & Branch/PR ready"
                                else "@$user olarak bağlı · Özel repolar ve Branch/PR aktif"
                            } else {
                                if (isEn) "Public repos work without a token. Add a PAT for private repos & 1-tap PRs."
                                else "Public repolar tokensız okunur. Özel repolar ve tek tıkla PR için Token girin."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (swarmState.hasGitHubToken) GeminiColors.SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (swarmState.hasGitHubToken) {
                        IconButton(
                            onClick = onRefreshRepos,
                            enabled = !swarmState.isLoadingGitHub,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (swarmState.hasGitHubToken) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRefreshRepos,
                            enabled = !swarmState.isLoadingGitHub,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isEn) "Refresh Repos" else "Repoları Yenile",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onDisconnect,
                            enabled = !swarmState.isLoadingGitHub,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = if (isEn) "Disconnect" else "Bağlantıyı Kes",
                                color = GeminiColors.DangerRed,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text(if (isEn) "GitHub Token (ghp_... / github_pat_...)" else "GitHub Token (ghp_... / github_pat_...)") },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onConnectToken(tokenInput)
                                tokenInput = ""
                            },
                            enabled = tokenInput.isNotBlank() && !swarmState.isLoadingGitHub,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = if (isEn) "Connect GitHub" else "GitHub Bağla",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val url = "https://github.com/settings/tokens/new?description=LocalGem%20Swarm&scopes=repo"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isEn) "Get Token" else "Token Al",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (swarmState.isLoadingGitHub) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                if (!swarmState.githubError.isNullOrBlank()) {
                    Text(
                        text = "⚠️ ${swarmState.githubError}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GeminiColors.DangerRed
                    )
                }
            }
        }

        // 2. Attach Any Off-Device Repo Card (Manual URL / owner/repo + Account Repo Picker)
        item(key = "gh_attach_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isEn) "☁️ Off-Device Remote Repository (0 MB Storage)" else "☁️ Cihaz Dışı Uzak Repo (0 MB Depolama)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isEn) {
                        "Swarm reads the repository tree and source files directly from GitHub API without cloning to your phone."
                    } else {
                        "Swarm, telefona klonlamadan doğrudan GitHub API üzerinden repo ağacını ve kod dosyalarını okuyup üzerinde çalışır."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        placeholder = { Text("sahip/repo veya https://github.com/...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onAttachRepo(repoInput, null) },
                        enabled = repoInput.isNotBlank() && !swarmState.isLoadingGitHub,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (isEn) "Attach" else "Bağla",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Active Attached Repo Details + Branch Picker
                if (swarmState.attachedRepo.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(GeminiColors.SafeGreen.copy(alpha = 0.11f))
                            .border(1.dp, GeminiColors.SafeGreen.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "✅ ${swarmState.attachedRepo}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${if (swarmState.repoIsPrivate) "🔒 Private" else "🌐 Public"} · ${swarmState.repoFilePaths.size} " +
                                        if (isEn) "indexed files" else "indekslenen dosya",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GeminiColors.SafeGreen
                                )
                            }
                            TextButton(onClick = onDetachRepo) {
                                Text(
                                    text = if (isEn) "Detach" else "Ayır",
                                    color = GeminiColors.DangerRed,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (swarmState.availableBranches.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(swarmState.availableBranches) { br ->
                                    FilterChip(
                                        selected = br == swarmState.attachedBranch,
                                        onClick = {
                                            if (br != swarmState.attachedBranch) {
                                                onAttachRepo(swarmState.attachedRepo, br)
                                            }
                                        },
                                        label = { Text("🌿 $br", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onGoToBoard,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isEn) "🐝 Start Swarm on This Repo" else "🐝 Bu Repoda Swarm Başlat",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 3. User's GitHub Repositories List (when token connected)
        if (swarmState.githubRepos.isNotEmpty()) {
            item(key = "gh_my_repos_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isEn) "📁 Your GitHub Repositories (${swarmState.githubRepos.size})" else "📁 GitHub Depoların (${swarmState.githubRepos.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (swarmState.githubRepos.size > 4) {
                        OutlinedTextField(
                            value = repoSearch,
                            onValueChange = { repoSearch = it },
                            placeholder = { Text(if (isEn) "Search your repos..." else "Depolarında ara...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            items(filteredRepos.take(25), key = { "gh_repo_${it.fullName}" }) { repo ->
                val isAttached = repo.fullName == swarmState.attachedRepo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isAttached) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            1.dp,
                            if (isAttached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(enabled = !swarmState.isLoadingGitHub) {
                            repoInput = repo.fullName
                            onAttachRepo(repo.fullName, repo.defaultBranch)
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = if (repo.isPrivate) "🔒" else "📂", fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = repo.fullName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = buildList {
                            if (repo.language.isNotBlank()) add(repo.language)
                            add("🌿 ${repo.defaultBranch}")
                            if (repo.description.isNotBlank()) add(repo.description)
                        }.joinToString(" · ")
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isAttached) "✓" else if (isEn) "Attach" else "Bağla",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isAttached) GeminiColors.SafeGreen else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 4. Remote File Pinning Picker (Optional — leave empty for Auto Smart Selection)
        if (swarmState.repoFilePaths.isNotEmpty()) {
            item(key = "gh_files_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isEn) {
                                "📄 Focus Files (${swarmState.selectedRepoFiles.size}/10 pinned · Auto if empty)"
                            } else {
                                "📄 Odak Dosyaları (${swarmState.selectedRepoFiles.size}/10 seçili · Boşsa Oto)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        if (swarmState.selectedRepoFiles.isNotEmpty()) {
                            TextButton(onClick = onClearFiles) {
                                Text(if (isEn) "Clear" else "Temizle", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = fileSearch,
                        onValueChange = { fileSearch = it },
                        placeholder = { Text(if (isEn) "Filter remote file paths..." else "Uzak dosya yollarında ara...") },
                        leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            items(filteredFiles, key = { "gh_file_$it" }) { path ->
                val pinned = path in swarmState.selectedRepoFiles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (pinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            1.dp,
                            if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onToggleFile(path) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = path,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    if (pinned) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwarmGitHubPrPushCard(
    swarmState: SwarmUiState,
    isEnglish: Boolean,
    onOpenGitHubTab: () -> Unit,
    onPushPr: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    var branchName by remember(swarmState.lastTaskPrompt) {
        mutableStateOf("swarm/update-${(System.currentTimeMillis() / 1000) % 100000}")
    }
    var commitMessage by remember(swarmState.lastTaskPrompt) {
        mutableStateOf("Swarm: ${swarmState.lastTaskPrompt.take(48)}")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GeminiColors.SafeGreen.copy(alpha = 0.1f))
            .border(1.5.dp, GeminiColors.SafeGreen.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isEnglish) {
                "🚀 ${swarmState.proposedEdits.size} File Edit(s) Ready for GitHub PR"
            } else {
                "🚀 ${swarmState.proposedEdits.size} Dosya Değişikliği GitHub PR İçin Hazır"
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(swarmState.proposedEdits) { edit ->
                Box(
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "📄 ${edit.path}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (swarmState.lastPrResult != null) {
            val pr = swarmState.lastPrResult
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(pr.prUrl))) }
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "✅ PR #${pr.prNumber} (${pr.branchName})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = GeminiColors.SafeGreen
                    )
                    Text(
                        text = pr.prUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        } else if (!swarmState.hasGitHubToken) {
            OutlinedButton(
                onClick = onOpenGitHubTab,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isEnglish) "🔑 Connect GitHub Token to Open PR" else "🔑 PR Açmak İçin GitHub Token Bağla",
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            OutlinedTextField(
                value = branchName,
                onValueChange = { branchName = it },
                label = { Text(if (isEnglish) "New Branch Name" else "Yeni Branch Adı") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = commitMessage,
                onValueChange = { commitMessage = it },
                label = { Text(if (isEnglish) "Commit & PR Title" else "Commit ve PR Başlığı") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onPushPr(branchName, commitMessage, commitMessage) },
                enabled = !swarmState.isPushingPr,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (swarmState.isPushingPr) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (swarmState.isPushingPr) {
                        if (isEnglish) "Pushing branch & opening PR..." else "Branch gönderilip PR açılıyor..."
                    } else {
                        if (isEnglish) "🚀 Push Branch & Open Pull Request" else "🚀 Branch Gönder ve Pull Request Aç"
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

