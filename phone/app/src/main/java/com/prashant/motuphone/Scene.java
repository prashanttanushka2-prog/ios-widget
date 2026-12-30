package com.prashant.motuphone;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The Lone Samurai scene. The sky, hills, gate and tree are one still picture; the figure, grass, mist, birds, leaves and
 * fireflies are drawn over it. Everything is placed in one "world", and each screen looks at its own window of that world.
 */
public class Scene {
    public static final int MORN = 0, DAY = 1, EVE = 2, NIGHT = 3;
    public static final int COVER = 0, INNER = 1;
    /** x, y, width, height of each screen's window */
    static final float[][] VIEW = {{640, -560, 540, 1260}, {440, -336, 902.4f, 1001.6f}};
    private static final float[] BIRDX = {1190, 1330}, BIRDY = {66, 40};
    private static final int[] INK = {0xff1c2032, 0xff16282a, 0xff0d080d, 0xff04070d};
    private static final int[] RIM = {0xffffe2cd, 0xfffffae1, 0xffff965a, 0xffbed7f5};
    private static final int[] MIST = {0xfffff0e8, 0xfffafaf0, 0xffff8c5a, 0xff96b9dc};
    private static final int[] RED = {0xffb8323a, 0xffb8323a, 0xffe23b2e, 0xffc23a35};
    private static final int[] BIRD = {0xff474c62, 0xff3d5b57, 0xff28131d, 0xff0c1523};
    private static final int[][] FALL = {{0xfff3b9c4, 0xffeaa0b0, 0xfffbdfe2}, {0xff8da75c, 0xff6f8c48, 0xffb9b765}, {0xffe2452f, 0xfff07a35, 0xffb52a27}, {0xffffe08a, 0xffffd15c, 0xfffff0b8}};
    private static final int N = 14, S = 20;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path p = new Path(), leaf = new Path();
    private final RectF r = new RectF();
    private final float[] tx = new float[S + 1], ty = new float[S + 1], bx = new float[S + 1], by = new float[S + 1];
    private final Bitmap[] mist = new Bitmap[3];
    private int mistFor = -1;
    /** extra wind from a touch, 0 to 1, fades by itself */
    public float gust = 0;

    public Scene() { line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND); }

    public static int viewFor(int w, int h) { return h > w * 1.5f ? COVER : INNER; }

    static float rnd(double s) { double v = Math.sin(s * 127.1 + 11.7) * 43758.5453; return (float) (v - Math.floor(v)); }
    private static float sin(double a) { return (float) Math.sin(a); }
    private static int al(int c, float a) { return (Math.round(Math.max(0, Math.min(1, a)) * 255) << 24) | (c & 0xffffff); }
    static float ground(float u) { double d = (u - 960) / 520; return (float) (522 + d * d * 66 + Math.sin(u * .013) * 5 + Math.sin(u * .041) * 2.5); }
    private float wind(float t) { return .62f + .24f * sin(t * .55) + .14f * sin(t * 1.37 + 1) + gust * .55f; }
    private static float cloth(float t, float wd, float s, float amp, float f) { return sin(t * f - s * 4.6) * amp * s * wd; }

    /** Draws one frame. old may be null; when given, it is the previous picture and mix (0 to 1) fades the new one in over it. */
    public void draw(Canvas c, int w, int h, Bitmap bg, Bitmap old, float mix, int view, int ph, float t) {
        float[] v = VIEW[view]; float k = Math.max(w / v[2], h / v[3]), vw = w / k, vh = h / k;
        float ox = Math.max(v[0], Math.min(v[0] + v[2] - vw, 930 - vw / 2)), oy = v[1] + v[3] - vh;
        if (vh < v[1] + v[3] - 190) { oy = 190; }
        c.save(); c.scale(k, k); c.translate(-ox, -oy);
        r.set(v[0], v[1], v[0] + v[2], v[1] + v[3]);
        if (old != null && mix < 1) { pic.setAlpha(255); c.drawBitmap(old, null, r, pic); pic.setAlpha(Math.round(mix * 255)); } else { pic.setAlpha(255); }
        if (bg != null) { c.drawBitmap(bg, null, r, pic); }
        haze(c, t, ph);
        if (ph != NIGHT) { birds(c, t, ph, view); }
        man(c, t, ph);
        grass(c, t, ph, v[0], v[2]);
        if (ph == NIGHT) { fireflies(c, t, v[0], v[2]); } else { leaves(c, t, ph, v[0], v[1], v[2]); }
        c.restore();
    }

    private void haze(Canvas c, float t, int ph) {
        int i, u;
        if (mistFor != ph) {
            mistFor = ph; Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (i = 0; i < 3; i++) {
                Bitmap b = Bitmap.createBitmap(450, 60, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.scale(.5f, .5f);
                for (u = 0; u < 9; u++) {
                    float x = 80 + rnd(i * 9 + u) * 740, w = 40 + rnd(i + u) * 18;
                    q.setShader(new RadialGradient(0, 0, w, al(MIST[ph], .2f), al(MIST[ph], 0), Shader.TileMode.CLAMP));
                    g.save(); g.translate(x, 60); g.scale(2.6f, 1); g.drawRect(-w, -w, w, w, q); g.restore();
                }
                mist[i] = b;
            }
        }
        pic.setAlpha(190);
        for (i = 0; i < 3; i++) {
            float a = (t * (9 + i * 5) + i * 620) % 2180 - 900;
            r.set(380 - a, 392 + i * 34, 1280 - a, 512 + i * 34); c.drawBitmap(mist[i], null, r, pic);
            r.set(a, 418 + i * 30, a + 900, 538 + i * 30); c.drawBitmap(mist[i], null, r, pic);
        }
        pic.setAlpha(255);
    }

    private void birds(Canvas c, float t, int ph, int view) {
        float q = (t * 22) % 1500, y0 = BIRDY[view]; line.setColor(BIRD[ph]); line.setStrokeWidth(2.4f); p.rewind();
        for (int i = 0; i < 6; i++) {
            float a = BIRDX[view] - q + i * 34 + rnd(i) * 14, b = y0 + (i % 2 == 1 ? 1 : -1) * i * 7, s = sin(t * 6 + rnd(i + 5) * 6) * 5;
            p.moveTo(a - 9, b - s); p.quadTo(a - 4, b - 4, a, b + 1); p.quadTo(a + 4, b - 4, a + 9, b - s);
        }
        c.drawPath(p, line);
    }

    private void man(Canvas x, float t, int ph) {
        float wd = wind(t), a, s, br = sin(t * 1.5) * 1.2f; int i, k, ink = INK[ph], rim = RIM[ph];
        x.save(); x.translate(938, 522); x.scale(1.02f, 1.02f);
        /* scabbard behind */
        line.setColor(ink); line.setStrokeWidth(7); p.rewind(); p.moveTo(30, -140); p.quadTo(-40, -126, -104, -78 + cloth(t, wd, .4f, 4, 2)); x.drawPath(p, line);
        /* wide pleated trousers, legs and sandals */
        fill.setColor(ink); a = cloth(t, wd, 1, 7, 2.3f);
        p.rewind(); p.moveTo(-23, -142); p.cubicTo(-34, -100, -46 + a, -50, -56 + a, -13); p.quadTo(-32 + a * .6f, -7, -9, -13); p.lineTo(3, -74); p.lineTo(12, -12); p.quadTo(30, -6, 46 + a * .35f, -13); p.cubicTo(40, -52, 32, -100, 25, -142); p.close(); x.drawPath(p, fill);
        x.drawRect(-36, -14, -23, 0, fill); x.drawRect(22, -14, 35, 0, fill); r.set(-43, -4, -13, 4); x.drawOval(r, fill); r.set(16, -4, 48, 4); x.drawOval(r, fill);
        /* body */
        p.rewind(); p.moveTo(-10, -232); p.cubicTo(-30, -228, -42, -214, -42, -196); p.lineTo(-25, -138); p.lineTo(27, -138); p.lineTo(40, -196); p.cubicTo(40, -214, 28, -228, 12, -232); p.close(); x.drawPath(p, fill);
        /* right sleeve, hand resting on the hilt */
        p.rewind(); p.moveTo(26, -222); p.cubicTo(48, -212, 60, -186, 58, -160); p.lineTo(48 + a * .3f, -128); p.lineTo(28 + a * .3f, -134); p.lineTo(24, -170); p.close(); x.drawPath(p, fill);
        /* cloak blown to the left */
        for (i = 0; i <= N; i++) {
            s = i / (float) N; int o = i % 2;
            tx[i] = -24 - s * (150 + 26 * wd); ty[i] = -224 + br + s * s * 62 - s * 26 * wd + cloth(t, wd, s, 17, 2.6f);
            bx[i] = -26 - s * (118 + 34 * wd) + o * 7 * s; by[i] = -128 + s * 34 - s * 30 * wd + cloth(t + .5f, wd, s, 24, 2.6f) + o * 9 * s;
        }
        p.rewind(); p.moveTo(20, -230 + br); for (i = 0; i <= N; i++) { p.lineTo(tx[i], ty[i]); }
        for (i = 1; i < 7; i++) { p.lineTo(tx[N] + (bx[N] - tx[N]) * i / 7 + (i % 2 == 1 ? 13 : -3), ty[N] + (by[N] - ty[N]) * i / 7); }
        for (i = N; i >= 0; i--) { p.lineTo(bx[i], by[i]); } p.lineTo(-10, -150); p.close(); x.drawPath(p, fill);
        line.setStrokeWidth(1.5f); line.setColor(al(rim, .16f)); p.rewind();
        for (k = 1; k < 4; k++) { for (i = 3 + k; i <= N; i++) { float gx = tx[i] + (bx[i] - tx[i]) * k / 4, gy = ty[i] + (by[i] - ty[i]) * k / 4; if (i == 3 + k) { p.moveTo(gx, gy); } else { p.lineTo(gx, gy); } } }
        x.drawPath(p, line);
        /* sash */
        fill.setColor(RED[ph]); p.rewind(); p.moveTo(-26, -148); p.lineTo(28, -148); p.lineTo(27, -137); p.lineTo(-25, -137); p.close(); x.drawPath(p, fill);
        /* hilt, guard and binding */
        line.setColor(ink); line.setStrokeWidth(8); x.drawLine(30, -140, 74, -158, line); line.setStrokeWidth(4); x.drawLine(36, -154, 44, -133, line);
        line.setColor(al(rim, .5f)); line.setStrokeWidth(1.6f); for (i = 0; i < 4; i++) { float d = i * 7; x.drawLine(46 + d * .92f, -148 - d * .39f, 46 + (d + 2.4f) * .92f, -148 - (d + 2.4f) * .39f, line); }
        /* neck, scarf, hat */
        fill.setColor(ink); r.set(-13, -266 + br, 19, -226 + br); x.drawOval(r, fill);
        for (k = 1; k >= 0; k--) {
            fill.setColor(k == 1 ? al(RED[ph], .8f) : RED[ph]);
            for (i = 0; i <= S; i++) { s = i / (float) S; tx[i] = -6 - s * (128 - k * 34 + 30 * wd); ty[i] = -234 + br + k * 7 - s * (34 - k * 30) * wd + cloth(t + k * .7f, wd, s, 22, 3.4f); }
            p.rewind(); p.moveTo(16, -239 + br); for (i = 0; i <= S; i++) { p.lineTo(tx[i], ty[i] - 6 + i * .1f); }
            for (i = S; i >= 0; i--) { p.lineTo(tx[i] + (i == S ? 7 : 0), ty[i] + 6 - i * .06f); } p.lineTo(18, -227 + br); p.close(); x.drawPath(p, fill);
        }
        x.save(); x.translate(4, -254 + br); x.rotate((float) Math.toDegrees(.045 + Math.sin(t * .8) * .008));
        fill.setColor(ink); p.rewind(); p.moveTo(-68, 6); p.quadTo(-30, -24, -3, -46); p.quadTo(1, -49, 5, -46); p.quadTo(32, -24, 70, 6); p.quadTo(0, 20, -68, 6); p.close(); x.drawPath(p, fill);
        line.setColor(al(rim, .2f)); line.setStrokeWidth(1.2f); p.rewind(); for (i = -3; i < 4; i++) { p.moveTo(1, -45); p.quadTo(i * 9, -22, i * 19, 10 - Math.abs(i)); } x.drawPath(p, line);
        line.setColor(al(rim, .85f)); line.setStrokeWidth(2); p.rewind(); p.moveTo(5, -46); p.quadTo(32, -24, 70, 6); x.drawPath(p, line); x.restore();
        line.setColor(al(rim, .6f)); line.setStrokeWidth(1.8f); p.rewind(); p.moveTo(28, -221); p.cubicTo(49, -211, 60, -186, 58, -160); p.moveTo(29, -130); p.cubicTo(34, -100, 41, -52, 46 + a * .35f, -14); x.drawPath(p, line);
        x.restore();
    }

    private void grass(Canvas c, float t, int ph, float x0, float w) {
        float wd = wind(t); line.setColor(INK[ph]); line.setStrokeWidth(2.2f); p.rewind();
        for (int i = 0; i < 250; i++) {
            float u = x0 - 10 + i * (w + 40) / 250 + rnd(i) * 5, h = 12 + rnd(i + 77) * 26 + (rnd(i + 3) > .9f ? 24 : 0), o = ground(u) + 3, s = (wd * .75f + sin(t * 2.2 + u * .02 + rnd(i + 11) * 1.2) * .2f) * h;
            p.moveTo(u, o); p.quadTo(u - s * .25f, o - h * .7f, u - s, o - h);
        }
        c.drawPath(p, line);
    }

    private void fireflies(Canvas c, float t, float x0, float w) {
        for (int i = 0; i < 30; i++) {
            float s = .5f + rnd(i + 90) * .8f, q = rnd(i + 130) * 7, a = x0 + rnd(i + 1) * w + sin(t * .5 * s + q) * 46, b = 400 + rnd(i + 50) * 140 + (float) Math.cos(t * .7 * s + q * 2) * 24, o = Math.max(0, sin(t * 1.3 * s + q * 3)); int col = FALL[NIGHT][i % 3];
            fill.setColor(al(col, o * .22f)); c.drawCircle(a, b, 9, fill); fill.setColor(al(col, o)); c.drawCircle(a, b, 2.3f, fill);
        }
    }

    private void leaves(Canvas c, float t, int ph, float x0, float y0, float w) {
        for (int i = 0; i < 46; i++) {
            float b = .5f + rnd(i + 90) * .8f, q = rnd(i + 130) * 7, s = (rnd(i + 50) + t * .045f * b) % 1;
            float x = x0 + w + 60 - ((rnd(i + 1) + t * .05f * b) % 1) * (w + 120) - sin(t * 1.4 + q) * 16, y = y0 + 120 + s * (420 - y0) + sin(t * 1.9 * b + q) * 14, o = .95f;
            if (s > .9f) { o *= (1 - s) * 10; } if (s < .08f) { o *= s * 12; }
            c.save(); c.translate(x, y); c.rotate((float) Math.toDegrees((t * 1.6 * b + q) % 6.283185)); c.scale(1, .35f + .65f * Math.abs(sin(t * 2.1 * b + q)));
            fill.setColor(al(FALL[ph][i % 3], o)); float l = 8 * b + 2, h = 8 * b; leaf.rewind(); leaf.moveTo(-l, 0); leaf.quadTo(0, -h, l, 0); leaf.quadTo(0, h, -l, 0); c.drawPath(leaf, fill); c.restore();
        }
    }

    /** Which light to show now. Sunrise and sunset are worked out on the phone from the date and time zone, so no location is needed. */
    public static int phaseAt(long now, java.util.TimeZone z) {
        java.util.Calendar d = java.util.Calendar.getInstance(z); d.setTimeInMillis(now);
        double n = d.get(java.util.Calendar.DAY_OF_YEAR), h = d.get(java.util.Calendar.HOUR_OF_DAY) + d.get(java.util.Calendar.MINUTE) / 60.0, b = Math.toRadians(360 / 365.0 * (n - 81));
        double eq = (9.87 * Math.sin(2 * b) - 7.53 * Math.cos(b) - 1.5 * Math.sin(b)) / 60, dec = Math.toRadians(23.45) * Math.sin(b);
        double ha = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, -Math.tan(Math.toRadians(37)) * Math.tan(dec) - .0145)))) / 15, noon = 12 - eq + (z.inDaylightTime(d.getTime()) ? 1 : 0), up = noon - ha, dn = noon + ha;
        return h >= up - .75 && h < up + 3 ? MORN : h >= up + 3 && h < dn - .75 ? DAY : h >= dn - .75 && h < dn + 2.5 ? EVE : NIGHT;
    }
}
