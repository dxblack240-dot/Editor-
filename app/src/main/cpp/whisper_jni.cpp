#include <jni.h>
#include <string>
#include <vector>
#include <algorithm>
#include <thread>
#include <android/log.h>
#include "whisper.h"

#define LOG_TAG "WhisperJNI"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_contoh_editor_media_WhisperNative_transcribeChunk(
        JNIEnv *env,
        jobject /* thiz */,
        jstring model_path_j,
        jfloatArray samples_j,
        jstring language_j) {

    jclass segClass = env->FindClass("com/contoh/editor/media/WhisperSegment");
    if (!segClass) {
        LOGE("WhisperSegment class not found");
        return nullptr;
    }
    jmethodID segCtor = env->GetMethodID(segClass, "<init>", "(JJLjava/lang/String;)V");
    if (!segCtor) {
        LOGE("WhisperSegment constructor not found");
        return nullptr;
    }

    const char *model_path = env->GetStringUTFChars(model_path_j, nullptr);
    const char *language = env->GetStringUTFChars(language_j, nullptr);
    jsize n_samples = env->GetArrayLength(samples_j);

    std::vector<float> pcm(n_samples);
    if (n_samples > 0) {
        env->GetFloatArrayRegion(samples_j, 0, n_samples, pcm.data());
    }

    struct whisper_context_params cparams = whisper_context_default_params();
    cparams.use_gpu = false;

    struct whisper_context *ctx = whisper_init_from_file_with_params(model_path, cparams);
    env->ReleaseStringUTFChars(model_path_j, model_path);

    if (!ctx) {
        env->ReleaseStringUTFChars(language_j, language);
        LOGE("Failed to initialize whisper context");
        return env->NewObjectArray(0, segClass, nullptr);
    }

    struct whisper_full_params wparams = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    wparams.print_progress = false;
    wparams.print_special = false;
    wparams.print_realtime = false;
    wparams.print_timestamps = false;
    wparams.translate = false;
    wparams.single_segment = false;
    wparams.n_threads = std::max(1, std::min(4, (int)std::thread::hardware_concurrency()));

    std::string langStr(language ? language : "id");
    env->ReleaseStringUTFChars(language_j, language);
    if (langStr == "auto") {
        wparams.language = "auto";
    } else {
        wparams.language = langStr.c_str();
    }

    int rc = whisper_full(ctx, wparams, pcm.data(), (int)pcm.size());
    if (rc != 0) {
        LOGE("whisper_full failed with code %d", rc);
        whisper_free(ctx);
        return env->NewObjectArray(0, segClass, nullptr);
    }

    int n_segments = whisper_full_n_segments(ctx);
    jobjectArray result = env->NewObjectArray(n_segments, segClass, nullptr);

    for (int i = 0; i < n_segments; ++i) {
        int64_t t0_ms = whisper_full_get_segment_t0(ctx, i) * 10;
        int64_t t1_ms = whisper_full_get_segment_t1(ctx, i) * 10;
        const char *text = whisper_full_get_segment_text(ctx, i);
        jstring jtext = env->NewStringUTF(text ? text : "");
        jobject segObj = env->NewObject(segClass, segCtor, (jlong)t0_ms, (jlong)t1_ms, jtext);
        env->SetObjectArrayElement(result, i, segObj);
        env->DeleteLocalRef(jtext);
        env->DeleteLocalRef(segObj);
    }

    whisper_free(ctx);
    return result;
}
