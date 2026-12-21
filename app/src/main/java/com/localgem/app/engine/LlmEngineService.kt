package com.localgem.app.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.util.Log
import androidx.core.app.NotificationCompat
import com.localgem.app.R
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Process-isolated local inference service (android:process=":llm_engine").
 *
 * Running llama.cpp in an isolated foreground service guarantees:
 * 1. If native OOM ever occurs, Android kills ONLY :llm_engine — NEVER HyperOS SystemUI.
 * 2. Responds to Android onTrimMemory/onLowMemory by aborting and freeing model memory cleanly.
 * 3. Supports live thermal throttling (thread scaling + inter-token cooldown sleep).
 */
class LlmEngineService : Service() {

    companion object {
        private const val TAG = "LocalGemEngine"
        private const val CHANNEL_ID = "localgem_engine_channel"
        private const val NOTIFICATION_ID = 7001
    }

    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "LocalGem-Inference").apply {
            // Slightly lower priority than SystemUI/UI thread so the phone NEVER stutters!
            priority = Thread.NORM_PRIORITY - 1
        }
    }

    private val isGenerating = AtomicBoolean(false)
    private val thermalCooldownMs = AtomicInteger(0)
    @Volatile
    private var currentModelPath: String? = null
    @Volatile
    private var lastSystemPrompt: String? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        try {
            LocalLlmNative.ensureLibraryLoaded()
            LocalLlmNative.nativeInit(applicationInfo.nativeLibraryDir)
            Log.i(TAG, "Isolated :llm_engine initialized (pid=${Process.myPid()})")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to init native engine", t)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "LocalGem Yerel AI Motoru",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Yerel yapay zeka izole bellek korumalı motor durumu"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("LocalGem — Yerel AI Motoru")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_localgem)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateForeground(text: String) {
        try {
            startForeground(NOTIFICATION_ID, buildNotification(text))
        } catch (t: Throwable) {
            Log.w(TAG, "Foreground update skipped: ${t.message}")
        }
    }

    private val binder = object : ILocalLlmService.Stub() {
        override fun loadModel(
            modelPath: String,
            nCtx: Int,
            nBatch: Int,
            nThreads: Int,
            kvQuantQ8: Boolean,
            useMmap: Boolean
        ): Int {
            val future = worker.submit<Int> {
                try {
                    if (currentModelPath == modelPath) {
                        return@submit 0
                    }
                    updateForeground("Model belleğe hazırlanıyor...")
                    val rc = LocalLlmNative.nativeLoadModel(
                        modelPath = modelPath,
                        nCtx = nCtx,
                        nBatch = nBatch,
                        nThreads = nThreads,
                        kvQuantQ8 = kvQuantQ8,
                        useMmap = useMmap
                    )
                    if (rc == 0) {
                        currentModelPath = modelPath
                        lastSystemPrompt = null
                        updateForeground("Yerel model hazır (İzole bellek koruması aktif)")
                    } else {
                        currentModelPath = null
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    }
                    rc
                } catch (t: Throwable) {
                    Log.e(TAG, "loadModel crash prevented", t)
                    currentModelPath = null
                    -99
                }
            }
            return try {
                future.get()
            } catch (_: Throwable) {
                -98
            }
        }

        override fun unloadModel() {
            LocalLlmNative.nativeAbort()
            worker.execute {
                LocalLlmNative.nativeUnload()
                currentModelPath = null
                lastSystemPrompt = null
                stopForeground(STOP_FOREGROUND_REMOVE)
            }
        }

        override fun resetChat() {
            LocalLlmNative.nativeAbort()
            worker.execute {
                LocalLlmNative.nativeResetChat()
                lastSystemPrompt = null
            }
        }

        override fun setThreads(nThreads: Int) {
            LocalLlmNative.nativeSetThreads(nThreads)
        }

        override fun setThermalCooldownMs(cooldownMs: Int) {
            thermalCooldownMs.set(cooldownMs.coerceIn(0, 200))
        }

        override fun generateReply(
            systemPrompt: String,
            userPrompt: String,
            temperature: Float,
            topP: Float,
            repeatPenalty: Float,
            maxTokens: Int,
            resetSessionFirst: Boolean,
            callback: ILlmStreamCallback
        ) {
            worker.execute {
                if (currentModelPath == null) {
                    safeCallback { callback.onError("Aktif yüklü model yok.") }
                    return@execute
                }
                isGenerating.set(true)
                updateForeground("Yanıt üretiliyor...")
                var generatedTokens = 0
                var aborted = false
                val tStart = System.nanoTime()
                try {
                    LocalLlmNative.nativeConfigureSampler(temperature, topP, 0.05f, repeatPenalty)
                    if (resetSessionFirst || lastSystemPrompt != systemPrompt) {
                        val sysRc = LocalLlmNative.nativeProcessSystemPrompt(systemPrompt)
                        if (sysRc == 3) {
                            aborted = true
                        } else if (sysRc != 0) {
                            safeCallback { callback.onError("Sistem istemi işlenemedi (kod: $sysRc)") }
                            return@execute
                        }
                        lastSystemPrompt = systemPrompt
                    }

                    if (!aborted) {
                        val promptRc = LocalLlmNative.nativeProcessUserPrompt(userPrompt, maxTokens)
                        if (promptRc == 3) {
                            aborted = true
                        } else if (promptRc != 0) {
                            safeCallback { callback.onError("İstem işlenemedi (kod: $promptRc)") }
                            return@execute
                        }
                    }

                    val genStart = System.nanoTime()
                    while (!aborted) {
                        val chunk = LocalLlmNative.nativeGenerateNextToken() ?: break
                        generatedTokens++
                        if (chunk.isNotEmpty()) {
                            safeCallback { callback.onToken(chunk) }
                        }
                        val cooldown = thermalCooldownMs.get()
                        if (cooldown > 0) {
                            Thread.sleep(cooldown.toLong())
                        }
                    }

                    val elapsedSec = ((System.nanoTime() - genStart).coerceAtLeast(1L)) / 1_000_000_000.0f
                    val tps = if (generatedTokens > 0) generatedTokens / elapsedSec else 0f
                    safeCallback { callback.onCompleted(generatedTokens, tps, aborted) }
                } catch (t: Throwable) {
                    Log.e(TAG, "Error during token generation", t)
                    safeCallback { callback.onError("Motor hatası: ${t.message ?: "Bilinmeyen hata"}") }
                } finally {
                    isGenerating.set(false)
                    if (currentModelPath != null) {
                        updateForeground("Yerel model hazır")
                    }
                    Log.i(TAG, "Generation finished: $generatedTokens tokens in ${(System.nanoTime() - tStart) / 1_000_000} ms")
                }
            }
        }

        override fun abortGeneration() {
            LocalLlmNative.nativeAbort()
        }

        override fun getLoadedModelPath(): String? = currentModelPath

        override fun getEnginePid(): Int = Process.myPid()

        override fun getSystemInfo(): String = try {
            LocalLlmNative.nativeGetSystemInfo()
        } catch (_: Throwable) {
            "ARM64"
        }
    }

    private inline fun safeCallback(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
            // UI client disconnected; abort cleanly
            LocalLlmNative.nativeAbort()
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        ) {
            Log.w(TAG, "Critical OS memory pressure (level=$level) — unloading model to protect SystemUI!")
            LocalLlmNative.nativeAbort()
            worker.execute {
                LocalLlmNative.nativeUnload()
                currentModelPath = null
                lastSystemPrompt = null
                stopForeground(STOP_FOREGROUND_REMOVE)
            }
        } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && !isGenerating.get()) {
            Log.w(TAG, "Low OS memory while idle (level=$level) — releasing model cleanly")
            worker.execute {
                if (!isGenerating.get()) {
                    LocalLlmNative.nativeUnload()
                    currentModelPath = null
                    lastSystemPrompt = null
                    stopForeground(STOP_FOREGROUND_REMOVE)
                }
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        Log.w(TAG, "onLowMemory triggered — emergency model unload to protect SystemUI")
        LocalLlmNative.nativeAbort()
        worker.execute {
            LocalLlmNative.nativeUnload()
            currentModelPath = null
            lastSystemPrompt = null
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    override fun onDestroy() {
        LocalLlmNative.nativeAbort()
        worker.execute {
            LocalLlmNative.nativeUnload()
        }
        worker.shutdown()
        super.onDestroy()
    }
}
