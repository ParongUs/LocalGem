package com.localgem.app.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface StreamEvent {
    data class Token(val chunk: String) : StreamEvent
    data class Completed(val totalTokens: Int, val tokensPerSec: Float, val wasAborted: Boolean) : StreamEvent
    data class Error(val message: String) : StreamEvent
    data class ThermalNotice(val notice: String) : StreamEvent
}

data class EngineConnectionState(
    val isConnected: Boolean = false,
    val loadedModelPath: String? = null,
    val enginePid: Int = -1,
    val recoveredFromOom: Boolean = false,
    val nativeSystemInfo: String = ""
)

/**
 * UI-process client binding to the isolated :llm_engine service via AIDL.
 * Automatically detects if Android LMKD reclaimed :llm_engine and recovers seamlessly
 * without crashing the main UI or SystemUI.
 */
class LlmEngineClient(private val context: Context) {

    private var service: ILocalLlmService? = null
    private var connectDeferred = CompletableDeferred<ILocalLlmService?>()

    private val _state = MutableStateFlow(EngineConnectionState())
    val state: StateFlow<EngineConnectionState> = _state.asStateFlow()

    private val deathRecipient = IBinder.DeathRecipient {
        service = null
        connectDeferred = CompletableDeferred()
        _state.value = _state.value.copy(
            isConnected = false,
            loadedModelPath = null,
            enginePid = -1,
            recoveredFromOom = true
        )
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val svc = ILocalLlmService.Stub.asInterface(binder)
            service = svc
            try {
                binder?.linkToDeath(deathRecipient, 0)
            } catch (_: Throwable) {
            }
            val pid = runCatching { svc.enginePid }.getOrDefault(-1)
            val sysInfo = runCatching { svc.systemInfo ?: "" }.getOrDefault("")
            val loaded = runCatching { svc.loadedModelPath }.getOrNull()
            _state.value = _state.value.copy(
                isConnected = true,
                loadedModelPath = loaded,
                enginePid = pid,
                nativeSystemInfo = sysInfo
            )
            if (!connectDeferred.isCompleted) {
                connectDeferred.complete(svc)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            connectDeferred = CompletableDeferred()
            _state.value = _state.value.copy(
                isConnected = false,
                loadedModelPath = null,
                enginePid = -1
            )
        }
    }

    suspend fun ensureConnected(): ILocalLlmService? {
        service?.let { if (it.asBinder().isBinderAlive) return it }
        if (connectDeferred.isCompleted) {
            connectDeferred = CompletableDeferred()
        }
        val intent = Intent(context, LlmEngineService::class.java)
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        return withTimeoutOrNull(8000L) { connectDeferred.await() }
    }

    suspend fun loadModel(
        modelPath: String,
        nCtx: Int,
        nBatch: Int,
        nThreads: Int,
        kvQuantQ8: Boolean,
        useMmap: Boolean = true
    ): Int = withContext(Dispatchers.IO) {
        val svc = ensureConnected() ?: return@withContext -10
        val rc = runCatching {
            svc.loadModel(modelPath, nCtx, nBatch, nThreads, kvQuantQ8, useMmap)
        }.getOrDefault(-11)
        if (rc == 0) {
            _state.value = _state.value.copy(
                loadedModelPath = modelPath,
                recoveredFromOom = false
            )
        }
        rc
    }

    suspend fun unloadModel() = withContext(Dispatchers.IO) {
        runCatching { service?.unloadModel() }
        _state.value = _state.value.copy(loadedModelPath = null)
    }

    suspend fun resetChat() = withContext(Dispatchers.IO) {
        runCatching { service?.resetChat() }
    }

    fun updateThermalControl(threads: Int, cooldownMs: Int) {
        runCatching {
            service?.setThreads(threads)
            service?.setThermalCooldownMs(cooldownMs)
        }
    }

    fun abortGeneration() {
        runCatching { service?.abortGeneration() }
    }

    fun clearOomRecoveryFlag() {
        _state.value = _state.value.copy(recoveredFromOom = false)
    }

    fun streamReply(
        systemPrompt: String,
        userPrompt: String,
        temperature: Float,
        topP: Float,
        repeatPenalty: Float,
        maxTokens: Int,
        resetSessionFirst: Boolean
    ): Flow<StreamEvent> = callbackFlow {
        val svc = ensureConnected()
        if (svc == null) {
            trySend(StreamEvent.Error("İzole AI motoruna bağlanılamadı."))
            close()
            return@callbackFlow
        }
        val cb = object : ILlmStreamCallback.Stub() {
            override fun onToken(chunk: String?) {
                if (chunk != null) trySend(StreamEvent.Token(chunk))
            }

            override fun onCompleted(totalTokens: Int, tokensPerSec: Float, wasAborted: Boolean) {
                trySend(StreamEvent.Completed(totalTokens, tokensPerSec, wasAborted))
                close()
            }

            override fun onError(message: String?) {
                trySend(StreamEvent.Error(message ?: "Bilinmeyen motor hatası"))
                close()
            }

            override fun onThermalNotice(notice: String?) {
                if (notice != null) trySend(StreamEvent.ThermalNotice(notice))
            }
        }
        try {
            svc.generateReply(
                systemPrompt,
                userPrompt,
                temperature,
                topP,
                repeatPenalty,
                maxTokens,
                resetSessionFirst,
                cb
            )
        } catch (t: Throwable) {
            trySend(StreamEvent.Error("Motor sıfırlandı (Bellek koruması): ${t.message}"))
            close()
        }
        awaitClose {
            // Do not force-abort on normal close; explicit abortGeneration handles user cancel
        }
    }
}
