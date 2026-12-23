#include <jni.h>
#include <android/log.h>
#include <cstring>
#include <string>
#include <vector>
#include <mutex>

#define LOG_TAG "YimiLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

#if YIMI_USE_LLAMA_CPP
#include "llama.h"
#endif

namespace {

std::mutex g_mutex;

#if YIMI_USE_LLAMA_CPP
struct LlamaHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    llama_sampler * sampler = nullptr;
};

static std::string jstring_to_utf8(JNIEnv * env, jstring value) {
    if (value == nullptr) return {};
    const char * chars = env->GetStringUTFChars(value, nullptr);
    std::string out = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return out;
}

static void free_handle(LlamaHandle * handle) {
    if (!handle) return;
    if (handle->sampler) {
        llama_sampler_free(handle->sampler);
        handle->sampler = nullptr;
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
#endif

}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeIsAvailable(JNIEnv *, jobject) {
#if YIMI_USE_LLAMA_CPP
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeLoadModel(
        JNIEnv * env, jobject, jstring model_path, jint n_ctx, jint n_threads) {
#if YIMI_USE_LLAMA_CPP
    std::lock_guard<std::mutex> lock(g_mutex);
    const std::string path = jstring_to_utf8(env, model_path);
    llama_backend_init();

    llama_model_params model_params = llama_model_default_params();
    llama_model * model = llama_model_load_from_file(path.c_str(), model_params);
    if (!model) {
        LOGE("failed to load model: %s", path.c_str());
        return 0;
    }

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = n_ctx > 0 ? n_ctx : 2048;
    ctx_params.n_threads = n_threads > 0 ? n_threads : 4;
    ctx_params.n_threads_batch = ctx_params.n_threads;
    llama_context * ctx = llama_init_from_model(model, ctx_params);
    if (!ctx) {
        llama_model_free(model);
        LOGE("failed to create llama context");
        return 0;
    }

    auto * handle = new LlamaHandle();
    handle->model = model;
    handle->ctx = ctx;
    char arch[128] = {0};
    char name[128] = {0};
    llama_model_meta_val_str(model, "general.architecture", arch, sizeof(arch));
    llama_model_meta_val_str(model, "general.name", name, sizeof(name));
    LOGI("model loaded, arch=%s name=%s n_ctx=%d threads=%d", arch, name, ctx_params.n_ctx, ctx_params.n_threads);
    if (std::strcmp(arch, "llama") != 0) {
        LOGI("unexpected GGUF architecture '%s'; MiniCPM5-2B should report llama / LlamaForCausalLM", arch);
    }
    return reinterpret_cast<jlong>(handle);
#else
    (void) env;
    (void) model_path;
    (void) n_ctx;
    (void) n_threads;
    LOGE("llama.cpp stub: native inference is not linked");
    return 0;
#endif
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeGenerate(
        JNIEnv * env, jobject, jlong handle_ptr, jstring prompt, jstring grammar, jint max_tokens) {
#if YIMI_USE_LLAMA_CPP
    std::lock_guard<std::mutex> lock(g_mutex);
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    if (!handle || !handle->ctx || !handle->model) {
        return env->NewStringUTF("");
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
        llama_sampler * grammar = llama_sampler_init_grammar(vocab, grammar_utf8.c_str(), "root");
        if (!grammar) {
            LOGE("failed to parse GBNF grammar");
        } else {
            llama_sampler_chain_add(handle->sampler, grammar);
        }
    }
    llama_sampler_chain_add(handle->sampler, llama_sampler_init_greedy());

    llama_memory_clear(llama_get_memory(handle->ctx), true);

    const int n_prompt = -llama_tokenize(
            vocab, prompt_utf8.c_str(), (int) prompt_utf8.size(), nullptr, 0, true, true);
    std::vector<llama_token> tokens(n_prompt);
    if (llama_tokenize(vocab, prompt_utf8.c_str(), (int) prompt_utf8.size(),
                       tokens.data(), (int) tokens.size(), true, true) < 0) {
        LOGE("tokenize failed");
        return env->NewStringUTF("");
    }

    llama_batch batch = llama_batch_get_one(tokens.data(), (int) tokens.size());
    if (llama_decode(handle->ctx, batch) != 0) {
        LOGE("prompt decode failed");
        return env->NewStringUTF("");
    }

    std::string output;
    const int limit = max_tokens > 0 ? max_tokens : 256;
    for (int i = 0; i < limit; ++i) {
        llama_token token = llama_sampler_sample(handle->sampler, handle->ctx, -1);
        llama_sampler_accept(handle->sampler, token);
        if (llama_vocab_is_eog(vocab, token)) {
            break;
        }
        char buf[256];
        int n = llama_token_to_piece(vocab, token, buf, sizeof(buf), 0, true);
        if (n > 0) {
            output.append(buf, n);
        }
        llama_batch next = llama_batch_get_one(&token, 1);
        if (llama_decode(handle->ctx, next) != 0) {
            LOGE("token decode failed");
            break;
        }
        if (!output.empty() && output.front() == '[' && output.find(']') != std::string::npos) {
            // Keep generating until grammar/EOG; JSON arrays can contain nested content.
        }
    }
    return env->NewStringUTF(output.c_str());
#else
    (void) handle_ptr;
    (void) prompt;
    (void) grammar;
    (void) max_tokens;
    return env->NewStringUTF("");
#endif
}

extern "C" JNIEXPORT void JNICALL
Java_com_yimi_ledger_llama_LlamaBridge_nativeRelease(JNIEnv *, jobject, jlong handle_ptr) {
#if YIMI_USE_LLAMA_CPP
    std::lock_guard<std::mutex> lock(g_mutex);
    auto * handle = reinterpret_cast<LlamaHandle *>(handle_ptr);
    free_handle(handle);
#else
    (void) handle_ptr;
#endif
}
