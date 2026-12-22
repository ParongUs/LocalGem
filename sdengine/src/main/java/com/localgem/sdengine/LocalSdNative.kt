package com.localgem.sdengine

interface SdProgressListener {
    fun onProgress(
        stage: String,
        step: Int,
        totalSteps: Int,
        previewRgb: ByteArray?,
        previewWidth: Int,
        previewHeight: Int
    )
}

data class SdNativeResult(
    val rgbBytes: ByteArray?,
    val width: Int,
    val height: Int,
    val error: String?
)

object LocalSdNative {
    @Volatile
    private var loaded = false

    fun ensureLoaded() {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    System.loadLibrary("localgem_sd_jni")
                    loaded = true
                }
            }
        }
    }

    fun generateImage(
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
        listener: SdProgressListener?
    ): SdNativeResult {
        ensureLoaded()
        val outDims = IntArray(2)
        val outError = arrayOfNulls<String>(1)
        val pixels = nativeGenerateImage(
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
            progressCallback = listener,
            outDims = outDims,
            outError = outError
        )
        return SdNativeResult(
            rgbBytes = pixels,
            width = outDims[0],
            height = outDims[1],
            error = outError[0]
        )
    }

    fun cancel() {
        if (loaded) {
            nativeCancel()
        }
    }

    private external fun nativeGenerateImage(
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
        progressCallback: SdProgressListener?,
        outDims: IntArray,
        outError: Array<String?>
    ): ByteArray?

    private external fun nativeCancel()
}
