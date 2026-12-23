package com.localgem.app.image

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GeneratedImageItem(
    val file: File,
    val prompt: String,
    val backendLabel: String,
    val timestamp: Long
)

/**
 * Free Keyless Cloud Image Generator (Pollinations FLUX / Turbo) + Gallery MediaStore Saver.
 * Allows instant 0 MB RAM image generation in ~3-6 seconds before downloading a 2 GB local SD GGUF!
 */
class CloudImageClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun generatedImagesDir(): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "generated_images")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun sdModelsDir(): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "sd_models")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listSavedImages(): List<File> {
        return generatedImagesDir()
            .listFiles { f -> f.isFile && (f.name.endsWith(".png", true) || f.name.endsWith(".jpg", true)) && !f.name.startsWith("preview_") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun listLocalSdModels(): List<File> {
        return sdModelsDir()
            .listFiles { f ->
                f.isFile && (f.name.endsWith(".gguf", true) || f.name.endsWith(".safetensors", true) || f.name.endsWith(".ckpt", true))
            }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun listLocalNpuModels(): List<File> {
        return sdModelsDir()
            .listFiles { f ->
                f.isFile && (f.name.endsWith(".zip", true) || f.name.endsWith(".bin", true))
            }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    /**
     * Generates an image via free keyless Pollinations AI endpoint (FLUX or Turbo).
     */
    suspend fun generatePollinations(
        prompt: String,
        model: String, // "flux" or "turbo"
        width: Int,
        height: Int,
        seed: Long
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(prompt.trim(), "UTF-8").replace("+", "%20")
            val effectiveSeed = if (seed < 0L) (System.currentTimeMillis() % 9999999L) else seed
            val url = "https://image.pollinations.ai/prompt/$encoded?model=$model&width=$width&height=$height&seed=$effectiveSeed&nologo=true"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "LocalGem-Android/1.2")
                .header("Accept", "image/png,image/jpeg,image/*")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Bulut görsel sunucusu yanıt vermedi (HTTP ${resp.code}). Yerel Offline SD modunu kullanabilirsiniz."))
                }
                val bytes = resp.body?.bytes()
                if (bytes == null || bytes.size < 1024) {
                    return@withContext Result.failure(IllegalStateException("Geçersiz görsel verisi döndü."))
                }
                val outFile = File(generatedImagesDir(), "dream_cloud_${System.currentTimeMillis()}.png")
                FileOutputStream(outFile).use { it.write(bytes) }
                Result.success(outFile)
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Bulut görsel hatası: ${t.message ?: "İnternet bağlantısı yok"}"))
        }
    }

    /**
     * Saves a generated PNG cleanly to Android's public Pictures/LocalGem gallery via MediaStore.
     */
    suspend fun saveToPhoneGallery(sourceFile: File): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists()) return@withContext Result.failure(IllegalStateException("Dosya bulunamadı"))
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LocalGem")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Galeri kaydı oluşturulamadı"))

            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success("Galeriye kaydedildi (Pictures/LocalGem/${sourceFile.name})")
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("Galeriye kaydedilemedi: ${t.message}"))
        }
    }
}
