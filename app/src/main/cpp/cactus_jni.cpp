#include <jni.h>
#include <dlfcn.h>
#include <android/asset_manager.h>
#include <android/asset_manager_jni.h>
#include <vector>
#include <string>

static std::vector<unsigned char> g_modelo;
static void (*fn_set_threads)(int) = nullptr;
static int (*fn_load)(const unsigned char*, unsigned long long) = nullptr;
static const char* (*fn_last_error)() = nullptr;
static int (*fn_init)(const char*, const char*, const char*) = nullptr;
static int (*fn_complete)(const char*, const char*, int, int, char*, int) = nullptr;

extern "C" JNIEXPORT jstring JNICALL
Java_com_ricardorio_juno_MainActivity_nativeInit(JNIEnv* env, jobject, jobject assetMgr, jstring sysP, jstring toolsJ) {
    void* h = dlopen("libcactus.so", RTLD_NOW | RTLD_GLOBAL);
    if (!h) return env->NewStringUTF(dlerror());
    fn_set_threads = (void(*)(int))dlsym(h, "cactus_set_threads");
    fn_load = (int(*)(const unsigned char*, unsigned long long))dlsym(h, "cactus_load");
    fn_last_error = (const char*(*)())dlsym(h, "cactus_last_error");
    fn_init = (int(*)(const char*, const char*, const char*))dlsym(h, "cactus_init");
    fn_complete = (int(*)(const char*, const char*, int, int, char*, int))dlsym(h, "cactus_complete");
    if (!fn_load || !fn_init || !fn_complete) return env->NewStringUTF("Error: simbolos faltantes en libcactus.so");
    AAssetManager* mgr = AAssetManager_fromJava(env, assetMgr);
    AAsset* asset = AAssetManager_open(mgr, "needle3.cact", AASSET_MODE_BUFFER);
    if (!asset) return env->NewStringUTF("Error: falta needle3.cact");
    off64_t len = AAsset_getLength64(asset);
    g_modelo.resize((size_t)len);
    AAsset_read(asset, g_modelo.data(), (size_t)len);
    AAsset_close(asset);

    if (fn_set_threads) fn_set_threads(4);
    if (fn_load(g_modelo.data(), (unsigned long long)g_modelo.size()) < 0)
        return env->NewStringUTF(fn_last_error ? fn_last_error() : "Error en cactus_load");
    const char* s = env->GetStringUTFChars(sysP, nullptr);
    const char* t = env->GetStringUTFChars(toolsJ, nullptr);
    int rc = fn_init(s, t, nullptr);
    env->ReleaseStringUTFChars(sysP, s);
    env->ReleaseStringUTFChars(toolsJ, t);
    return env->NewStringUTF(rc < 0 ? (fn_last_error ? fn_last_error() : "Error en cactus_init") : "OK");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_ricardorio_juno_MainActivity_nativeComplete(JNIEnv* env, jobject, jstring prompt) {
    if (!fn_complete) return env->NewStringUTF("{\"error\":\"Motor no inicializado\"}");
    const char* p = env->GetStringUTFChars(prompt, nullptr);
    std::vector<char> out(16384, 0);
    int rc = fn_complete(p, nullptr, 0, 256, out.data(), (int)out.size());
    env->ReleaseStringUTFChars(prompt, p);
    if (rc < 0) return env->NewStringUTF(("{\"error\":\"" + std::string(fn_last_error ? fn_last_error() : "Error") + "\"}").c_str());
    return env->NewStringUTF(out.data());
}
