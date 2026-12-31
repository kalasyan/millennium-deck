package com.kalasyan.portpack;

import android.app.Activity;
import android.app.Presentation;
import android.database.ContentObserver;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Display;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** The device's second screen while a game runs: the game's picture, black, or left alone. It never takes the focus:
 *  the controller goes on with the activity, which is on the main one.
 *  AYN's consoles have a switch of their own for "only the top screen": it covers the other one in black while Android
 *  still calls it lit, so that setting is read too. */
final class Second implements DisplayManager.DisplayListener {
    interface Host {
        void here(boolean on); // the picture goes in the activity, or not
    }

    private static final String AYN = "dual_screen_display_mode"; // 0 both, 1 only the top one, 2 only the bottom one

    private final Activity a;
    private final SurfaceHolder.Callback picture;
    private final Host host;
    private final DisplayManager manager;
    private final ContentObserver mode;
    private Presentation window;
    private boolean game, on, asked, wantGame, wantBlack;

    Second(Activity a, SurfaceHolder.Callback picture, Host host) {
        this.a = a;
        this.picture = picture;
        this.host = host;
        manager = a.getSystemService(DisplayManager.class);
        Handler h = new Handler(Looper.getMainLooper());
        manager.registerDisplayListener(this, h);
        mode = new ContentObserver(h) {
            @Override
            public void onChange(boolean self) {
                place();
            }
        };
        a.getContentResolver().registerContentObserver(Settings.System.getUriFor(AYN), false, mode);
    }

    private int ayn() {
        try {
            return Settings.System.getInt(a.getContentResolver(), AYN, 0);
        } catch (RuntimeException e) {
            return 0; // not ours to read here
        }
    }

    /** The second screen, when there is one that is lit. */
    private Display display() {
        if (ayn() == 1)
            return null;
        for (Display d : manager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION))
            if (d.getDisplayId() != Display.DEFAULT_DISPLAY && d.getState() != Display.STATE_OFF)
                return d;
        return null;
    }

    void want(boolean game, boolean black) {
        asked = game;
        wantBlack = black;
        place();
    }

    void started(boolean on) {
        this.on = on;
        place();
    }

    void end() {
        manager.unregisterDisplayListener(this);
        a.getContentResolver().unregisterContentObserver(mode);
        started(false);
    }

    private void place() {
        wantGame = asked || ayn() == 2;
        Display d = on && (wantGame || wantBlack) ? display() : null;
        if (window != null && (d == null || window.getDisplay().getDisplayId() != d.getDisplayId() || game != wantGame)) {
            Presentation old = window;
            window = null;
            old.dismiss();
        }
        if (d != null && window == null) {
            Presentation p = new Presentation(a, d);
            p.getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            p.setCancelable(false);
            FrameLayout root = new FrameLayout(p.getContext());
            root.setBackgroundColor(Color.BLACK);
            if (wantGame) {
                host.here(false); // one picture at a time
                SurfaceView v = new SurfaceView(p.getContext());
                v.getHolder().addCallback(picture);
                root.addView(v);
            }
            p.setContentView(root);
            p.getWindow().setLayout(-1, -1);
            p.setOnDismissListener(x -> {
                if (window == p) { // its screen is gone
                    window = null;
                    place();
                }
            });
            try {
                p.show();
                Ui.immersive(p.getWindow());
                window = p;
                game = wantGame;
            } catch (WindowManager.InvalidDisplayException e) {
                window = null; // gone meanwhile
            }
        }
        if (on)
            host.here(window == null || !game);
    }

    @Override public void onDisplayAdded(int id) { place(); }
    @Override public void onDisplayRemoved(int id) { place(); }
    @Override public void onDisplayChanged(int id) { place(); }
}
