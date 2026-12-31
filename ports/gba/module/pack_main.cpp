// A GBA game recompiled by gbarecomp, behind the pack's start interface. The game's identity comes from CMake.
#include "game_config.h" // kGameToml
#include "mobile_platform.h"
#include "pack.h"
#include "runtime.h"
#include <fcntl.h>
#include <cstdio>
#include <cstdlib>
#include <exception>
#include <filesystem>
#include <pthread.h>
#include <string>
#include <unistd.h>
#include <vector>

static int play(const PackStart &st) {
    const std::string &d = st.data_dir;
    std::string config = d + "/game.toml", state = d + "/states/" + st.language; // where the launcher looks (Store.state)
    std::error_code ec;
    std::filesystem::create_directories(d + "/states", ec);
    if (!std::filesystem::exists(state, ec)) // up to 0.1.0 it was state/
        std::filesystem::rename(d + "/state", state, ec);
    std::filesystem::create_directories(state, ec);
    if (chdir(d.c_str())) { // where the engine leaves its reports
        pack::log("no data folder %s", d.c_str());
        return 1;
    }
    if (FILE *f = fopen(config.c_str(), "w"))
        fputs(kGameToml, f), fclose(f);
#ifdef __ANDROID__
    // Not freopen(): it leaves descriptor 2 free for a moment, another thread can get it, and then Android ends the process (fdsan).
    if (int log = open("runtime.log", O_WRONLY | O_CREAT | O_TRUNC | O_APPEND | O_CLOEXEC, 0600); log >= 0) {
        dup2(log, STDERR_FILENO), dup2(log, STDOUT_FILENO);
        if (log > STDERR_FILENO)
            close(log);
        setvbuf(stderr, nullptr, _IOLBF, 0);
    }
#endif
    setenv("GBARECOMP_SELFHEAL_RECOMPILE", "0", 0); // no compiler here: missing code is interpreted and reported
    setenv("GBARECOMP_DIAGNOSTICS", st.arg("diagnostics", "0").c_str(), 1); // no recording of the whole session

    if (st.arg("measure") == "1")
        setenv("PACK_MEASURE", "1", 1); // tests: speed in the log
    if (st.arg("tap") == "1")
        setenv("PACK_TAP", (d + "/sound.pcm").c_str(), 1); // tests: the sound as the device gets it
    if (!st.arg("show").empty())
        setenv("PACK_SHOW", st.arg("show").c_str(), 1); // tests: one picture of every N

    gbarecomp::RunOptions o;
    o.bios_free_supported = true;
    o.builtin_game_name = GAME_TITLE;
    o.builtin_rom_sha1 = GAME_SHA1;
    o.config_dir = d.c_str();
    o.expose_assist_tools = true;
    o.assist_tools_enabled_by_default = true;
    o.autosave_interval_seconds = 0;
    o.resume_suspend_state_on_launch = true;
    std::vector<std::string> args = {d + "/" GAME_ID, "--window", "--uncapped", "--rom", st.rom, "--config", config,
                                     "--save", d + "/" GAME_ID ".sav", "--state-dir", state};
    std::string word; // tests: the engine's own options, separated by spaces
    for (char c : st.arg("argv") + " ")
        if (c != ' ')
            word += c;
        else if (!word.empty())
            args.push_back(word), word.clear();
    std::vector<char *> av;
    for (auto &a : args)
        av.push_back(a.data());
    av.push_back(nullptr);
    try {
        for (;;) {
            int rc = gbarecomp::run_game((int)args.size(), av.data(), o);
            if (!pack::settings.reset || pack::settings.quit)
                return rc;
            pack::settings.reset = 0; // back to the title screen
        }
    } catch (const std::exception &e) {
        fprintf(stderr, "%s\n", e.what());
        pack::log("game stopped: %s", e.what());
        return 1;
    }
}

int pack_game_main(const PackStart &st) { // recompiled code nests its calls on the host's stack: a big one
    struct Call { const PackStart *st; int rc; } call = {&st, 1};
    pthread_attr_t a;
    pthread_attr_init(&a);
    pthread_attr_setstacksize(&a, (size_t)256 << 20); // address space, used as it grows
    pthread_t t;
    auto run = [](void *p) -> void * {
        gbarecomp::host_stack_guard_arm_current(32u << 20);
        ((Call *)p)->rc = play(*((Call *)p)->st);
        return nullptr;
    };
    if (pthread_create(&t, &a, run, &call))
        return pack::log("no memory for the game's thread"), 1;
    pthread_attr_destroy(&a);
    pthread_join(t, nullptr);
    return call.rc;
}
