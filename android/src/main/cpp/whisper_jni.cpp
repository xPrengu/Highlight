#include <jni.h>
#include <android/log.h>
#include <algorithm>
#include <cstdint>
#include <sstream>
#include <string>
#include <vector>
#include "whisper.h"

namespace {
constexpr const char *TAG = "HighlightWhisper";
struct HighlightContext {
    whisper_context *whisper;
    int thread_count;
};

void throw_state(JNIEnv *env, const std::string &message) {
    jclass type = env->FindClass("java/lang/IllegalStateException");
    if (type != nullptr) env->ThrowNew(type, message.c_str());
}

std::string escape_json(const char *text) {
    std::ostringstream out;
    for (const unsigned char *cursor = reinterpret_cast<const unsigned char *>(text); *cursor; ++cursor) {
        switch (*cursor) {
            case '"': out << "\\\""; break;
            case '\\': out << "\\\\"; break;
            case '\n': out << "\\n"; break;
            case '\r': out << "\\r"; break;
            case '\t': out << "\\t"; break;
            default:
                if (*cursor < 0x20) {
                    const char hex[] = "0123456789abcdef";
                    out << "\\u00" << hex[(*cursor >> 4) & 0xf] << hex[*cursor & 0xf];
                } else {
                    out << static_cast<char>(*cursor);
                }
        }
    }
    return out.str();
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_highlight_app_processing_WhisperNative_nativeCreate(JNIEnv *env, jobject, jstring model_path, jint thread_count) {
    const char *path = env->GetStringUTFChars(model_path, nullptr);
    if (path == nullptr) return 0;
    auto params = whisper_context_default_params();
    params.use_gpu = false;
    whisper_context *context = whisper_init_from_file_with_params(path, params);
    env->ReleaseStringUTFChars(model_path, path);
    if (context == nullptr) {
        throw_state(env, "Whisper could not load the downloaded model.");
        return 0;
    }
    auto *wrapper = new HighlightContext{context, std::clamp(static_cast<int>(thread_count), 1, 4)};
    __android_log_print(ANDROID_LOG_INFO, TAG, "Whisper context ready; threads=%d", wrapper->thread_count);
    return reinterpret_cast<jlong>(wrapper);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_highlight_app_processing_WhisperNative_nativeTranscribe(JNIEnv *env, jobject, jlong handle, jfloatArray input, jstring language) {
    auto *wrapper = reinterpret_cast<HighlightContext *>(handle);
    if (wrapper == nullptr || wrapper->whisper == nullptr || input == nullptr) {
        throw_state(env, "Whisper is not ready.");
        return nullptr;
    }
    auto *context = wrapper->whisper;
    const jsize count = env->GetArrayLength(input);
    if (count <= 0) return env->NewStringUTF("[]");
    std::vector<float> samples(static_cast<size_t>(count));
    env->GetFloatArrayRegion(input, 0, count, samples.data());
    if (env->ExceptionCheck()) return nullptr;
    const char *language_text = language == nullptr ? nullptr : env->GetStringUTFChars(language, nullptr);

    auto params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.n_threads = wrapper->thread_count;
    params.language = language_text == nullptr ? "auto" : language_text;
    params.no_context = true;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.single_segment = false;
    const int result = whisper_full(context, params, samples.data(), static_cast<int>(samples.size()));
    if (language_text != nullptr) env->ReleaseStringUTFChars(language, language_text);
    if (result != 0) {
        throw_state(env, "Whisper could not transcribe this audio segment.");
        return nullptr;
    }

    std::ostringstream json;
    json << '[';
    const int segment_count = whisper_full_n_segments(context);
    for (int index = 0; index < segment_count; ++index) {
        if (index > 0) json << ',';
        const int64_t start_ms = whisper_full_get_segment_t0(context, index) * 10;
        const int64_t end_ms = std::max(start_ms + 1, whisper_full_get_segment_t1(context, index) * 10);
        json << "{\"startMs\":" << start_ms << ",\"endMs\":" << end_ms
             << ",\"text\":\"" << escape_json(whisper_full_get_segment_text(context, index)) << "\"}";
    }
    json << ']';
    return env->NewStringUTF(json.str().c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_highlight_app_processing_WhisperNative_nativeRelease(JNIEnv *, jobject, jlong handle) {
    auto *wrapper = reinterpret_cast<HighlightContext *>(handle);
    if (wrapper != nullptr) {
        if (wrapper->whisper != nullptr) whisper_free(wrapper->whisper);
        delete wrapper;
    }
}

