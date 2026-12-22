package com.localgem.app.image

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withTimeoutOrNull

sealed interface SdEvent {
    data class Progress(
        val stage: String,
        val step: Int,
        val totalSteps: Int,
        val previewPath: String?,
        val tick: Long = System.nanoTime()
    ) : SdEvent

    data class Completed(
        val imagePath: String,
        val width: Int,
        val height: Int,
        val elapsedMs: Long
    ) : SdEvent

    data class Error(val message: String) : SdEvent
}

class SdEngineClient(private val context: Context) {

    private var service: ISdEngineService? = null
    private var connectDeferred = CompletableDeferred<ISdEngineService?>()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val svc = ISdEngineService.Stub.asInterface(binder)
            service = svc
            if (!connectDeferred.isCompleted) {
                connectDeferred.complete(svc)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            connectDeferred = CompletableDeferred()
        }
    }

    private suspend fun ensureConnected(): ISdEngineService? {
        service?.let { if (it.asBinder().isBinderAlive) return it }
        if (connectDeferred.isCompleted) {
            connectDeferred = CompletableDeferred()
        }
        context.bindService(Intent(context, SdEngineService::class.java), connection, Context.BIND_AUTO_CREATE)
        return withTimeoutOrNull(8000L) { connectDeferred.await() }
    }

    fun cancelGeneration() {
        runCatching { service?.cancelGeneration() }
    }

    fun getEnginePid(): Int = runCatching { service?.enginePid ?: -1 }.getOrDefault(-1)

    fun generateLocalImage(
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
        previewPngPath: String
    ): Flow<SdEvent> = callbackFlow {
        val svc = ensureConnected()
        if (svc == null) {
            trySend(SdEvent.Error("Yerel görsel motoruna (:sd_engine) bağlanılamadı."))
            close()
            return@callbackFlow
        }
        val cb = object : ISdProgressCallback.Stub() {
            override fun onProgress(stage: String?, step: Int, totalSteps: Int, previewPath: String?) {
                trySend(SdEvent.Progress(stage ?: "sampling", step, totalSteps, previewPath))
            }

            override fun onCompleted(imagePath: String?, width: Int, height: Int, elapsedMs: Long) {
                if (imagePath != null) {
                    trySend(SdEvent.Completed(imagePath, width, height, elapsedMs))
                } else {
                    trySend(SdEvent.Error("Görsel yolu boş döndü."))
                }
                close()
            }

            override fun onError(message: String?) {
                trySend(SdEvent.Error(message ?: "Bilinmeyen görsel motoru hatası"))
                close()
            }
        }
        try {
            svc.generateImage(
                modelPath, prompt, negativePrompt,
                width, height, steps, cfgScale, seed, sampler, nThreads,
                outputPngPath, previewPngPath, cb
            )
        } catch (t: Throwable) {
            trySend(SdEvent.Error("Görsel motoru bellek koruması nedeniyle sıfırlandı: ${t.message}"))
            close()
        }
        awaitClose { }
    }
}
