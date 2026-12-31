// gbarecomp's window (host_window.h) over the pack's host (native/pack.h): picture, keys, sound, pause and speed.
// It replaces the engine's host_window.cpp; what the launcher does itself (menus, touch, filters) is absent here.
#include "color_lut.h"
#include "gba_ppu.h"
#include "host_overlay.h"
#include "host_window.h"
#include "pack.h"
#include <algorithm>
#include <cstdlib>
#include <cstring>
#include <memory>
#include <vector>

namespace gbarecomp {
namespace {
struct Host {
    int w = 240, h = 160, speed = 2;
    bool sound = true, away = false;
    std::unique_ptr<runtime::ColorLut> lut;
    std::vector<uint32_t> px;
};
Host *host(void *p) { return (Host *)p; }
bool fits(int w, int h) { return w > 0 && h > 0 && w <= (int)gba::GbaPpu::kMaxRenderWidth && h <= (int)gba::GbaPpu::kMaxRenderHeight; }
}

// The game's pace. The engine's own (off: --uncapped) never makes up for a late frame, and each one leaves the sound
// short; here the next ones catch up, unless it is a real stop.
static void pace() {
    static double next;
    double t = pack::now();
    next += 280896 / 16777216.;
    if (t > next + .07 || t < next - .07)
        next = t;
    else
        pack::sleep_ms((int)((next - t) * 1000));
}

HostWindow::HostWindow() = default;
HostWindow::~HostWindow() { close(); }
bool HostWindow::is_available() { return true; }
void HostWindow::report_graphics_error(const char *reason) { pack::log("picture: %s", reason); }

bool HostWindow::open(int, int w, int h, const char *, const char *screen, bool, bool, bool, bool, int) {
    close();
    if (!fits(w, h))
        return false;
    auto b = std::make_unique<Host>();
    b->w = w, b->h = h;
    runtime::ColorSettings color;
    if (const char *e = std::getenv("GBARECOMP_SCREEN"))
        screen = e;
    if (screen)
        runtime::screen_kind_from_name(screen, color.screen);
    b->lut = std::make_unique<runtime::ColorLut>(color, runtime::UploadPixelOrder::Argb8888);
    impl_ = b.release();
    return open_ = true;
}
void HostWindow::close() {
    delete host(impl_);
    impl_ = nullptr, open_ = false;
}
bool HostWindow::set_surface_size(int w, int h) {
    if (!impl_ || !fits(w, h))
        return false;
    host(impl_)->w = w, host(impl_)->h = h;
    return true;
}
bool HostWindow::drawable_size(int *w, int *h) const { // a multiple of the picture: the launcher does the fitting
    if (!impl_)
        return false;
    *w = host(impl_)->w * 4, *h = host(impl_)->h * 4;
    return true;
}

void HostWindow::present(const uint8_t *rgb) {
    if (impl_)
        present(rgb, host(impl_)->w, host(impl_)->h);
}
void HostWindow::present(const uint8_t *rgb, unsigned w, unsigned h) {
    if (!impl_ || !rgb)
        return;
    pace();
    Host &b = *host(impl_);
    static const int every = std::max(1, std::atoi(std::getenv("PACK_SHOW") ? std::getenv("PACK_SHOW") : "1"));
    static unsigned count;
    if (count++ % every) // tests: an emulator without a GPU shows too slowly to hear the sound
        return;
    b.px.resize((size_t)w * h);
    b.lut->map_packed8888(rgb, b.px.data(), (int)w, (int)h, false);
    int ow, oh;
    pack::Rect r = pack::frame(b.w, b.h, &ow, &oh);
    pack::picture(b.px.data(), (int)w * 4, (int)w, (int)h, r);
    double t = pack::now();
    pack::present();
    static const bool measure = std::getenv("PACK_MEASURE");
    static double since = t, shown;
    static int frames;
    shown += pack::now() - t;
    if (measure && (frames += every) >= 300) {
        pack::log("%.1f fps, %.1f ms a frame showing it, sound queue %d", 300 / (t - since), shown / 300 * every * 1000, pack::audio_queued());
        since = t, shown = 0, frames = 0;
    }
}
bool HostWindow::hd_jobs_available() { return false; }
bool HostWindow::present_hd(const gba::GbaHighResolutionFrame::DrawFrame &) { return false; }
bool HostWindow::readback_hd(std::vector<uint8_t> &, unsigned &, unsigned &) { return false; }

// ---- keys, speed and life
HostWindow::Events HostWindow::pump() {
    Events e;
    if (!impl_)
        return e;
    Host &b = *host(impl_);
    if (pack::settings.paused && !pack::settings.quit && !b.away) { // the menu, or the app goes to the background:
        b.away = true;                                             // saves reach the disk before anything else
        e.enter_background = true;
        return e;
    }
    b.away = false;
    int speed = 1, k = pack::input(&speed);
    if (k < 0 || pack::settings.reset)
        e.quit = true;
    else
        e.keyinput = (uint16_t)(~k & 0x3FF);
    e.save_slot = pack::settings.save_state, e.load_slot = pack::settings.load_state;
    pack::settings.save_state = pack::settings.load_state = 0;
    if (speed > 1)
        e.fast_forward = true, b.speed = speed;
    return e;
}
bool HostWindow::wait_for_foreground() {
    int speed, k = pack::input(&speed); // returns when the pause ends
    if (impl_)
        host(impl_)->away = false;
    return k >= 0; // false: left from the pause menu, the next start goes on from there
}
int HostWindow::fast_forward_multiplier() const { return impl_ ? host(impl_)->speed : 2; }
bool HostWindow::assist_tools_enabled() const { return true; }
void HostWindow::service_events() {}

// ---- sound. The game's clock and the device's differ a little: the rate given to pack::audio follows its queue
void HostWindow::push_audio_stereo_block(const int16_t *s, std::size_t n, uint32_t rate) {
    if (!impl_ || !host(impl_)->sound || !n || !rate)
        return;
    const int want = 3600; // 75 ms at 48 kHz
    int have = pack::audio_queued();
    if (have > want * 3) // e.g. after a stall
        return;
    if (have == 0) {
        static const int16_t none[1200 * 2] = {};
        pack::audio(none, 1200, 48000), pack::audio(none, 1200, 48000);
        have = 2400;
    }
    if (have > 0)
        rate = (uint32_t)(rate * (1 + .005 * std::clamp((have - want) / (double)want, -1., 1.)));
    pack::audio(s, (int)n, (int)rate);
}
void HostWindow::push_audio_block(const int16_t *s, std::size_t n, uint32_t rate) {
    std::vector<int16_t> two(n * 2);
    for (std::size_t i = 0; i < n; i++)
        two[i * 2] = two[i * 2 + 1] = s[i];
    push_audio_stereo_block(two.data(), n, rate);
}
void HostWindow::push_audio_samples(const int16_t *s, std::size_t n) { push_audio_block(s, n, 65536); }
void HostWindow::reset_audio() {}
void HostWindow::set_audio_enabled(bool on) { if (impl_) host(impl_)->sound = on; }
bool HostWindow::audio_enabled() const { return impl_ && host(impl_)->sound; }

// ---- the launcher's own business
void HostWindow::set_title(const char *) {}
void HostWindow::load_input_config(const char *, bool, int, const char *, const char *) {}
void HostWindow::set_fullscreen(int) {}
int HostWindow::fullscreen() const { return 0; }
void HostWindow::adjust_scale(int) {}
void HostWindow::set_volume(int) {}
int HostWindow::volume() const { return 100; }
int HostWindow::window_scale() const { return 1; }
void HostWindow::set_linear_filter(bool) {}
bool HostWindow::linear_filter() const { return false; }
void HostWindow::set_integer_scale(bool) {}
bool HostWindow::integer_scale() const { return false; }
void HostWindow::set_scanlines(bool, int) {}
bool HostWindow::scanlines() const { return false; }
int HostWindow::scanline_strength() const { return 35; }
bool HostWindow::saved_audio_enhanced(bool &) const { return false; }
void HostWindow::save_audio_enhanced(bool) {}
void HostWindow::set_resize_driven_view(bool) {}
void HostWindow::configure_touch(bool, std::uint32_t, int, bool) {}
void HostWindow::set_touch_config_dir(const char *) {}
bool HostWindow::touch_controls_available() const { return false; }
bool HostWindow::touch_pad_visible() const { return false; }
void HostWindow::set_touch_pad_visible(bool) {}
void HostWindow::set_view_margins(std::uint32_t, std::uint32_t, std::uint32_t, std::uint32_t) {}
void HostWindow::set_host_overlay(void (*)(HostOverlay *)) {}
float HostWindow::px_per_mm() const { return 96 / 25.4f; }
void HostWindow::set_presentation_anchor_top(bool) {}
void HostWindow::set_camera_view(int, int, int, int) {}
void HostWindow::set_scene_presentation(bool, bool) {}
void HostWindow::haptic_pulse(int, float) {}
void HostWindow::set_fps_readout(bool) {}
bool HostWindow::fps_readout() const { return false; }
void host_haptic_pulse(int, float) {}
void host_request_settings_menu() {}
}
