package com.localgem.app.engine

/**
 * Direct JNI bridge to localgem_jni.cpp (llama.cpp + ARM64 KleidiAI).
 * Invoked exclusively inside the isolated :llm_engine process.
 */
object LocalLlmNative {
    @Volatile
    private var loaded = false

    fun ensureLibraryLoaded() {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    System.loadLibrary("localgem_jni")
                    loaded = true
                }
            }
        }
    }

    external fun nativeInit(nativeLibDir: String)

    external fun nativeLoadModel(
        modelPath: String,
        nCtx: Int,
        nBatch: Int,
        nThreads: Int,
        kvQuantQ8: Boolean,
        useMmap: Boolean
    ): Int

    external fun nativeConfigureSampler(
        temperature: Float,
        topP: Float,
        minP: Float,
        repeatPenalty: Float
    )

    external fun nativeSetThreads(nThreads: Int)

    external fun nativeResetChat()

    external fun nativeProcessSystemPrompt(systemPrompt: String): Int

    external fun nativeProcessUserPrompt(userPrompt: String, maxTokens: Int): Int

    external fun nativeGenerateNextToken(): String?

    external fun nativeAbort()

    external fun nativeUnload()

    external fun nativeGetSystemInfo(): String
}
