package com.prashant.samurai;

import android.app.WallpaperColors;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;

/** The moving wallpaper. It draws only while it can be seen, and holds still in battery saver. */
public class SamuraiWallpaper extends WallpaperService {
    @Override public Engine onCreateEngine() { return new Eng(); }

    private class Eng extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
        private final Handler h = new Handler(Looper.getMainLooper()); private Player pl; private SharedPreferences sp; private boolean seen; private int w, ht, shown = -1;
        private final Runnable tick = new Runnable() { @Override public void run() { frame(); } };

        @Override public void onCreate(SurfaceHolder s) { super.onCreate(s); pl = new Player(SamuraiWallpaper.this); sp = Player.prefs(SamuraiWallpaper.this); sp.registerOnSharedPreferenceChangeListener(this); setTouchEventsEnabled(true); setOffsetNotificationsEnabled(false); }
        @Override public void onDestroy() { h.removeCallbacks(tick); sp.unregisterOnSharedPreferenceChangeListener(this); super.onDestroy(); }
        @Override public void onSurfaceChanged(SurfaceHolder s, int f, int nw, int nh) { super.onSurfaceChanged(s, f, nw, nh); w = nw; ht = nh; frame(); }
        @Override public void onSurfaceRedrawNeeded(SurfaceHolder s) { super.onSurfaceRedrawNeeded(s); frame(); }
        @Override public void onSurfaceDestroyed(SurfaceHolder s) { w = 0; h.removeCallbacks(tick); super.onSurfaceDestroyed(s); }
        @Override public void onVisibilityChanged(boolean v) { seen = v; h.removeCallbacks(tick); if (v) { frame(); } else { pl.pause(); } }
        @Override public void onSharedPreferenceChanged(SharedPreferences p, String k) { frame(); }
        @Override public void onTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN && pl.motion() == 0) { pl.gust(); } super.onTouchEvent(e); }

        private void frame() {
            h.removeCallbacks(tick); if (w == 0) { return; }
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE); int m = pm != null && pm.isPowerSaveMode() ? 2 : pl.motion();
            SurfaceHolder s = getSurfaceHolder(); Canvas c = null;
            try { c = s.lockHardwareCanvas(); if (c != null) { pl.draw(c, w, ht, m == 0 ? 1 : m == 1 ? .5f : 0); } }
            catch (IllegalStateException | IllegalArgumentException e) { c = null; }
            finally { if (c != null) { try { s.unlockCanvasAndPost(c); } catch (IllegalStateException | IllegalArgumentException e) { /* the screen changed under us; the next frame draws again */ } } }
            int p = pl.phase(); if (p != shown) { shown = p; if (Build.VERSION.SDK_INT >= 27) { notifyColorsChanged(); } ClockWidget.refresh(SamuraiWallpaper.this, p); }
            if (seen) { h.postDelayed(tick, pl.fading() || m == 0 ? 33 : m == 1 ? 50 : 60000); }
        }

        /** lets the phone tint its own buttons and panels to match */
        @Override public WallpaperColors onComputeColors() {
            int[][] q = {{0xffe5b9bf, 0xff1c2032, 0xffb8323a}, {0xffcfe0dc, 0xff16282a, 0xffb8323a}, {0xffe2432c, 0xff1d1420, 0xffff965a}, {0xff27405c, 0xff060a16, 0xffc23a35}}; int p = pl == null ? 2 : pl.phase(); int[] a = q[p];
            if (Build.VERSION.SDK_INT >= 31 && p < 2) { return new WallpaperColors(Color.valueOf(a[0]), Color.valueOf(a[1]), Color.valueOf(a[2]), WallpaperColors.HINT_SUPPORTS_DARK_TEXT); }
            return new WallpaperColors(Color.valueOf(a[0]), Color.valueOf(a[1]), Color.valueOf(a[2]));
        }
    }
}
