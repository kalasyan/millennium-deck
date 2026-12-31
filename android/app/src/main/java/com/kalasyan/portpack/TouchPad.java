package com.kalasyan.portpack;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** The touch buttons. Keys in KEYINPUT order: A B SELECT START RIGHT LEFT UP DOWN R L. */
final class TouchPad extends View {
    interface Listener {
        void keys(int mask);
        void menu();
        void fast(boolean on);
    }

    private static final int A = 1, B = 2, SELECT = 4, START = 8, RIGHT = 16, LEFT = 32, UP = 64, DOWN = 128, R = 256, L = 512, MENU = 1 << 16, FAST = 1 << 17;
    private static final int[] KEYS = {A, B, SELECT, START, R, L, MENU, FAST};
    private static final String[] NAMES = {"A", "B", "SELECT", "START", "R", "L", "≡", "»"};
    private final Ui ui;
    private final Listener listener;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF[] box = new RectF[KEYS.length];
    private float padX, padY, padR;
    private int held, size = 100, alpha = 60;
    boolean canFast;

    TouchPad(Context c, Ui ui, Listener l) {
        super(c);
        this.ui = ui;
        listener = l;
        p.setTypeface(ui.title(700));
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < box.length; i++)
            box[i] = new RectF();
    }

    void setup(int size, int alpha) {
        this.size = size;
        this.alpha = alpha;
        place();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        place();
    }

    private void set(int i, float cx, float cy, float w, float h) {
        box[i].set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
    }

    private void place() {
        float w = getWidth(), h = getHeight(), k = ui.unit * size / 100f, m = 22 * ui.unit;
        padR = 72 * k;
        padX = m + padR;
        padY = h - m - padR;
        float d = 62 * k;
        set(0, w - m - d / 2, h - m - d * 1.45f, d, d);
        set(1, w - m - d * 1.62f, h - m - d * .62f, d, d);
        set(2, w / 2 - 48 * k, h - 20 * k, 74 * k, 26 * k);
        set(3, w / 2 + 48 * k, h - 20 * k, 74 * k, 26 * k);
        set(4, w - m - 48 * k, 36 * k, 96 * k, 40 * k);
        set(5, m + 48 * k, 36 * k, 96 * k, 40 * k);
        set(6, w / 2 - (canFast ? 28 * k : 0), 22 * k, 44 * k, 30 * k);
        set(7, w / 2 + 28 * k, 22 * k, canFast ? 44 * k : 0, 30 * k);
    }

    @Override
    protected void onDraw(Canvas c) {
        int a = alpha * 255 / 100;
        float k = ui.unit * size / 100f, arm = padR * .36f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.alpha(0x10131C, a * 6 / 10));
        c.drawCircle(padX, padY, padR, p);
        float len = padR * .92f;
        android.graphics.Path cross = new android.graphics.Path(), bar = new android.graphics.Path();
        cross.addRoundRect(padX - len, padY - arm, padX + len, padY + arm, 8 * k, 8 * k, android.graphics.Path.Direction.CW);
        bar.addRoundRect(padX - arm, padY - len, padX + arm, padY + len, 8 * k, 8 * k, android.graphics.Path.Direction.CW);
        cross.op(bar, android.graphics.Path.Op.UNION);
        p.setColor(Ui.alpha(0xC9D2E6, a * 7 / 10));
        c.drawPath(cross, p);
        int[] dir = {RIGHT, DOWN, LEFT, UP};
        for (int i = 0; i < 4; i++) {
            c.save();
            c.rotate(i * 90, padX, padY);
            float x = padX + padR * .7f, s = 9 * k;
            android.graphics.Path t = new android.graphics.Path();
            t.moveTo(x + s, padY);
            t.lineTo(x - s * .6f, padY - s);
            t.lineTo(x - s * .6f, padY + s);
            t.close();
            p.setColor((held & dir[i]) != 0 ? Ui.alpha(0xFFFFFF, 255) : Ui.alpha(0x10131C, a));
            c.drawPath(t, p);
            c.restore();
        }
        for (int i = 0; i < KEYS.length; i++) {
            if (box[i].width() == 0)
                continue;
            boolean on = (held & KEYS[i]) != 0;
            float r = Math.min(box[i].height() / 2, 40 * k);
            p.setColor(on ? Ui.alpha(0xFFFFFF, a) : Ui.alpha(0x10131C, a * 7 / 10));
            c.drawRoundRect(box[i], r, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * k);
            p.setColor(Ui.alpha(0xFFFFFF, a * 7 / 10));
            c.drawRoundRect(box[i], r, r, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextSize((i < 2 ? 24 : i == 2 || i == 3 ? 10 : 16) * k);
            p.setColor(Ui.alpha(on ? 0x10131C : 0xFFFFFF, Math.min(255, a * 13 / 10)));
            c.drawText(NAMES[i], box[i].centerX(), box[i].centerY() - (p.ascent() + p.descent()) / 2, p);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked(), now = 0;
        float slack = 12 * ui.unit;
        for (int i = 0; i < e.getPointerCount(); i++) {
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL || act == MotionEvent.ACTION_POINTER_UP && i == e.getActionIndex())
                continue;
            float x = e.getX(i), y = e.getY(i), dx = x - padX, dy = y - padY, d = (float) Math.hypot(dx, dy);
            if (d < padR * 1.5f && d > padR * .2f) { // eight ways
                int o = Math.floorMod(Math.round((float) (Math.atan2(dy, dx) / (Math.PI / 4))), 8);
                now |= new int[] {RIGHT, RIGHT | DOWN, DOWN, DOWN | LEFT, LEFT, LEFT | UP, UP, UP | RIGHT}[o];
            }
            for (int k = 0; k < KEYS.length; k++)
                if (box[k].width() > 0 && x > box[k].left - slack && x < box[k].right + slack && y > box[k].top - slack && y < box[k].bottom + slack)
                    now |= KEYS[k];
        }
        if (now != held) {
            if ((now & ~held) != 0)
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            int was = held;
            held = now;
            listener.keys(now & 0x3FF);
            if ((was & MENU) != 0 && (now & MENU) == 0 && act != MotionEvent.ACTION_CANCEL)
                listener.menu();
            if (((was ^ now) & FAST) != 0)
                listener.fast((now & FAST) != 0);
            invalidate();
        }
        return true;
    }
}
