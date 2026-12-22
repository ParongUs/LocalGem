#include <android/log.h>
#include <jni.h>
#include <algorithm>
#include <atomic>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "stable-diffusion.h"

#define LOG_TAG "LocalGemSD"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN,  LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::mutex g_sd_mutex;
sd_ctx_t* g_active_ctx = nullptr;
std::atomic<bool> g_cancel_flag{false};

struct ProgressBridge {
    JNIEnv* env = nullptr;
    jobject callbackObj = nullptr;
    jmethodID onProgressMethod = nullptr;
};

void sd_android_log_cb(enum sd_log_level_t level, const char* text, void* /*data*/) {
    if (!text) return;
    int prio = ANDROID_LOG_DEBUG;
    if (level == SD_LOG_ERROR) prio = ANDROID_LOG_ERROR;
    else if (level == SD_LOG_WARN) prio = ANDROID_LOG_WARN;
    else if (level == SD_LOG_INFO) prio = ANDROID_LOG_INFO;
    __android_log_print(prio, LOG_TAG, "%s", text);
}

void sd_progress_trampoline(const sd_generation_progress_t* progress, void* userdata) {
    if (!progress || !userdata) return;
    auto* bridge = static_cast<ProgressBridge*>(userdata);
    if (!bridge->env || !bridge->callbackObj || !bridge->onProgressMethod) return;

    const char* stage = progress->stage ? progress->stage : "working";
    const int step = static_cast<int>(progress->completed);
    const int total = static_cast<int>(progress->total);

    jbyteArray previewBytes = nullptr;
    int prevW = 0;
    int prevH = 0;

    if (std::strcmp(stage, "sampling") == 0 && progress->stage_data != nullptr) {
        const auto* sp = static_cast<const sd_sampling_progress_t*>(progress->stage_data);
        if (sp->denoised.frame_count > 0 && sp->denoised.frames != nullptr && sp->denoised.frames[0] != nullptr) {
            const sd_tensor_t* t = sp->denoised.frames[0];
            if (sd_tensor_type(t) == SD_TENSOR_U8 && sd_tensor_rank(t) == 3) {
                const int64_t ch = sd_tensor_dim(t, 0);
                const int64_t w  = sd_tensor_dim(t, 1);
                const int64_t h  = sd_tensor_dim(t, 2);
                const size_t nbytes = sd_tensor_byte_size(t);
                const void* ptr = sd_tensor_data(t);
                if (ch == 3 && w > 0 && h > 0 && ptr != nullptr && nbytes == static_cast<size_t>(ch * w * h)) {
                    previewBytes = bridge->env->NewByteArray(static_cast<jsize>(nbytes));
                    if (previewBytes) {
                        bridge->env->SetByteArrayRegion(previewBytes, 0, static_cast<jsize>(nbytes),
                                                        reinterpret_cast<const jbyte*>(ptr));
                        prevW = static_cast<int>(w);
                        prevH = static_cast<int>(h);
                    }
                }
            }
        }
    }

    jstring jStage = bridge->env->NewStringUTF(stage);
    bridge->env->CallVoidMethod(bridge->callbackObj, bridge->onProgressMethod,
                                jStage, step, total, previewBytes, prevW, prevH);
    if (bridge->env->ExceptionCheck()) {
        bridge->env->ExceptionClear();
    }
    bridge->env->DeleteLocalRef(jStage);
    if (previewBytes) {
        bridge->env->DeleteLocalRef(previewBytes);
    }
}

} // namespace

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_localgem_sdengine_LocalSdNative_nativeGenerateImage(
        JNIEnv* env,
        jobject /*thiz*/,
        jstring jModelPath,
        jstring jPrompt,
        jstring jNegativePrompt,
        jint width,
        jint height,
        jint steps,
        jfloat cfgScale,
        jlong seed,
        jstring jSampler,
        jint nThreads,
        jobject progressCallback,
        jintArray outDims,
        jobjectArray outError) {
    std::lock_guard<std::mutex> lock(g_sd_mutex);
    g_cancel_flag.store(false, std::memory_order_relaxed);
    sd_set_log_callback(sd_android_log_cb, nullptr, false);

    auto setError = [&](const std::string& msg) {
        LOGE("%s", msg.c_str());
        if (outError && env->GetArrayLength(outError) > 0) {
            jstring jMsg = env->NewStringUTF(msg.c_str());
            env->SetObjectArrayElement(outError, 0, jMsg);
            env->DeleteLocalRef(jMsg);
        }
    };

    const char* modelPath = env->GetStringUTFChars(jModelPath, nullptr);
    const char* prompt    = env->GetStringUTFChars(jPrompt, nullptr);
    const char* negPrompt = env->GetStringUTFChars(jNegativePrompt, nullptr);
    const char* sampler   = env->GetStringUTFChars(jSampler, nullptr);

    std::string modelStr(modelPath ? modelPath : "");
    std::string promptStr(prompt ? prompt : "");
    std::string negStr(negPrompt ? negPrompt : "");
    std::string samplerStr(sampler ? sampler : "auto");

    if (modelPath) env->ReleaseStringUTFChars(jModelPath, modelPath);
    if (prompt)    env->ReleaseStringUTFChars(jPrompt, prompt);
    if (negPrompt) env->ReleaseStringUTFChars(jNegativePrompt, negPrompt);
    if (sampler)   env->ReleaseStringUTFChars(jSampler, sampler);

    sd_ctx_opt_t* ctxOpt = sd_ctx_opt_create();
    sd_img_gen_opt_t* imgOpt = sd_img_gen_opt_create();
    sd_ctx_t* ctx = nullptr;
    sd_result_t* result = nullptr;
    jbyteArray outputPixels = nullptr;

    if (!ctxOpt || !imgOpt) {
        setError("Bellek ayrilamadi (sd_opt_create).");
        goto cleanup;
    }

    // Xiaomi 13 Pro (12 GB RAM + HyperOS) safety configuration:
    // - enable_mmap = true: OS demand-pages weights safely
    // - run_once = true: frees CLIP/UNet/VAE immediately after each stage (~1.8-2.2 GB peak RAM!)
    // - flash_attn = true: faster & lower attention memory
    // - n_threads capped to 2..5 so SD 8 Gen 2 stays cool
    {
        const int safeThreads = std::clamp(static_cast<int>(nThreads), 2, 5);
        sd_opt_set_string(ctxOpt, "model_path", modelStr.c_str());
        sd_opt_set_int(ctxOpt, "n_threads", safeThreads);
        sd_opt_set_bool(ctxOpt, "enable_mmap", true);
        sd_opt_set_bool(ctxOpt, "flash_attn", true);
        sd_opt_set_bool(ctxOpt, "run_once", true);

        sd_status_t st = sd_ctx_create(ctxOpt, &ctx);
        if (st != SD_STATUS_OK || !ctx) {
            const char* err = sd_get_last_error();
            setError(std::string("SD model yuklenemedi: ") + (err ? err : "bilinmeyen hata"));
            goto cleanup;
        }
        g_active_ctx = ctx;

        ProgressBridge bridge;
        if (progressCallback != nullptr) {
            jclass cls = env->GetObjectClass(progressCallback);
            jmethodID mid = env->GetMethodID(cls, "onProgress", "(Ljava/lang/String;II[BII)V");
            env->DeleteLocalRef(cls);
            if (mid != nullptr) {
                bridge.env = env;
                bridge.callbackObj = progressCallback;
                bridge.onProgressMethod = mid;

                sd_progress_options_t pOpts{};
                pOpts.console_progress = false;
                pOpts.preview.mode = "proj";
                pOpts.preview.interval = 1;
                pOpts.preview.denoised = true;
                pOpts.preview.noisy = false;
                sd_ctx_set_progress_callback(ctx, sd_progress_trampoline, &bridge, &pOpts);
            }
        }

        const int safeW = std::clamp(static_cast<int>(width), 256, 768);
        const int safeH = std::clamp(static_cast<int>(height), 256, 768);
        const int safeSteps = std::clamp(static_cast<int>(steps), 1, 40);

        sd_opt_set_string(imgOpt, "prompt", promptStr.c_str());
        if (!negStr.empty()) {
            sd_opt_set_string(imgOpt, "negative_prompt", negStr.c_str());
        }
        sd_opt_set_int(imgOpt, "width", safeW);
        sd_opt_set_int(imgOpt, "height", safeH);
        sd_opt_set_int(imgOpt, "sample.steps", safeSteps);
        sd_opt_set_float(imgOpt, "sample.guidance.txt_cfg", static_cast<double>(cfgScale));
        sd_opt_set_int(imgOpt, "seed", static_cast<int64_t>(seed));
        if (!samplerStr.empty() && samplerStr != "auto") {
            sd_opt_set_string(imgOpt, "sample.method", samplerStr.c_str());
        }
        // Enable VAE tiling to keep decode peak RAM ultra low on mobile!
        sd_opt_set_bool(imgOpt, "vae_tiling.enabled", true);

        if (g_cancel_flag.load(std::memory_order_relaxed)) {
            setError("Gorsel uretimi iptal edildi.");
            goto cleanup;
        }

        LOGI("Generating image: %dx%d, steps=%d, cfg=%.2f, threads=%d", safeW, safeH, safeSteps, cfgScale, safeThreads);
        st = sd_generate_image(ctx, imgOpt, &result);
        if (st == SD_STATUS_CANCELLED) {
            setError("Gorsel uretimi durduruldu.");
            goto cleanup;
        }
        if (st != SD_STATUS_OK || !result || sd_result_get_image_count(result) == 0) {
            const char* err = sd_get_last_error();
            setError(std::string("Gorsel uretilemedi: ") + (err ? err : "bilinmeyen hata"));
            goto cleanup;
        }

        const sd_tensor_t* imgTensor = sd_result_get_image(result, 0);
        if (!imgTensor || sd_tensor_type(imgTensor) != SD_TENSOR_U8 || sd_tensor_rank(imgTensor) != 3) {
            setError("Gecersiz gorsel tensor cikisi.");
            goto cleanup;
        }

        const int64_t ch = sd_tensor_dim(imgTensor, 0);
        const int64_t outW = sd_tensor_dim(imgTensor, 1);
        const int64_t outH = sd_tensor_dim(imgTensor, 2);
        const size_t nbytes = sd_tensor_byte_size(imgTensor);
        const void* ptr = sd_tensor_data(imgTensor);

        if (ch != 3 || !ptr || nbytes == 0) {
            setError("RGB piksel verisi bos.");
            goto cleanup;
        }

        outputPixels = env->NewByteArray(static_cast<jsize>(nbytes));
        if (outputPixels) {
            env->SetByteArrayRegion(outputPixels, 0, static_cast<jsize>(nbytes),
                                    reinterpret_cast<const jbyte*>(ptr));
            if (outDims && env->GetArrayLength(outDims) >= 2) {
                jint dims[2] = { static_cast<jint>(outW), static_cast<jint>(outH) };
                env->SetIntArrayRegion(outDims, 0, 2, dims);
            }
        }
    }

cleanup:
    if (ctx) {
        sd_ctx_set_progress_callback(ctx, nullptr, nullptr, nullptr);
        g_active_ctx = nullptr;
        sd_ctx_free(ctx);
    }
    if (result) sd_result_free(result);
    if (ctxOpt) sd_opt_free(ctxOpt);
    if (imgOpt) sd_opt_free(imgOpt);
    return outputPixels;
}

extern "C" JNIEXPORT void JNICALL
Java_com_localgem_sdengine_LocalSdNative_nativeCancel(
        JNIEnv* /*env*/,
        jobject /*thiz*/) {
    g_cancel_flag.store(true, std::memory_order_relaxed);
    if (g_active_ctx != nullptr) {
        sd_cancel_generation(g_active_ctx, SD_CANCEL_ALL);
    }
}
