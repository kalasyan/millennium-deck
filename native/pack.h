// One start interface for every port of the pack. A game module implements pack_game_main(); the host (gfx.cpp,
// host.cpp) gives it a picture, sound, keys and settings, on Android and on the Linux test bench alike.
#pragma once
#include <stdint.h>
#include <string>

struct PackStart {
    std::string rom;      // the player's own file, already checked by the launcher
    std::string app_dir;  // the module's read-only files (patches, tables)
    std::string data_dir; // saves and caches of this game
    std::string language; // "en", "es"
    std::string args;     // extra options of the module, one a line (key=value)
    std::string arg(const std::string &key, const std::string &def = "") const;
};

// Implemented by the module: runs the game until it ends or pack::input() says quit.
int pack_game_main(const PackStart &start);

namespace pack {
struct Vertex { float x, y; uint8_t r, g, b, a; float u, v; };
struct Rect { float x, y, w, h; };
enum Blend { BLEND_NONE, BLEND_ALPHA, BLEND_ADD, BLEND_MOD = 4 };

// ---- picture (game thread)
int tex_create(int w, int h);
void tex_update(int id, int x, int y, int w, int h, const void *px, int pitch, bool abgr);
void tex_free(int id);
void draw(int tex, int blend, bool linear, const Vertex *v, int n, const int *clip); // clip: x y w h or null
Rect frame(int w, int h, int *out_w, int *out_h); // starts a frame; where a w x h picture goes
void picture(const uint32_t *argb, int pitch, int w, int h, const Rect &r);
void present();
bool screenshot(const char *path); // the frame as drawn, 32-bit BMP

// ---- keys: KEYINPUT order (A B SELECT START RIGHT LEFT UP DOWN R L), 1 = held; -1 quit
int input(int *speed);
int icons();

// ---- sound: stereo frames at rate Hz
void audio(const int16_t *stereo, int frames, int rate);
int audio_queued(); // frames (48 kHz) waiting, -1 without sound
double now();
void sleep_ms(int ms);
void log(const char *fmt, ...) __attribute__((format(printf, 1, 2)));

// ---- set by the launcher, any thread
struct Settings {
    volatile int scale = 0;      // 0 fit, 1 whole pixels, 2 fill the screen (stretched)
    volatile int filter = 0;     // 0 sharp, 1 smooth, 2 LCD grid, 3 scanlines, 4 rounded edges
    volatile int volume = 100;
    volatile int align = 0;      // 0 centre, 1 top (touch buttons below, portrait)
    volatile int keys = 0, speed = 1, icons = 1, quit = 0, paused = 0;
    // asked for by the pause menu, for modules with save states ("states" in pack.json), which set them back to 0:
    volatile int save_state = 0, load_state = 0, reset = 0; // a slot (1...), a slot, start again
};
extern Settings settings;
void request_shot(const char *path); // the next frame as a BMP

// platform (android.cpp / linux.cpp)
bool gl_acquire(int *w, int *h); // the GL context current on a live surface; false: quitting
void gl_swap();
void gl_reset_state();
}
