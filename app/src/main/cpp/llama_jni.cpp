#include <jni.h>
#include <android/log.h>
#include <unistd.h>

#include <algorithm>
#include <chrono>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

#define LOG_TAG "YimiLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::mutex g_mutex;
std::string g_last_error;

struct LlamaHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    llama_sampler * sampler = nullptr;
    llama_batch_ext * batch = nullptr;
};

static void set_error(const std::string & message) {
    g_last_error = message;
    LOGE("%s", message.c_str());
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
    if (requested > 0) return requested;
    long cpu = sysconf(_SC_NPROCESSORS_ONLN);
    if (cpu < 2) return 2;
    if (cpu > 6) return 6;
    return static_cast<int>(cpu);
}

static bool decode_tokens(
        LlamaHandle * handle,
        const llama_token * tokens,
        int n_tokens,
        int pos_0,
        int n_batch) {
    int offset = 0;
    while (offset < n_tokens) {
        const int chunk = std::min(n_batch, n_tokens - offset);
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
    std::lock_guard<std::mutex> lock(g_mutex);
    return utf8_to_jstring(env, g_last_error);
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeLoadModel(
        JNIEnv * env, jobject, jstring model_path, jint n_ctx, jint n_threads) {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_last_error.clear();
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
    ctx_params.n_ctx = n_ctx > 0 ? static_cast<uint32_t>(n_ctx) : 2048;
    ctx_params.n_batch = std::min<uint32_t>(ctx_params.n_ctx, 512);
    ctx_params.n_ubatch = ctx_params.n_batch;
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
    LOGI("model loaded, arch=%s name=%s pre=%s n_ctx=%u threads=%d",
         arch, name, tokenizer_pre, ctx_params.n_ctx, threads);
    if (std::strcmp(arch, "llama") != 0) {
        LOGI("unexpected GGUF architecture '%s'; MiniCPM5-2B should report llama", arch);
    }
    return reinterpret_cast<jlong>(handle);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeGenerate(
        JNIEnv * env, jobject, jlong handle_ptr, jstring prompt, jstring grammar, jint max_tokens) {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_last_error.clear();
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle || !handle->ctx || !handle->model || !handle->batch) {
        set_error("模型尚未加载");
        return utf8_to_jstring(env, "");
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
            return utf8_to_jstring(env, "");
        }
        llama_sampler_chain_add(handle->sampler, grammar_sampler);
    }
    llama_sampler_chain_add(handle->sampler, llama_sampler_init_greedy());

    llama_memory_clear(llama_get_memory(handle->ctx), true);

    const int n_prompt = -llama_tokenize(
            vocab, prompt_utf8.c_str(), (int) prompt_utf8.size(), nullptr, 0, true, true);
    if (n_prompt <= 0) {
        set_error("提示词分词失败");
        return utf8_to_jstring(env, "");
    }
    std::vector<llama_token> tokens(n_prompt);
    if (llama_tokenize(vocab, prompt_utf8.c_str(), (int) prompt_utf8.size(),
                       tokens.data(), (int) tokens.size(), true, true) < 0) {
        set_error("提示词分词失败");
        return utf8_to_jstring(env, "");
    }

    const int n_ctx = static_cast<int>(llama_n_ctx(handle->ctx));
    if (n_prompt >= n_ctx) {
        set_error("提示词超过上下文长度");
        return utf8_to_jstring(env, "");
    }
    const int n_batch = std::min(n_ctx, 512);
    if (!decode_tokens(handle, tokens.data(), n_prompt, 0, n_batch)) {
        return utf8_to_jstring(env, "");
    }

    std::string output;
    const int limit = max_tokens > 0 ? max_tokens : 256;
    int n_pos = n_prompt;
    const auto deadline = std::chrono::steady_clock::now() + std::chrono::seconds(90);
    for (int i = 0; i < limit; ++i) {
        if (std::chrono::steady_clock::now() > deadline) {
            set_error("推理超时（超过 90 秒）");
            break;
        }
        llama_token token = llama_sampler_sample(handle->sampler, handle->ctx, -1);
        llama_sampler_accept(handle->sampler, token);
        if (llama_vocab_is_eog(vocab, token)) {
            break;
        }
        output += token_piece(vocab, token);
        if (output.find("<|im_end|>") != std::string::npos) {
            break;
        }
        if (n_pos >= n_ctx) {
            set_error("生成超过上下文长度");
            break;
        }
        if (!decode_tokens(handle, &token, 1, n_pos, n_batch)) {
            return utf8_to_jstring(env, output);
        }
        n_pos += 1;
        // JSON array is complete once a top-level closing bracket appears after '['.
        const auto start = output.find('[');
        const auto end = output.rfind(']');
        if (start != std::string::npos && end != std::string::npos && end > start) {
            break;
        }
    }
    if (output.empty() && g_last_error.empty()) {
        set_error("模型没有生成有效内容");
    }
    return utf8_to_jstring(env, output);
}

extern "C" JNIEXPORT void JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeRelease(JNIEnv *, jobject, jlong handle_ptr) {
    std::lock_guard<std::mutex> lock(g_mutex);
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    free_handle(handle);
}
