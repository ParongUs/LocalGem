#include <android/log.h>
#include <jni.h>
#include <atomic>
#include <algorithm>
#include <cmath>
#include <mutex>
#include <sstream>
#include <string>
#include <vector>
#include <unistd.h>

#include "chat.h"
#include "common.h"
#include "llama.h"
#include "sampling.h"

#define LOG_TAG "LocalGemJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN,  LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

constexpr int OVERFLOW_HEADROOM = 16;
constexpr const char *ROLE_SYSTEM    = "system";
constexpr const char *ROLE_USER      = "user";
constexpr const char *ROLE_ASSISTANT = "assistant";

std::mutex g_mutex;
std::atomic<bool> g_abort{false};
bool g_backend_initialized = false;

llama_model              *g_model          = nullptr;
llama_context            *g_context        = nullptr;
common_batch              g_batch;
common_chat_templates_ptr g_chat_templates;
common_sampler           *g_sampler        = nullptr;

int g_n_ctx          = 4096;
int g_n_batch        = 256;
int g_n_threads      = 4;

std::vector<common_chat_msg> g_chat_msgs;
llama_pos g_system_pos   = 0;
llama_pos g_current_pos  = 0;
llama_pos g_stop_pos     = 0;
std::string g_utf8_buf;
std::ostringstream g_assistant_ss;

void android_log_callback(ggml_log_level level, const char *fmt, void * /*data*/) {
    if (!fmt) return;
    int prio = ANDROID_LOG_DEBUG;
    if (level == GGML_LOG_LEVEL_ERROR) prio = ANDROID_LOG_ERROR;
    else if (level == GGML_LOG_LEVEL_WARN) prio = ANDROID_LOG_WARN;
    else if (level == GGML_LOG_LEVEL_INFO) prio = ANDROID_LOG_INFO;
    __android_log_print(prio, LOG_TAG, "%s", fmt);
}

bool abort_callback(void * /*data*/) {
    return g_abort.load(std::memory_order_relaxed);
}

bool is_valid_utf8(const std::string &str) {
    const auto *bytes = reinterpret_cast<const unsigned char *>(str.c_str());
    size_t i = 0;
    const size_t len = str.size();
    while (i < len) {
        unsigned char c = bytes[i];
        size_t num = 0;
        if ((c & 0x80) == 0x00) num = 1;
        else if ((c & 0xE0) == 0xC0) num = 2;
        else if ((c & 0xF0) == 0xE0) num = 3;
        else if ((c & 0xF8) == 0xF0) num = 4;
        else return false;
        if (i + num > len) return false;
        for (size_t j = 1; j < num; ++j) {
            if ((bytes[i + j] & 0xC0) != 0x80) return false;
        }
        i += num;
    }
    return true;
}

void reset_short_term() {
    g_stop_pos = 0;
    g_utf8_buf.clear();
    g_assistant_ss.str("");
    g_assistant_ss.clear();
}

void reset_long_term(bool clear_kv) {
    g_chat_msgs.clear();
    g_system_pos  = 0;
    g_current_pos = 0;
    if (clear_kv && g_context) {
        llama_memory_clear(llama_get_memory(g_context), false);
    }
}

void shift_context() {
    if (!g_context) return;
    const int available = g_current_pos - g_system_pos;
    if (available <= 32) return;
    const int n_discard = available / 2;
    LOGI("Context shifting: discarding %d tokens (keep system=%d, cur=%d)", n_discard, g_system_pos, g_current_pos);
    llama_memory_seq_rm(llama_get_memory(g_context), 0, g_system_pos, g_system_pos + n_discard);
    llama_memory_seq_add(llama_get_memory(g_context), 0, g_system_pos + n_discard, g_current_pos, -n_discard);
    g_current_pos -= n_discard;
}

std::string chat_add_and_format(const std::string &role, const std::string &content) {
    common_chat_msg msg;
    msg.role = role;
    msg.content = content;

    std::string formatted;
    if (g_chat_templates && common_chat_templates_was_explicit(g_chat_templates.get())) {
        formatted = common_chat_format_single(
                g_chat_templates.get(), g_chat_msgs, msg, role == ROLE_USER, /* use_jinja */ false);
    } else {
        // Safe ChatML fallback if a GGUF omits an explicit chat_template
        if (role == ROLE_SYSTEM) {
            formatted = "<|im_start|>system\n" + content + "<|im_end|>\n";
        } else if (role == ROLE_USER) {
            formatted = "<|im_start|>user\n" + content + "<|im_end|>\n<|im_start|>assistant\n";
        } else {
            formatted = content + "<|im_end|>\n";
        }
    }
    g_chat_msgs.push_back(msg);
    return formatted;
}

int decode_tokens_in_batches(const llama_tokens &tokens, bool compute_last_logit) {
    if (!g_context) return 1;
    const int total = static_cast<int>(tokens.size());
    for (int i = 0; i < total; i += g_n_batch) {
        if (g_abort.load(std::memory_order_relaxed)) {
            LOGI("Prompt decoding aborted by user/safety watchdog");
            return 3;
        }
        const int cur_batch = std::min(total - i, g_n_batch);
        if (g_current_pos + cur_batch >= g_n_ctx - OVERFLOW_HEADROOM) {
            shift_context();
        }
        g_batch.clear();
        for (int j = 0; j < cur_batch; ++j) {
            const bool want_logit = compute_last_logit && (i + j == total - 1);
            g_batch.add(tokens[i + j], g_current_pos + j, 0, want_logit);
        }
        const int rc = llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, g_batch.get());
        if (rc != 0) {
            LOGE("llama_process decode failed with rc=%d", rc);
            return 2;
        }
        g_current_pos += cur_batch;
    }
    return 0;
}

void unload_locked() {
    reset_short_term();
    reset_long_term(false);
    if (g_sampler) {
        common_sampler_free(g_sampler);
        g_sampler = nullptr;
    }
    g_chat_templates.reset();
    g_batch = common_batch();
    if (g_context) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    LOGI("Model and context unloaded cleanly");
}

} // namespace

extern "C" JNIEXPORT void JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeInit(
        JNIEnv *env,
        jobject /*thiz*/,
        jstring jNativeLibDir) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_backend_initialized) return;

    llama_log_set(android_log_callback, nullptr);
    const char *libDir = env->GetStringUTFChars(jNativeLibDir, nullptr);
    if (libDir) {
        LOGI("Loading ggml backends from: %s", libDir);
        ggml_backend_load_all_from_path(libDir);
        env->ReleaseStringUTFChars(jNativeLibDir, libDir);
    }
    llama_backend_init();
    g_backend_initialized = true;
    LOGI("LocalGem llama.cpp backend initialized (Mi 13 Pro ARM64 KleidiAI ready)");
}

extern "C" JNIEXPORT jint JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeLoadModel(
        JNIEnv *env,
        jobject /*thiz*/,
        jstring jModelPath,
        jint nCtx,
        jint nBatch,
        jint nThreads,
        jboolean kvQuantQ8,
        jboolean useMmap) {
    std::lock_guard<std::mutex> lock(g_mutex);
    unload_locked();
    g_abort.store(false, std::memory_order_relaxed);

    const char *path = env->GetStringUTFChars(jModelPath, nullptr);
    if (!path) return -1;

    llama_model_params mparams = llama_model_default_params();
    // CRITICAL FOR MI 13 PRO 12GB RAM + HYPEROS STABILITY:
    // Always use LLAMA_LOAD_MODE_MMAP (demand paging) and NEVER MLOCK (which pins physical pages and kills SystemUI!)
    mparams.load_mode    = (useMmap == JNI_TRUE) ? LLAMA_LOAD_MODE_MMAP : LLAMA_LOAD_MODE_NONE;
    mparams.lazy_mode    = LLAMA_LAZY_MODE_AUTO;
    mparams.n_gpu_layers = 0;

    LOGI("Loading GGUF: %s (load_mode=%d, lazy_mode=AUTO)", path, static_cast<int>(mparams.load_mode));
    g_model = llama_model_load_from_file(path, mparams);
    env->ReleaseStringUTFChars(jModelPath, path);

    if (!g_model) {
        LOGE("Failed to load model file");
        return 1;
    }

    const int trained_ctx = llama_model_n_ctx_train(g_model);
    g_n_ctx = std::max(512, std::min(static_cast<int>(nCtx), trained_ctx > 0 ? trained_ctx : static_cast<int>(nCtx)));
    g_n_batch = std::max(64, std::min(static_cast<int>(nBatch), 512));
    g_n_threads = std::max(2, std::min(static_cast<int>(nThreads), 6));

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx           = static_cast<uint32_t>(g_n_ctx);
    cparams.n_batch         = static_cast<uint32_t>(g_n_batch);
    cparams.n_ubatch        = static_cast<uint32_t>(g_n_batch);
    cparams.n_threads       = g_n_threads;
    cparams.n_threads_batch = g_n_threads;
    cparams.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_ENABLED;
    cparams.abort_callback  = abort_callback;
    cparams.abort_callback_data = nullptr;

    if (kvQuantQ8 == JNI_TRUE) {
        // Halves KV cache memory footprint while preserving generation quality
        cparams.type_k = GGML_TYPE_Q8_0;
        cparams.type_v = GGML_TYPE_Q8_0;
    }

    g_context = llama_init_from_model(g_model, cparams);
    if (!g_context) {
        LOGE("Failed to create llama_context (n_ctx=%d)", g_n_ctx);
        unload_locked();
        return 2;
    }

    g_batch = common_batch(g_context);
    g_chat_templates = common_chat_templates_init(g_model, "");

    common_params_sampling sparams;
    sparams.temp = 0.7f;
    sparams.top_p = 0.9f;
    sparams.min_p = 0.05f;
    sparams.penalty_repeat = 1.1f;
    g_sampler = common_sampler_init(g_model, sparams);

    LOGI("Model loaded successfully! n_ctx=%d, n_batch=%d, threads=%d, kvQ8=%d",
         g_n_ctx, g_n_batch, g_n_threads, kvQuantQ8 ? 1 : 0);
    return 0;
}

extern "C" JNIEXPORT void JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeConfigureSampler(
        JNIEnv * /*env*/,
        jobject /*thiz*/,
        jfloat temperature,
        jfloat topP,
        jfloat minP,
        jfloat repeatPenalty) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model) return;
    if (g_sampler) {
        common_sampler_free(g_sampler);
        g_sampler = nullptr;
    }
    common_params_sampling sparams;
    sparams.temp           = std::clamp(static_cast<float>(temperature), 0.0f, 2.0f);
    sparams.top_p          = std::clamp(static_cast<float>(topP), 0.05f, 1.0f);
    sparams.min_p          = std::clamp(static_cast<float>(minP), 0.0f, 1.0f);
    sparams.penalty_repeat = std::clamp(static_cast<float>(repeatPenalty), 1.0f, 1.5f);
    g_sampler = common_sampler_init(g_model, sparams);
}

extern "C" JNIEXPORT void JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeSetThreads(
        JNIEnv * /*env*/,
        jobject /*thiz*/,
        jint nThreads) {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_n_threads = std::max(1, std::min(static_cast<int>(nThreads), 6));
    if (g_context) {
        llama_set_n_threads(g_context, g_n_threads, g_n_threads);
        LOGI("Thermal watchdog adjusted inference threads to %d", g_n_threads);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeResetChat(
        JNIEnv * /*env*/,
        jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_mutex);
    reset_short_term();
    reset_long_term(true);
    if (g_sampler) {
        common_sampler_reset(g_sampler);
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeProcessSystemPrompt(
        JNIEnv *env,
        jobject /*thiz*/,
        jstring jSystemPrompt) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_context || !g_model) return -1;

    g_abort.store(false, std::memory_order_relaxed);
    reset_short_term();
    reset_long_term(true);

    const char *raw = env->GetStringUTFChars(jSystemPrompt, nullptr);
    std::string prompt_str(raw ? raw : "");
    if (raw) env->ReleaseStringUTFChars(jSystemPrompt, raw);

    if (prompt_str.empty()) return 0;

    std::string formatted = chat_add_and_format(ROLE_SYSTEM, prompt_str);
    auto tokens = common_tokenize(g_context, formatted, true, true);

    const int max_allowed = g_n_ctx / 3;
    if (static_cast<int>(tokens.size()) > max_allowed) {
        tokens.resize(max_allowed);
    }

    const int rc = decode_tokens_in_batches(tokens, false);
    if (rc != 0) return rc;

    g_system_pos = g_current_pos;
    return 0;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeProcessUserPrompt(
        JNIEnv *env,
        jobject /*thiz*/,
        jstring jUserPrompt,
        jint maxTokens) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_context || !g_model) return -1;

    g_abort.store(false, std::memory_order_relaxed);
    reset_short_term();

    const char *raw = env->GetStringUTFChars(jUserPrompt, nullptr);
    std::string prompt_str(raw ? raw : "");
    if (raw) env->ReleaseStringUTFChars(jUserPrompt, raw);

    std::string formatted = chat_add_and_format(ROLE_USER, prompt_str);
    // Only prepend BOS on the very first turn if no system prompt was processed
    const bool add_bos = (g_current_pos == 0);
    auto tokens = common_tokenize(g_context, formatted, add_bos, true);

    const int max_prompt_tokens = g_n_ctx - OVERFLOW_HEADROOM - 64;
    if (static_cast<int>(tokens.size()) > max_prompt_tokens && max_prompt_tokens > 0) {
        tokens.resize(max_prompt_tokens);
    }

    const int rc = decode_tokens_in_batches(tokens, true);
    if (rc != 0) return rc;

    g_stop_pos = g_current_pos + std::max(32, static_cast<int>(maxTokens));
    return 0;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeGenerateNextToken(
        JNIEnv *env,
        jobject /*thiz*/) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_context || !g_model || !g_sampler) return nullptr;
    if (g_abort.load(std::memory_order_relaxed)) {
        if (!g_assistant_ss.str().empty()) {
            chat_add_and_format(ROLE_ASSISTANT, g_assistant_ss.str());
        }
        return nullptr;
    }

    if (g_current_pos >= g_n_ctx - OVERFLOW_HEADROOM) {
        shift_context();
    }
    if (g_current_pos >= g_stop_pos) {
        chat_add_and_format(ROLE_ASSISTANT, g_assistant_ss.str());
        return nullptr;
    }

    const llama_token token_id = common_sampler_sample(g_sampler, g_context, -1);
    common_sampler_accept(g_sampler, token_id, true);

    if (llama_vocab_is_eog(llama_model_get_vocab(g_model), token_id)) {
        chat_add_and_format(ROLE_ASSISTANT, g_assistant_ss.str());
        return nullptr;
    }

    g_batch.clear();
    g_batch.add(token_id, g_current_pos, 0, true);
    if (llama_process(g_context, LLAMA_PROCESS_TYPE_DECODE, g_batch.get()) != 0) {
        LOGE("llama_process failed on token generation");
        return nullptr;
    }
    g_current_pos++;

    std::string piece = common_token_to_piece(g_context, token_id);
    g_utf8_buf += piece;

    if (is_valid_utf8(g_utf8_buf)) {
        jstring out = env->NewStringUTF(g_utf8_buf.c_str());
        g_assistant_ss << g_utf8_buf;
        g_utf8_buf.clear();
        return out;
    } else {
        // Multi-byte UTF-8 sequence (e.g. Turkish characters) still completing; return empty string to continue
        return env->NewStringUTF("");
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeAbort(
        JNIEnv * /*env*/,
        jobject /*thiz*/) {
    g_abort.store(true, std::memory_order_relaxed);
}

extern "C" JNIEXPORT void JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeUnload(
        JNIEnv * /*env*/,
        jobject /*thiz*/) {
    g_abort.store(true, std::memory_order_relaxed);
    std::lock_guard<std::mutex> lock(g_mutex);
    unload_locked();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_localgem_app_engine_LocalLlmNative_nativeGetSystemInfo(
        JNIEnv *env,
        jobject /*thiz*/) {
    const char *info = llama_print_system_info();
    return env->NewStringUTF(info ? info : "ARM64");
}
