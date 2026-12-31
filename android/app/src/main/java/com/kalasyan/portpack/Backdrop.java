package com.kalasyan.portpack;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** The launcher's background: the chosen game's colours over stone slabs. */
final class Backdrop extends View {
    private final Paint fill = new Paint(), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path slabs = new Path();
    private int[] from = {0xFF1A2030, 0xFF070910, 0xFFFFFFFF}, to = from;
    private float mix = 1;
    private ValueAnimator fade;

    Backdrop(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
    }

    void colors(int[] c) {
        if (c == to)
            return;
        from = new int[] {now(0), now(1), now(2)};
        to = c;
        if (fade != null)
            fade.cancel();
        fade = ValueAnimator.ofFloat(0, 1).setDuration(350);
        fade.addUpdateListener(a -> {
            mix = (float) a.getAnimatedValue();
            invalidate();
        });
        fade.start();
    }

    private int now(int i) {
        int a = from[i], b = to[i], r = 0;
        for (int s = 0; s < 32; s += 8)
            r |= Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * mix) << s;
        return r;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        // tall slabs with their corners cut, leaning, one row shifted half a slab from the next
        float sw = h * .2f, sh = h * .34f, gap = h * .022f, cut = h * .03f;
        slabs.reset();
        for (int j = -2; j * (sh + gap) < h * 1.6f; j++)
            for (int i = -2; i * (sw + gap) < w * 1.4f; i++) {
                float x = (i + (j & 1) / 2f) * (sw + gap), y = j * (sh + gap), r = x + sw, b = y + sh;
                slabs.moveTo(x + cut, y);
                slabs.lineTo(r - cut, y);
                slabs.lineTo(r, y + cut);
                slabs.lineTo(r, b - cut);
                slabs.lineTo(r - cut, b);
                slabs.lineTo(x + cut, b);
                slabs.lineTo(x, b - cut);
                slabs.lineTo(x, y + cut);
                slabs.close();
            }
        android.graphics.Matrix lean = new android.graphics.Matrix();
        lean.setRotate(-13, w / 2f, h / 2f);
        slabs.transform(lean);
        line.setStrokeWidth(h / 420f);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        fill.setShader(new LinearGradient(0, 0, w * .4f, h, now(0), now(1), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, fill);
        fill.setShader(new RadialGradient(w * .8f, 0, h * 1.1f, Ui.alpha(now(2), 0x40), Ui.alpha(now(2), 0), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, fill);
        line.setColor(Ui.alpha(now(2), 0x16));
        c.drawPath(slabs, line);
        fill.setShader(new LinearGradient(0, h * .55f, 0, h, 0, 0xB0000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, fill);
    }
}
