package com.localgem.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localgem.app.cloud.AiProfileOrganizer
import com.localgem.app.cloud.AiSourceFilter
import com.localgem.app.data.AiProfileEntity
import com.localgem.app.data.ChatMessageEntity
import com.localgem.app.data.ChatSessionEntity
import com.localgem.app.models.RouteCategory
import com.localgem.app.safety.DeviceTelemetry
import com.localgem.app.safety.ThermalState
import com.localgem.app.ui.AppScreen
import com.localgem.app.ui.ChatUiState
import com.localgem.app.ui.components.GeminiSparkle
import com.localgem.app.ui.components.MarkdownMessageText
import com.localgem.app.ui.components.PulsingTypingDots
import com.localgem.app.ui.components.ThinkingAccordion
import com.localgem.app.ui.components.splitThinkTags
import com.localgem.app.ui.i18n.LocalStrings
import com.localgem.app.ui.i18n.localizedShort
import com.localgem.app.ui.theme.GeminiColors
import com.localgem.app.web.WebAccessMode
import com.localgem.app.web.WebResearchEngine
import com.localgem.app.web.WebSource
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    uiState: ChatUiState,
    messages: List<ChatMessageEntity>,
    sessions: List<ChatSessionEntity>,
    installedProfiles: List<AiProfileEntity>,
    apiProviders: List<com.localgem.app.data.ApiProviderEntity>,
    loadedModelPath: String?,
    webAccessMode: WebAccessMode,
    onCycleWebMode: () -> Unit,
    onToggleQuickLanguage: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSelectPinnedProfile: (String?) -> Unit,
    onToggleFavoriteProfile: (AiProfileEntity) -> Unit,
    onDeleteProfile: (AiProfileEntity) -> Unit,
    onNavigate: (AppScreen, Int?) -> Unit,
    onDismissBanner: () -> Unit
) {
    val s = LocalStrings.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showModelSheet by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val validProfiles = remember(installedProfiles, apiProviders) {
        val enabledIds = apiProviders.filter { it.isReadyToUse() }.map { it.id }.toSet()
        installedProfiles.filter { p ->
            if (p.isCloudApi()) p.apiProviderId in enabledIds
            else p.localFilePath.isNotBlank() && File(p.localFilePath).exists()
        }
    }
    val pinnedProfile = remember(uiState.pinnedProfileId, validProfiles) {
        validProfiles.find { it.id == uiState.pinnedProfileId }
    }

    val showScrollDownBtn by remember {
        derivedStateOf { listState.canScrollForward }
    }

    // Smoothly scroll on new messages, and only follow streaming when already near the bottom
    // so users can freely scroll up/down without fighting auto-scroll!
    LaunchedEffect(messages.size) {
        val target = messages.size + if (uiState.isGenerating || uiState.isLoadingModel) 1 else 0
        if (target > 0) {
            listState.animateScrollToItem(target - 1)
        }
    }
    LaunchedEffect(uiState.streamingRawText.length) {
        if (uiState.isGenerating) {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            if (total > 0 && lastVisible >= total - 2) {
                listState.scrollToItem(total - 1)
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            GeminiDrawerContent(
                sessions = sessions,
                activeSessionId = uiState.activeSessionId,
                installedCount = validProfiles.size,
                telemetry = uiState.telemetry,
                onNewChat = {
                    onNewChat()
                    scope.launch { drawerState.close() }
                },
                onSelectSession = {
                    onSelectSession(it)
                    scope.launch { drawerState.close() }
                },
                onDeleteSession = onDeleteSession,
                onOpenSwarm = {
                    onNavigate(AppScreen.SWARM, null)
                    scope.launch { drawerState.close() }
                },
                onOpenModels = {
                    onNavigate(AppScreen.MODEL_HUB, 0)
                    scope.launch { drawerState.close() }
                },
                onOpenApis = {
                    onNavigate(AppScreen.MODEL_HUB, 1)
                    scope.launch { drawerState.close() }
                },
                onOpenDream = {
                    onNavigate(AppScreen.DREAM_STUDIO, null)
                    scope.launch { drawerState.close() }
                },
                onOpenSafety = {
                    onNavigate(AppScreen.SAFETY, null)
                    scope.launch { drawerState.close() }
                },
                onToggleQuickLanguage = onToggleQuickLanguage
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // --- Gemini Top Bar ---
            GeminiTopBar(
                pinnedProfile = pinnedProfile,
                telemetry = uiState.telemetry,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onOpenModelPicker = { showModelSheet = true },
                onOpenSafety = { onNavigate(AppScreen.SAFETY, null) }
            )

            // --- Optional Safety / Info Banner ---
            AnimatedVisibility(
                visible = uiState.bannerMessageTr != null,
                enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
            ) {
                uiState.bannerMessageTr?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable { onDismissBanner() }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = s.ok,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // --- Main Chat Area or Gemini Welcome ---
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (messages.isEmpty() && !uiState.isGenerating && !uiState.isLoadingModel) {
                    GeminiEmptyWelcome(
                        installedProfiles = validProfiles,
                        pinnedProfile = pinnedProfile,
                        onSuggestionClick = { suggestion ->
                            onSendMessage(suggestion)
                        },
                        onOpenFreeApis = { onNavigate(AppScreen.MODEL_HUB, 1) },
                        onOpenModelHub = { onNavigate(AppScreen.MODEL_HUB, 2) }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            Box(modifier = Modifier.animateItem()) {
                                if (msg.role == "user") {
                                    UserMessageBubble(msg.content)
                                } else {
                                    AssistantMessageView(
                                        nickname = msg.modelNickname ?: "LocalGem",
                                        emoji = msg.modelEmoji ?: "✨",
                                        routingBadge = msg.routingBadge,
                                        thinkingText = msg.thinkingContent,
                                        content = msg.content,
                                        webSources = remember(msg.webSourcesJson) { WebResearchEngine.deserializeSources(msg.webSourcesJson) },
                                        tokensPerSec = msg.tokensPerSec,
                                        isStreaming = false
                                    )
                                }
                            }
                        }

                        if (uiState.isLoadingModel || uiState.isGenerating) {
                            item(key = "streaming_active") {
                                val profile = uiState.activeGeneratingProfile
                                if (uiState.isLoadingModel) {
                                    LoadingModelCard(
                                        statusText = uiState.statusTextTr ?: s.preparingModel,
                                        routingBadge = uiState.activeRoutingBadge
                                    )
                                } else {
                                    val (thinking, visible) = splitThinkTags(uiState.streamingRawText)
                                    AssistantMessageView(
                                        nickname = profile?.nickname ?: "LocalGem",
                                        emoji = profile?.emoji ?: "✨",
                                        routingBadge = uiState.activeRoutingBadge,
                                        thinkingText = thinking.ifBlank { null },
                                        content = visible,
                                        webSources = uiState.activeWebSources,
                                        tokensPerSec = null,
                                        isStreaming = true
                                    )
                                }
                            }
                        }
                    }

                    // Smooth Animated Scroll-to-Bottom Button
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollDownBtn,
                        enter = scaleIn(tween(180)) + fadeIn(tween(180)),
                        exit = scaleOut(tween(150)) + fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 10.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                scope.launch {
                                    val lastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                    listState.animateScrollToItem(lastIdx)
                                }
                            },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = if (s.isEnglish) "Scroll to bottom" else "En alta in",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // --- Gemini Floating Pill Composer ---
            GeminiComposerBar(
                text = inputText,
                onTextChange = { inputText = it },
                isGenerating = uiState.isGenerating || uiState.isLoadingModel,
                isAutoRouter = pinnedProfile == null,
                activeLabel = pinnedProfile?.let { "${it.emoji} ${it.nickname}" } ?: s.autoLabel,
                webAccessMode = webAccessMode,
                onCycleWebMode = onCycleWebMode,
                onOpenDream = { onNavigate(AppScreen.DREAM_STUDIO, null) },
                onOpenSwarm = { onNavigate(AppScreen.SWARM, null) },
                onToggleModelSheet = { showModelSheet = true },
                onSend = {
                    val toSend = inputText.trim()
                    if (toSend.isNotEmpty()) {
                        inputText = ""
                        onSendMessage(toSend)
                    }
                },
                onStop = onStopGeneration
            )
        }
    }

    // --- Gemini Model / Lakap Switcher Bottom Sheet (Scrollable + Searchable + Categorized) ---
    if (showModelSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModelSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            ModelSwitcherBottomSheet(
                profiles = validProfiles,
                pinnedProfileId = uiState.pinnedProfileId,
                loadedModelPath = loadedModelPath,
                onSelectProfile = { id ->
                    onSelectPinnedProfile(id)
                    showModelSheet = false
                },
                onToggleFavorite = onToggleFavoriteProfile,
                onDeleteProfile = onDeleteProfile,
                onOpenFreeApis = {
                    showModelSheet = false
                    onNavigate(AppScreen.MODEL_HUB, 1)
                },
                onOpenModelHub = {
                    showModelSheet = false
                    onNavigate(AppScreen.MODEL_HUB, 0)
                }
            )
        }
    }
}

@Composable
private fun GeminiTopBar(
    pinnedProfile: AiProfileEntity?,
    telemetry: DeviceTelemetry?,
    onOpenDrawer: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onOpenSafety: () -> Unit
) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onOpenDrawer) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = if (s.isEnglish) "Menu" else "Menü",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        // Centered Gemini Model / Lakap Selector Pill
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 215.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                    .clickable { onOpenModelPicker() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pinnedProfile == null) {
                    GeminiSparkle(size = 16.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = s.autoAi,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    Text(text = pinnedProfile.emoji, fontSize = 15.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = pinnedProfile.nickname,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = s.aiSelectionTitle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Live Mi 13 Pro RAM + Thermal Micro-Chip
        val chipColor = when (telemetry?.thermalState) {
            ThermalState.CRITICAL -> GeminiColors.DangerRed
            ThermalState.HOT -> GeminiColors.WarnAmber
            else -> GeminiColors.SafeGreen
        }
        val availGb = telemetry?.let { String.format("%.1fG", it.availableRamMb / 1024f) } ?: "--"
        val tempStr = telemetry?.let { "${it.batteryTempC.toInt()}°" } ?: "--"

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, chipColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .clickable { onOpenSafety() }
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(chipColor)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "$availGb · $tempStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun GeminiEmptyWelcome(
    installedProfiles: List<AiProfileEntity>,
    pinnedProfile: AiProfileEntity?,
    onSuggestionClick: (String) -> Unit,
    onOpenFreeApis: () -> Unit,
    onOpenModelHub: () -> Unit
) {
    val s = LocalStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        GeminiSparkle(size = 40.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = s.greetingHello,
            style = TextStyle(
                fontSize = 36.sp,
                fontWeight = FontWeight.SemiBold,
                brush = GeminiColors.SparkleGradient
            )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (installedProfiles.isEmpty()) {
                s.emptySubtitleNoModels
            } else if (pinnedProfile != null) {
                String.format(s.emptySubtitlePinnedFormat, pinnedProfile.emoji, pinnedProfile.nickname)
            } else {
                s.emptySubtitleAuto
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(22.dp))

        if (installedProfiles.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = onOpenFreeApis,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = s.ctaAddFreeApiTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = s.ctaAddFreeApiSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
                Surface(
                    onClick = onOpenModelHub,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = s.ctaDownloadLocalTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = s.ctaDownloadLocalSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(s.suggestions) { (title, prompt) ->
                    Column(
                        modifier = Modifier
                            .width(180.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                            .clickable { onSuggestionClick(prompt) }
                            .padding(14.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserMessageBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AssistantMessageView(
    nickname: String,
    emoji: String,
    routingBadge: String?,
    thinkingText: String?,
    content: String,
    webSources: List<WebSource>,
    tokensPerSec: Float?,
    isStreaming: Boolean
) {
    val s = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header: Gemini Sparkle + AI Nickname (Lakap) + Auto-Router Reason Chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GeminiSparkle(size = 20.dp, animated = isStreaming)
            Text(
                text = "$emoji $nickname",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!routingBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 170.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = routingBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (!thinkingText.isNullOrBlank()) {
            ThinkingAccordion(
                thinkingText = thinkingText,
                isStreaming = isStreaming && content.isBlank()
            )
        }

        if (content.isNotBlank()) {
            MarkdownMessageText(markdown = content)
        } else if (isStreaming && thinkingText.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulsingTypingDots()
                Spacer(Modifier.width(8.dp))
                Text(
                    text = s.generatingReply,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (webSources.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(webSources) { src ->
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
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = GeminiColors.SparkleBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(
                                text = src.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = host,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (!isStreaming && content.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(content)) },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = if (s.isEnglish) "Copy reply" else "Yanıtı kopyala",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (tokensPerSec != null && tokensPerSec > 0.1f) {
                    Text(
                        text = String.format(s.tokPerSecFormat, tokensPerSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingModelCard(statusText: String, routingBadge: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GeminiSparkle(size = 24.dp, animated = true)
        Spacer(Modifier.width(12.dp))
        Column {
            if (!routingBadge.isNullOrBlank()) {
                Text(
                    text = routingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun GeminiComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    isGenerating: Boolean,
    isAutoRouter: Boolean,
    activeLabel: String,
    webAccessMode: WebAccessMode,
    onCycleWebMode: () -> Unit,
    onOpenDream: () -> Unit,
    onOpenSwarm: () -> Unit,
    onToggleModelSheet: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    lineHeight = 22.sp
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                decorationBox = { inner ->
                    if (text.isEmpty()) {
                        Text(
                            text = s.composerPlaceholder,
                            style = MaterialTheme.typography.bodyLarge,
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Left action group takes remaining width while Send/Stop stays locked on the right
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Auto / Nicknamed AI quick pill (safely ellipsizes long names without pushing buttons!)
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = 148.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onToggleModelSheet() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isAutoRouter) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = GeminiColors.SparkleBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = activeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }

                    // Live Internet Access Toggle Pill (Auto / On / Off)
                    val webTint by animateColorAsState(
                        targetValue = when (webAccessMode) {
                            WebAccessMode.ALWAYS -> GeminiColors.SafeGreen
                            WebAccessMode.AUTO -> GeminiColors.SparkleBlue
                            WebAccessMode.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(220),
                        label = "web_tint"
                    )
                    val webBg by animateColorAsState(
                        targetValue = when (webAccessMode) {
                            WebAccessMode.ALWAYS -> GeminiColors.SafeGreen.copy(alpha = 0.16f)
                            WebAccessMode.AUTO -> GeminiColors.SparkleBlue.copy(alpha = 0.16f)
                            WebAccessMode.OFF -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        animationSpec = tween(220),
                        label = "web_bg"
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(webBg)
                            .border(1.dp, webTint.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clickable { onCycleWebMode() }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = if (s.isEnglish) "Web access" else "İnternet erişimi",
                            tint = webTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = webAccessMode.localizedShort(s),
                            style = MaterialTheme.typography.labelMedium,
                            color = webTint,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Dream Studio ✨ quick button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(GeminiColors.SparklePurple.copy(alpha = 0.16f))
                            .border(1.dp, GeminiColors.SparklePurple.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clickable { onOpenDream() }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = s.dreamStudioNav,
                            tint = GeminiColors.SparklePurple,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    // AI Swarm 🐝 quick button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(GeminiColors.SparkleBlue.copy(alpha = 0.16f))
                            .border(1.dp, GeminiColors.SparkleBlue.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clickable { onOpenSwarm() }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = if (s.isEnglish) "AI Swarm" else "AI Swarm Takımı",
                            tint = GeminiColors.SparkleBlue,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (isGenerating) {
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(GeminiColors.DangerRed)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = s.stop,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    val enabled = text.isNotBlank()
                    val sendBg by animateColorAsState(
                        targetValue = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        animationSpec = tween(200),
                        label = "send_btn_bg"
                    )
                    val sendIconTint by animateColorAsState(
                        targetValue = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(200),
                        label = "send_btn_tint"
                    )
                    IconButton(
                        onClick = onSend,
                        enabled = enabled,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(sendBg)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = s.send,
                            tint = sendIconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelSwitcherBottomSheet(
    profiles: List<AiProfileEntity>,
    pinnedProfileId: String?,
    loadedModelPath: String?,
    onSelectProfile: (String?) -> Unit,
    onToggleFavorite: (AiProfileEntity) -> Unit,
    onDeleteProfile: (AiProfileEntity) -> Unit,
    onOpenFreeApis: () -> Unit,
    onOpenModelHub: () -> Unit
) {
    val s = LocalStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var sourceFilter by remember { mutableStateOf(AiSourceFilter.ALL) }
    var categoryFilter by remember { mutableStateOf<RouteCategory?>(null) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    val favoriteProfiles = remember(profiles) { profiles.filter { it.isFavorite } }
    val filteredProfiles = remember(profiles, searchQuery, sourceFilter, categoryFilter) {
        AiProfileOrganizer.filterProfiles(
            profiles = profiles,
            query = searchQuery,
            sourceFilter = sourceFilter,
            categoryFilter = categoryFilter
        )
    }
    val groupedProfiles = remember(filteredProfiles) {
        AiProfileOrganizer.groupByPrimaryCategory(filteredProfiles)
    }
    val availableCategories = remember(profiles) {
        RouteCategory.entries.filter { cat ->
            profiles.any { p ->
                cat in p.categories() || (cat == RouteCategory.UNCENSORED && AiProfileOrganizer.isUncensoredProfile(p))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = s.aiSelectionTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (profiles.isNotEmpty()) {
                Text(
                    text = if (s.isEnglish) "${filteredProfiles.size}/${profiles.size} AIs" else "${filteredProfiles.size}/${profiles.size} AI",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (profiles.size > 3) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = if (s.isEnglish) "Search AI by nickname, model, or category..." else "AI ara (lakap, model veya kategori)...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (s.isEnglish) "Clear" else "Temizle",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (profiles.size >= 2) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(AiSourceFilter.entries) { src ->
                    val labelText = if (src == AiSourceFilter.FAVORITES && favoriteProfiles.isNotEmpty()) {
                        "${src.label(s.isEnglish)} (${favoriteProfiles.size})"
                    } else {
                        src.label(s.isEnglish)
                    }
                    FilterChip(
                        selected = sourceFilter == src,
                        onClick = { sourceFilter = src },
                        label = {
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
                items(availableCategories) { cat ->
                    val selected = categoryFilter == cat
                    FilterChip(
                        selected = selected,
                        onClick = { categoryFilter = if (selected) null else cat },
                        label = {
                            Text(
                                text = "${cat.emoji} ${cat.shortLabel(s.isEnglish)}",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Auto-Router Option
            item(key = "auto_router_option") {
                val isAutoSelected = pinnedProfileId == null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isAutoSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                        .clickable { onSelectProfile(null) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GeminiSparkle(size = 24.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.autoRouterOptionTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = s.autoRouterOptionSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isAutoSelected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (profiles.isNotEmpty()) {
                item(key = "sheet_divider") {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                }
            }

            // Pinned Favorites quick-access section at the very top when browsing all models
            if (sourceFilter == AiSourceFilter.ALL && searchQuery.isBlank() && categoryFilter == null && favoriteProfiles.isNotEmpty()) {
                item(key = "cat_header_favorites") {
                    Text(
                        text = if (s.isEnglish) "⭐ Favorites (${favoriteProfiles.size})" else "⭐ Favoriler (${favoriteProfiles.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = GeminiColors.WarnAmber,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
                    )
                }
                items(favoriteProfiles, key = { "sheet_fav_${it.id}" }) { profile ->
                    ModelSwitcherRow(
                        modifier = Modifier.animateItem(),
                        profile = profile,
                        selected = pinnedProfileId == profile.id,
                        isLoaded = !profile.isCloudApi() && loadedModelPath == profile.localFilePath,
                        isConfirmingDelete = confirmDeleteId == "fav_${profile.id}",
                        onSelect = {
                            confirmDeleteId = null
                            onSelectProfile(profile.id)
                        },
                        onToggleFavorite = { onToggleFavorite(profile) },
                        onRequestDelete = { confirmDeleteId = "fav_${profile.id}" },
                        onCancelDelete = { confirmDeleteId = null },
                        onConfirmDelete = {
                            confirmDeleteId = null
                            onDeleteProfile(profile)
                        }
                    )
                }
            }

            if (filteredProfiles.isEmpty() && profiles.isNotEmpty()) {
                item(key = "no_match") {
                    Text(
                        text = if (sourceFilter == AiSourceFilter.FAVORITES) {
                            if (s.isEnglish) "No favorite AIs yet. Tap ☆ on any model to favorite it."
                            else "Henüz favori AI yok. İstediğin modelin ☆ yıldızına dokunarak favorilere ekle."
                        } else {
                            if (s.isEnglish) "No AIs match this search/filter." else "Bu arama/filtreye uyan AI bulunamadı."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                    )
                }
            } else {
                groupedProfiles.forEach { (category, groupList) ->
                    item(key = "cat_header_${category.name}") {
                        Text(
                            text = "${category.emoji} ${category.label(s.isEnglish)} (${groupList.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(groupList, key = { it.id }) { profile ->
                        ModelSwitcherRow(
                            modifier = Modifier.animateItem(),
                            profile = profile,
                            selected = pinnedProfileId == profile.id,
                            isLoaded = !profile.isCloudApi() && loadedModelPath == profile.localFilePath,
                            isConfirmingDelete = confirmDeleteId == profile.id,
                            onSelect = {
                                confirmDeleteId = null
                                onSelectProfile(profile.id)
                            },
                            onToggleFavorite = { onToggleFavorite(profile) },
                            onRequestDelete = { confirmDeleteId = profile.id },
                            onCancelDelete = { confirmDeleteId = null },
                            onConfirmDelete = {
                                confirmDeleteId = null
                                onDeleteProfile(profile)
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onOpenFreeApis,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = s.sheetAddApiBtn,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Surface(
                onClick = onOpenModelHub,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = s.sheetModelsNickBtn,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ModelSwitcherRow(
    profile: AiProfileEntity,
    selected: Boolean,
    isLoaded: Boolean,
    isConfirmingDelete: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val rowBg by animateColorAsState(
        targetValue = when {
            isConfirmingDelete -> GeminiColors.DangerRed.copy(alpha = 0.14f)
            selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "sheet_row_bg"
    )
    val starTint by animateColorAsState(
        targetValue = if (profile.isFavorite) GeminiColors.WarnAmber else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        animationSpec = tween(180),
        label = "sheet_star_tint"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(rowBg)
            .clickable { onSelect() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = profile.emoji, fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile.nickname,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                if (profile.isCloudApi()) {
                    Text(
                        text = "☁️ API",
                        style = MaterialTheme.typography.labelSmall,
                        color = GeminiColors.SparkleBlue,
                        maxLines = 1,
                        softWrap = false
                    )
                } else if (isLoaded) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(GeminiColors.SafeGreen)
                    )
                }
            }
            Text(
                text = if (profile.isCloudApi()) {
                    profile.baseModelName
                } else {
                    "${profile.baseModelName} · ${String.format("%.2f GB", profile.fileSizeBytes / 1e9)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isConfirmingDelete) {
            Surface(
                onClick = onConfirmDelete,
                shape = RoundedCornerShape(10.dp),
                color = GeminiColors.DangerRed
            ) {
                Text(
                    text = if (s.isEnglish) "Remove?" else "Kaldır?",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = onCancelDelete,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = s.cancel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (profile.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = if (s.isEnglish) "Favorite" else "Favori",
                    tint = starTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = s.delete,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun GeminiDrawerContent(
    sessions: List<ChatSessionEntity>,
    activeSessionId: String?,
    installedCount: Int,
    telemetry: DeviceTelemetry?,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onOpenSwarm: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenApis: () -> Unit,
    onOpenDream: () -> Unit,
    onOpenSafety: () -> Unit,
    onToggleQuickLanguage: () -> Unit
) {
    val s = LocalStrings.current
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.width(305.dp)
    ) {
        // Unified single LazyColumn so the entire drawer scrolls smoothly without cramped nested lists
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item(key = "drawer_brand") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    GeminiSparkle(size = 24.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "LocalGem",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            item(key = "drawer_nav_items") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NavigationDrawerItem(
                        label = { Text(s.newChat, fontWeight = FontWeight.Medium) },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        selected = false,
                        onClick = onNewChat,
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )

                    Spacer(Modifier.height(6.dp))

                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = if (s.isEnglish) "🐝 AI Swarm (Multi-AI Team)" else "🐝 AI Swarm (Takım Modu)",
                                fontWeight = FontWeight.Medium
                            )
                        },
                        icon = { Icon(Icons.Rounded.Groups, contentDescription = null, tint = GeminiColors.SparkleBlue) },
                        selected = false,
                        onClick = onOpenSwarm
                    )

                    NavigationDrawerItem(
                        label = { Text(s.dreamStudioNav) },
                        icon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                        selected = false,
                        onClick = onOpenDream
                    )

                    NavigationDrawerItem(
                        label = { Text(s.freeApiKeysNav) },
                        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                        selected = false,
                        onClick = onOpenApis
                    )

                    NavigationDrawerItem(
                        label = { Text(String.format(s.modelsAndNicknamesFormat, installedCount)) },
                        icon = { Icon(Icons.Rounded.Hub, contentDescription = null) },
                        selected = false,
                        onClick = onOpenModels
                    )

                    NavigationDrawerItem(
                        label = {
                            val freeWord = if (s.isEnglish) "free" else "boş"
                            val sub = telemetry?.let {
                                "${String.format("%.1f GB %s", it.availableRamMb / 1024f, freeWord)} · ${it.batteryTempC.toInt()}°C"
                            } ?: s.safetyPanelDefaultSub
                            Column {
                                Text(s.safetyPanelNav)
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        icon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
                        selected = false,
                        onClick = onOpenSafety
                    )

                    NavigationDrawerItem(
                        label = { Text(s.languageLabel) },
                        icon = { Icon(Icons.Rounded.Language, contentDescription = null) },
                        selected = false,
                        onClick = onToggleQuickLanguage
                    )
                }
            }

            item(key = "drawer_recent_header") {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = s.recentChats,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            items(sessions, key = { it.id }) { session ->
                val selected = session.id == activeSessionId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else Color.Transparent
                        )
                        .clickable { onSelectSession(session.id) }
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onDeleteSession(session.id) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = s.delete,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
