#include <jni.h>
#include <android/asset_manager.h>
#include <android/asset_manager_jni.h>
#include <vector>
#include <string>
#include "cactus.h"

static std::vector<unsigned char> g_modelo;

extern "C" JNIEXPORT jstring JNICALL
Java_com_ricardorio_juno_MainActivity_nativeInit(JNIEnv* env, jobject, jobject assetMgr, jstring sysP, jstring toolsJ) {
    AAssetManager* mgr = AAssetManager_fromJava(env, assetMgr);
    AAsset* asset = AAssetManager_open(mgr, "needle3.cact", AASSET_MODE_BUFFER);
    if (!asset) return env->NewStringUTF("Error: falta needle3.cact");
    off64_t len = AAsset_getLength64(asset);
    g_modelo.resize((size_t)len);
    AAsset_read(asset, g_modelo.data(), (size_t)len);
    AAsset_close(asset);
    cactus_set_threads(4);
    if (cactus_load(g_modelo.data(), (unsigned long long)g_modelo.size()) < 0)
        return env->NewStringUTF(cactus_last_error());
    const char* s = env->GetStringUTFChars(sysP, nullptr);
    const char* t = env->GetStringUTFChars(toolsJ, nullptr);
    int rc = cactus_init(s, t, nullptr);
    env->ReleaseStringUTFChars(sysP, s);
    env->ReleaseStringUTFChars(toolsJ, t);
    return env->NewStringUTF(rc < 0 ? cactus_last_error() : "OK");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_ricardorio_juno_MainActivity_nativeComplete(JNIEnv* env, jobject, jstring prompt) {
    const char* p = env->GetStringUTFChars(prompt, nullptr);
    std::vector<char> out(16384, 0);
    int rc = cactus_complete(p, nullptr, 0, 256, out.data(), (int)out.size());
    env->ReleaseStringUTFChars(prompt, p);
    if (rc < 0) return env->NewStringUTF((std::string("{\"error\":\"") + cactus_last_error() + "\"}").c_str());
    return env->NewStringUTF(out.data());
}
