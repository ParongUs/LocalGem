package com.localgem.app.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localgem.app.image.ImageCatalogModel
import com.localgem.app.image.ImageModelCatalog
import com.localgem.app.models.DownloadStatus
import com.localgem.app.models.DownloadTaskState
import com.localgem.app.ui.DreamBackend
import com.localgem.app.ui.DreamUiState
import com.localgem.app.ui.components.GeminiSparkle
import com.localgem.app.ui.i18n.LocalStrings
import com.localgem.app.ui.i18n.localizedLabel
import com.localgem.app.ui.theme.GeminiColors
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DreamStudioScreen(
    dreamState: DreamUiState,
    downloads: Map<String, DownloadTaskState>,
    bannerMessageTr: String?,
    onDismissBanner: () -> Unit,
    onBack: () -> Unit,
    onSelectBackend: (DreamBackend) -> Unit,
    onSelectLocalModelPath: (String) -> Unit,
    onGenerate: (
        prompt: String,
        negativePrompt: String,
        width: Int,
        height: Int,
        steps: Int,
        cfg: Float,
        seed: Long,
        sampler: String
    ) -> Unit,
    onCancelGeneration: () -> Unit,
    onDownloadSdModel: (ImageCatalogModel) -> Unit,
    onDeleteSdModel: (File) -> Unit,
    onPauseDownload: (String) -> Unit,
    onImportLocalSdModel: (Uri, String) -> Unit,
    onSaveToGallery: (File) -> Unit,
    onDeleteImage: (File) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var prompt by remember { mutableStateOf(dreamState.lastPrompt) }
    var negativePrompt by remember { mutableStateOf("blurry, low quality, deformed, watermark, text, ugly") }
    var selectedResIdx by remember { mutableIntStateOf(0) }
    var steps by remember { mutableIntStateOf(4) }
    var cfgScale by remember { mutableFloatStateOf(1.0f) }
    var sampler by remember { mutableStateOf("euler_a") }
    var seedText by remember { mutableStateOf("-1") }
    var viewingImage by remember { mutableStateOf<File?>(null) }

    val resolutions = if (s.isEnglish) listOf(
        Triple("512×512 (1:1)", 512, 512),
        Triple("512×768 (Portrait)", 512, 768),
        Triple("768×512 (Landscape)", 768, 512),
        Triple("384×512 (Fast)", 384, 512)
    ) else listOf(
        Triple("512×512 (1:1)", 512, 512),
        Triple("512×768 (Dikey)", 512, 768),
        Triple("768×512 (Yatay)", 768, 512),
        Triple("384×512 (Hızlı)", 384, 512)
    )
    val styleChips = if (s.isEnglish) listOf(
        "Photorealistic" to ", photorealistic, 8k uhd, sharp focus, natural lighting",
        "Anime" to ", anime illustration, studio quality, vibrant colors, crisp lineart",
        "Cyberpunk" to ", cyberpunk neon city, rain reflections, dramatic lighting, futuristic",
        "Cinematic" to ", cinematic film still, depth of field, moody atmospheric lighting",
        "3D Render" to ", octane render, unreal engine 5, intricate details, volumetric light"
    ) else listOf(
        "Fotogerçekçi" to ", photorealistic, 8k uhd, sharp focus, natural lighting",
        "Anime" to ", anime illustration, studio quality, vibrant colors, crisp lineart",
        "Siberpunk" to ", cyberpunk neon city, rain reflections, dramatic lighting, futuristic",
        "Sinematik" to ", cinematic film still, depth of field, moody atmospheric lighting",
        "3D Render" to ", octane render, unreal engine 5, intricate details, volumetric light"
    )
    val samplers = listOf("auto", "euler_a", "euler", "lcm", "dpm++2m")

    val sdFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var name = "custom_sd.gguf"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
            onImportLocalSdModel(uri, name)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Header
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
            GeminiSparkle(size = 22.dp, animated = dreamState.isGenerating)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LocalGem Dream ✨",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = s.dreamSubtitle,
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
                    Text(s.ok, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.dreamTabCreate) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(String.format(s.dreamTabGalleryFormat, dreamState.savedImages.size)) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(s.dreamTabSdModels) })
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "dream_tab_transition"
        ) { activeTab ->
        when (activeTab) {
            // --- TAB 0: CREATE (LOCAL DREAM STYLE) ---
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Preview / Generated Canvas
                    item {
                        val displayPath = if (dreamState.isGenerating) {
                            dreamState.previewImagePath ?: dreamState.currentImagePath
                        } else {
                            dreamState.currentImagePath
                        }
                        val previewTick = dreamState.previewTick
                        val bitmap = remember(displayPath, previewTick) {
                            if (displayPath != null && File(displayPath).exists()) {
                                runCatching { BitmapFactory.decodeFile(displayPath) }.getOrNull()
                            } else null
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                                .clickable(enabled = !dreamState.isGenerating && displayPath != null) {
                                    displayPath?.let { viewingImage = File(it) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = if (s.isEnglish) "Generated image" else "Üretilen görsel",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = s.dreamEmptyCanvas,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (dreamState.isGenerating) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .padding(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = dreamState.statusTextTr ?: if (s.isEnglish) "Generating..." else "Çiziliyor...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White
                                        )
                                        if (dreamState.totalSteps > 0) {
                                            LinearProgressIndicator(
                                                progress = { (dreamState.currentStep.toFloat() / dreamState.totalSteps.toFloat()).coerceIn(0f, 1f) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        } else {
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            }
                        }

                        if (!dreamState.isGenerating && dreamState.currentImagePath != null) {
                            val currentFile = File(dreamState.currentImagePath)
                            if (currentFile.exists()) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onSaveToGallery(currentFile) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.saveToGalleryBtn)
                                    }
                                    OutlinedButton(
                                        onClick = { viewingImage = currentFile },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(s.fullScreenBtn)
                                    }
                                }
                            }
                        }
                    }

                    // Backend Mode Selector (Local Offline SD.cpp vs Free Cloud FLUX/Turbo)
                    item {
                        Text(s.drawingEngineLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DreamBackend.entries.forEach { b ->
                                FilterChip(
                                    selected = dreamState.selectedBackend == b,
                                    onClick = { onSelectBackend(b) },
                                    label = { Text(b.localizedLabel(s)) }
                                )
                            }
                        }
                    }

                    // Local SD Model selector when Local Offline mode active
                    if (dreamState.selectedBackend == DreamBackend.LOCAL_SD) {
                        item {
                            if (dreamState.localSdModels.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, GeminiColors.WarnAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.noLocalSdTitle, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = s.noLocalSdSub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { selectedTab = 2 }) { Text(s.download) }
                                }
                            } else {
                                Text(s.localSdModelLabel, style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.height(4.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    dreamState.localSdModels.forEach { file ->
                                        val isSelected = dreamState.selectedLocalModelPath == file.absolutePath
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                onSelectLocalModelPath(file.absolutePath)
                                                val match = ImageModelCatalog.models.find { it.fileName == file.name }
                                                if (match != null) {
                                                    steps = match.defaultSteps
                                                    cfgScale = match.defaultCfg
                                                    sampler = match.defaultSampler
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = file.nameWithoutExtension,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 200.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Prompt & Style Chips
                    item {
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = { Text(s.promptFieldLabel) },
                            placeholder = { Text("A cyberpunk samurai standing in rainy neon Istanbul, 8k...") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            styleChips.forEach { (label, suffix) ->
                                FilterChip(
                                    selected = false,
                                    onClick = { prompt = (prompt.trim() + suffix).trim() },
                                    label = { Text("+ $label", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    // Negative prompt (for Local SD)
                    if (dreamState.selectedBackend == DreamBackend.LOCAL_SD) {
                        item {
                            OutlinedTextField(
                                value = negativePrompt,
                                onValueChange = { negativePrompt = it },
                                label = { Text(s.negativePromptLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Resolution & Local Dream Parameters
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(s.resolutionLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                resolutions.forEachIndexed { idx, (label, _, _) ->
                                    FilterChip(
                                        selected = selectedResIdx == idx,
                                        onClick = { selectedResIdx = idx },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            if (dreamState.selectedBackend == DreamBackend.LOCAL_SD) {
                                Text(String.format(s.stepsLabelFormat, steps), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = steps.toFloat(),
                                    onValueChange = { steps = it.toInt() },
                                    valueRange = 1f..30f
                                )
                                Text(String.format(s.cfgLabelFormat, cfgScale), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = cfgScale,
                                    onValueChange = { cfgScale = it },
                                    valueRange = 1.0f..12.0f
                                )
                                Text("Sampler", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    samplers.forEach { sm ->
                                        FilterChip(
                                            selected = sampler == sm,
                                            onClick = { sampler = sm },
                                            label = { Text(sm, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = seedText,
                                onValueChange = { seedText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                                label = { Text(s.seedFieldLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Generate / Stop Button
                    item {
                        val (_, w, h) = resolutions[selectedResIdx]
                        if (dreamState.isGenerating) {
                            Button(
                                onClick = onCancelGeneration,
                                colors = ButtonDefaults.buttonColors(containerColor = GeminiColors.DangerRed),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(s.stopGenBtn, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    val seed = seedText.toLongOrNull() ?: -1L
                                    onGenerate(prompt, negativePrompt, w, h, steps, cfgScale, seed, sampler)
                                },
                                enabled = prompt.isNotBlank(),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(s.generateImageBtn, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // --- TAB 1: GENERATED IMAGE GALLERY ---
            1 -> {
                if (dreamState.savedImages.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = s.noGalleryImages,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(dreamState.savedImages, key = { it.absolutePath }) { file ->
                            val bmp = remember(file.absolutePath) {
                                runCatching {
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                    BitmapFactory.decodeFile(file.absolutePath, opts)
                                }.getOrNull()
                            }
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                    .clickable { viewingImage = file }
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = file.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- TAB 2: LOCAL OFFLINE STABLE DIFFUSION MODEL CATALOG (CPU + NPU) ---
            2 -> {
                val npuInfo = remember { com.localgem.app.image.NpuHardwareDetector.detectCurrentDevice() }
                var modelSubTab by remember { mutableIntStateOf(0) } // 0 = CPU (GGUF), 1 = NPU (QNN)
                var selectedNpuTier by remember { mutableStateOf(npuInfo.recommendedTier) }
                val activeCatalog = remember(modelSubTab, selectedNpuTier) {
                    if (modelSubTab == 0) ImageModelCatalog.models
                    else ImageModelCatalog.npuModelsForTier(selectedNpuTier)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Local Dream-style CPU / NPU switcher
                    item(key = "sd_cpu_npu_switch") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = modelSubTab == 0,
                                    onClick = { modelSubTab = 0 },
                                    modifier = Modifier.weight(1f),
                                    label = {
                                        Text(
                                            text = if (s.isEnglish) "💻 CPU Models (${ImageModelCatalog.models.size})" else "💻 CPU Modelleri (${ImageModelCatalog.models.size})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = modelSubTab == 1,
                                    onClick = { modelSubTab = 1 },
                                    modifier = Modifier.weight(1f),
                                    label = {
                                        Text(
                                            text = if (s.isEnglish) "⚡ NPU Models (8)" else "⚡ NPU Modelleri (8)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }

                            if (modelSubTab == 1) {
                                // Live NPU SoC Detection & QNN Chip Tier Selector
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (npuInfo.isQualcommSnapdragon) GeminiColors.SparklePurple.copy(alpha = 0.14f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        )
                                        .border(
                                            1.dp,
                                            if (npuInfo.isQualcommSnapdragon) GeminiColors.SparklePurple.copy(alpha = 0.55f)
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (s.isEnglish) "⚡ NPU Hardware Detection (Qualcomm QNN)" else "⚡ NPU Donanım Algılama (Qualcomm QNN)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = npuInfo.status(s.isEnglish),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        com.localgem.app.image.QnnChipTier.entries.forEach { tier ->
                                            FilterChip(
                                                selected = selectedNpuTier == tier,
                                                onClick = { selectedNpuTier = tier },
                                                label = {
                                                    Text(
                                                        text = tier.label(s.isEnglish),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (s.isEnglish) {
                                            "Note: QNN .zip packages match Local Dream's Hexagon NPU format (xororz/sd-qnn). LocalGem's built-in open-source engine (sd.cpp) cannot bundle Qualcomm's proprietary QNN HTP binary, so downloaded QNN packs are stored for NPU runtimes/Local Dream; for instant rendering directly inside LocalGem on any phone, use the 4–6 step LCM/Turbo models in the CPU tab."
                                        } else {
                                            "Not: QNN .zip paketleri Local Dream'in Hexagon NPU formatıyla (xororz/sd-qnn) birebir uyumludur. Yerleşik açık kaynak sd.cpp motoru Qualcomm'un kapalı lisanslı QNN HTP ikilisini içeremediğinden indirilen NPU paketleri cihazda hazır tutulur; doğrudan LocalGem içinde hızlı çizim için CPU sekmesindeki 4–6 adımlı DreamShaper LCM / Turbo modellerini kullanabilirsiniz."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { sdFilePicker.launch(arrayOf("*/*")) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.importSdModelBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    items(activeCatalog, key = { it.id }) { sdModel ->
                        val installedFile = if (sdModel.accelerator == com.localgem.app.image.ImageAccelerator.NPU_QNN) {
                            dreamState.localNpuPacks.find { it.name == sdModel.fileName }
                        } else {
                            dreamState.localSdModels.find { it.name == sdModel.fileName }
                        }
                        val task = downloads[sdModel.id]
                        SdCatalogCard(
                            model = sdModel,
                            installedFile = installedFile,
                            downloadState = task,
                            onDownload = { onDownloadSdModel(sdModel) },
                            onPause = { onPauseDownload(sdModel.id) },
                            onDelete = { file -> onDeleteSdModel(file) }
                        )
                    }
                }
            }
        }
        }
    }

    viewingImage?.let { file ->
        val fullBmp = remember(file.absolutePath) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { viewingImage = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                if (fullBmp != null) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Image(
                            bitmap = fullBmp.asImageBitmap(),
                            contentDescription = file.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveToGallery(file)
                    viewingImage = null
                }) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.saveToGalleryBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                Row {
                    IconButton(onClick = {
                        onDeleteImage(file)
                        viewingImage = null
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = GeminiColors.DangerRed)
                    }
                    TextButton(onClick = { viewingImage = null }) { Text(s.close) }
                }
            }
        )
    }
}

@Composable
private fun SdCatalogCard(
    model: ImageCatalogModel,
    installedFile: File?,
    downloadState: DownloadTaskState?,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onDelete: (File) -> Unit
) {
    val s = LocalStrings.current
    val isNpu = model.accelerator == com.localgem.app.image.ImageAccelerator.NPU_QNN
    val accentColor = if (isNpu) GeminiColors.SparklePurple else GeminiColors.SparkleBlue
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = model.emoji, fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = model.displayName,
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
                            .background(accentColor.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = model.accelerator.badge(s.isEnglish),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                val stepUnit = if (s.isEnglish) "steps" else "adım"
                Text(
                    text = "${model.quantLabel} · ${model.sizeGbFormatted()} · ${model.defaultSteps} $stepUnit · CFG ${model.defaultCfg}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = model.summary(s.isEnglish),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val status = downloadState?.status
        if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PAUSED) {
            LinearProgressIndicator(
                progress = { downloadState.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val dlGb = String.format("%.2f", downloadState.downloadedBytes / 1e9)
                val totGb = String.format("%.2f", downloadState.totalBytes / 1e9)
                val speed = String.format("%.1f MB/s", downloadState.speedBytesPerSec / 1e6)
                Text(
                    text = if (status == DownloadStatus.DOWNLOADING) "$dlGb / $totGb GB · $speed" else "${if (s.isEnglish) "Paused" else "Duraklatıldı"} ($dlGb / $totGb GB)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                if (status == DownloadStatus.DOWNLOADING) {
                    OutlinedButton(onClick = onPause) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.pause, maxLines = 1, softWrap = false)
                    }
                } else {
                    Button(onClick = onDownload) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.resume, maxLines = 1, softWrap = false)
                    }
                }
            }
        } else {
            if (status == DownloadStatus.FAILED && !downloadState.errorTr.isNullOrBlank()) {
                Text(downloadState.errorTr, style = MaterialTheme.typography.labelSmall, color = GeminiColors.DangerRed)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (installedFile != null) {
                    Text(
                        text = if (isNpu) {
                            if (s.isEnglish) "✓ QNN Pack Downloaded" else "✓ QNN Paketi İndirildi"
                        } else s.offlineReady,
                        style = MaterialTheme.typography.labelMedium,
                        color = GeminiColors.SafeGreen,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onDelete(installedFile) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = s.delete,
                            tint = GeminiColors.DangerRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Button(onClick = onDownload, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = String.format(s.bgDownloadFormat, model.sizeGbFormatted()),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
