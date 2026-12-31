package com.kalasyan.portpack;

import android.view.Surface;

/** native/android.cpp, the same for every game library. One game a process. */
final class Native {
    /** The library is loaded; before that only run() may be called, the rest does nothing. */
    static volatile boolean ready;

    static void surface(Surface surface) {
        if (ready)
            surface0(surface);
    }

    static void keys(int mask) {
        if (ready)
            keys0(mask);
    }

    static void set(String key, int value) {
        if (ready)
            set0(key, value);
    }

    static native int run(String rom, String appDir, String dataDir, String language, String args);
    static native void surface0(Surface surface);
    static native void keys0(int mask);
    static native void set0(String key, int value);
    static native void shot(String path);
    static native int frames();
}
