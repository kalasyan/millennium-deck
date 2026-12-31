package com.kalasyan.portpack;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** The launcher: a card a game, what it needs and its settings. */
public final class HomeActivity extends Activity {
    private static final int PICK = 1;
    private Pack pack;
    private Ui ui;
    private FrameLayout root;
    private Backdrop backdrop;
    private HorizontalScrollView strip;
    private LinearLayout cards, buttons;
    private TextView title, about, info, message;
    private final List<CardView> all = new ArrayList<>();
    private CardView current;
    private SettingsPanel panel;
    private View aboutPage;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        build();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        build();
    }

    private void build() {
        String was = current == null ? getPreferences(0).getString("game", "") : current.game.id;
        panel = null;
        aboutPage = null;
        all.clear();
        pack = Pack.get(this);
        ui = new Ui(this);
        root = new FrameLayout(this);
        backdrop = new Backdrop(this);
        root.addView(backdrop);
        LinearLayout page = ui.column();
        page.setPadding(ui.u(34), ui.u(18), ui.u(34), ui.u(12));

        LinearLayout top = ui.row();
        top.addView(ui.text(pack.name, 24, Ui.TEXT, 800));
        top.addView(ui.text(pack.tagline, 12, Ui.DIM, 500), Ui.at(-2, -2, ui.u(12), ui.u(7), 0, 0));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        top.addView(ui.button("+  " + getString(R.string.add_roms), pack.accent, false, v -> pick()));
        top.addView(ui.button(getString(R.string.about), pack.accent, false, v -> about()), Ui.at(-2, -2, ui.u(10), 0, 0, 0));
        page.addView(top);

        cards = ui.row();
        cards.setPadding(ui.u(10), ui.u(12), ui.u(10), ui.u(12));
        for (Pack.Game g : pack.games) {
            CardView v = new CardView(this, ui, g);
            v.setOnFocusChangeListener((x, f) -> {
                if (f)
                    select((CardView) x);
            });
            v.setOnClickListener(x -> {
                if (x == current)
                    main();
                else
                    select((CardView) x);
            });
            all.add(v);
            cards.addView(v, Ui.at(ui.u(158), ui.u(211), ui.u(7), 0, ui.u(7), 0));
        }
        strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setClipChildren(false);
        strip.setClipToPadding(false);
        strip.setFocusable(false);
        FrameLayout centre = new FrameLayout(this);
        centre.addView(cards, new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        strip.setFillViewport(true);
        strip.addView(centre);
        LinearLayout.LayoutParams sp = Ui.at(Ui.MATCH, 0, 0, 0, 0, 0);
        sp.weight = 1;
        page.addView(strip, sp);

        LinearLayout bottom = ui.row();
        LinearLayout text = ui.column();
        title = ui.text("", 18, Ui.TEXT, 700);
        about = ui.text("", 12, Ui.TEXT, 0);
        about.setMaxLines(2);
        about.setLineSpacing(0, 1.15f);
        info = ui.text("", 11, Ui.DIM, 0);
        info.setMaxLines(1);
        info.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(title);
        text.addView(about, Ui.at(-1, -2, 0, ui.u(5), 0, 0));
        text.addView(info, Ui.at(-1, -2, 0, ui.u(6), 0, 0));
        bottom.addView(text, new LinearLayout.LayoutParams(0, ui.u(74), 1));
        buttons = ui.row();
        bottom.addView(buttons, Ui.at(-2, -2, ui.u(20), 0, 0, 0));
        page.addView(bottom);

        LinearLayout hints = ui.row();
        hints.addView(ui.hint("A", getString(R.string.hint_play)));
        hints.addView(ui.hint("X", getString(R.string.hint_settings)));
        hints.addView(ui.hint("Y", getString(R.string.hint_add)));
        page.addView(hints, Ui.at(-2, -2, 0, ui.u(4), 0, 0));
        root.addView(page);

        message = ui.text("", 13, Ui.TEXT, 600);
        message.setBackground(ui.box(0xF21B2130, 14, 0x40FFFFFF, 1));
        message.setPadding(ui.u(20), ui.u(12), ui.u(20), ui.u(12));
        message.setMaxWidth(ui.u(560));
        message.setVisibility(View.GONE);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        mp.topMargin = ui.u(18);
        root.addView(message, mp);
        setContentView(root);
        Ui.immersive(this);

        CardView first = all.get(0);
        for (CardView v : all)
            if (v.game.id.equals(was))
                first = v;
        current = null;
        select(first);
        CardView start = first;
        root.post(start::requestFocus);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
        for (CardView v : all) {
            File mark = GameActivity.mark(this, v.game);
            if (mark.exists() && !GameActivity.running(this)) {
                if (mark.length() == 0)
                    say(getString(R.string.crashed, v.game.title));
                mark.delete();
            }
        }
        refresh();
        root.postDelayed(this::refresh, 1500); // a game just left takes a moment to end
    }

    @Override
    public void onWindowFocusChanged(boolean f) {
        if (f)
            Ui.immersive(this);
    }

    private void select(CardView v) {
        current = v;
        getPreferences(0).edit().putString("game", v.game.id).apply();
        for (CardView c : all) {
            c.select(c == v);
            c.setFocusedByDefault(c == v); // where a controller starts after a touch
        }
        backdrop.colors(v.game.colors);
        strip.post(() -> strip.smoothScrollTo(v.getLeft() + cards.getLeft() - (strip.getWidth() - v.getWidth()) / 2, 0));
        refresh();
    }

    private void refresh() {
        if (current == null)
            return;
        for (CardView v : all) {
            boolean ok = new Store(this, v.game).ready();
            v.state(v.game.soon != null ? v.game.soon : getString(open(v.game) ? R.string.paused : ok ? R.string.ready : R.string.missing), ok);
            Pack.Version in = new Store(this, v.game).version();
            v.cover(in == null ? "" : in.roms.get(new Store(this, v.game).rom(in)));
        }
        Pack.Game g = current.game;
        Store s = new Store(this, g);
        title.setText(g.subtitle.isEmpty() ? g.title : g.title + "  ·  " + g.subtitle);
        about.setText(g.about);
        boolean ready = g.soon == null && s.ready();
        long last = Long.parseLong(s.get("last", "0"));
        if (g.soon != null)
            info.setText(g.soon);
        else if (!ready)
            info.setText(R.string.need_rom);
        else {
            Pack.Version v = s.version();
            String played = last == 0 ? getString(R.string.never_played) : getString(R.string.last_played,
                DateUtils.getRelativeTimeSpanString(last, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
                time(Long.parseLong(s.get("seconds", "0")) / 60));
            info.setText(played + "   ·   " + getString(R.string.rom_in_use, v.roms.get(s.rom(v))));
        }
        boolean focus = buttons.getFocusedChild() != null;
        int at = focus ? buttons.indexOfChild(buttons.getFocusedChild()) : 0;
        buttons.removeAllViews();
        if (g.soon == null) {
            buttons.addView(ui.button(getString(!ready ? R.string.add_roms : last == 0 ? R.string.play : R.string.resume), g.colors[2], true, v -> main()));
            buttons.addView(ui.button(getString(R.string.settings), g.colors[2], false, v -> settings()), Ui.at(-2, -2, ui.u(10), 0, 0, 0));
            if (focus)
                buttons.getChildAt(Math.min(at, 1)).requestFocus();
        }
    }

    /** Started and not left: waiting behind the launcher. */
    private boolean open(Pack.Game g) {
        return GameActivity.mark(this, g).exists() && GameActivity.running(this);
    }

    private String time(long minutes) {
        return minutes < 60 ? getString(R.string.minutes, minutes) : getString(R.string.hours, minutes / 60, minutes % 60);
    }

    /** The card's main button. */
    private void main() {
        Pack.Game g = current.game;
        if (g.soon != null)
            return;
        Store s = new Store(this, g);
        if (!s.ready()) {
            pick();
            return;
        }
        for (Pack.Game other : pack.games)
            if (other != g && open(other)) { // never drop a game with unsaved progress
                say(getString(R.string.still_open, other.title));
                return;
            }
        Intent i = new Intent(this, GameActivity.class).putExtra("game", g.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ActivityOptions o = ActivityOptions.makeCustomAnimation(this, android.R.anim.fade_in, android.R.anim.fade_out);
        o.setLaunchDisplayId(Display.DEFAULT_DISPLAY); // the picture may go to the other one from there (Second.java)
        try {
            startActivity(i, o.toBundle());
        } catch (SecurityException e) { // a screen that takes no apps
            startActivity(i);
        }
    }

    private void settings() {
        if (panel != null || current.game.soon != null)
            return;
        panel = new SettingsPanel(this, ui, new Store(this, current.game), false, new SettingsPanel.Host() {
            @Override public void changed(Pack.Setting s, String v) { }
            @Override public void close() { closePanel(); }
            @Override public void exit() { }
            @Override public int speed(int d) { return 1; }
            @Override public void state(String what, int slot) { }
        });
        open(panel);
        panel.show(0, true);
    }

    private void open(View v) {
        root.getChildAt(1).setVisibility(View.INVISIBLE); // nothing under it takes the focus
        v.setAlpha(0);
        root.addView(v);
        v.animate().alpha(1).setDuration(140);
    }

    private void closePanel() {
        View v = panel != null ? panel : aboutPage;
        if (v == null)
            return;
        root.removeView(v);
        panel = null;
        aboutPage = null;
        root.getChildAt(1).setVisibility(View.VISIBLE);
        refresh();
        current.requestFocus();
    }

    private void about() {
        LinearLayout page = ui.column();
        page.setPadding(ui.u(34), ui.u(22), ui.u(34), ui.u(22));
        page.setBackgroundColor(0xE6080A11);
        page.setClickable(true);
        page.setFocusable(false);
        LinearLayout head = ui.row();
        String v = "";
        try {
            v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            // ourselves
        }
        head.addView(ui.text(pack.name + "  " + v, 24, Ui.TEXT, 800), new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        head.addView(ui.button("✕", pack.accent, false, x -> closePanel()));
        page.addView(head);
        LinearLayout list = ui.column();
        list.addView(ui.text(getString(R.string.about_text), 13, Ui.TEXT, 0), Ui.at(-1, -2, 0, 0, 0, ui.u(16)));
        for (String[] c : pack.credits) {
            LinearLayout r = ui.row();
            r.setPadding(ui.u(16), ui.u(10), ui.u(16), ui.u(10));
            r.setFocusable(true);
            r.setBackground(Ui.focusable(ui.box(Ui.FAINT, 12, 0, 0), ui.box(0x33FFFFFF, 12, 0xFFFFFFFF, 2)));
            LinearLayout t = ui.column();
            t.addView(ui.text(c[0], 15, Ui.TEXT, 600));
            t.addView(ui.text(c[1] + "\n" + c[2], 11, Ui.DIM, 0), Ui.at(-2, -2, 0, ui.u(4), 0, 0));
            r.addView(t);
            list.addView(r, Ui.at(-1, -2, 0, 0, 0, ui.u(8)));
        }
        ScrollView s = new ScrollView(this);
        s.addView(list);
        page.addView(s, Ui.at(-1, -1, 0, ui.u(16), 0, 0));
        aboutPage = page;
        open(page);
        if (list.getChildCount() > 1)
            list.getChildAt(1).requestFocus();
    }

    // ---- ROMs

    private void pick() {
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), PICK);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK || result != RESULT_OK || data == null)
            return;
        List<Uri> files = new ArrayList<>();
        ClipData c = data.getClipData();
        for (int i = 0; c != null && i < c.getItemCount(); i++)
            files.add(c.getItemAt(i).getUri());
        if (c == null)
            files.add(data.getData());
        say(getString(R.string.importing));
        new Thread(() -> {
            StringBuilder said = new StringBuilder();
            Pack.Game last = null;
            boolean unknown = false;
            for (Uri u : files) {
                Store.Import r = Store.add(this, u);
                said.append(said.length() > 0 ? "\n" : "").append(r.game != null ? getString(R.string.imported, r.game.title, r.rom)
                    : r.refused != null ? r.refused
                    : getString(r.failed ? R.string.import_failed : R.string.unknown_rom, r.file));
                last = r.game != null ? r.game : last;
                unknown |= r.game == null && !r.failed && r.refused == null;
            }
            if (unknown) { // what would do
                List<String> names = new ArrayList<>();
                for (Pack.Game g : pack.games)
                    for (Pack.Version v : g.versions)
                        for (String n : v.roms.values())
                            if (!names.contains(g.title + " " + n))
                                names.add(g.title + " " + n);
                said.append("\n").append(getString(R.string.known_roms, String.join(", ", names)));
            }
            Pack.Game show = last;
            runOnUiThread(() -> {
                say(said.toString());
                for (CardView v : all)
                    if (v.game == show)
                        select(v);
                refresh();
            });
        }).start();
    }

    private void say(String s) {
        message.setText(s);
        message.setVisibility(View.VISIBLE);
        message.removeCallbacks(hush);
        message.postDelayed(hush, 5000 + 40L * s.length());
    }

    private final Runnable hush = () -> message.setVisibility(View.GONE);

    // ---- controller

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (panel != null && panel.key(e))
            return true;
        int c = e.getKeyCode();
        boolean up = e.getAction() == KeyEvent.ACTION_UP;
        if (aboutPage != null && (c == KeyEvent.KEYCODE_BACK || c == KeyEvent.KEYCODE_BUTTON_B)) {
            if (up)
                closePanel();
            return true;
        }
        if (c == KeyEvent.KEYCODE_BUTTON_A && panel == null && aboutPage == null && getWindow().getDecorView().isInTouchMode()) {
            if (up) // nothing has the focus after a touch: A is for the game on show, at the first press
                main();
            return true;
        }
        if (c == KeyEvent.KEYCODE_BUTTON_A) // Android presses the focused view with DPAD_CENTER
            return super.dispatchKeyEvent(new KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(), KeyEvent.KEYCODE_DPAD_CENTER, e.getRepeatCount()));
        if (panel == null && aboutPage == null && (c == KeyEvent.KEYCODE_BUTTON_X || c == KeyEvent.KEYCODE_BUTTON_Y || c == KeyEvent.KEYCODE_BUTTON_START)) {
            if (up && c == KeyEvent.KEYCODE_BUTTON_X)
                settings();
            else if (up && c == KeyEvent.KEYCODE_BUTTON_Y)
                pick();
            else if (up)
                main();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
