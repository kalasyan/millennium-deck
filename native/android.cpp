// The host on Android: the game runs on its own thread over a Surface that may come and go; keys, settings and the
// sound's queue are shared with the activity (GameActivity.java).
#include "pack.h"
#include <EGL/egl.h>
#include <aaudio/AAudio.h>
#include <android/log.h>
#include <android/native_window_jni.h>
#include <atomic>
#include <condition_variable>
#include <jni.h>
#include <mutex>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

static std::mutex sLock;
static std::condition_variable sWake;
static ANativeWindow *sWindow;     // the activity's surface, or null
static bool sChanged;              // it is another one than the game thread's
static EGLDisplay sDpy = EGL_NO_DISPLAY;
static EGLContext sCtx = EGL_NO_CONTEXT;
static EGLSurface sSurf = EGL_NO_SURFACE;
static EGLConfig sCfg;
static int sW, sH;
static std::atomic<int> sRedraw; // paused, but a new surface or another look asks for so many pictures
static std::atomic<int> sFrames; // shown so far (the on-screen counter)

namespace pack {
void log(const char *fmt, ...) {
    va_list a;
    va_start(a, fmt);
    __android_log_vprint(ANDROID_LOG_INFO, "pack", fmt, a);
    va_end(a);
}
double now() {
    timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec + t.tv_nsec / 1e9;
}
void sleep_ms(int ms) {
    if (ms > 0) {
        timespec t = {ms / 1000, ms % 1000 * 1000000L};
        nanosleep(&t, nullptr);
    }
}

static void drop_surface() { // sLock held
    if (sSurf != EGL_NO_SURFACE) {
        eglMakeCurrent(sDpy, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        eglDestroySurface(sDpy, sSurf);
        sSurf = EGL_NO_SURFACE;
    }
    sChanged = false;
    sWake.notify_all();
}

bool gl_acquire(int *w, int *h) {
    std::unique_lock<std::mutex> l(sLock);
    while (sSurf == EGL_NO_SURFACE || sChanged) {
        if (sChanged)
            drop_surface();
        if (settings.quit)
            return false;
        if (!sWindow) {
            sWake.wait(l);
            continue;
        }
        if (sDpy == EGL_NO_DISPLAY) {
            const EGLint ca[] = {EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL_SURFACE_TYPE, EGL_WINDOW_BIT, EGL_RED_SIZE, 8,
                                 EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_NONE};
            const EGLint xa[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
            EGLint n = 0;
            sDpy = eglGetDisplay(EGL_DEFAULT_DISPLAY);
            eglInitialize(sDpy, nullptr, nullptr);
            eglChooseConfig(sDpy, ca, &sCfg, 1, &n);
            sCtx = eglCreateContext(sDpy, sCfg, EGL_NO_CONTEXT, xa);
        }
        sSurf = eglCreateWindowSurface(sDpy, sCfg, sWindow, nullptr);
        if (sSurf == EGL_NO_SURFACE || !eglMakeCurrent(sDpy, sSurf, sSurf, sCtx)) {
            log("no surface: %x", eglGetError());
            drop_surface();
            sWake.wait_for(l, std::chrono::milliseconds(100));
            continue;
        }
        eglSwapInterval(sDpy, 0); // the game keeps its own pace
        eglQuerySurface(sDpy, sSurf, EGL_WIDTH, &sW);
        eglQuerySurface(sDpy, sSurf, EGL_HEIGHT, &sH);
    }
    *w = sW, *h = sH;
    return true;
}

void gl_swap() {
    eglSwapBuffers(sDpy, sSurf);
    EGLint w = sW, h = sH; // a resized view keeps its surface
    eglQuerySurface(sDpy, sSurf, EGL_WIDTH, &w);
    eglQuerySurface(sDpy, sSurf, EGL_HEIGHT, &h);
    sW = w, sH = h;
    sFrames++;
    if (sRedraw > 0)
        sRedraw--;
}

int input(int *speed) {
    if (settings.paused && !settings.quit) {
        std::unique_lock<std::mutex> l(sLock);
        while (settings.paused && !settings.quit) {
            if (sChanged)
                drop_surface(); // the surface goes away while the game waits
            if (sRedraw && sWindow) { // a few frames more, without keys or sound: the picture is where it should be at once
                *speed = 1;
                return 0;
            }
            sWake.wait(l);
        }
    }
    *speed = settings.speed;
    return settings.quit ? -1 : settings.keys;
}
int icons() { return settings.icons; }

// ---- sound: a ring of 48 kHz stereo frames, the device pulls
static const int kRing = 1 << 14;
static int16_t sRing[kRing * 2];
static std::atomic<uint32_t> sPut, sGot;
static AAudioStream *sStream;
static std::atomic<bool> sLost;

static FILE *sTap; // tests: what the device got, in a file (PACK_TAP)

static aaudio_data_callback_result_t pull(AAudioStream *, void *, void *out, int32_t n) {
    int16_t *o = (int16_t *)out;
    uint32_t got = sGot, have = sPut - got;
    int vol = settings.paused ? 0 : settings.volume;
    static int16_t last[2];
    for (int i = 0; i < n; i++) {
        if (have && !settings.paused) {
            const int16_t *s = &sRing[(got++ & (kRing - 1)) * 2];
            have--;
            last[0] = (int16_t)(s[0] * vol / 100), last[1] = (int16_t)(s[1] * vol / 100);
        } else // nothing left: fade, no click
            last[0] = (int16_t)(last[0] * 63 / 64), last[1] = (int16_t)(last[1] * 63 / 64);
        o[i * 2] = last[0], o[i * 2 + 1] = last[1];
    }
    sGot = got;
    if (sTap)
        fwrite(out, 4, n, sTap);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}
static void broke(AAudioStream *, void *, aaudio_result_t) { sLost = true; } // e.g. headphones in or out

static void open_sound() {
    AAudioStreamBuilder *b;
    sLost = false;
    if (const char *tap = getenv("PACK_TAP"))
        if (!sTap)
            sTap = fopen(tap, "wb");
    if (AAudio_createStreamBuilder(&b) != AAUDIO_OK)
        return;
    AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(b, 2);
    AAudioStreamBuilder_setSampleRate(b, 48000);
    AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(b, pull, nullptr);
    AAudioStreamBuilder_setErrorCallback(b, broke, nullptr);
    if (AAudioStreamBuilder_openStream(b, &sStream) == AAUDIO_OK) {
        AAudioStream_setBufferSizeInFrames(sStream, AAudioStream_getFramesPerBurst(sStream) * 3);
        AAudioStream_requestStart(sStream);
    } else
        sStream = nullptr;
    AAudioStreamBuilder_delete(b);
}
static void close_sound() {
    if (sStream)
        AAudioStream_requestStop(sStream), AAudioStream_close(sStream);
    sStream = nullptr;
}

void audio(const int16_t *s, int frames, int rate) {
    static double pos;            // resampling: a position between the last frame and this block's
    static int16_t prev[2];
    static bool opened;
    if (!opened || sLost)
        close_sound(), open_sound(), opened = true;
    double step = rate / 48000.0;
    uint32_t put = sPut, room = kRing - (put - sGot);
    if (rate == 48000) {
        for (int i = 0; i < frames && room; i++, room--, put++)
            memcpy(&sRing[(put & (kRing - 1)) * 2], s + i * 2, 4);
    } else
        for (; pos < frames; pos += step) {
            int i = (int)pos;
            double f = pos - i;
            const int16_t *a = i ? s + (i - 1) * 2 : prev, *b = s + i * 2;
            if (!room)
                continue;
            sRing[(put & (kRing - 1)) * 2] = (int16_t)(a[0] + (b[0] - a[0]) * f);
            sRing[(put & (kRing - 1)) * 2 + 1] = (int16_t)(a[1] + (b[1] - a[1]) * f);
            put++, room--;
        }
    if (rate != 48000 && frames)
        pos -= frames, memcpy(prev, s + (frames - 1) * 2, 4);
    sPut = put;
}
int audio_queued() { return sStream && !sLost ? (int)(sPut - sGot) : -1; }
}

using pack::settings;
static std::string str(JNIEnv *e, jstring s) {
    const char *c = e->GetStringUTFChars(s, nullptr);
    std::string r = c;
    e->ReleaseStringUTFChars(s, c);
    return r;
}
#define J(name) Java_com_kalasyan_portpack_Native_##name
extern "C" {
JNIEXPORT jint JNICALL J(run)(JNIEnv *e, jclass, jstring rom, jstring app, jstring data, jstring lang, jstring args) {
    static PackStart st;
    st.rom = str(e, rom), st.app_dir = str(e, app), st.data_dir = str(e, data), st.language = str(e, lang), st.args = str(e, args);
    int rc = pack_game_main(st);
    std::lock_guard<std::mutex> l(sLock);
    pack::close_sound();
    pack::drop_surface();
    settings.quit = 1;
    return rc;
}
JNIEXPORT void JNICALL J(surface0)(JNIEnv *e, jclass, jobject s) {
    std::unique_lock<std::mutex> l(sLock);
    ANativeWindow *old = sWindow;
    sWindow = s ? ANativeWindow_fromSurface(e, s) : nullptr;
    if (old) { // the caller may free the old one as soon as this returns: the game thread lets go of it first
        sChanged = sSurf != EGL_NO_SURFACE;
        sWake.notify_all();
        sWake.wait_for(l, std::chrono::seconds(1), [] { return !sChanged; });
        ANativeWindow_release(old);
    }
    sRedraw = sWindow ? 3 : 0; // the first one alone may come before the window is shown
    sWake.notify_all();
}
JNIEXPORT void JNICALL J(keys0)(JNIEnv *, jclass, jint k) { settings.keys = k; }
JNIEXPORT void JNICALL J(set0)(JNIEnv *e, jclass, jstring key, jint v) {
    std::string k = str(e, key);
    std::lock_guard<std::mutex> l(sLock);
    if (k == "scale") settings.scale = v;
    else if (k == "filter") settings.filter = v;
    else if (k == "volume") settings.volume = v;
    else if (k == "align") settings.align = v;
    else if (k == "speed") settings.speed = v;
    else if (k == "icons") settings.icons = v;
    else if (k == "paused") settings.paused = v;
    else if (k == "quit") settings.quit = v;
    else if (k == "save_state") settings.save_state = v;
    else if (k == "load_state") settings.load_state = v;
    else if (k == "reset") settings.reset = v;
    if (k == "scale" || k == "filter" || k == "align") sRedraw = 1;
    sWake.notify_all();
}
JNIEXPORT void JNICALL J(shot)(JNIEnv *e, jclass, jstring path) { pack::request_shot(str(e, path).c_str()); }
JNIEXPORT jint JNICALL J(frames)(JNIEnv *, jclass) { return sFrames; }
}
