package com.localgem.app.models

import android.content.Context
import android.net.Uri
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DownloadTaskState(
    val id: String,
    val title: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.IDLE,
    val errorTr: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

enum class DownloadStatus {
    IDLE, DOWNLOADING, PAUSED, COMPLETED, FAILED
}

/**
 * Resumable HTTP Range downloader for multi-gigabyte Hugging Face GGUF models.
 * Writes to .part files and atomically renames on completion so partial downloads
 * never corrupt the model engine.
 */
class ModelDownloader(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _downloads = MutableStateFlow<Map<String, DownloadTaskState>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadTaskState>> = _downloads.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()

    fun modelsDir(): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "models")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getFreeStorageBytes(): Long {
        return try {
            val stat = StatFs(modelsDir().absolutePath)
            stat.availableBytes
        } catch (_: Throwable) {
            Long.MAX_VALUE
        }
    }

    fun pauseOrCancel(id: String) {
        activeJobs.remove(id)?.cancel()
        _downloads.update { map ->
            val current = map[id] ?: return@update map
            map + (id to current.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L))
        }
    }

    suspend fun downloadFile(
        id: String,
        title: String,
        url: String,
        fileName: String,
        expectedSizeBytes: Long,
        targetDir: File = modelsDir(),
        onJobRegistered: (Job) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        val job = coroutineContext[Job]
        if (job != null) {
            activeJobs[id] = job
            onJobRegistered(job)
        }

        if (!targetDir.exists()) targetDir.mkdirs()
        val finalFile = File(targetDir, sanitizeFileName(fileName))
        val partFile = File(targetDir, "${finalFile.name}.part")

        try {
            if (finalFile.exists() && finalFile.length() > 10_000_000L &&
                (expectedSizeBytes <= 0L || finalFile.length() >= (expectedSizeBytes * 0.95).toLong())
            ) {
                _downloads.update {
                    it + (id to DownloadTaskState(
                        id = id,
                        title = title,
                        downloadedBytes = finalFile.length(),
                        totalBytes = finalFile.length(),
                        status = DownloadStatus.COMPLETED
                    ))
                }
                return@withContext Result.success(finalFile)
            }

            val existingBytes = if (partFile.exists()) partFile.length() else 0L
            val neededBytes = (expectedSizeBytes - existingBytes).coerceAtLeast(0L) + 250_000_000L
            if (expectedSizeBytes > 0L && getFreeStorageBytes() < neededBytes) {
                val msg = "Yetersiz depolama alanı! En az ${String.format("%.1f", neededBytes / 1e9)} GB boş yer gerekli."
                updateFailed(id, title, msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", "LocalGem-Android/1.0")
            if (existingBytes > 0L) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }

            _downloads.update {
                it + (id to DownloadTaskState(
                    id = id,
                    title = title,
                    downloadedBytes = existingBytes,
                    totalBytes = expectedSizeBytes,
                    status = DownloadStatus.DOWNLOADING
                ))
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    val msg = "İndirme başarısız (HTTP ${response.code})"
                    updateFailed(id, title, msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val isResuming = response.code == 206 && existingBytes > 0L
                val body = response.body ?: run {
                    updateFailed(id, title, "Sunucu boş yanıt döndürdü")
                    return@withContext Result.failure(IllegalStateException("Empty body"))
                }

                val contentLength = body.contentLength()
                val totalBytes = when {
                    isResuming && contentLength > 0L -> existingBytes + contentLength
                    contentLength > 0L -> contentLength
                    else -> expectedSizeBytes
                }

                var downloaded = if (isResuming) existingBytes else 0L
                val buffer = ByteArray(128 * 1024)
                var lastReportTime = System.currentTimeMillis()
                var bytesSinceReport = 0L

                FileOutputStream(partFile, isResuming).use { fos ->
                    body.byteStream().use { input ->
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                            downloaded += read
                            bytesSinceReport += read

                            val now = System.currentTimeMillis()
                            val elapsed = now - lastReportTime
                            if (elapsed >= 450L) {
                                val speed = (bytesSinceReport * 1000L) / elapsed.coerceAtLeast(1L)
                                _downloads.update {
                                    it + (id to DownloadTaskState(
                                        id = id,
                                        title = title,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = speed,
                                        status = DownloadStatus.DOWNLOADING
                                    ))
                                }
                                lastReportTime = now
                                bytesSinceReport = 0L
                            }
                        }
                    }
                }

                if (!isActive) {
                    throw CancellationException("Paused by user")
                }

                // Validate GGUF magic header ("GGUF") before accepting
                if (!hasValidGgufHeader(partFile)) {
                    partFile.delete()
                    val msg = "İndirilen dosya geçerli bir GGUF modeli değil."
                    updateFailed(id, title, msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                _downloads.update {
                    it + (id to DownloadTaskState(
                        id = id,
                        title = title,
                        downloadedBytes = finalFile.length(),
                        totalBytes = finalFile.length(),
                        speedBytesPerSec = 0L,
                        status = DownloadStatus.COMPLETED
                    ))
                }
                Result.success(finalFile)
            }
        } catch (ce: CancellationException) {
            _downloads.update { map ->
                val cur = map[id] ?: DownloadTaskState(id, title)
                map + (id to cur.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L))
            }
            Result.failure(ce)
        } catch (t: Throwable) {
            updateFailed(id, title, t.message ?: "Ağ hatası")
            Result.failure(t)
        } finally {
            activeJobs.remove(id)
        }
    }

    suspend fun importLocalUri(uri: Uri, targetFileName: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            val dest = File(modelsDir(), sanitizeFileName(targetFileName))
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 256 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Dosya okunamadı"))

            if (!hasValidGgufHeader(dest)) {
                dest.delete()
                return@withContext Result.failure(IllegalArgumentException("Seçilen dosya geçerli bir .gguf dosyası değil."))
            }
            Result.success(dest)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun hasValidGgufHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        return try {
            val magic = ByteArray(4)
            file.inputStream().use { it.read(magic) }
            magic[0] == 'G'.code.toByte() &&
                magic[1] == 'G'.code.toByte() &&
                magic[2] == 'U'.code.toByte() &&
                magic[3] == 'F'.code.toByte()
        } catch (_: Throwable) {
            false
        }
    }

    private fun updateFailed(id: String, title: String, msg: String) {
        _downloads.update { map ->
            val cur = map[id] ?: DownloadTaskState(id, title)
            map + (id to cur.copy(status = DownloadStatus.FAILED, speedBytesPerSec = 0L, errorTr = msg))
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringBefore('?')
        val cleaned = base.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return if (cleaned.endsWith(".gguf", ignoreCase = true)) cleaned else "$cleaned.gguf"
    }
}
