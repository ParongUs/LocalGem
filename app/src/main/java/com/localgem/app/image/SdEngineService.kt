package com.localgem.app.image

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentCallbacks2
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.util.Log
import androidx.core.app.NotificationCompat
import com.localgem.app.R
import com.localgem.sdengine.LocalSdNative
import com.localgem.sdengine.SdProgressListener
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/**
 * Isolated Stable Diffusion inference process (android:process=":sd_engine").
 *
 * Completely separated from both the UI process and the :llm_engine process so:
 * - Zero ggml symbol collision between llama.cpp and stable-diffusion.cpp
 * - If memory gets tight on Mi 13 Pro, HyperOS SystemUI is NEVER affected
 * - Streams real-time step-by-step preview PNG frames (Local Dream style!)
 */
class SdEngineService : Service() {

    companion object {
        private const val TAG = "LocalGemSDEngine"
        private const val CHANNEL_ID = "localgem_sd_engine_channel"
        private const val NOTIFICATION_ID = 7002
    }

    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "LocalGem-Dream-SD").apply {
            priority = Thread.NORM_PRIORITY - 1
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        Log.i(TAG, "Isolated :sd_engine ready (pid=${Process.myPid()})")
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "LocalGem Görsel Motoru (SD)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Yerel Stable Diffusion görsel oluşturma motoru"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("LocalGem Dream ✨ — Görsel Motoru")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_localgem)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateForeground(text: String) {
        try {
            startForeground(NOTIFICATION_ID, buildNotification(text))
        } catch (_: Throwable) {
        }
    }

    private val binder = object : ISdEngineService.Stub() {
        override fun generateImage(
            modelPath: String,
            prompt: String,
            negativePrompt: String,
            width: Int,
            height: Int,
            steps: Int,
            cfgScale: Float,
            seed: Long,
            sampler: String,
            nThreads: Int,
            outputPngPath: String,
            previewPngPath: String,
            callback: ISdProgressCallback
        ) {
            worker.execute {
                val tStart = System.currentTimeMillis()
                updateForeground("Yerel görsel çiziliyor ($width×$height, $steps adım)...")
                try {
                    val listener = object : SdProgressListener {
                        override fun onProgress(
                            stage: String,
                            step: Int,
                            totalSteps: Int,
                            previewRgb: ByteArray?,
                            previewWidth: Int,
                            previewHeight: Int
                        ) {
                            var savedPreview: String? = null
                            if (previewRgb != null && previewWidth > 0 && previewHeight > 0) {
                                if (saveRgbToPng(previewRgb, previewWidth, previewHeight, File(previewPngPath))) {
                                    savedPreview = previewPngPath
                                }
                            }
                            if (stage == "sampling" && totalSteps > 0) {
                                updateForeground("Adım $step / $totalSteps çiziliyor...")
                            }
                            runCatching { callback.onProgress(stage, step, totalSteps, savedPreview) }
                        }
                    }

                    val res = LocalSdNative.generateImage(
                        modelPath = modelPath,
                        prompt = prompt,
                        negativePrompt = negativePrompt,
                        width = width,
                        height = height,
                        steps = steps,
                        cfgScale = cfgScale,
                        seed = seed,
                        sampler = sampler,
                        nThreads = nThreads,
                        listener = listener
                    )

                    val rgb = res.rgbBytes
                    if (rgb != null && res.width > 0 && res.height > 0) {
                        val outFile = File(outputPngPath)
                        outFile.parentFile?.mkdirs()
                        if (saveRgbToPng(rgb, res.width, res.height, outFile)) {
                            val elapsed = System.currentTimeMillis() - tStart
                            runCatching { callback.onCompleted(outFile.absolutePath, res.width, res.height, elapsed) }
                        } else {
                            runCatching { callback.onError("PNG dosyası diske kaydedilemedi.") }
                        }
                    } else {
                        runCatching { callback.onError(res.error ?: "Görsel üretilemedi.") }
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "SD generation error", t)
                    runCatching { callback.onError("Görsel motoru hatası: ${t.message ?: "Bilinmeyen hata"}") }
                } finally {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                }
            }
        }

        override fun cancelGeneration() {
            LocalSdNative.cancel()
        }

        override fun getEnginePid(): Int = Process.myPid()
    }

    private fun saveRgbToPng(rgb: ByteArray, w: Int, h: Int, target: File): Boolean {
        return try {
            val pixelCount = w * h
            if (rgb.size < pixelCount * 3) return false
            val argb = IntArray(pixelCount)
            var idx = 0
            for (p in 0 until pixelCount) {
                val r = rgb[idx++].toInt() and 0xFF
                val g = rgb[idx++].toInt() and 0xFF
                val b = rgb[idx++].toInt() and 0xFF
                argb[p] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            val bmp = Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888)
            val tmp = File(target.parentFile, "${target.name}.tmp")
            FileOutputStream(tmp).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bmp.recycle()
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        } catch (t: Throwable) {
            Log.e(TAG, "saveRgbToPng failed", t)
            false
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL || level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            Log.w(TAG, "Critical memory pressure — cancelling SD generation to protect SystemUI")
            LocalSdNative.cancel()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        LocalSdNative.cancel()
    }

    override fun onDestroy() {
        LocalSdNative.cancel()
        worker.shutdown()
        super.onDestroy()
    }
}
