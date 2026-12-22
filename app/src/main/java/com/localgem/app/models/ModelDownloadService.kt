package com.localgem.app.models

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.localgem.app.LocalGemApp
import com.localgem.app.MainActivity
import com.localgem.app.R
import com.localgem.app.data.AiProfileEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Foreground download service ensuring multi-GB Hugging Face GGUF models continue
 * downloading reliably in the background and with screen off on Xiaomi HyperOS / MIUI.
 *
 * - Holds PARTIAL_WAKE_LOCK + WifiLock while active downloads run.
 * - Shows live progress bar, speed (MB/s), and Pause action in Android notification tray.
 * - Registers downloaded models directly into Room DB even if the UI Activity was closed.
 */
class ModelDownloadService : Service() {

    companion object {
        private const val CHANNEL_PROGRESS_ID = "localgem_downloads_progress"
        private const val CHANNEL_DONE_ID = "localgem_downloads_done"
        private const val NOTIFICATION_PROGRESS_ID = 7101

        private const val ACTION_START_CATALOG = "com.localgem.app.action.START_CATALOG"
        private const val ACTION_START_SD_CATALOG = "com.localgem.app.action.START_SD_CATALOG"
        private const val ACTION_START_CUSTOM = "com.localgem.app.action.START_CUSTOM"
        private const val ACTION_PAUSE = "com.localgem.app.action.PAUSE"
        private const val ACTION_PAUSE_ALL = "com.localgem.app.action.PAUSE_ALL"

        private const val EXTRA_ID = "id"
        private const val EXTRA_CATALOG_ID = "catalog_id"
        private const val EXTRA_URL = "url"
        private const val EXTRA_NICKNAME = "nickname"
        private const val EXTRA_EMOJI = "emoji"
        private const val EXTRA_CATEGORIES = "categories"

        fun startCatalogDownload(context: Context, catalogId: String) {
            val intent = Intent(context, ModelDownloadService::class.java).apply {
                action = ACTION_START_CATALOG
                putExtra(EXTRA_CATALOG_ID, catalogId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startSdCatalogDownload(context: Context, sdCatalogId: String) {
            val intent = Intent(context, ModelDownloadService::class.java).apply {
                action = ACTION_START_SD_CATALOG
                putExtra(EXTRA_CATALOG_ID, sdCatalogId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startCustomDownload(
            context: Context,
            url: String,
            nickname: String,
            emoji: String,
            categoriesCsv: String
        ) {
            val intent = Intent(context, ModelDownloadService::class.java).apply {
                action = ACTION_START_CUSTOM
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_NICKNAME, nickname)
                putExtra(EXTRA_EMOJI, emoji)
                putExtra(EXTRA_CATEGORIES, categoriesCsv)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseDownload(context: Context, id: String) {
            val intent = Intent(context, ModelDownloadService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_ID, id)
            }
            context.startService(intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeIds = ConcurrentHashMap.newKeySet<String>()
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private val app: LocalGemApp get() = application as LocalGemApp

    override fun onCreate() {
        super.onCreate()
        createChannels()
        startProgressNotificationLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_CATALOG -> {
                val catalogId = intent.getStringExtra(EXTRA_CATALOG_ID)
                val model = ModelCatalog.curatedModels.find { it.id == catalogId }
                if (model != null) {
                    startForegroundSafely(buildProgressNotification("İndirme başlatılıyor: ${model.defaultEmoji} ${model.defaultNickname}", 0, indeterminate = true))
                    launchCatalogDownload(model)
                } else {
                    stopIfIdle()
                }
            }

            ACTION_START_SD_CATALOG -> {
                val sdId = intent.getStringExtra(EXTRA_CATALOG_ID)
                val sdModel = com.localgem.app.image.ImageModelCatalog.models.find { it.id == sdId }
                if (sdModel != null) {
                    startForegroundSafely(buildProgressNotification("Görsel modeli indiriliyor: ${sdModel.emoji} ${sdModel.displayName}", 0, indeterminate = true))
                    launchSdCatalogDownload(sdModel)
                } else {
                    stopIfIdle()
                }
            }

            ACTION_START_CUSTOM -> {
                val url = intent.getStringExtra(EXTRA_URL).orEmpty().trim()
                val nickname = intent.getStringExtra(EXTRA_NICKNAME).orEmpty().ifBlank { "Özel AI" }
                val emoji = intent.getStringExtra(EXTRA_EMOJI).orEmpty().ifBlank { "🤖" }
                val cats = intent.getStringExtra(EXTRA_CATEGORIES).orEmpty().ifBlank { RouteCategory.GENERAL.name }
                if (url.startsWith("http")) {
                    startForegroundSafely(buildProgressNotification("İndirme başlatılıyor: $emoji $nickname", 0, indeterminate = true))
                    launchCustomDownload(url, nickname, emoji, cats)
                } else {
                    stopIfIdle()
                }
            }

            ACTION_PAUSE -> {
                val id = intent.getStringExtra(EXTRA_ID)
                if (id != null) {
                    app.downloader.pauseOrCancel(id)
                    activeIds.remove(id)
                }
                stopIfIdle()
            }

            ACTION_PAUSE_ALL -> {
                activeIds.toList().forEach { app.downloader.pauseOrCancel(it) }
                activeIds.clear()
                stopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private fun launchCatalogDownload(model: CatalogModel) {
        if (!activeIds.add(model.id)) return
        acquireLocks()
        scope.launch {
            try {
                val result = app.downloader.downloadFile(
                    id = model.id,
                    title = "${model.defaultEmoji} ${model.defaultNickname} (${model.displayName})",
                    url = model.downloadUrl,
                    fileName = model.fileName,
                    expectedSizeBytes = model.fileSizeBytes
                )
                result.onSuccess { file ->
                    val dao = app.database.aiProfileDao()
                    val existing = dao.getAll().firstOrNull { it.catalogId == model.id }
                    if (existing == null) {
                        dao.upsert(
                            AiProfileEntity(
                                id = UUID.randomUUID().toString(),
                                catalogId = model.id,
                                baseModelName = model.displayName,
                                nickname = model.defaultNickname,
                                emoji = model.defaultEmoji,
                                accentColorHex = model.accentColorHex,
                                localFilePath = file.absolutePath,
                                fileSizeBytes = file.length(),
                                paramBillions = model.paramBillions,
                                quantLabel = model.quantLabel,
                                systemPrompt = model.defaultSystemPrompt,
                                categoriesCsv = model.categories.joinToString(",") { it.name },
                                temperature = model.defaultTemperature,
                                contextSize = model.defaultContextSize,
                                isReasoningModel = model.isReasoningModel
                            )
                        )
                    }
                    postCompletionNotification(
                        "${model.defaultEmoji} ${model.defaultNickname} hazır!",
                        "${model.displayName} indirildi ve LocalGem'de kullanıma hazır."
                    )
                }.onFailure { err ->
                    if (err !is kotlinx.coroutines.CancellationException) {
                        postCompletionNotification(
                            "İndirme başarısız: ${model.defaultNickname}",
                            err.message ?: "Bağlantı kesildi — kaldığı yerden devam edebilirsiniz."
                        )
                    }
                }
            } finally {
                activeIds.remove(model.id)
                stopIfIdle()
            }
        }
    }

    private fun launchSdCatalogDownload(sdModel: com.localgem.app.image.ImageCatalogModel) {
        if (!activeIds.add(sdModel.id)) return
        acquireLocks()
        scope.launch {
            try {
                val result = app.downloader.downloadFile(
                    id = sdModel.id,
                    title = "${sdModel.emoji} ${sdModel.displayName}",
                    url = sdModel.downloadUrl,
                    fileName = sdModel.fileName,
                    expectedSizeBytes = sdModel.fileSizeBytes,
                    targetDir = app.cloudImageClient.sdModelsDir()
                )
                result.onSuccess {
                    postCompletionNotification(
                        "${sdModel.emoji} ${sdModel.displayName} hazır!",
                        "Görsel Stüdyo ✨ ekranında çevrimdışı görsel üretebilirsiniz."
                    )
                }.onFailure { err ->
                    if (err !is kotlinx.coroutines.CancellationException) {
                        postCompletionNotification(
                            "Görsel modeli indirilemedi: ${sdModel.displayName}",
                            err.message ?: "Bağlantı kesildi — kaldığı yerden devam edebilirsiniz."
                        )
                    }
                }
            } finally {
                activeIds.remove(sdModel.id)
                stopIfIdle()
            }
        }
    }

    private fun launchCustomDownload(url: String, nickname: String, emoji: String, categoriesCsv: String) {
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        if (!activeIds.add(id)) return
        acquireLocks()
        val fileName = url.substringAfterLast('/').substringBefore('?').ifBlank { "$id.gguf" }
        scope.launch {
            try {
                val res = app.downloader.downloadFile(
                    id = id,
                    title = "$emoji $nickname",
                    url = url,
                    fileName = fileName,
                    expectedSizeBytes = 0L
                )
                res.onSuccess { file ->
                    val approxBillions = (file.length() / 600_000_000.0f).coerceIn(1.0f, 14.0f)
                    app.database.aiProfileDao().upsert(
                        AiProfileEntity(
                            id = UUID.randomUUID().toString(),
                            catalogId = null,
                            baseModelName = file.nameWithoutExtension,
                            nickname = nickname,
                            emoji = emoji,
                            accentColorHex = 0xFF4285F4,
                            localFilePath = file.absolutePath,
                            fileSizeBytes = file.length(),
                            paramBillions = approxBillions,
                            quantLabel = "GGUF",
                            systemPrompt = "Sen sansürsüz, doğrudan ve yardımsever bir yerel yapay zekasın.",
                            categoriesCsv = categoriesCsv
                        )
                    )
                    postCompletionNotification(
                        "$emoji $nickname hazır!",
                        "Özel GGUF modeli indirildi ve kullanıma hazır."
                    )
                }
            } finally {
                activeIds.remove(id)
                stopIfIdle()
            }
        }
    }

    private fun startProgressNotificationLoop() {
        scope.launch {
            while (isActive) {
                delay(900L)
                if (activeIds.isEmpty()) continue
                val map = app.downloader.downloads.value
                val running = activeIds.mapNotNull { map[it] }.filter { it.status == DownloadStatus.DOWNLOADING }
                if (running.isNotEmpty()) {
                    val primary = running.first()
                    val pct = (primary.progress * 100f).toInt().coerceIn(0, 100)
                    val dlGb = String.format("%.2f", primary.downloadedBytes / 1e9)
                    val totGb = if (primary.totalBytes > 0L) String.format("%.2f GB", primary.totalBytes / 1e9) else "..."
                    val speed = String.format("%.1f MB/s", primary.speedBytesPerSec / 1e6)
                    val extraCount = if (running.size > 1) " (+${running.size - 1})" else ""
                    val text = "${primary.title}$extraCount · $dlGb / $totGb · $speed"
                    val nm = getSystemService(NotificationManager::class.java)
                    nm?.notify(
                        NOTIFICATION_PROGRESS_ID,
                        buildProgressNotification(text, pct, indeterminate = primary.totalBytes <= 0L)
                    )
                }
            }
        }
    }

    private fun buildProgressNotification(text: String, percent: Int, indeterminate: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ModelDownloadService::class.java).apply { action = ACTION_PAUSE_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_PROGRESS_ID)
            .setContentTitle("LocalGem — Arkaplanda Model İndiriliyor")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_localgem)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, percent, indeterminate)
            .addAction(0, "Duraklat", pauseIntent)
            .build()
    }

    private fun postCompletionNotification(title: String, body: String) {
        val openIntent = PendingIntent.getActivity(
            this,
            2,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_DONE_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(R.drawable.ic_launcher_localgem)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify((System.currentTimeMillis() % 100000).toInt() + 7200, notif)
    }

    private fun startForegroundSafely(notification: Notification) {
        try {
            startForeground(NOTIFICATION_PROGRESS_ID, notification)
        } catch (_: Throwable) {
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PROGRESS_ID,
                    "Arkaplan Model İndirmeleri",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "GGUF modellerini ekran kapalıyken ve arkaplanda indirir"
                    setShowBadge(false)
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_DONE_ID,
                    "İndirme Bildirimleri",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Model indirme tamamlandığında bildirim gösterir"
                }
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LocalGem::ModelDownloadWakeLock")
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(60 * 60 * 1000L) // max 1h safety timeout
            }
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "LocalGem::ModelDownloadWifiLock")
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun stopIfIdle() {
        if (activeIds.isEmpty()) {
            releaseLocks()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseLocks()
        scope.cancel()
        super.onDestroy()
    }
}
