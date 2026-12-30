package com.prashant.motuphone;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.os.SystemClock;
import java.util.TimeZone;

/** Holds the pictures, the settings and the clock for one Scene. Used by the wallpaper and by the preview in the app. */
class Player {
    static final int[][] BG = {{R.drawable.bg_cover_morn, R.drawable.bg_cover_day, R.drawable.bg_cover_eve, R.drawable.bg_cover_night}, {R.drawable.bg_inner_morn, R.drawable.bg_inner_day, R.drawable.bg_inner_eve, R.drawable.bg_inner_night}};
    private final Resources res; private final SharedPreferences sp; private final Scene scene = new Scene();
    private final Bitmap[] cur = new Bitmap[2]; private Bitmap old; private int ph = -1, lastView = -1; private long fade = 0, last = 0; private float t = 3.7f;

    Player(Context c) { res = c.getResources(); sp = prefs(c); }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("s", Context.MODE_PRIVATE); }
    /** 0 follows the day, 1 to 4 keep one light */
    int phase() { int n = sp.getInt("time", 0); return n > 0 ? n - 1 : Scene.phaseAt(System.currentTimeMillis(), TimeZone.getDefault()); }
    /** 0 full, 1 calm, 2 still */
    int motion() { return sp.getInt("motion", 0); }
    void gust() { scene.gust = 1; }
    boolean fading() { return old != null; }
    void pause() { last = 0; }

    private Bitmap load(int view, int p) {
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; o.inPreferredConfig = Bitmap.Config.HARDWARE;
        return BitmapFactory.decodeResource(res, BG[view][p], o);
    }

    void draw(Canvas c, int w, int h, float speed) {
        int view = Scene.viewFor(w, h), p = phase(); long now = SystemClock.uptimeMillis();
        if (p != ph) {
            old = ph >= 0 && view == lastView ? cur[view] : null; fade = now; cur[0] = null; cur[1] = null; ph = p;
        }
        if (view != lastView) { old = null; lastView = view; }
        if (cur[view] == null) { cur[view] = load(view, p); }
        float dt = last == 0 ? 0 : Math.min(.1f, (now - last) / 1000f); last = now; t += dt * speed; if (t > 50000) { t = 3.7f; }
        scene.gust = Math.max(0, scene.gust - dt * .45f);
        float mix = old == null ? 1 : Math.min(1, (now - fade) / 2500f); if (mix >= 1) { old = null; }
        scene.draw(c, w, h, cur[view], old, mix, view, p, t);
    }
}
