package com.localgem.app.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localgem.app.data.AiProfileEntity
import com.localgem.app.models.CatalogModel
import com.localgem.app.models.DownloadStatus
import com.localgem.app.models.DownloadTaskState
import com.localgem.app.models.ModelCatalog
import com.localgem.app.models.RamFitTier
import com.localgem.app.models.RouteCategory
import com.localgem.app.ui.theme.GeminiColors
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelHubScreen(
    installedProfiles: List<AiProfileEntity>,
    downloads: Map<String, DownloadTaskState>,
    loadedModelPath: String?,
    onBack: () -> Unit,
    onStartCatalogDownload: (CatalogModel) -> Unit,
    onPauseDownload: (String) -> Unit,
    onStartCustomUrlDownload: (String, String, String, Set<RouteCategory>) -> Unit,
    onImportLocalGguf: (Uri, String, String, String) -> Unit,
    onUpdateProfile: (AiProfileEntity) -> Unit,
    onCloneProfile: (AiProfileEntity, String, String, String, Set<RouteCategory>) -> Unit,
    onDeleteProfile: (AiProfileEntity, Boolean) -> Unit,
    onUnloadModel: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(if (installedProfiles.isEmpty()) 1 else 0) }
    var editingProfile by remember { mutableStateOf<AiProfileEntity?>(null) }
    var cloningProfile by remember { mutableStateOf<AiProfileEntity?>(null) }
    var showCustomUrlDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var fileName = "yerel_model.gguf"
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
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
                    contentDescription = "Geri",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Model Merkezi & Lakaplar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Mi 13 Pro (12 GB RAM) için doğrulanmış sansürsüz GGUF'lar",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                text = { Text("AI'larım & Lakaplar (${installedProfiles.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Sansürsüz Katalog") }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (installedProfiles.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Henüz indirilmiş yerel AI yok", fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Sansürsüz Katalog sekmesinden tek tıkla indirebilir veya telefonunuzdaki .gguf dosyasını ekleyebilirsiniz.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(onClick = { selectedTab = 1 }) {
                                    Text("Sansürsüz Katalogu Aç")
                                }
                            }
                        }
                    }
                } else {
                    items(installedProfiles, key = { it.id }) { profile ->
                        val isLoaded = loadedModelPath == profile.localFilePath
                        val fileExists = File(profile.localFilePath).exists()
                        InstalledProfileCard(
                            profile = profile,
                            isLoaded = isLoaded,
                            fileExists = fileExists,
                            onEdit = { editingProfile = profile },
                            onClone = { cloningProfile = profile },
                            onUnload = onUnloadModel,
                            onDelete = { onDeleteProfile(profile, true) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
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
                            Text("Özel URL", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(".gguf Ekle", maxLines = 1)
                        }
                    }
                }

                // Active custom downloads if any
                val customDownloads = downloads.values.filter { d ->
                    ModelCatalog.curatedModels.none { it.id == d.id } &&
                        d.status != DownloadStatus.COMPLETED
                }
                items(customDownloads, key = { it.id }) { task ->
                    ActiveDownloadCard(task = task, onPause = { onPauseDownload(task.id) })
                }

                items(ModelCatalog.curatedModels, key = { it.id }) { model ->
                    val installed = installedProfiles.any { it.catalogId == model.id && File(it.localFilePath).exists() }
                    val task = downloads[model.id]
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledProfileCard(
    profile: AiProfileEntity,
    isLoaded: Boolean,
    fileExists: Boolean,
    onEdit: () -> Unit,
    onClone: () -> Unit,
    onUnload: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (isLoaded) GeminiColors.SafeGreen.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                RoundedCornerShape(18.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = profile.emoji, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.nickname,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isLoaded) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "● RAM'de Aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = GeminiColors.SafeGreen
                        )
                    } else if (!fileExists) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Dosya Eksik",
                            style = MaterialTheme.typography.labelSmall,
                            color = GeminiColors.DangerRed
                        )
                    }
                }
                Text(
                    text = "${profile.baseModelName} · ${profile.quantLabel} · ${String.format("%.2f GB", profile.fileSizeBytes / 1e9)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = cat.shortTr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Lakap & Ayar", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onClone,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Yeni Lakap", style = MaterialTheme.typography.labelMedium)
            }
            if (isLoaded) {
                TextButton(onClick = onUnload) {
                    Text("Boşalt")
                }
            } else {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Sil",
                        tint = GeminiColors.DangerRed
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
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${model.quantLabel} · ${model.fileSizeGbFormatted()} · ${model.huggingFaceRepo}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                text = model.ramFitTier.labelTr,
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
                    Text(cat.shortTr, style = MaterialTheme.typography.labelSmall)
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
                            "Duraklatıldı ($dlGb / $totGb GB)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (status == DownloadStatus.DOWNLOADING) {
                        OutlinedButton(onClick = onPause, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Duraklat")
                        }
                    } else {
                        Button(onClick = onDownload, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Devam Et")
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
                        text = "✓ İndirildi ve Hazır",
                        style = MaterialTheme.typography.labelMedium,
                        color = GeminiColors.SafeGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Button(onClick = onDownload, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("İndir (${model.fileSizeGbFormatted()})")
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDownloadCard(task: DownloadTaskState, onPause: () -> Unit) {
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
            TextButton(onClick = onPause) { Text("Durdur") }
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
    var nickname by remember { mutableStateOf(profile.nickname) }
    var emoji by remember { mutableStateOf(profile.emoji) }
    var systemPrompt by remember { mutableStateOf(profile.systemPrompt) }
    var temperature by remember { mutableFloatStateOf(profile.temperature) }
    var selectedCategories by remember { mutableStateOf(profile.categories()) }

    val quickEmojis = listOf("⚡", "🐬", "💻", "🧠", "✨", "🔮", "🔥", "🦊", "🦅", "🤖", "🛡️", "🎯")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("AI Lakabı ve Kişilik Ayarı") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("Lakap (Ör: Kodçu, Bilge, Kanka)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Emoji Seç", style = MaterialTheme.typography.labelMedium)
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
                Text("Otomatik Yönlendirme Uzmanlıkları", style = MaterialTheme.typography.labelMedium)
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
                            label = { Text(cat.shortTr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("Sistem İstemi (Kişilik / Kurallar)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Yaratıcılık (Temperature): ${String.format("%.2f", temperature)}",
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
                        systemPrompt = systemPrompt.trim(),
                        temperature = temperature,
                        categoriesCsv = selectedCategories.joinToString(",") { it.name }
                    )
                )
            }) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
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
    var nickname by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🦊") }
    var systemPrompt by remember { mutableStateOf(source.systemPrompt) }
    var categories by remember { mutableStateOf(setOf(RouteCategory.CREATIVE)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("Aynı Modelden Yeni Lakap Oluştur") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${source.baseModelName} dosyasını paylaşır — telefonunuzda 0 MB ek yer kaplar!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("Yeni Lakap (Ör: Felsefeci, Senarist)") },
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
                            label = { Text(cat.shortTr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("Bu Lakabın Kişilik İstemi") },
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
                Text("Oluştur")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomUrlDialog(
    onDismiss: () -> Unit,
    onDownload: (String, String, String, Set<RouteCategory>) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🤖") }
    var categories by remember { mutableStateOf(setOf(RouteCategory.GENERAL)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("Özel GGUF Linki İndir") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Direkt .gguf Hugging Face URL") },
                    placeholder = { Text("https://huggingface.co/.../resolve/main/model.gguf") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("AI Lakabı") },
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
                            label = { Text(cat.shortTr) }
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
                Text("İndirmeyi Başlat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
