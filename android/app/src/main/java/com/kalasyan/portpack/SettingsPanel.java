package com.kalasyan.portpack;

import android.app.Activity;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** A game's settings over the launcher, and over the game itself as its pause menu (with the session's tab). */
final class SettingsPanel extends FrameLayout {
    interface Host {
        void changed(Pack.Setting s, String value);
        void close();
        void exit();            // the game's: back to the launcher
        int speed(int change);  // the game's: 0 asks
        void state(String what, int slot); // save_state, load_state or reset, and back to the game
    }

    private final Activity a;
    private final Ui ui;
    private final Store store;
    private final Host host;
    private final boolean inGame;
    private final int accent;
    private final List<String> groups = new ArrayList<>();
    private final LinearLayout tabs, list;
    private final ScrollView scroll;
    private int tab;

    SettingsPanel(Activity a, Ui ui, Store store, boolean inGame, Host host) {
        super(a);
        this.a = a;
        this.ui = ui;
        this.store = store;
        this.host = host;
        this.inGame = inGame;
        accent = store.game.colors[2];
        setBackgroundColor(inGame ? 0xE005070C : 0xE6080A11);
        setClickable(true);
        setFocusable(false); // clickable makes it focusable, and a controller would be stuck on it after a touch
        if (inGame)
            groups.add("session");
        for (String g : new String[] {"game", "image", "controls", "sound", "screen"})
            if (!rows(g).isEmpty() || g.equals("game"))
                groups.add(g);

        LinearLayout page = ui.column();
        page.setPadding(ui.u(34), ui.u(22), ui.u(34), ui.u(14));
        LinearLayout head = ui.row();
        TextView title = ui.text(store.game.title, 24, Ui.TEXT, 800);
        head.addView(title);
        head.addView(ui.text(a.getString(R.string.settings), 14, Ui.DIM, 500), Ui.at(-2, -2, ui.u(12), ui.u(6), 0, 0));
        head.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        head.addView(ui.button("✕", accent, false, v -> host.close()));
        page.addView(head);

        LinearLayout body = new LinearLayout(a);
        tabs = ui.column();
        body.addView(tabs, Ui.at(ui.u(150), Ui.WRAP, 0, 0, ui.u(24), 0));
        list = ui.column();
        list.setPadding(ui.u(4), ui.u(4), ui.u(4), ui.u(4));
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.addView(list);
        body.addView(scroll, new LinearLayout.LayoutParams(0, Ui.MATCH, 1));
        page.addView(body, Ui.at(Ui.MATCH, 0, 0, ui.u(16), 0, ui.u(8)));
        ((LinearLayout.LayoutParams) body.getLayoutParams()).weight = 1;

        LinearLayout hints = ui.row();
        hints.addView(ui.hint("L1 R1", a.getString(R.string.hint_section)));
        hints.addView(ui.hint("◀ ▶", a.getString(R.string.hint_change)));
        hints.addView(ui.hint("B", a.getString(R.string.back)));
        page.addView(hints);
        addView(page);
        show(0, true);
    }

    static int screens(Activity a) {
        return a.getSystemService(DisplayManager.class).getDisplays().length;
    }

    private List<Pack.Setting> rows(String group) {
        List<Pack.Setting> l = new ArrayList<>();
        for (Pack.Setting s : store.game.settings)
            if (s.group.equals(group) && screens(a) >= s.screens)
                l.add(s);
        return l;
    }

    private String label(String group) {
        switch (group) {
            case "session": return a.getString(R.string.group_session);
            case "game": return a.getString(R.string.group_game);
            case "image": return a.getString(R.string.group_image);
            case "controls": return a.getString(R.string.group_controls);
            case "sound": return a.getString(R.string.group_sound);
            default: return a.getString(R.string.group_screen);
        }
    }

    void show(int i, boolean focusList) {
        tab = Math.floorMod(i, groups.size());
        tabs.removeAllViews();
        for (int k = 0; k < groups.size(); k++) {
            int n = k;
            boolean on = k == tab;
            TextView t = ui.text(label(groups.get(k)), 15, on ? Ui.TEXT : Ui.DIM, on ? 700 : 500);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(ui.u(16), 0, ui.u(12), 0);
            t.setBackground(Ui.focusable(ui.box(on ? Ui.alpha(accent, 0x47) : 0, 10, 0, 0), ui.box(Ui.alpha(accent, 0x47), 10, Color.WHITE, 2)));
            t.setOnClickListener(v -> show(n, false));
            t.setFocusable(false); // a controller changes section with L1 / R1
            tabs.addView(t, Ui.at(Ui.MATCH, ui.u(38), 0, 0, 0, ui.u(6)));
        }
        list.removeAllViews();
        String g = groups.get(tab);
        if (g.equals("session")) {
            list.addView(action(a.getString(R.string.resume), null, v -> host.close()));
            if (store.game.maxSpeed > 1)
                list.addView(option(a.getString(R.string.speed), a.getString(R.string.speed_note), d -> "x" + host.speed(d)));
            if (store.game.states > 0) {
                list.addView(option(a.getString(R.string.slot), a.getString(R.string.slot_note), this::slot));
                list.addView(action(a.getString(R.string.save_state), null, v -> host.state("save_state", slot)));
                list.addView(action(a.getString(R.string.load_state), a.getString(R.string.load_note), v -> {
                    if (store.state(slot).exists())
                        host.state("load_state", slot);
                }));
                list.addView(action(a.getString(R.string.restart), a.getString(R.string.exit_note), v -> host.state("reset", 1)));
            }
            list.addView(action(a.getString(R.string.exit), a.getString(store.game.states > 0 ? R.string.exit_resumes : R.string.exit_note), v -> host.exit()));
        }
        if (g.equals("game")) {
            if (store.game.versions.size() > 1 && !inGame)
                list.addView(option(a.getString(R.string.version), null, this::version));
            if (store.game.languages.size() > 1)
                list.addView(option(a.getString(R.string.language), inGame ? a.getString(R.string.next_start) : null, this::language));
        }
        for (Pack.Setting s : rows(g)) {
            String note = s.note;
            if (inGame && !s.host && !s.group.equals("screen") && !s.key.startsWith("touch") && !s.key.equals("swap"))
                note = (note.isEmpty() ? "" : note + " ") + a.getString(R.string.next_start);
            list.addView(option(s.title, note, d -> change(s, d)));
        }
        if (g.equals("game") && !inGame)
            list.addView(action(a.getString(R.string.defaults), null, v -> {
                for (Pack.Setting s : store.game.settings)
                    store.put(s.key, null);
                store.put("language", null);
                show(tab, true);
            }));
        scroll.scrollTo(0, 0);
        if (list.getChildCount() > 0)
            list.getChildAt(0).setFocusedByDefault(true); // where a controller starts after a touch
        if (focusList && list.getChildCount() > 0)
            list.getChildAt(0).requestFocus();
    }

    private static int slot = 1;

    private String slot(int d) {
        slot = Math.floorMod(slot - 1 + d, store.game.states) + 1;
        long at = store.state(slot).lastModified();
        return slot + " · " + (at == 0 ? a.getString(R.string.empty) : android.text.format.DateUtils.formatDateTime(a, at,
            android.text.format.DateUtils.FORMAT_SHOW_DATE | android.text.format.DateUtils.FORMAT_SHOW_TIME | android.text.format.DateUtils.FORMAT_ABBREV_ALL));
    }

    private String version(int d) {
        List<Pack.Version> have = new ArrayList<>();
        for (Pack.Version v : store.game.versions)
            if (store.rom(v) != null)
                have.add(v);
        if (have.isEmpty())
            return "–";
        Pack.Version v = have.get(Math.floorMod(have.indexOf(store.version()) + d, have.size()));
        if (d != 0)
            store.put("version", v.id);
        return v.title;
    }

    private String language(int d) {
        List<String> l = new ArrayList<>(store.game.languages);
        l.add(0, "auto");
        int i = Math.floorMod(Math.max(0, l.indexOf(store.get("language", "auto"))) + d, l.size());
        if (d != 0)
            store.put("language", l.get(i));
        java.util.Locale loc = new java.util.Locale(l.get(i));
        return i == 0 ? a.getString(R.string.auto_language) : cap(loc.getDisplayLanguage(loc));
    }

    private static String cap(String s) {
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }

    private String change(Pack.Setting s, int d) {
        int i = s.values.indexOf(store.get(s)) + d;
        // a list goes round, a range stops at its ends
        i = s.unit.isEmpty() ? Math.floorMod(i, s.values.size()) : Math.max(0, Math.min(s.values.size() - 1, i));
        if (d != 0) {
            store.put(s.key, s.values.get(i));
            host.changed(s, s.values.get(i));
        }
        return s.toggle ? a.getString(i == 1 ? R.string.on : R.string.off) : s.labels.get(i);
    }

    private interface Change {
        String by(int d);
    }

    private LinearLayout line(String title, String note) {
        LinearLayout r = ui.row();
        r.setPadding(ui.u(16), ui.u(9), ui.u(10), ui.u(9));
        r.setMinimumHeight(ui.u(50));
        r.setBackground(Ui.focusable(ui.box(Ui.FAINT, 12, 0, 0), ui.box(Ui.alpha(accent, 0x38), 12, Color.WHITE, 2)));
        r.setFocusable(true);
        LinearLayout t = ui.column();
        t.addView(ui.text(title, 15, Ui.TEXT, 600));
        if (note != null && !note.isEmpty())
            t.addView(ui.text(note, 11, Ui.DIM, 0), Ui.at(-2, -2, 0, ui.u(4), 0, 0));
        r.addView(t, new LinearLayout.LayoutParams(0, Ui.WRAP, 1));
        r.setLayoutParams(Ui.at(Ui.MATCH, Ui.WRAP, 0, 0, 0, ui.u(8)));
        return r;
    }

    private View action(String title, String note, View.OnClickListener l) {
        LinearLayout r = line(title, note);
        r.setOnClickListener(l);
        return r;
    }

    private View option(String title, String note, Change change) {
        LinearLayout r = line(title, note);
        TextView v = ui.text(change.by(0), 14, Ui.TEXT, 700);
        v.setGravity(Gravity.CENTER);
        java.util.function.IntConsumer go = d -> v.setText(change.by(d));
        TextView less = arrow("◀"), more = arrow("▶");
        less.setOnClickListener(x -> go.accept(-1));
        more.setOnClickListener(x -> go.accept(1));
        r.addView(less, new LinearLayout.LayoutParams(ui.u(40), ui.u(34)));
        r.addView(v, new LinearLayout.LayoutParams(ui.u(150), Ui.WRAP));
        r.addView(more, new LinearLayout.LayoutParams(ui.u(40), ui.u(34)));
        r.setOnClickListener(x -> go.accept(1));
        r.setOnKeyListener((x, code, e) -> {
            int d = code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
            if (d != 0 && e.getAction() == KeyEvent.ACTION_DOWN)
                go.accept(d);
            return d != 0;
        });
        return r;
    }

    private TextView arrow(String s) {
        TextView t = ui.text(s, 13, accent, 0);
        t.setGravity(Gravity.CENTER);
        t.setFocusable(false);
        return t;
    }

    /** The keys the panel takes before its views. */
    boolean key(KeyEvent e) {
        int c = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
        if (c == KeyEvent.KEYCODE_BUTTON_L1 || c == KeyEvent.KEYCODE_BUTTON_R1) {
            if (down)
                show(tab + (c == KeyEvent.KEYCODE_BUTTON_L1 ? -1 : 1), true);
            return true;
        }
        if (c == KeyEvent.KEYCODE_BUTTON_B || c == KeyEvent.KEYCODE_BACK || c == KeyEvent.KEYCODE_ESCAPE) {
            if (e.getAction() == KeyEvent.ACTION_UP)
                host.close();
            return true;
        }
        return false;
    }
}
