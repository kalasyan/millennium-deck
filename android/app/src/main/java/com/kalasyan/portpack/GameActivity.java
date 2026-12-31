package com.kalasyan.portpack;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Process;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Runs one game, in a process of its own that ends with it. */
public final class GameActivity extends Activity implements SurfaceHolder.Callback {
    private static final float FPS = 59.7275f;
    private Pack.Game game;
    private Store store;
    private Ui ui;
    private FrameLayout root;
    private TouchPad pad;
    private SettingsPanel panel;
    private int buttonKeys, stickKeys, touchKeys, speed = 1;
    private boolean fast, controller;
    private long since;
    private boolean shown;
    private android.view.Surface surface;
    private SurfaceHolder holder; // the one the picture is on: the old one goes after the new one comes
    private SurfaceView view;
    private Second second;
    private Thread thread;

    /** Exists while a game runs: left behind by one that crashed, or not empty by one ended while out of sight. */
    static File mark(Context c, Pack.Game g) {
        return new File(c.getFilesDir(), "state/" + g.id + ".running");
    }

    private void away(boolean on) {
        if (mark(this, game).exists())
            try (FileOutputStream o = new FileOutputStream(mark(this, game))) {
                if (on)
                    o.write('b');
            } catch (IOException e) {
                // only a message depends on it
            }
    }

    static boolean running(Context c) {
        for (ActivityManager.RunningAppProcessInfo p : c.getSystemService(ActivityManager.class).getRunningAppProcesses())
            if (p.processName.endsWith(":game"))
                return true;
        return false;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(null);
        game = Pack.get(this).game(getIntent().getStringExtra("game"));
        store = game == null ? null : new Store(this, game);
        Pack.Version version = store == null ? null : store.version();
        if (version == null) {
            finish();
            return;
        }
        ui = new Ui(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        pad = new TouchPad(this, ui, new TouchPad.Listener() {
            @Override public void keys(int mask) { touchKeys = mask; send(); }
            @Override public void menu() { openPanel(); }
            @Override public void fast(boolean on) { fast = on; send(); }
        });
        pad.canFast = game.maxSpeed > 1;
        root.addView(pad);
        setContentView(root);
        second = new Second(this, this, this::here);
        screens();
        Ui.immersive(this);

        for (int id : InputDevice.getDeviceIds())
            controller |= pads(InputDevice.getDevice(id));
        touch();

        String rom = Store.romFile(this, store.rom(version)).getPath(), app = new File(getFilesDir(), "modules/" + game.module).getPath();
        File data = store.saves(version);
        data.mkdirs();
        mark(this, game).getParentFile().mkdirs();
        String lib = game.lib.replace("{version}", version.id).replace("{lang}", store.language());
        thread = new Thread(null, () -> { // all of it here: unpacking and a library of tens of MB would hold the screen up
            try {
                unpack("modules/" + game.module);
                new FileOutputStream(mark(this, game)).close();
            } catch (IOException e) {
                runOnUiThread(this::finish);
                return;
            }
            System.loadLibrary(lib);
            runOnUiThread(this::loaded);
            Native.run(rom, app, data.getPath(), store.language(), store.args() + java.util.Objects.toString(getIntent().getStringExtra("args"), ""));
            mark(this, game).delete();
            runOnUiThread(this::finish);
        }, "game", 16 << 20);
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
    }

    /** The game's library is in: it gets what happened meanwhile. */
    private void loaded() {
        Native.ready = true;
        for (Pack.Setting s : game.settings)
            if (s.host)
                Native.set(s.key, Integer.parseInt(store.get(s)));
        send();
        Native.set("paused", shown && panel == null ? 0 : 1);
        if (surface != null)
            Native.surface(surface);
    }

    /** The module's own files, once for each version of the app. */
    private void unpack(String path) throws IOException {
        long stamp;
        try {
            stamp = getPackageManager().getPackageInfo(getPackageName(), 0).lastUpdateTime;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            throw new IOException(e);
        }
        File done = new File(getFilesDir(), path + "/.done");
        if (done.lastModified() / 1000 == stamp / 1000)
            return;
        copy(path);
        done.getParentFile().mkdirs();
        new FileOutputStream(done).close();
        done.setLastModified(stamp);
    }

    private void copy(String path) throws IOException {
        String[] in = getAssets().list(path);
        File to = new File(getFilesDir(), path);
        if (in != null && in.length > 0) {
            to.mkdirs();
            for (String f : in)
                copy(path + "/" + f);
            return;
        }
        try (InputStream i = getAssets().open(path); FileOutputStream o = new FileOutputStream(to)) {
            byte[] b = new byte[65536];
            for (int n; (n = i.read(b)) > 0; )
                o.write(b, 0, n);
        } catch (java.io.FileNotFoundException e) {
            // an empty folder: a module without files
        }
    }

    // ---- screens

    private void screens() {
        second.want(store.number("display") == 1, store.number("other") == 1);
    }

    private void here(boolean on) {
        if (on && view == null) {
            view = new SurfaceView(this);
            view.getHolder().addCallback(this);
            root.addView(view, 0);
        } else if (!on && view != null) {
            root.removeView(view);
            view = null;
        }
    }

    // ---- life

    @Override
    protected void onStart() {
        super.onStart();
        if (second != null)
            second.started(true);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (second != null)
            second.started(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        shown = true;
        Ui.immersive(this);
        since = System.currentTimeMillis();
        if (thread != null)
            away(false);
        if (thread != null && panel == null)
            Native.set("paused", 0);
    }

    @Override
    protected void onPause() {
        super.onPause();
        shown = false;
        if (thread == null)
            return;
        Native.set("paused", 1);
        away(true);
        long s = Long.parseLong(store.get("seconds", "0")) + (System.currentTimeMillis() - since) / 1000;
        store.put("seconds", "" + s, "last", "" + System.currentTimeMillis());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (second != null)
            second.end();
        if (thread != null) {
            Native.set("quit", 1);
            try {
                thread.join(3000);
            } catch (InterruptedException e) {
                // leaving anyway
            }
            mark(this, game).delete();
        }
        Process.killProcess(Process.myPid());
    }

    @Override
    public void onWindowFocusChanged(boolean f) {
        if (f)
            Ui.immersive(this);
    }

    @Override
    public void surfaceCreated(SurfaceHolder h) { }

    @Override
    public void surfaceChanged(SurfaceHolder h, int format, int w, int height) {
        if (android.os.Build.VERSION.SDK_INT >= 30)
            h.getSurface().setFrameRate(FPS, android.view.Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE);
        holder = h;
        surface = h.getSurface();
        Native.surface(surface);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder h) {
        if (holder != h)
            return;
        holder = null;
        surface = null;
        Native.surface(null);
    }

    // ---- menu

    private void openPanel() {
        if (panel != null)
            return;
        Native.set("paused", 1);
        buttonKeys = stickKeys = touchKeys = 0;
        fast = false;
        send();
        panel = new SettingsPanel(this, ui, store, true, new SettingsPanel.Host() {
            @Override
            public void changed(Pack.Setting s, String v) {
                if (s.host)
                    Native.set(s.key, Integer.parseInt(v));
                touch();
                if (s.group.equals("screen"))
                    screens();
            }

            @Override
            public void close() {
                root.removeView(panel);
                panel = null;
                touch();
                Native.set("paused", 0);
            }

            @Override
            public void exit() {
                finish();
            }

            @Override
            public void state(String what, int slot) {
                Native.set(what, slot);
                close();
            }

            @Override
            public int speed(int d) {
                speed = Math.floorMod(speed - 1 + d, game.maxSpeed) + 1;
                send();
                return speed;
            }
        });
        pad.setVisibility(View.GONE);
        root.addView(panel);
        panel.show(0, true);
    }

    private void touch() {
        boolean on = panel == null && !controller && store.get("touch", "auto").equals("auto");
        pad.setup(store.number("touch_size"), store.number("touch_alpha"));
        pad.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void send() {
        Native.keys(buttonKeys | stickKeys | touchKeys);
        Native.set("speed", fast ? game.maxSpeed == 1 ? 1 : Math.max(speed, Math.min(3, game.maxSpeed)) : speed);
    }

    // ---- controller

    private static boolean pads(InputDevice d) {
        return d != null && !d.isVirtual() && (d.supportsSource(InputDevice.SOURCE_GAMEPAD) || d.supportsSource(InputDevice.SOURCE_JOYSTICK));
    }

    private void used(boolean on) {
        if (controller != on) {
            controller = on;
            touch();
        }
    }

    private int key(int code) {
        boolean swap = store.number("swap") == 1;
        switch (code) {
            case KeyEvent.KEYCODE_BUTTON_A: return swap ? 2 : 1;
            case KeyEvent.KEYCODE_BUTTON_B: return swap ? 1 : 2;
            case KeyEvent.KEYCODE_X: case KeyEvent.KEYCODE_BUTTON_Y: return 1;
            case KeyEvent.KEYCODE_Z: case KeyEvent.KEYCODE_BUTTON_X: return 2;
            case KeyEvent.KEYCODE_BUTTON_SELECT: case KeyEvent.KEYCODE_DEL: return 4;
            case KeyEvent.KEYCODE_BUTTON_START: case KeyEvent.KEYCODE_ENTER: return 8;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return 16;
            case KeyEvent.KEYCODE_DPAD_LEFT: return 32;
            case KeyEvent.KEYCODE_DPAD_UP: return 64;
            case KeyEvent.KEYCODE_DPAD_DOWN: return 128;
            case KeyEvent.KEYCODE_BUTTON_R1: case KeyEvent.KEYCODE_S: return 256;
            case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_A: return 512;
            default: return 0;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (panel != null) {
            if (panel.key(e))
                return true;
            if (c == KeyEvent.KEYCODE_BUTTON_A)
                e = new KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(), KeyEvent.KEYCODE_DPAD_CENTER, e.getRepeatCount());
            return super.dispatchKeyEvent(e);
        }
        if (pads(e.getDevice()))
            used(true);
        if (c == KeyEvent.KEYCODE_BACK || c == KeyEvent.KEYCODE_BUTTON_MODE || c == KeyEvent.KEYCODE_ESCAPE || c == KeyEvent.KEYCODE_BUTTON_THUMBL) {
            if (!down)
                openPanel();
            return true;
        }
        if (c == KeyEvent.KEYCODE_BUTTON_R2 || c == KeyEvent.KEYCODE_TAB) {
            fast = down;
            send();
            return true;
        }
        int k = key(c);
        if (k == 0)
            return super.dispatchKeyEvent(e);
        buttonKeys = down ? buttonKeys | k : buttonKeys & ~k;
        send();
        return true;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || panel != null)
            return super.dispatchGenericMotionEvent(e);
        float x = e.getAxisValue(MotionEvent.AXIS_HAT_X), y = e.getAxisValue(MotionEvent.AXIS_HAT_Y);
        if (Math.hypot(x, y) < .5) {
            x = e.getAxisValue(MotionEvent.AXIS_X);
            y = e.getAxisValue(MotionEvent.AXIS_Y);
        }
        int k = 0;
        if (Math.hypot(x, y) > .45) {
            double a = Math.toDegrees(Math.atan2(y, x));
            k = (Math.abs(a) < 67.5 ? 16 : 0) | (Math.abs(a) > 112.5 ? 32 : 0) | (a > 22.5 && a < 157.5 ? 128 : 0) | (a < -22.5 && a > -157.5 ? 64 : 0);
        }
        boolean f = Math.max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS)) > .5f;
        if (k != stickKeys || f != fast) {
            used(true);
            stickKeys = k;
            fast = f;
            send();
        }
        return true;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && panel == null)
            used(false); // a finger on the screen: its buttons come back
        return super.dispatchTouchEvent(e);
    }
}
