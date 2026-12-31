package com.kalasyan.portpack;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import java.io.IOException;

/** A game's card: its picture, name and state. */
final class CardView extends View {
    final Pack.Game game;
    private final Ui ui;
    private final Paint art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Typeface bold, normal;
    private Bitmap bitmap, cover, blur; // cover: the game's box, shown whole; without it, our own picture fills the card
    private String state = "", version = "", shown;
    private boolean ready, selected;

    CardView(Context c, Ui ui, Pack.Game g) {
        super(c);
        this.ui = ui;
        game = g;
        bold = ui.title(800);
        normal = ui.title(500);
        try {
            bitmap = BitmapFactory.decodeStream(c.getAssets().open("pack/art/" + g.art));
        } catch (IOException e) {
            bitmap = null;
        }
        setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), ui.u(14));
            }
        });
        setFocusable(true);
        setClickable(true);
        setDefaultFocusHighlightEnabled(false); // the theme's own does not reach a view made with only a context: a pale square over the picture
        setContentDescription(g.title);
    }

    void state(String s, boolean ok) {
        state = s;
        ready = ok;
        setContentDescription(game.title + ", " + s);
        invalidate();
    }

    /** The box of the version in use, by its ROM's name; the first one without a ROM. */
    void cover(String rom) {
        String key = null;
        for (String k : game.covers.keySet())
            if (key == null || rom.startsWith(k))
                key = k;
        if (key == null)
            return;
        version = rom.startsWith(key) ? key : "";
        invalidate();
        if (key.equals(shown))
            return;
        shown = key;
        cover = own(game.covers.get(key));
        if (cover == null)
            try (java.io.InputStream in = getContext().getAssets().open("pack/covers/" + game.covers.get(key))) {
                cover = BitmapFactory.decodeStream(in);
            } catch (IOException e) {
                cover = null; // a build without covers: our own picture
            }
        if (cover != null) {
            cover.setHasMipMap(true);
            blur = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(cover, 48, 64, true), 6, 8, true);
        }
    }

    /** A picture the player put in the app's folder "covers", named like the game's file there (webp, png or jpg). */
    private Bitmap own(String file) {
        java.io.File dir = getContext().getExternalFilesDir("covers"); // made here, so that the player finds it
        if (dir == null)
            return null;
        String name = file.substring(0, file.lastIndexOf('.'));
        for (String e : new String[] {".webp", ".png", ".jpg", ".jpeg"}) {
            String f = new java.io.File(dir, name + e).getPath();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f, o);
            if (o.outWidth <= 0)
                continue;
            for (o.inSampleSize = 1; Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 1600; )
                o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            Bitmap b = BitmapFactory.decodeFile(f, o);
            if (b != null)
                return b;
        }
        return null;
    }

    void select(boolean on) {
        selected = on;
        float k = on ? 1.06f : .94f;
        if (isLaidOut())
            animate().scaleX(k).scaleY(k).alpha(on ? 1 : .72f).setDuration(160);
        else {
            setScaleX(k);
            setScaleY(k);
            setAlpha(on ? 1 : .72f);
        }
        setElevation(on ? ui.u(10) : 0);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (bitmap == null)
            return;
        float k = Math.max(w / (float) bitmap.getWidth(), h / (float) bitmap.getHeight());
        Matrix m = new Matrix();
        m.setScale(k, k);
        m.postTranslate((w - bitmap.getWidth() * k) / 2, 0);
        BitmapShader s = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        s.setLocalMatrix(m);
        art.setShader(s);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), rad = ui.u(14), x = ui.u(14);
        if (cover != null) {
            box(c, w, h, rad);
            frame(c, w, h, rad);
            return;
        }
        r.set(0, 0, w, h);
        c.drawRoundRect(r, rad, rad, art);
        p.setShader(new LinearGradient(0, h * .5f, 0, h, 0, 0xE6000000, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, rad, rad, p);
        p.setShader(null);

        p.setTypeface(normal);
        p.setTextSize(ui.u(10));
        p.setColor(Ui.DIM);
        c.drawText(game.system, x, h - ui.u(16), p);
        p.setTypeface(bold);
        p.setTextSize(ui.u(20));
        while (p.measureText(game.title) > w - 2 * x)
            p.setTextSize(p.getTextSize() * .95f);
        p.setColor(Ui.TEXT);
        c.drawText(game.title, x, h - ui.u(32), p);

        p.setTypeface(bold);
        p.setTextSize(ui.u(10));
        float tw = p.measureText(state), y = ui.u(12);
        r.set(x - ui.u(2), y, x + tw + ui.u(24), y + ui.u(20));
        p.setColor(0xC0080A10);
        c.drawRoundRect(r, ui.u(10), ui.u(10), p);
        p.setColor(game.soon != null ? 0xFF9AA3B5 : ready ? 0xFF6BE675 : 0xFFFFC04A);
        c.drawCircle(x + ui.u(8), r.centerY(), ui.u(3), p);
        p.setColor(Ui.TEXT);
        c.drawText(state, x + ui.u(16), r.centerY() + ui.u(3.5f), p);
        frame(c, w, h, rad);
    }

    /** The whole box over its own colours, and under it the name, the state and the version. */
    private void box(Canvas c, float w, float h, float rad) {
        Matrix m = new Matrix();
        m.setScale(w / blur.getWidth(), h / blur.getHeight());
        BitmapShader s = new BitmapShader(blur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        s.setLocalMatrix(m);
        art.setShader(s);
        r.set(0, 0, w, h);
        c.drawRoundRect(r, rad, rad, art);
        art.setShader(null);
        p.setColor(0x99080A10);
        c.drawRoundRect(r, rad, rad, p);

        float x = ui.u(9), room = h - ui.u(46) - x;
        float k = Math.min((w - 2 * x) / cover.getWidth(), room / cover.getHeight()), cw = cover.getWidth() * k, ch = cover.getHeight() * k;
        r.set((w - cw) / 2, x + (room - ch) / 2, (w + cw) / 2, x + (room + ch) / 2);
        c.drawBitmap(cover, null, r, art);

        p.setTypeface(bold);
        p.setTextSize(ui.u(17));
        while (p.measureText(game.title) > w - 2 * x)
            p.setTextSize(p.getTextSize() * .95f);
        p.setColor(Ui.TEXT);
        c.drawText(game.title, x, h - ui.u(26), p);
        p.setTextSize(ui.u(11));
        p.setColor(game.soon != null ? 0xFF9AA3B5 : ready ? 0xFF6BE675 : 0xFFFFC04A);
        c.drawCircle(x + ui.u(3), h - ui.u(13), ui.u(3), p);
        p.setColor(Ui.TEXT);
        c.drawText(version.isEmpty() ? state : version + "  ·  " + state, x + ui.u(11), h - ui.u(9), p);
    }

    private void frame(Canvas c, float w, float h, float rad) {
        if (selected) {
            float s = ui.u(isFocused() ? 3 : 1.5f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s);
            p.setColor(isFocused() ? 0xFFFFFFFF : 0x99FFFFFF);
            r.set(s / 2, s / 2, w - s / 2, h - s / 2);
            c.drawRoundRect(r, rad - s / 2, rad - s / 2, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    @Override
    protected void onFocusChanged(boolean f, int d, android.graphics.Rect prev) {
        super.onFocusChanged(f, d, prev);
        invalidate();
    }
}
