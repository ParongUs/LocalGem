package com.localgem.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localgem.app.cloud.AiProfileOrganizer
import com.localgem.app.cloud.AiSourceFilter
import com.localgem.app.cloud.ApiProviderPreset
import com.localgem.app.cloud.ApiProviderPresets
import com.localgem.app.data.AiProfileEntity
import com.localgem.app.data.ApiProviderEntity
import com.localgem.app.models.CatalogModel
import com.localgem.app.models.DownloadStatus
import com.localgem.app.models.DownloadTaskState
import com.localgem.app.models.ModelCatalog
import com.localgem.app.models.RamFitTier
import com.localgem.app.models.RouteCategory
import com.localgem.app.ui.i18n.LocalStrings
import com.localgem.app.ui.i18n.localizedLabel
import com.localgem.app.ui.i18n.localizedShort
import com.localgem.app.ui.theme.GeminiColors
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelHubScreen(
    initialTab: Int,
    installedProfiles: List<AiProfileEntity>,
    apiProviders: List<ApiProviderEntity>,
    fetchingModelsProviderId: String?,
    downloads: Map<String, DownloadTaskState>,
    loadedModelPath: String?,
    bannerMessageTr: String?,
    onDismissBanner: () -> Unit,
    onBack: () -> Unit,
    onStartCatalogDownload: (CatalogModel) -> Unit,
    onPauseDownload: (String) -> Unit,
    onStartCustomUrlDownload: (String, String, String, Set<RouteCategory>) -> Unit,
    onImportLocalGguf: (Uri, String, String, String) -> Unit,
    onSaveApiProvider: (String?, String, String, String, String, Boolean) -> Unit,
    onFetchProviderModels: (ApiProviderEntity) -> Unit,
    onToggleApiProvider: (ApiProviderEntity, Boolean) -> Unit,
    onDeleteApiProvider: (ApiProviderEntity) -> Unit,
    onAddCloudModelProfile: (ApiProviderEntity, String, String, String, String, Set<RouteCategory>) -> Unit,
    onAddAllCloudModels: (ApiProviderEntity, List<String>?) -> Unit,
    onUpdateProfile: (AiProfileEntity) -> Unit,
    onToggleFavoriteProfile: (AiProfileEntity) -> Unit,
    onCloneProfile: (AiProfileEntity, String, String, String, Set<RouteCategory>) -> Unit,
    onDeleteProfile: (AiProfileEntity, Boolean) -> Unit,
    onDeleteProfiles: (List<AiProfileEntity>, Boolean) -> Unit,
    onUnloadModel: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab.coerceIn(0, 2)
    }

    // Tab 0: Advanced Search, Filter, Grouping & Multi-Select Delete state
    var myAiSearch by remember { mutableStateOf("") }
    var favoritesCollapsed by remember { mutableStateOf(false) }
    var myAiSourceFilter by remember { mutableStateOf(AiSourceFilter.ALL) }
    var myAiCategoryFilter by remember { mutableStateOf<RouteCategory?>(null) }
    var groupByCategory by remember { mutableStateOf(true) }
    var collapsedCategories by remember { mutableStateOf(setOf<RouteCategory>()) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedProfileIds by remember { mutableStateOf(setOf<String>()) }
    var pendingDeleteProfiles by remember { mutableStateOf<List<AiProfileEntity>?>(null) }

    // Tab 2: Local Catalog Search & Category Filter
    var catalogSearch by remember { mutableStateOf("") }
    var catalogCategoryFilter by remember { mutableStateOf<RouteCategory?>(null) }

    var editingProfile by remember { mutableStateOf<AiProfileEntity?>(null) }
    var cloningProfile by remember { mutableStateOf<AiProfileEntity?>(null) }
    var showCustomUrlDialog by remember { mutableStateOf(false) }

    // API dialogs state
    var providerDialogPreset by remember { mutableStateOf<ApiProviderPreset?>(null) }
    var editingProvider by remember { mutableStateOf<ApiProviderEntity?>(null) }
    var modelPickerProviderId by remember { mutableStateOf<String?>(null) }
    var pendingCloudModelPick by remember { mutableStateOf<Pair<ApiProviderEntity, String>?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var fileName = "local_model.gguf"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    fileName = cursor.getString(nameIndex) ?: fileName
                }
            }
            val defaultNick = fileName.removeSuffix(".gguf").take(16)
            onImportLocalGguf(uri, fileName, defaultNick, "🧩")
        }
    }

    val filteredMyProfiles = remember(installedProfiles, myAiSearch, myAiSourceFilter, myAiCategoryFilter) {
        AiProfileOrganizer.filterProfiles(
            profiles = installedProfiles,
            query = myAiSearch,
            sourceFilter = myAiSourceFilter,
            categoryFilter = myAiCategoryFilter
        )
    }
    val groupedMyProfiles = remember(filteredMyProfiles) {
        AiProfileOrganizer.groupByPrimaryCategory(filteredMyProfiles)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = s.back,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.hubTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = s.hubSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(
            visible = !bannerMessageTr.isNullOrBlank(),
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
        ) {
            bannerMessageTr?.let { msg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .clickable { onDismissBanner() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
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

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(String.format(s.tabMyAisFormat, installedProfiles.size), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(String.format(s.tabApisFormat, apiProviders.size), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(s.tabLocalGguf, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "hub_tab_transition"
        ) { activeTab ->
            when (activeTab) {
                // --- TAB 0: MY ACTIVE AI PROFILES (SEARCH + ADVANCED FILTERS + GROUPED CATEGORIES + BULK REMOVE) ---
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (installedProfiles.isEmpty()) {
                            item(key = "empty_profiles") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(22.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(s.noAisYetTitle, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = s.noAisYetSub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { selectedTab = 1 }) {
                                                Text(if (s.isEnglish) "Add Free API" else "Ücretsiz API Ekle")
                                            }
                                            OutlinedButton(onClick = { selectedTab = 2 }) {
                                                Text(if (s.isEnglish) "Download Local" else "Yerel Model İndir")
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Search bar + Filter chips + Grouping & Multi-select bar
                            item(key = "my_ai_controls") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = myAiSearch,
                                        onValueChange = { myAiSearch = it },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
                                        trailingIcon = {
                                            if (myAiSearch.isNotEmpty()) {
                                                IconButton(onClick = { myAiSearch = "" }) {
                                                    Icon(Icons.Rounded.Close, contentDescription = s.close, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        },
                                        placeholder = {
                                            Text(
                                                if (s.isEnglish) "Search AIs by nickname, model, provider..."
                                                else "AI ara (lakap, model, sağlayıcı, kategori...)"
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Source filter chips with live counts
                                    val favoriteCount = remember(installedProfiles) { installedProfiles.count { it.isFavorite } }
                                    val apiCount = remember(installedProfiles) { installedProfiles.count { it.isCloudApi() } }
                                    val localCount = installedProfiles.size - apiCount
                                    val uncensoredCount = remember(installedProfiles) {
                                        installedProfiles.count { AiProfileOrganizer.isUncensoredProfile(it) }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(AiSourceFilter.entries) { src ->
                                            val count = when (src) {
                                                AiSourceFilter.ALL -> installedProfiles.size
                                                AiSourceFilter.FAVORITES -> favoriteCount
                                                AiSourceFilter.CLOUD_API -> apiCount
                                                AiSourceFilter.LOCAL_GGUF -> localCount
                                                AiSourceFilter.UNCENSORED -> uncensoredCount
                                            }
                                            FilterChip(
                                                selected = myAiSourceFilter == src,
                                                onClick = { myAiSourceFilter = src },
                                                label = { Text("${src.label(s.isEnglish)} ($count)", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }

                                    // Advanced Category filter chips
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            FilterChip(
                                                selected = myAiCategoryFilter == null,
                                                onClick = { myAiCategoryFilter = null },
                                                label = { Text(if (s.isEnglish) "All Categories" else "Tüm Kategoriler", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                        items(RouteCategory.entries) { cat ->
                                            val catCount = installedProfiles.count {
                                                cat in it.categories() || (cat == RouteCategory.UNCENSORED && AiProfileOrganizer.isUncensoredProfile(it))
                                            }
                                            if (catCount > 0 || myAiCategoryFilter == cat) {
                                                FilterChip(
                                                    selected = myAiCategoryFilter == cat,
                                                    onClick = {
                                                        myAiCategoryFilter = if (myAiCategoryFilter == cat) null else cat
                                                    },
                                                    label = {
                                                        Text(
                                                            "${cat.emoji} ${cat.shortLabel(s.isEnglish)} ($catCount)",
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // View mode & Multi-Select Removal Toolbar
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = groupByCategory,
                                            onClick = { groupByCategory = !groupByCategory },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (groupByCategory) Icons.Rounded.ViewAgenda else Icons.AutoMirrored.Rounded.ViewList,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    if (groupByCategory) {
                                                        if (s.isEnglish) "Categorized" else "Kategorili"
                                                    } else {
                                                        if (s.isEnglish) "Flat List" else "Düz Liste"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                        FilterChip(
                                            selected = selectionMode,
                                            onClick = {
                                                selectionMode = !selectionMode
                                                if (!selectionMode) selectedProfileIds = emptySet()
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            label = {
                                                Text(
                                                    if (s.isEnglish) "Bulk Remove" else "Toplu Kaldır",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = "${filteredMyProfiles.size}/${installedProfiles.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = selectionMode,
                                        enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                                        exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val allFilteredSelected = filteredMyProfiles.isNotEmpty() &&
                                                filteredMyProfiles.all { it.id in selectedProfileIds }
                                            OutlinedButton(
                                                onClick = {
                                                    selectedProfileIds = if (allFilteredSelected) {
                                                        selectedProfileIds - filteredMyProfiles.map { it.id }.toSet()
                                                    } else {
                                                        selectedProfileIds + filteredMyProfiles.map { it.id }
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = if (allFilteredSelected) {
                                                        if (s.isEnglish) "Unselect All" else "Seçimi Bırak"
                                                    } else {
                                                        if (s.isEnglish) "Select Filtered (${filteredMyProfiles.size})" else "Görünenleri Seç (${filteredMyProfiles.size})"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                            Spacer(Modifier.weight(1f))
                                            val selectedList = installedProfiles.filter { it.id in selectedProfileIds }
                                            Button(
                                                enabled = selectedList.isNotEmpty(),
                                                onClick = { pendingDeleteProfiles = selectedList },
                                                colors = ButtonDefaults.buttonColors(containerColor = GeminiColors.DangerRed),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = if (s.isEnglish) "Remove (${selectedList.size})" else "Kaldır (${selectedList.size})",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (filteredMyProfiles.isEmpty()) {
                                item(key = "no_filter_matches") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (s.isEnglish) "No AI matches this filter" else "Bu filtreye uygun AI bulunamadı",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(onClick = {
                                                myAiSearch = ""
                                                myAiSourceFilter = AiSourceFilter.ALL
                                                myAiCategoryFilter = null
                                            }) {
                                                Text(if (s.isEnglish) "Reset Filters" else "Filtreleri Sıfırla")
                                            }
                                        }
                                    }
                                }
                            } else if (groupByCategory) {
                                val favoriteList = filteredMyProfiles.filter { it.isFavorite }
                                if (myAiSourceFilter == AiSourceFilter.ALL && myAiSearch.isBlank() && myAiCategoryFilter == null && favoriteList.isNotEmpty()) {
                                    item(key = "cat_header_favorites") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(GeminiColors.WarnAmber.copy(alpha = 0.14f))
                                                .border(1.dp, GeminiColors.WarnAmber.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                                .clickable { favoritesCollapsed = !favoritesCollapsed }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = GeminiColors.WarnAmber,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (s.isEnglish) "Favorite Models" else "Favori Modeller",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${favoriteList.size}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = GeminiColors.WarnAmber,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = if (favoritesCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (!favoritesCollapsed) {
                                        items(favoriteList, key = { "hub_fav_${it.id}" }) { profile ->
                                            val isLoaded = !profile.isCloudApi() && loadedModelPath == profile.localFilePath
                                            val fileExists = profile.isCloudApi() || File(profile.localFilePath).exists()
                                            InstalledProfileCard(
                                                modifier = Modifier.animateItem(),
                                                profile = profile,
                                                isLoaded = isLoaded,
                                                fileExists = fileExists,
                                                selectionMode = selectionMode,
                                                isSelected = profile.id in selectedProfileIds,
                                                onToggleSelect = {
                                                    selectedProfileIds = if (profile.id in selectedProfileIds) {
                                                        selectedProfileIds - profile.id
                                                    } else {
                                                        selectedProfileIds + profile.id
                                                    }
                                                },
                                                onToggleFavorite = { onToggleFavoriteProfile(profile) },
                                                onEdit = { editingProfile = profile },
                                                onClone = { cloningProfile = profile },
                                                onUnload = onUnloadModel,
                                                onDelete = { pendingDeleteProfiles = listOf(profile) }
                                            )
                                        }
                                    }
                                }
                                groupedMyProfiles.forEach { (category, groupList) ->
                                    val isCollapsed = category in collapsedCategories
                                    item(key = "cat_header_${category.name}") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                                .clickable {
                                                    collapsedCategories = if (isCollapsed) collapsedCategories - category
                                                    else collapsedCategories + category
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(text = category.emoji, fontSize = 16.sp)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = category.label(s.isEnglish),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${groupList.size}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (!isCollapsed) {
                                        items(groupList, key = { it.id }) { profile ->
                                            val isLoaded = !profile.isCloudApi() && loadedModelPath == profile.localFilePath
                                            val fileExists = profile.isCloudApi() || File(profile.localFilePath).exists()
                                            InstalledProfileCard(
                                                modifier = Modifier.animateItem(),
                                                profile = profile,
                                                isLoaded = isLoaded,
                                                fileExists = fileExists,
                                                selectionMode = selectionMode,
                                                isSelected = profile.id in selectedProfileIds,
                                                onToggleSelect = {
                                                    selectedProfileIds = if (profile.id in selectedProfileIds) {
                                                        selectedProfileIds - profile.id
                                                    } else {
                                                        selectedProfileIds + profile.id
                                                    }
                                                },
                                                onToggleFavorite = { onToggleFavoriteProfile(profile) },
                                                onEdit = { editingProfile = profile },
                                                onClone = { cloningProfile = profile },
                                                onUnload = onUnloadModel,
                                                onDelete = { pendingDeleteProfiles = listOf(profile) }
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(filteredMyProfiles, key = { it.id }) { profile ->
                                    val isLoaded = !profile.isCloudApi() && loadedModelPath == profile.localFilePath
                                    val fileExists = profile.isCloudApi() || File(profile.localFilePath).exists()
                                    InstalledProfileCard(
                                        modifier = Modifier.animateItem(),
                                        profile = profile,
                                        isLoaded = isLoaded,
                                        fileExists = fileExists,
                                        selectionMode = selectionMode,
                                        isSelected = profile.id in selectedProfileIds,
                                        onToggleSelect = {
                                            selectedProfileIds = if (profile.id in selectedProfileIds) {
                                                selectedProfileIds - profile.id
                                            } else {
                                                selectedProfileIds + profile.id
                                            }
                                        },
                                        onToggleFavorite = { onToggleFavoriteProfile(profile) },
                                        onEdit = { editingProfile = profile },
                                        onClone = { cloningProfile = profile },
                                        onUnload = onUnloadModel,
                                        onDelete = { pendingDeleteProfiles = listOf(profile) }
                                    )
                                }
                            }
                        }
                    }
                }

                // --- TAB 1: MULTI-API FREE PROVIDERS & LIVE MODEL PICKER ---
                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (apiProviders.isNotEmpty()) {
                            item(key = "saved_apis_header") {
                                Text(
                                    text = String.format(s.savedApiKeysFormat, apiProviders.size),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(apiProviders, key = { it.id }) { provider ->
                                val linkedCount = installedProfiles.count { it.apiProviderId == provider.id }
                                Box(modifier = Modifier.animateItem()) {
                                    SavedApiProviderCard(
                                        provider = provider,
                                        linkedModelsCount = linkedCount,
                                        isFetching = fetchingModelsProviderId == provider.id,
                                        onPickModels = { modelPickerProviderId = provider.id },
                                        onAddAllModels = { onAddAllCloudModels(provider, null) },
                                        onRefreshModels = { onFetchProviderModels(provider) },
                                        onEdit = { editingProvider = provider },
                                        onToggleEnabled = { onToggleApiProvider(provider, it) },
                                        onDelete = { onDeleteApiProvider(provider) }
                                    )
                                }
                            }
                            item(key = "saved_apis_divider") {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                )
                            }
                        }

                        item(key = "add_free_api_header") {
                            Text(
                                text = s.addFreeApiHeader,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = s.addFreeApiSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        items(ApiProviderPresets.presets, key = { it.id }) { preset ->
                            Box(modifier = Modifier.animateItem()) {
                                ApiPresetCard(
                                    preset = preset,
                                    onAddApi = { providerDialogPreset = preset },
                                    onOpenKeyUrl = { url ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // --- TAB 2: LOCAL UNCENSORED GGUF CATALOG ---
                2 -> {
                    val filteredCatalog = remember(catalogSearch, catalogCategoryFilter) {
                        val q = catalogSearch.trim().lowercase()
                        ModelCatalog.curatedModels.filter { m ->
                            val matchesCat = catalogCategoryFilter == null || catalogCategoryFilter in m.categories
                            val matchesQ = q.isEmpty() ||
                                m.displayName.lowercase().contains(q) ||
                                m.defaultNickname.lowercase().contains(q) ||
                                m.summaryTr.lowercase().contains(q)
                            matchesCat && matchesQ
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "local_actions_and_filter") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showCustomUrlDialog = true },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.customUrlBtn, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { filePicker.launch(arrayOf("*/*")) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.importGgufBtn, maxLines = 1)
                                    }
                                }
                                OutlinedTextField(
                                    value = catalogSearch,
                                    onValueChange = { catalogSearch = it },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    trailingIcon = {
                                        if (catalogSearch.isNotEmpty()) {
                                            IconButton(onClick = { catalogSearch = "" }) {
                                                Icon(Icons.Rounded.Close, contentDescription = s.close, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    },
                                    placeholder = {
                                        Text(if (s.isEnglish) "Search local GGUF models..." else "Yerel model ara (Qwen, Dolphin, Coder...)")
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        FilterChip(
                                            selected = catalogCategoryFilter == null,
                                            onClick = { catalogCategoryFilter = null },
                                            label = { Text(if (s.isEnglish) "All" else "Tümü", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                    items(listOf(RouteCategory.UNCENSORED, RouteCategory.CODE, RouteCategory.REASONING, RouteCategory.CREATIVE, RouteCategory.FAST)) { cat ->
                                        FilterChip(
                                            selected = catalogCategoryFilter == cat,
                                            onClick = {
                                                catalogCategoryFilter = if (catalogCategoryFilter == cat) null else cat
                                            },
                                            label = { Text("${cat.emoji} ${cat.shortLabel(s.isEnglish)}", style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }

                        val customDownloads = downloads.values.filter { d ->
                            ModelCatalog.curatedModels.none { it.id == d.id } &&
                                d.status != DownloadStatus.COMPLETED
                        }
                        items(customDownloads, key = { it.id }) { task ->
                            Box(modifier = Modifier.animateItem()) {
                                ActiveDownloadCard(task = task, onPause = { onPauseDownload(task.id) })
                            }
                        }

                        items(filteredCatalog, key = { it.id }) { model ->
                            val installed = installedProfiles.any { it.catalogId == model.id && File(it.localFilePath).exists() }
                            val task = downloads[model.id]
                            Box(modifier = Modifier.animateItem()) {
                                CatalogModelCard(
                                    model = model,
                                    isInstalled = installed,
                                    downloadState = task,
                                    onDownload = { onStartCatalogDownload(model) },
                                    onPause = { onPauseDownload(model.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Dialogs ---

    pendingDeleteProfiles?.let { toRemove ->
        val hasLocal = toRemove.any { !it.isCloudApi() }
        var alsoDeleteFiles by remember(toRemove) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { pendingDeleteProfiles = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = {
                Text(
                    if (toRemove.size == 1) {
                        val p = toRemove.first()
                        if (s.isEnglish) "Remove ${p.emoji} ${p.nickname}?" else "${p.emoji} ${p.nickname} kaldırılsın mı?"
                    } else {
                        if (s.isEnglish) "Remove ${toRemove.size} AI profiles?" else "${toRemove.size} yapay zeka kaldırılsın mı?"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (s.isEnglish) {
                            "Removed AI profiles will no longer appear in chat or Auto-Router."
                        } else {
                            "Kaldırılan yapay zekalar sohbet listesinden ve Otomatik Yönlendirici'den çıkarılır."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasLocal) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (s.isEnglish) "Also delete local .gguf files from storage" else "Telefondaki .gguf dosyalarını da sil",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(checked = alsoDeleteFiles, onCheckedChange = { alsoDeleteFiles = it })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = GeminiColors.DangerRed),
                    onClick = {
                        if (toRemove.size == 1) {
                            onDeleteProfile(toRemove.first(), alsoDeleteFiles)
                        } else {
                            onDeleteProfiles(toRemove, alsoDeleteFiles)
                        }
                        selectedProfileIds = selectedProfileIds - toRemove.map { it.id }.toSet()
                        if (selectedProfileIds.isEmpty()) selectionMode = false
                        pendingDeleteProfiles = null
                    }
                ) {
                    Text(if (s.isEnglish) "Remove" else "Kaldır")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProfiles = null }) { Text(s.cancel) }
            }
        )
    }

    providerDialogPreset?.let { preset ->
        ApiProviderEditorDialog(
            preset = preset,
            existing = null,
            onDismiss = { providerDialogPreset = null },
            onSave = { name, url, key ->
                onSaveApiProvider(null, preset.id, name, url, key, true)
                providerDialogPreset = null
            }
        )
    }

    editingProvider?.let { prov ->
        ApiProviderEditorDialog(
            preset = ApiProviderPresets.byId(prov.presetId),
            existing = prov,
            onDismiss = { editingProvider = null },
            onSave = { name, url, key ->
                onSaveApiProvider(prov.id, prov.presetId, name, url, key, true)
                editingProvider = null
            }
        )
    }

    val livePickerProvider = modelPickerProviderId?.let { id -> apiProviders.find { it.id == id } }
    if (livePickerProvider != null) {
        ApiModelPickerDialog(
            provider = livePickerProvider,
            isFetching = fetchingModelsProviderId == livePickerProvider.id,
            existingRemoteIds = installedProfiles
                .filter { it.apiProviderId == livePickerProvider.id }
                .mapNotNull { it.remoteModelId }
                .toSet(),
            onRefresh = { onFetchProviderModels(livePickerProvider) },
            onSelectModelId = { modelId ->
                pendingCloudModelPick = livePickerProvider to modelId
            },
            onAddAllFiltered = { modelIds ->
                onAddAllCloudModels(livePickerProvider, modelIds)
                modelPickerProviderId = null
            },
            onDismiss = { modelPickerProviderId = null }
        )
    }

    pendingCloudModelPick?.let { (prov, modelId) ->
        AddCloudModelNicknameDialog(
            provider = prov,
            modelId = modelId,
            onDismiss = { pendingCloudModelPick = null },
            onConfirm = { nick, emoji, sysPrompt, cats ->
                onAddCloudModelProfile(prov, modelId, nick, emoji, sysPrompt, cats)
                pendingCloudModelPick = null
            }
        )
    }

    editingProfile?.let { profile ->
        EditNicknameDialog(
            profile = profile,
            onDismiss = { editingProfile = null },
            onSave = { updated ->
                onUpdateProfile(updated)
                editingProfile = null
            }
        )
    }

    cloningProfile?.let { source ->
        ClonePersonaDialog(
            source = source,
            onDismiss = { cloningProfile = null },
            onCreate = { nick, emoji, sysPrompt, cats ->
                onCloneProfile(source, nick, emoji, sysPrompt, cats)
                cloningProfile = null
            }
        )
    }

    if (showCustomUrlDialog) {
        CustomUrlDialog(
            onDismiss = { showCustomUrlDialog = false },
            onDownload = { url, nick, emoji, cats ->
                onStartCustomUrlDownload(url, nick, emoji, cats)
                showCustomUrlDialog = false
            }
        )
    }
}

@Composable
private fun SavedApiProviderCard(
    provider: ApiProviderEntity,
    linkedModelsCount: Int,
    isFetching: Boolean,
    onPickModels: () -> Unit,
    onAddAllModels: () -> Unit,
    onRefreshModels: () -> Unit,
    onEdit: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val preset = ApiProviderPresets.byId(provider.presetId)
    val cachedCount = provider.cachedModels().size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (provider.enabled) GeminiColors.SparkleBlue.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                RoundedCornerShape(18.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = preset.emoji, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = provider.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (s.isEnglish) {
                        "Key: ${provider.maskedKey(true)} · $linkedModelsCount active models"
                    } else {
                        "Anahtar: ${provider.maskedKey(false)} · $linkedModelsCount aktif model"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = provider.enabled,
                onCheckedChange = onToggleEnabled
            )
        }

        Text(
            text = "${provider.baseUrl} ${if (cachedCount > 0) "· $cachedCount ${if (s.isEnglish) "live models" else "canlı model"}" else ""}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onPickModels,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = s.pickModelsBtn,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            OutlinedButton(
                onClick = onAddAllModels,
                enabled = !isFetching,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.LibraryAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (s.isEnglish) "Add All" else "Tümünü Ekle",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            OutlinedButton(
                onClick = onRefreshModels,
                enabled = !isFetching,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                if (isFetching) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = if (s.isEnglish) "Refresh models" else "Modelleri getir", modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = GeminiColors.DangerRed, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ApiPresetCard(
    preset: ApiProviderPreset,
    onAddApi: () -> Unit,
    onOpenKeyUrl: (String) -> Unit
) {
    val s = LocalStrings.current
    val badgeColor = if (preset.isUncensoredFocus) GeminiColors.SparklePurple else GeminiColors.SafeGreen
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (preset.isUncensoredFocus) GeminiColors.SparklePurple.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                RoundedCornerShape(18.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = preset.emoji, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = preset.badge(s.isEnglish),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Text(
            text = preset.description(s.isEnglish),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (preset.freeKeyUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = { onOpenKeyUrl(preset.freeKeyUrl) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(s.getFreeKeyBtn, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
            Button(
                onClick = onAddApi,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (!preset.requiresApiKey) {
                        if (s.isEnglish) "Add Free (No Key)" else "Anında Ekle"
                    } else {
                        s.enterApiKeyBtn
                    },
                    maxLines = 1,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun ApiProviderEditorDialog(
    preset: ApiProviderPreset,
    existing: ApiProviderEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf(existing?.displayName ?: preset.name) }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: preset.baseUrl) }
    var apiKey by remember { mutableStateOf(existing?.apiKey ?: "") }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("${preset.emoji} ${if (existing == null) s.apiDialogAddTitle else s.apiDialogEditTitle}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!preset.requiresApiKey) {
                    Text(
                        text = if (s.isEnglish) {
                            "API key is optional for this provider — you can save immediately or paste an optional key for higher rate limits."
                        } else {
                            "Bu sağlayıcıda API anahtarı opsiyoneldir — boş bırakıp doğrudan kaydedebilir veya daha yüksek limit için anahtar girebilirsiniz."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = GeminiColors.SafeGreen
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.apiLabelField) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = {
                        val opt = if (!preset.requiresApiKey) {
                            if (s.isEnglish) " (Optional)" else " (Opsiyonel)"
                        } else ""
                        Text("${if (s.isEnglish) "API Key" else "API Anahtarı"}$opt (${preset.keyHint})")
                    },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.showKeyLabel, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    Switch(checked = showKey, onCheckedChange = { showKey = it })
                }
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text(if (s.isEnglish) "Base URL (OpenAI compatible)" else "Base URL (OpenAI uyumlu)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = (apiKey.isNotBlank() || !preset.requiresApiKey) && baseUrl.startsWith("http"),
                onClick = { onSave(name, baseUrl, apiKey) }
            ) {
                Text(s.saveAndFetchBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
private fun ApiModelPickerDialog(
    provider: ApiProviderEntity,
    isFetching: Boolean,
    existingRemoteIds: Set<String>,
    onRefresh: () -> Unit,
    onSelectModelId: (String) -> Unit,
    onAddAllFiltered: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val preset = ApiProviderPresets.byId(provider.presetId)
    var searchQuery by remember { mutableStateOf("") }
    var onlyFree by remember { mutableStateOf(preset.supportsFreeFilter) }
    var customModelId by remember { mutableStateOf("") }

    val cached = provider.cachedModels()
    val presetIds = preset.recommendedModels.map { it.modelId }
    val allModels = remember(cached, presetIds) {
        (presetIds + cached).distinct()
    }
    val filtered = remember(allModels, searchQuery, onlyFree) {
        allModels.filter { id ->
            val matchesSearch = searchQuery.isBlank() || id.contains(searchQuery.trim(), ignoreCase = true)
            val matchesFree = !onlyFree || id.endsWith(":free", ignoreCase = true) || id in presetIds
            matchesSearch && matchesFree
        }
    }
    val addableList = remember(filtered, existingRemoteIds) {
        val existingLower = existingRemoteIds.map { it.trim().lowercase() }.toSet()
        val chatOnly = filtered.filter { ApiProviderPresets.isChatModelCandidate(it) }.ifEmpty { filtered }
        chatOnly.filter { it.trim().lowercase() !in existingLower }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${preset.emoji} ${provider.displayName}",
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onRefresh, enabled = !isFetching) {
                    if (isFetching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = if (s.isEnglish) "Refresh" else "Yenile")
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    placeholder = { Text(s.searchModelsHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (preset.supportsFreeFilter) {
                    FilterChip(
                        selected = onlyFree,
                        onClick = { onlyFree = !onlyFree },
                        label = { Text(s.onlyFreeFilter) }
                    )
                }

                // 1-Tap Bulk Add All Filtered Models Button
                Button(
                    onClick = { onAddAllFiltered(addableList) },
                    enabled = addableList.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.LibraryAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (addableList.isNotEmpty()) {
                            if (s.isEnglish) "Add All Models (${addableList.size})" else "Tümünü Tek Seferde Ekle (${addableList.size})"
                        } else {
                            if (s.isEnglish) "✓ All Listed Models Added" else "✓ Listelenen Tüm Modeller Ekli"
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 250.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it }) { modelId ->
                        val alreadyAdded = modelId in existingRemoteIds
                        val isRecommended = modelId in presetIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSelectModelId(modelId) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = modelId,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isRecommended) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isRecommended || modelId.endsWith(":free")) {
                                    Text(
                                        text = if (modelId.endsWith(":free")) {
                                            if (s.isEnglish) "Free (:free)" else "Ücretsiz (:free)"
                                        } else {
                                            if (s.isEnglish) "Recommended Free" else "Önerilen Ücretsiz"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GeminiColors.SafeGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (alreadyAdded) {
                                    if (s.isEnglish) "✓ Added" else "✓ Eklendi"
                                } else {
                                    if (s.isEnglish) "+ Pick" else "+ Seç"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (alreadyAdded) GeminiColors.SafeGreen else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = customModelId,
                        onValueChange = { customModelId = it },
                        placeholder = { Text(s.customModelIdHint) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = customModelId.isNotBlank(),
                        onClick = {
                            onSelectModelId(customModelId.trim())
                            customModelId = ""
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Text(s.add)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCloudModelNicknameDialog(
    provider: ApiProviderEntity,
    modelId: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Set<RouteCategory>) -> Unit
) {
    val s = LocalStrings.current
    val preset = ApiProviderPresets.byId(provider.presetId)
    val presetModel = preset.recommendedModels.find { it.modelId == modelId }

    var nickname by remember {
        mutableStateOf(
            presetModel?.suggestedNickname
                ?: modelId.substringAfterLast('/').removeSuffix(":free").take(20)
        )
    }
    var emoji by remember { mutableStateOf(presetModel?.emoji ?: preset.emoji) }
    var categories by remember {
        mutableStateOf(
            presetModel?.categories?.toSet()
                ?: if (modelId.contains("coder", ignoreCase = true) || modelId.contains("codestral", ignoreCase = true)) {
                    setOf(RouteCategory.CODE)
                } else {
                    setOf(RouteCategory.CODE, RouteCategory.GENERAL)
                }
        )
    }
    var systemPrompt by remember {
        mutableStateOf(
            if (RouteCategory.CODE in categories) {
                s.promptPresets.first().prompt
            } else {
                s.promptPresets.getOrNull(1)?.prompt ?: s.promptPresets.first().prompt
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(s.cloudNicknameTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${provider.displayName} → $modelId",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text(s.nicknameFieldLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it },
                    label = { Text("Emoji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(s.routingCategoriesLabel, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RouteCategory.entries.forEach { cat ->
                        val active = cat in categories
                        FilterChip(
                            selected = active,
                            onClick = {
                                categories = if (active && categories.size > 1) categories - cat else categories + cat
                            },
                            label = { Text(cat.localizedShort(s.isEnglish)) }
                        )
                    }
                }
                Text(s.promptPresetsLabel, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.promptPresets.forEach { p ->
                        FilterChip(
                            selected = systemPrompt == p.prompt,
                            onClick = { systemPrompt = p.prompt },
                            label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text(s.systemPromptLabel) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = nickname.isNotBlank(),
                onClick = { onConfirm(nickname, emoji, systemPrompt, categories) }
            ) {
                Text(s.addToAisBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledProfileCard(
    profile: AiProfileEntity,
    isLoaded: Boolean,
    fileExists: Boolean,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onClone: () -> Unit,
    onUnload: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val isCloud = profile.isCloudApi()
    val targetBorderColor = when {
        selectionMode && isSelected -> GeminiColors.DangerRed
        isLoaded -> GeminiColors.SafeGreen.copy(alpha = 0.75f)
        profile.isFavorite -> GeminiColors.WarnAmber.copy(alpha = 0.7f)
        AiProfileOrganizer.isUncensoredProfile(profile) -> GeminiColors.SparklePurple.copy(alpha = 0.6f)
        isCloud -> GeminiColors.SparkleBlue.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(220),
        label = "card_border"
    )
    val starTint by animateColorAsState(
        targetValue = if (profile.isFavorite) GeminiColors.WarnAmber else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        animationSpec = tween(200),
        label = "card_star_tint"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(tween(200))
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selectionMode && isSelected) GeminiColors.DangerRed.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surface
            )
            .border(if (selectionMode && isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(enabled = selectionMode) { onToggleSelect() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(visible = selectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = null,
                        tint = if (isSelected) GeminiColors.DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
            Text(text = profile.emoji, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.nickname,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    if (isCloud) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(GeminiColors.SparkleBlue.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "☁️ API · 0 MB",
                                style = MaterialTheme.typography.labelSmall,
                                color = GeminiColors.SparkleBlue,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else if (isLoaded) {
                        Text(
                            text = s.activeInRam,
                            style = MaterialTheme.typography.labelSmall,
                            color = GeminiColors.SafeGreen,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else if (!fileExists) {
                        Text(
                            text = s.missingFile,
                            style = MaterialTheme.typography.labelSmall,
                            color = GeminiColors.DangerRed,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = if (isCloud) {
                        profile.baseModelName
                    } else {
                        "${profile.baseModelName} · ${profile.quantLabel} · ${String.format("%.2f GB", profile.fileSizeBytes / 1e9)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!selectionMode) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (profile.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = if (s.isEnglish) "Toggle favorite" else "Favori ekle/çıkar",
                        tint = starTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            profile.categories().forEach { cat ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (cat == RouteCategory.UNCENSORED) GeminiColors.SparklePurple.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${cat.emoji} ${cat.localizedShort(s.isEnglish)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cat == RouteCategory.UNCENSORED) GeminiColors.SparklePurple else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        AnimatedVisibility(visible = !selectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = s.editNicknameBtn,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onClone,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = s.cloneNicknameBtn,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isLoaded) {
                    TextButton(
                        onClick = onUnload,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(s.unloadBtn, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = s.delete,
                        tint = GeminiColors.DangerRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogModelCard(
    model: CatalogModel,
    isInstalled: Boolean,
    downloadState: DownloadTaskState?,
    onDownload: () -> Unit,
    onPause: () -> Unit
) {
    val s = LocalStrings.current
    val tierColor = when (model.ramFitTier) {
        RamFitTier.ULTRA_SAFE -> GeminiColors.SafeGreen
        RamFitTier.OPTIMAL_MI13PRO -> GeminiColors.SparkleBlue
        RamFitTier.HIGH_QUALITY -> GeminiColors.WarnAmber
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = model.defaultEmoji, fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${model.defaultNickname} — ${model.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${model.quantLabel} · ${model.fileSizeGbFormatted()} · ${model.huggingFaceRepo}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(tierColor.copy(alpha = 0.16f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = model.ramFitTier.localizedLabel(s.isEnglish),
                style = MaterialTheme.typography.labelSmall,
                color = tierColor,
                fontWeight = FontWeight.Medium
            )
        }

        Text(
            text = model.summaryTr,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            model.categories.forEach { cat ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(cat.localizedShort(s.isEnglish), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        val status = downloadState?.status
        if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PAUSED) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { downloadState.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dlGb = String.format("%.2f", downloadState.downloadedBytes / 1e9)
                    val totGb = String.format("%.2f", downloadState.totalBytes / 1e9)
                    val speedMb = String.format("%.1f MB/s", downloadState.speedBytesPerSec / 1e6)
                    Text(
                        text = if (status == DownloadStatus.DOWNLOADING) {
                            "$dlGb / $totGb GB · $speedMb"
                        } else {
                            "${if (s.isEnglish) "Paused" else "Duraklatıldı"} ($dlGb / $totGb GB)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (status == DownloadStatus.DOWNLOADING) {
                        OutlinedButton(onClick = onPause, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.pause)
                        }
                    } else {
                        Button(onClick = onDownload, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.resume)
                        }
                    }
                }
            }
        } else {
            if (status == DownloadStatus.FAILED && !downloadState.errorTr.isNullOrBlank()) {
                Text(
                    text = downloadState.errorTr,
                    style = MaterialTheme.typography.labelSmall,
                    color = GeminiColors.DangerRed
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (isInstalled) {
                    Text(
                        text = s.installedReady,
                        style = MaterialTheme.typography.labelMedium,
                        color = GeminiColors.SafeGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Button(onClick = onDownload, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${s.download} (${model.fileSizeGbFormatted()})")
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDownloadCard(task: DownloadTaskState, onPause: () -> Unit) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        LinearProgressIndicator(
            progress = { task.progress },
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = task.errorTr ?: "${String.format("%.2f", task.downloadedBytes / 1e9)} GB · ${String.format("%.1f MB/s", task.speedBytesPerSec / 1e6)}",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onPause) { Text(s.stop) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditNicknameDialog(
    profile: AiProfileEntity,
    onDismiss: () -> Unit,
    onSave: (AiProfileEntity) -> Unit
) {
    val s = LocalStrings.current
    var nickname by remember { mutableStateOf(profile.nickname) }
    var emoji by remember { mutableStateOf(profile.emoji) }
    var remoteModelId by remember { mutableStateOf(profile.remoteModelId ?: "") }
    var systemPrompt by remember { mutableStateOf(profile.systemPrompt) }
    var temperature by remember { mutableFloatStateOf(profile.temperature) }
    var selectedCategories by remember { mutableStateOf(profile.categories()) }

    val quickEmojis = listOf("⚡", "💎", "💻", "🧠", "🐬", "✨", "🔮", "🔥", "🦊", "🌐", "🤖", "🎯")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(s.nicknameDialogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text(s.nicknameFieldLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (profile.isCloudApi()) {
                    OutlinedTextField(
                        value = remoteModelId,
                        onValueChange = { remoteModelId = it },
                        label = { Text("API Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(s.emojiSelectLabel, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickEmojis.forEach { e ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (emoji == e) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { emoji = e }
                                .padding(8.dp)
                        ) {
                            Text(e, fontSize = 18.sp)
                        }
                    }
                }
                Text(s.routingCategoriesLabel, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RouteCategory.entries.forEach { cat ->
                        val active = cat in selectedCategories
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedCategories = if (active && selectedCategories.size > 1) {
                                    selectedCategories - cat
                                } else {
                                    selectedCategories + cat
                                }
                            },
                            label = { Text(cat.localizedShort(s.isEnglish)) }
                        )
                    }
                }
                Text(s.promptPresetsLabel, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.promptPresets.forEach { p ->
                        FilterChip(
                            selected = systemPrompt == p.prompt,
                            onClick = { systemPrompt = p.prompt },
                            label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text(s.systemPromptLabel) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = String.format(s.temperatureLabelFormat, temperature),
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0.1f..1.3f
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    profile.copy(
                        nickname = nickname.trim().ifBlank { profile.nickname },
                        emoji = emoji.trim().ifBlank { profile.emoji },
                        remoteModelId = if (profile.isCloudApi()) remoteModelId.trim().ifBlank { profile.remoteModelId } else profile.remoteModelId,
                        systemPrompt = systemPrompt.trim(),
                        temperature = temperature,
                        categoriesCsv = selectedCategories.joinToString(",") { it.name }
                    )
                )
            }) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClonePersonaDialog(
    source: AiProfileEntity,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, Set<RouteCategory>) -> Unit
) {
    val s = LocalStrings.current
    var nickname by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🦊") }
    var systemPrompt by remember { mutableStateOf(source.systemPrompt) }
    var categories by remember { mutableStateOf(setOf(RouteCategory.CODE)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(s.cloneDialogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = String.format(s.cloneDialogSubFormat, source.baseModelName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text(s.nicknameFieldLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it },
                    label = { Text("Emoji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RouteCategory.entries.forEach { cat ->
                        val active = cat in categories
                        FilterChip(
                            selected = active,
                            onClick = {
                                categories = if (active && categories.size > 1) categories - cat else categories + cat
                            },
                            label = { Text(cat.localizedShort(s.isEnglish)) }
                        )
                    }
                }
                Text(s.promptPresetsLabel, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.promptPresets.forEach { p ->
                        FilterChip(
                            selected = systemPrompt == p.prompt,
                            onClick = { systemPrompt = p.prompt },
                            label = { Text(p.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text(s.systemPromptLabel) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = nickname.isNotBlank(),
                onClick = { onCreate(nickname, emoji, systemPrompt, categories) }
            ) {
                Text(s.createBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomUrlDialog(
    onDismiss: () -> Unit,
    onDownload: (String, String, String, Set<RouteCategory>) -> Unit
) {
    val s = LocalStrings.current
    var url by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🤖") }
    var categories by remember { mutableStateOf(setOf(RouteCategory.GENERAL)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(if (s.isEnglish) "Download Custom GGUF URL" else "Özel GGUF Linki İndir") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(if (s.isEnglish) "Direct .gguf Hugging Face URL" else "Direkt .gguf Hugging Face URL") },
                    placeholder = { Text("https://huggingface.co/.../resolve/main/model.gguf") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text(s.nicknameFieldLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it },
                    label = { Text("Emoji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RouteCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = cat in categories,
                            onClick = {
                                categories = if (cat in categories && categories.size > 1) categories - cat else categories + cat
                            },
                            label = { Text(cat.localizedShort(s.isEnglish)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = url.startsWith("http"),
                onClick = { onDownload(url, nickname, emoji, categories) }
            ) {
                Text(if (s.isEnglish) "Start Download" else "İndirmeyi Başlat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
