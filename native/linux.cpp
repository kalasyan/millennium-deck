// Test bench: runs a game module on Linux without a window (EGL pbuffer), keys from a script, BMP pictures.
// usage: bench ROM APP_DIR DATA_DIR LANG FRAMES [--size WxH] [--keys FILE] [--shots N PREFIX] [--speed N] [--at FRAME save=1|load=1|reset=1|speed=3]... [--set key=value]...
#include "pack.h"
#include <EGL/egl.h>
#include <execinfo.h>
#include <signal.h>
#include <unistd.h>
#include <EGL/eglext.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <vector>

static int sW = 1440, sH = 960, sFrames, sFrame, sEvery;
static std::string sPrefix;
static std::vector<std::pair<int, int>> sKeys;
static std::vector<std::pair<int, std::string>> sDo;
static EGLDisplay sDpy;
static EGLSurface sSurf;
static FILE *sPcm;
static long sLoud, sSamples;

namespace pack {
void log(const char *fmt, ...) {
    va_list a;
    va_start(a, fmt);
    vfprintf(stderr, fmt, a);
    va_end(a);
    fputc('\n', stderr);
}
double now() {
    timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec + t.tv_nsec / 1e9;
}
void sleep_ms(int) {}
bool gl_acquire(int *w, int *h) {
    static bool made;
    if (!made) {
        made = true;
        auto get = (PFNEGLGETPLATFORMDISPLAYEXTPROC)eglGetProcAddress("eglGetPlatformDisplayEXT");
        sDpy = get(EGL_PLATFORM_SURFACELESS_MESA, EGL_DEFAULT_DISPLAY, nullptr);
        eglInitialize(sDpy, nullptr, nullptr);
        eglBindAPI(EGL_OPENGL_ES_API);
        EGLint ca[] = {EGL_SURFACE_TYPE, EGL_PBUFFER_BIT, EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT, EGL_RED_SIZE, 8,
                       EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8, EGL_NONE}, n = 0;
        EGLConfig cfg;
        eglChooseConfig(sDpy, ca, &cfg, 1, &n);
        EGLint sa[] = {EGL_WIDTH, sW, EGL_HEIGHT, sH, EGL_NONE}, xa[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
        sSurf = eglCreatePbufferSurface(sDpy, cfg, sa);
        EGLContext cx = eglCreateContext(sDpy, cfg, EGL_NO_CONTEXT, xa);
        if (!n || !eglMakeCurrent(sDpy, sSurf, sSurf, cx)) {
            log("no EGL: %x", eglGetError());
            exit(2);
        }
    }
    *w = sW, *h = sH;
    return true;
}
void gl_swap() {}
int input(int *speed) {
    int k = 0;
    *speed = settings.speed;
    for (auto &p : sKeys)
        if (p.first <= sFrame)
            k = p.second;
    sFrame++;
    for (auto &d : sDo)
        if (d.first == sFrame) {
            char k[16];
            int v;
            if (sscanf(d.second.c_str(), "%15[a-z]=%d", k, &v) == 2) {
                std::string n = k;
                (n == "save" ? settings.save_state : n == "load" ? settings.load_state : n == "reset" ? settings.reset : settings.speed) = v;
            }
        }
    if (sEvery && sFrame % sEvery == 0) {
        char path[512];
        snprintf(path, sizeof path, "%s_%06d.bmp", sPrefix.c_str(), sFrame);
        request_shot(path);
    }
    return sFrame >= sFrames ? -1 : k;
}
int icons() { return settings.icons; }
void audio(const int16_t *s, int frames, int) {
    if (sPcm)
        fwrite(s, 4, frames, sPcm);
    for (int i = 0; i < frames * 2; i++)
        sLoud += s[i] > 200 || s[i] < -200;
    sSamples += frames * 2;
}
int audio_queued() { return -1; } // no device: the module must not steer by it
}

static void crashed(int sig, siginfo_t *i, void *) {
    void *b[40];
    fprintf(stderr, "signal %d at %p, frame %d\n", sig, i->si_addr, sFrame);
    backtrace_symbols_fd(b, backtrace(b, 40), 2);
    _exit(128 + sig);
}

int main(int argc, char **argv) {
    static char stack[65536];
    stack_t ss = {stack, 0, sizeof stack};
    struct sigaction sa = {};
    sa.sa_sigaction = crashed, sa.sa_flags = SA_SIGINFO | SA_ONSTACK;
    sigaltstack(&ss, nullptr);
    for (int s : {SIGSEGV, SIGBUS, SIGABRT, SIGFPE, SIGILL})
        sigaction(s, &sa, nullptr);
    PackStart st;
    if (argc < 6)
        return fprintf(stderr, "usage: see linux.cpp\n"), 1;
    st.rom = argv[1], st.app_dir = argv[2], st.data_dir = argv[3], st.language = argv[4];
    sFrames = atoi(argv[5]);
    for (int i = 6; i < argc; i++) {
        std::string a = argv[i];
        if (a == "--size")
            sscanf(argv[++i], "%dx%d", &sW, &sH);
        else if (a == "--shots")
            sEvery = atoi(argv[++i]), sPrefix = argv[++i];
        else if (a == "--pcm")
            sPcm = fopen(argv[++i], "wb");
        else if (a == "--filter")
            pack::settings.filter = atoi(argv[++i]);
        else if (a == "--speed")
            pack::settings.speed = atoi(argv[++i]);
        else if (a == "--set")
            st.args += std::string(argv[++i]) + "\n";
        else if (a == "--at") {
            int f = atoi(argv[++i]);
            sDo.push_back({f, argv[++i]});
        } else if (a == "--keys") {
            FILE *f = fopen(argv[++i], "r");
            char line[128];
            int fr, k;
            while (f && fgets(line, sizeof line, f))
                if (sscanf(line, "%d %x", &fr, &k) == 2)
                    sKeys.push_back({fr, k});
            if (f)
                fclose(f);
        }
    }
    double t = pack::now();
    int rc = pack_game_main(st);
    t = pack::now() - t;
    printf("exit %d, %d frames in %.2f s (%.0f fps), sound: %ld of %ld samples loud\n", rc, sFrame, t, sFrame / t, sLoud, sSamples);
    return rc;
}
