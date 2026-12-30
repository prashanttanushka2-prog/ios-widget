package com.prashant.motuphone;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** The moving samurai behind the page. The page says how far to slide it, so the figure stays clear of the cards. */
class SceneView extends View {
    private final Player pl; private float dx, dy, gx, gy; private boolean run = true;
    SceneView(Context c) { super(c); pl = new Player(c); }
    void place(float x, float y) { gx = x; gy = y; invalidate(); }
    void run(boolean on) { run = on; if (on) { invalidate(); } else { pl.pause(); } }
    void gust() { pl.gust(); }
    int phase() { return pl.phase(); }
    @Override protected void onDraw(Canvas c) {
        dx += (gx - dx) * .22f; dy += (gy - dy) * .22f; if (Math.abs(gx - dx) < .0005f) { dx = gx; } if (Math.abs(gy - dy) < .0005f) { dy = gy; }
        int m = pl.motion(); c.save(); c.translate(dx * getWidth(), dy * getHeight()); pl.draw(c, getWidth(), getHeight(), m == 0 ? 1 : m == 1 ? .5f : 0); c.restore();
        if (run) { boolean slide = dx != gx || dy != gy; if (slide) { postInvalidateOnAnimation(); } else { postInvalidateDelayed(m == 2 && !pl.fading() ? 60000 : m == 1 ? 50 : 33); } }
    }
}
