#include <jni.h>
#include <android/log.h>
#include <unistd.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstring>
#include <exception>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

#define LOG_TAG "YimiLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::timed_mutex g_mutex;
std::mutex g_log_mutex;
std::string g_last_error;
std::string g_last_stats;
std::string g_stage_log;
std::atomic<bool> g_cancel{false};
constexpr int kPrefillChunk = 64;
constexpr int kInferDeadlineSec = 45;

#if defined(__aarch64__)
static const char * kBuildMarker = "xiajie-native opt=O3 cmake=Release arm64=armv8.2-a+dotprod+fp16";
#else
static const char * kBuildMarker = "xiajie-native opt=O3 cmake=Release";
#endif

struct LlamaHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    llama_sampler * sampler = nullptr;
    llama_batch_ext * batch = nullptr;
    std::vector<llama_token> prev_tokens;
};

static void note_stage(const std::string & stage) {
    LOGI("%s", stage.c_str());
    std::lock_guard<std::mutex> lock(g_log_mutex);
    g_stage_log += stage;
    g_stage_log += "\n";
    if (g_stage_log.size() > 8000) {
        g_stage_log.erase(0, g_stage_log.size() - 4000);
    }
}

static void set_error(const std::string & message) {
    {
        std::lock_guard<std::mutex> lock(g_log_mutex);
        g_last_error = message;
    }
    note_stage(std::string("error=") + message);
    LOGE("%s", message.c_str());
}

static bool cancelled_or_late(const std::chrono::steady_clock::time_point & deadline) {
    if (g_cancel.load()) {
        set_error("推理已取消");
        return true;
    }
    if (std::chrono::steady_clock::now() > deadline) {
        set_error("推理超时");
        return true;
    }
    return false;
}

static std::string jstring_to_utf8(JNIEnv * env, jstring value) {
    if (value == nullptr) return {};
    const char * chars = env->GetStringUTFChars(value, nullptr);
    std::string out = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return out;
}

static bool is_valid_utf8(const std::string & text) {
    const auto * bytes = reinterpret_cast<const unsigned char *>(text.data());
    size_t i = 0;
    while (i < text.size()) {
        unsigned char c = bytes[i];
        size_t need = 0;
        if (c <= 0x7F) {
            need = 1;
        } else if ((c & 0xE0) == 0xC0) {
            need = 2;
        } else if ((c & 0xF0) == 0xE0) {
            need = 3;
        } else if ((c & 0xF8) == 0xF0) {
            need = 4;
        } else {
            return false;
        }
        if (i + need > text.size()) return false;
        for (size_t j = 1; j < need; ++j) {
            if ((bytes[i + j] & 0xC0) != 0x80) return false;
        }
        i += need;
    }
    return true;
}

static std::string sanitize_utf8(const std::string & text) {
    if (is_valid_utf8(text)) return text;
    std::string out;
    out.reserve(text.size());
    const auto * bytes = reinterpret_cast<const unsigned char *>(text.data());
    size_t i = 0;
    while (i < text.size()) {
        unsigned char c = bytes[i];
        size_t need = 0;
        if (c <= 0x7F) need = 1;
        else if ((c & 0xE0) == 0xC0) need = 2;
        else if ((c & 0xF0) == 0xE0) need = 3;
        else if ((c & 0xF8) == 0xF0) need = 4;
        if (need == 0 || i + need > text.size()) {
            out.push_back('?');
            ++i;
            continue;
        }
        bool ok = true;
        for (size_t j = 1; j < need; ++j) {
            if ((bytes[i + j] & 0xC0) != 0x80) {
                ok = false;
                break;
            }
        }
        if (!ok) {
            out.push_back('?');
            ++i;
            continue;
        }
        out.append(text, i, need);
        i += need;
    }
    return out;
}

static jstring utf8_to_jstring(JNIEnv * env, const std::string & text) {
    const std::string clean = sanitize_utf8(text);
    return env->NewStringUTF(clean.c_str());
}

static jbyteArray utf8_to_jbytes(JNIEnv * env, const std::string & text) {
    const jsize size = static_cast<jsize>(text.size());
    jbyteArray out = env->NewByteArray(size);
    if (out == nullptr) return nullptr;
    if (size > 0) {
        env->SetByteArrayRegion(out, 0, size, reinterpret_cast<const jbyte *>(text.data()));
    }
    return out;
}

static void free_handle(LlamaHandle * handle) {
    if (!handle) return;
    if (handle->sampler) {
        llama_sampler_free(handle->sampler);
        handle->sampler = nullptr;
    }
    if (handle->batch) {
        llama_batch_ext_free(handle->batch);
        handle->batch = nullptr;
    }
    if (handle->ctx) {
        llama_free(handle->ctx);
        handle->ctx = nullptr;
    }
    if (handle->model) {
        llama_model_free(handle->model);
        handle->model = nullptr;
    }
    delete handle;
}

static int recommended_threads(int requested) {
    // 8-core phones are faster with 4 big-core threads than with every little core.
    if (requested > 0) return std::min(requested, 4);
    long cpu = sysconf(_SC_NPROCESSORS_ONLN);
    if (cpu < 2) return 2;
    return 4;
}

static bool decode_tokens(
        LlamaHandle * handle,
        const llama_token * tokens,
        int n_tokens,
        int pos_0,
        int n_batch,
        const std::chrono::steady_clock::time_point & deadline) {
    int offset = 0;
    const int chunk_limit = std::max(1, std::min(n_batch, kPrefillChunk));
    while (offset < n_tokens) {
        if (cancelled_or_late(deadline)) return false;
        const int chunk = std::min(chunk_limit, n_tokens - offset);
        llama_batch_ext_clear(handle->batch);
        for (int i = 0; i < chunk; ++i) {
            const int32_t idx = llama_batch_ext_add_token(handle->batch, 0, tokens[offset + i]);
            if (idx < 0) {
                set_error("无法写入推理 batch");
                return false;
            }
            const llama_pos pos = pos_0 + offset + i;
            llama_batch_ext_set_pos(handle->batch, idx, &pos);
        }
        const bool last_chunk = offset + chunk == n_tokens;
        if (last_chunk) {
            llama_batch_ext_set_output_logits(handle->batch, chunk - 1, true);
        }
        const int rc = llama_process(handle->ctx, LLAMA_PROCESS_TYPE_DECODE, handle->batch);
        if (rc != 0) {
            set_error("llama_process 失败，code=" + std::to_string(rc));
            return false;
        }
        offset += chunk;
        note_stage("prefill_chunk_done offset=" + std::to_string(offset) + "/" + std::to_string(n_tokens));
    }
    return true;
}

static std::string token_piece(const llama_vocab * vocab, llama_token token) {
    char buf[256];
    int n = llama_token_to_piece(vocab, token, buf, sizeof(buf), 0, true);
    if (n < 0) {
        std::vector<char> bigger(static_cast<size_t>(-n) + 8);
        n = llama_token_to_piece(vocab, token, bigger.data(), static_cast<int32_t>(bigger.size()), 0, true);
        if (n <= 0) return {};
        return std::string(bigger.data(), n);
    }
    if (n <= 0) return {};
    return std::string(buf, n);
}

}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeIsAvailable(JNIEnv *, jobject) {
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeLastError(JNIEnv * env, jobject) {
    std::lock_guard<std::mutex> lock(g_log_mutex);
    return utf8_to_jstring(env, g_last_error);
}

extern "C" JNIEXPORT void JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeRequestCancel(JNIEnv *, jobject) {
    g_cancel.store(true);
    note_stage("cancel_requested");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeDrainStages(JNIEnv * env, jobject) {
    std::lock_guard<std::mutex> lock(g_log_mutex);
    std::string out = g_stage_log;
    g_stage_log.clear();
    return utf8_to_jstring(env, out);
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeLoadModel(
        JNIEnv * env, jobject, jstring model_path, jint n_ctx, jint n_threads) {
    std::unique_lock<std::timed_mutex> lock(g_mutex, std::defer_lock);
    if (!lock.try_lock_for(std::chrono::seconds(8))) {
        set_error("模型加载等待超时，上一次推理仍占用引擎");
        return 0;
    }
    g_cancel.store(false);
    {
        std::lock_guard<std::mutex> log_lock(g_log_mutex);
        g_last_error.clear();
    }
    note_stage("lock_acquired load");
    const std::string path = jstring_to_utf8(env, model_path);
    llama_backend_init();

    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    model_params.load_mode = LLAMA_LOAD_MODE_MMAP;
    llama_model * model = llama_model_load_from_file(path.c_str(), model_params);
    if (!model) {
        set_error("无法加载 GGUF 模型: " + path);
        return 0;
    }

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = n_ctx > 0 ? static_cast<uint32_t>(n_ctx) : 4096;
    ctx_params.n_batch = std::min<uint32_t>(ctx_params.n_ctx, 512);
    ctx_params.n_ubatch = std::min<uint32_t>(ctx_params.n_batch, 256);
    const int threads = recommended_threads(n_threads);
    ctx_params.n_threads = threads;
    ctx_params.n_threads_batch = threads;
    llama_context * ctx = llama_init_from_model(model, ctx_params);
    if (!ctx) {
        llama_model_free(model);
        set_error("无法创建 llama 上下文，可能是内存不足");
        return 0;
    }

    auto * handle = new LlamaHandle();
    handle->model = model;
    handle->ctx = ctx;
    handle->batch = llama_batch_ext_init(ctx);
    if (!handle->batch) {
        free_handle(handle);
        set_error("无法创建 llama batch");
        return 0;
    }

    char arch[128] = {0};
    char name[128] = {0};
    char tokenizer_pre[64] = {0};
    llama_model_meta_val_str(model, "general.architecture", arch, sizeof(arch));
    llama_model_meta_val_str(model, "general.name", name, sizeof(name));
    llama_model_meta_val_str(model, "tokenizer.ggml.pre", tokenizer_pre, sizeof(tokenizer_pre));
    LOGI("model loaded, arch=%s name=%s pre=%s n_ctx=%u threads=%d %s",
         arch, name, tokenizer_pre, ctx_params.n_ctx, threads, kBuildMarker);
    {
        std::lock_guard<std::mutex> log_lock(g_log_mutex);
        g_last_stats = std::string("n_ctx=") + std::to_string(ctx_params.n_ctx) +
                       " n_batch=" + std::to_string(ctx_params.n_batch) +
                       " n_threads=" + std::to_string(threads) +
                       " " + kBuildMarker;
    }
    note_stage("model_loaded");
    if (std::strcmp(arch, "llama") != 0) {
        LOGI("unexpected GGUF architecture '%s'; MiniCPM5-2B should report llama", arch);
    }
    return reinterpret_cast<jlong>(handle);
}

static jbyteArray native_generate_bytes(
        JNIEnv * env, jlong handle_ptr, jstring prompt, jstring grammar, jint max_tokens);

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeGenerate(
        JNIEnv * env, jobject, jlong handle_ptr, jstring prompt, jstring grammar, jint max_tokens) {
    try {
        return native_generate_bytes(env, handle_ptr, prompt, grammar, max_tokens);
    } catch (const std::exception & error) {
        set_error(std::string("native exception: ") + error.what());
        return utf8_to_jbytes(env, "");
    } catch (...) {
        set_error("native exception");
        return utf8_to_jbytes(env, "");
    }
}

static jbyteArray native_generate_bytes(
        JNIEnv * env, jlong handle_ptr, jstring prompt, jstring grammar, jint max_tokens) {
    std::unique_lock<std::timed_mutex> lock(g_mutex, std::defer_lock);
    note_stage("generate_wait_lock");
    if (!lock.try_lock_for(std::chrono::seconds(8))) {
        set_error("推理等待锁超时，上一次 JNI 调用仍占用引擎");
        return utf8_to_jbytes(env, "");
    }
    g_cancel.store(false);
    {
        std::lock_guard<std::mutex> log_lock(g_log_mutex);
        g_last_error.clear();
    }
    note_stage("lock_acquired generate");
    const auto deadline = std::chrono::steady_clock::now() + std::chrono::seconds(kInferDeadlineSec);
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle || !handle->ctx || !handle->model || !handle->batch) {
        set_error("模型尚未加载");
        return utf8_to_jbytes(env, "");
    }

    const std::string prompt_utf8 = jstring_to_utf8(env, prompt);
    const std::string grammar_utf8 = jstring_to_utf8(env, grammar);
    const llama_vocab * vocab = llama_model_get_vocab(handle->model);

    if (handle->sampler) {
        llama_sampler_free(handle->sampler);
        handle->sampler = nullptr;
    }

    auto sparams = llama_sampler_chain_default_params();
    sparams.no_perf = true;
    handle->sampler = llama_sampler_chain_init(sparams);
    if (!grammar_utf8.empty()) {
        llama_sampler * grammar_sampler = llama_sampler_init_grammar(vocab, grammar_utf8.c_str(), "root");
        if (!grammar_sampler) {
            set_error("GBNF 语法解析失败");
            return utf8_to_jbytes(env, "");
        }
        llama_sampler_chain_add(handle->sampler, grammar_sampler);
    }
    llama_sampler_chain_add(handle->sampler, llama_sampler_init_greedy());

    const bool has_explicit_bos =
            prompt_utf8.rfind("<s>", 0) == 0 || prompt_utf8.rfind("<bos>", 0) == 0;
    const bool add_special = !has_explicit_bos;
    const int n_prompt = -llama_tokenize(
            vocab, prompt_utf8.c_str(), (int) prompt_utf8.size(), nullptr, 0, add_special, true);
    if (n_prompt <= 0) {
        set_error("提示词分词失败");
        return utf8_to_jbytes(env, "");
    }
    std::vector<llama_token> tokens(n_prompt);
    if (llama_tokenize(vocab, prompt_utf8.c_str(), (int) prompt_utf8.size(),
                       tokens.data(), (int) tokens.size(), add_special, true) < 0) {
        set_error("提示词分词失败");
        return utf8_to_jbytes(env, "");
    }

    // Reuse identical system-prompt KV prefix when memory backend supports partial removal
    // (cuts repeat prefill on MiniCPM5 / Gemma 4 by ~30x; falls back cleanly for hybrid models).
    size_t reused_prefix = 0;
    while (reused_prefix < handle->prev_tokens.size() &&
           reused_prefix + 1 < tokens.size() &&
           handle->prev_tokens[reused_prefix] == tokens[reused_prefix]) {
        reused_prefix += 1;
    }
    llama_memory_t mem = llama_get_memory(handle->ctx);
    if (reused_prefix > 0 && llama_memory_seq_rm(mem, 0, static_cast<llama_pos>(reused_prefix), -1)) {
        note_stage("kv_prefix_reused=" + std::to_string(reused_prefix) + "/" + std::to_string(n_prompt));
    } else {
        llama_memory_clear(mem, true);
        reused_prefix = 0;
    }
    note_stage("tokenize_done tokens=" + std::to_string(n_prompt));

    const int n_ctx = static_cast<int>(llama_n_ctx(handle->ctx));
    const int limit = max_tokens > 0 ? max_tokens : 384;
    const int headroom = n_ctx - n_prompt;
    if (n_prompt >= n_ctx || headroom < 16) {
        set_error("提示词超过上下文长度");
        return utf8_to_jbytes(env, "");
    }
    const int n_batch = std::min(n_ctx, 512);
    const auto prefill_started = std::chrono::steady_clock::now();
    if (!decode_tokens(handle,
                       tokens.data() + reused_prefix,
                       n_prompt - static_cast<int>(reused_prefix),
                       static_cast<int>(reused_prefix),
                       n_batch,
                       deadline)) {
        handle->prev_tokens.clear();
        return utf8_to_jbytes(env, "");
    }
    handle->prev_tokens = tokens;
    const auto prefill_ms = std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::steady_clock::now() - prefill_started).count();

    std::string output;
    const int decode_limit = std::min(limit, headroom);
    int n_pos = n_prompt;
    int decode_tokens_n = 0;
    bool in_string = false;
    bool escaped = false;
    bool saw_array_open = false;
    int array_depth = 0;
    const auto decode_started = std::chrono::steady_clock::now();
    for (int i = 0; i < decode_limit; ++i) {
        if (cancelled_or_late(deadline)) break;
        // llama.cpp v1.2.0 llama_sampler_sample() already calls llama_sampler_accept().
        // Accepting again feeds the same piece into the GBNF stack twice. The first
        // sampled token is "[", and the second accept throws:
        // "Unexpected empty grammar stack after accepting piece: [".
        llama_token token = llama_sampler_sample(handle->sampler, handle->ctx, -1);
        if (i == 0) note_stage("first_token_sampled");
        if (llama_vocab_is_eog(vocab, token)) {
            break;
        }
        const std::string piece = token_piece(vocab, token);
        output += piece;
        if (output.find("<|im_end|>") != std::string::npos ||
            output.find("<turn|>") != std::string::npos ||
            output.find("<end_of_turn>") != std::string::npos) {
            break;
        }
        // Track JSON array bracket depth outside string literals so ']' in a note cannot truncate output.
        for (char ch : piece) {
            if (in_string) {
                if (escaped) {
                    escaped = false;
                } else if (ch == '\\') {
                    escaped = true;
                } else if (ch == '"') {
                    in_string = false;
                }
            } else {
                if (ch == '"') {
                    in_string = true;
                } else if (ch == '[') {
                    saw_array_open = true;
                    array_depth += 1;
                } else if (ch == ']') {
                    array_depth -= 1;
                }
            }
        }
        if (saw_array_open && array_depth == 0) {
            break;
        }
        if (n_pos >= n_ctx) {
            set_error("生成超过上下文长度");
            break;
        }
        if (!decode_tokens(handle, &token, 1, n_pos, n_batch, deadline)) {
            break;
        }
        if (i == 0) note_stage("first_token_decoded");
        decode_tokens_n += 1;
        n_pos += 1;
    }
    const auto decode_ms = std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::steady_clock::now() - decode_started).count();
    {
        std::lock_guard<std::mutex> log_lock(g_log_mutex);
        g_last_stats = std::string(kBuildMarker) +
                       " promptTokens=" + std::to_string(n_prompt) +
                       " prefillMs=" + std::to_string(prefill_ms) +
                       " decodeTokens=" + std::to_string(decode_tokens_n) +
                       " decodeMs=" + std::to_string(decode_ms) +
                       " totalInferMs=" + std::to_string(prefill_ms + decode_ms) +
                       " n_ctx=" + std::to_string(n_ctx) +
                       " maxTokens=" + std::to_string(limit) +
                       " headroom=" + std::to_string(headroom);
    }
    note_stage("decode_done");
    LOGI("%s", g_last_stats.c_str());
    if (output.empty() && g_last_error.empty()) {
        set_error("模型没有生成有效内容");
    }
    return utf8_to_jbytes(env, output);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeLastStats(JNIEnv * env, jobject) {
    std::lock_guard<std::mutex> lock(g_log_mutex);
    return utf8_to_jstring(env, g_last_stats);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeBuildInfo(JNIEnv * env, jobject) {
    return utf8_to_jstring(env, kBuildMarker);
}

extern "C" JNIEXPORT void JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeRelease(JNIEnv *, jobject, jlong handle_ptr) {
    g_cancel.store(true);
    std::unique_lock<std::timed_mutex> lock(g_mutex, std::defer_lock);
    if (!lock.try_lock_for(std::chrono::seconds(8))) {
        note_stage("release_wait_lock_timeout");
        return;
    }
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    free_handle(handle);
    g_cancel.store(false);
    note_stage("released");
}
