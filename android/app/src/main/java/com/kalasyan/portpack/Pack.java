package com.kalasyan.portpack;

import android.content.Context;
import android.graphics.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The pack's data (assets/pack/pack.json) and the settings every game has (assets/settings.json). */
final class Pack {
    static final class Setting {
        String key, group, title, note, def, unit = "";
        boolean host, toggle; // host: the native host's, applied at once; else the game's, at its next start
        int screens;          // shown with at least that many screens
        final List<String> values = new ArrayList<>(), labels = new ArrayList<>();
    }

    static final class Version {
        String id, title;
        final Map<String, String> roms = new LinkedHashMap<>(); // SHA-1 -> its name
    }

    static final class Game {
        String id, title, subtitle, system, art, about, soon, lib, module;
        int maxSpeed;
        int states; // save slots of the pause menu; such a game also goes on where it was left
        int[] colors;
        final Map<String, String> covers = new LinkedHashMap<>(); // start of a ROM's name -> its box art, if this build has it
        final List<String> languages = new ArrayList<>();
        final List<Version> versions = new ArrayList<>();
        final List<Setting> settings = new ArrayList<>();
    }

    String name, tagline;
    int accent;
    final List<Game> games = new ArrayList<>();
    final Map<String, String> refused = new java.util.HashMap<>(); // SHA-1 of a known ROM no game here can use -> why
    final List<String[]> credits = new ArrayList<>();
    private static Pack sPack;
    private static String sLang;

    static Pack get(Context c) {
        String lang = Locale.getDefault().getLanguage();
        if (sPack == null || !lang.equals(sLang)) {
            try {
                sLang = lang;
                sPack = new Pack(c);
            } catch (IOException | JSONException e) {
                throw new IllegalStateException("pack.json", e);
            }
        }
        return sPack;
    }

    Game game(String id) {
        for (Game g : games)
            if (g.id.equals(id))
                return g;
        return null;
    }

    static byte[] read(InputStream in) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            for (int n; (n = i.read(b)) > 0; )
                out.write(b, 0, n);
            return out.toByteArray();
        }
    }

    private static String json(Context c, String path) throws IOException {
        return new String(read(c.getAssets().open(path)), "UTF-8");
    }

    /** {"en": ..., "es": ...} or plain text. */
    private static String text(JSONObject o, String key) {
        Object v = o.opt(key);
        return v instanceof JSONObject ? pick((JSONObject) v) : v == null ? "" : v.toString();
    }

    private static String pick(JSONObject t) {
        return t.optString(sLang, t.optString("en"));
    }

    private Pack(Context c) throws IOException, JSONException {
        JSONObject p = new JSONObject(json(c, "pack/pack.json"));
        JSONArray common = new JSONArray(json(c, "settings.json"));
        name = text(p, "name");
        tagline = text(p, "tagline");
        accent = Color.parseColor(p.getString("accent"));
        JSONArray cr = p.getJSONArray("credits");
        for (int i = 0; i < cr.length(); i++)
            credits.add(new String[] {cr.getJSONArray(i).getString(0), cr.getJSONArray(i).getString(1), cr.getJSONArray(i).getString(2)});
        JSONArray gs = p.getJSONArray("games");
        for (int i = 0; i < gs.length(); i++) {
            JSONObject o = gs.getJSONObject(i);
            Game g = new Game();
            g.id = o.getString("id");
            g.title = text(o, "title");
            g.subtitle = text(o, "subtitle");
            g.system = text(o, "system");
            g.art = o.getString("art");
            g.about = text(o, "about");
            JSONObject cv = o.optJSONObject("covers");
            for (java.util.Iterator<String> it = cv == null ? java.util.Collections.emptyIterator() : cv.keys(); it.hasNext(); ) {
                String k = it.next();
                g.covers.put(k, cv.getString(k));
            }
            g.soon = o.has("soon") ? text(o, "soon") : null;
            g.lib = o.optString("lib");
            g.module = o.optString("module");
            g.maxSpeed = o.optInt("maxSpeed", 1);
            g.states = o.optInt("states");
            JSONArray a = o.getJSONArray("colors");
            g.colors = new int[a.length()];
            for (int k = 0; k < a.length(); k++)
                g.colors[k] = Color.parseColor(a.getString(k));
            a = o.optJSONArray("languages");
            for (int k = 0; a != null && k < a.length(); k++)
                g.languages.add(a.getString(k));
            JSONObject no = o.optJSONObject("refused");
            for (java.util.Iterator<String> it = no == null ? java.util.Collections.emptyIterator() : no.keys(); it.hasNext(); ) {
                String k = it.next();
                refused.put(k, text(no, k));
            }
            a = o.optJSONArray("versions");
            for (int k = 0; a != null && k < a.length(); k++) {
                JSONObject vo = a.getJSONObject(k), roms = vo.getJSONObject("roms");
                Version v = new Version();
                v.id = vo.getString("id");
                v.title = text(vo, "title");
                for (java.util.Iterator<String> it = roms.keys(); it.hasNext(); ) {
                    String sha = it.next();
                    v.roms.put(sha, roms.getString(sha));
                }
                g.versions.add(v);
            }
            settings(o.optJSONArray("settings"), g);
            settings(common, g);
            games.add(g);
        }
    }

    private static void settings(JSONArray a, Game g) throws JSONException {
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            Setting s = new Setting();
            s.key = o.getString("key");
            s.group = o.getString("group");
            s.title = text(o, "title");
            s.note = text(o, "note");
            s.def = o.getString("def");
            s.unit = o.optString("unit");
            s.host = o.optBoolean("host");
            s.screens = o.optInt("screens", 1);
            s.toggle = "switch".equals(o.optString("type"));
            JSONArray v = o.optJSONArray("values"), r = o.optJSONArray("range");
            for (int k = 0; v != null && k < v.length(); k++) {
                s.values.add(v.getJSONArray(k).getString(0));
                s.labels.add(pick(v.getJSONArray(k).getJSONObject(1)));
            }
            for (int k = r == null ? 1 : r.getInt(0); r != null && k <= r.getInt(1); k += r.getInt(2)) {
                s.values.add("" + k);
                s.labels.add(k + s.unit);
            }
            if (s.toggle) {
                s.values.add("0");
                s.values.add("1");
            }
            g.settings.add(s);
        }
    }
}
