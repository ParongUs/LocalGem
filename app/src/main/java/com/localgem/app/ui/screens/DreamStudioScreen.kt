package com.localgem.app.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
    onPauseDownload: (String) -> Unit,
    onImportLocalSdModel: (Uri, String) -> Unit,
    onSaveToGallery: (File) -> Unit,
    onDeleteImage: (File) -> Unit
) {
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

    val resolutions = listOf(
        Triple("512×512 (1:1)", 512, 512),
        Triple("512×768 (Dikey)", 512, 768),
        Triple("768×512 (Yatay)", 768, 512),
        Triple("384×512 (Hızlı)", 384, 512)
    )
    val styleChips = listOf(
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
                    contentDescription = "Geri",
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
                    text = "Yerel Offline Stable Diffusion + Ücretsiz Bulut FLUX",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!bannerMessageTr.isNullOrBlank()) {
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
                    text = bannerMessageTr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text("Tamam", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("✨ Oluştur") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("🖼️ Galeri (${dreamState.savedImages.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("📦 SD Modeller") })
        }

        when (selectedTab) {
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
                                    contentDescription = "Üretilen görsel",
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
                                        text = "Hayal ettiğin sahneyi yaz, çizelim ✨",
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
                                            text = dreamState.statusTextTr ?: "Çiziliyor...",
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
                                        Text("Galeriye Kaydet")
                                    }
                                    OutlinedButton(
                                        onClick = { viewingImage = currentFile },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Tam Ekran")
                                    }
                                }
                            }
                        }
                    }

                    // Backend Mode Selector (Local Offline SD.cpp vs Free Cloud FLUX/Turbo)
                    item {
                        Text("Çizim Motoru", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DreamBackend.entries.forEach { b ->
                                FilterChip(
                                    selected = dreamState.selectedBackend == b,
                                    onClick = { onSelectBackend(b) },
                                    label = { Text(b.labelTr) }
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
                                        Text("Yerel SD modeli henüz indirilmemiş", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = "SD Modeller sekmesinden SD-Turbo (2.19 GB) indirin veya şimdilik Bulut FLUX seçin.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { selectedTab = 2 }) { Text("İndir") }
                                }
                            } else {
                                Text("Yerel SD Modeli", style = MaterialTheme.typography.labelMedium)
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
                                            label = { Text(file.nameWithoutExtension.take(24), maxLines = 1) }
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
                            label = { Text("İstem (Ne çizilsin? İngilizce en iyi sonucu verir)") },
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
                                label = { Text("Negatif İstem (İstenmeyenler)") },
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
                            Text("Çözünürlük", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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
                                Text("Adım Sayısı (Steps — Turbo: 2-4, SD1.5: 16-20): $steps", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = steps.toFloat(),
                                    onValueChange = { steps = it.toInt() },
                                    valueRange = 1f..30f
                                )
                                Text("CFG Ölçeği (Turbo: 1.0, SD1.5: 7.0): ${String.format("%.1f", cfgScale)}", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = cfgScale,
                                    onValueChange = { cfgScale = it },
                                    valueRange = 1.0f..12.0f
                                )
                                Text("Sampler", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    samplers.forEach { s ->
                                        FilterChip(
                                            selected = sampler == s,
                                            onClick = { sampler = s },
                                            label = { Text(s, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = seedText,
                                onValueChange = { seedText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                                label = { Text("Tohum / Seed (-1 = Rastgele)") },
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
                                Text("Üretimi Durdur", fontWeight = FontWeight.SemiBold)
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
                                Text("Görsel Oluştur ✨", fontWeight = FontWeight.SemiBold)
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
                            text = "Henüz oluşturulan görsel yok ✨",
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

            // --- TAB 2: LOCAL OFFLINE STABLE DIFFUSION MODEL CATALOG ---
            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedButton(
                            onClick = { sdFilePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Telefondan SD Modeli Ekle (.gguf / .safetensors / .ckpt)")
                        }
                    }

                    items(ImageModelCatalog.models, key = { it.id }) { sdModel ->
                        val installed = dreamState.localSdModels.any { it.name == sdModel.fileName }
                        val task = downloads[sdModel.id]
                        SdCatalogCard(
                            model = sdModel,
                            isInstalled = installed,
                            downloadState = task,
                            onDownload = { onDownloadSdModel(sdModel) },
                            onPause = { onPauseDownload(sdModel.id) }
                        )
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
                    Image(
                        bitmap = fullBmp.asImageBitmap(),
                        contentDescription = file.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveToGallery(file)
                    viewingImage = null
                }) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Galeriye Kaydet")
                }
            },
            dismissButton = {
                Row {
                    IconButton(onClick = {
                        onDeleteImage(file)
                        viewingImage = null
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = GeminiColors.DangerRed)
                    }
                    TextButton(onClick = { viewingImage = null }) { Text("Kapat") }
                }
            }
        )
    }
}

@Composable
private fun SdCatalogCard(
    model: ImageCatalogModel,
    isInstalled: Boolean,
    downloadState: DownloadTaskState?,
    onDownload: () -> Unit,
    onPause: () -> Unit
) {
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
            Text(text = model.emoji, fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${model.quantLabel} · ${model.sizeGbFormatted()} · ${model.defaultSteps} adım · CFG ${model.defaultCfg}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = model.summaryTr,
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
                    text = if (status == DownloadStatus.DOWNLOADING) "$dlGb / $totGb GB · $speed" else "Duraklatıldı ($dlGb / $totGb GB)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (status == DownloadStatus.DOWNLOADING) {
                    OutlinedButton(onClick = onPause) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Duraklat")
                    }
                } else {
                    Button(onClick = onDownload) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Devam Et")
                    }
                }
            }
        } else {
            if (status == DownloadStatus.FAILED && !downloadState.errorTr.isNullOrBlank()) {
                Text(downloadState.errorTr, style = MaterialTheme.typography.labelSmall, color = GeminiColors.DangerRed)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (isInstalled) {
                    Text(
                        text = "✓ İndirildi · Çevrimdışı Hazır",
                        style = MaterialTheme.typography.labelMedium,
                        color = GeminiColors.SafeGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Button(onClick = onDownload, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Arkaplanda İndir (${model.sizeGbFormatted()})")
                    }
                }
            }
        }
    }
}
