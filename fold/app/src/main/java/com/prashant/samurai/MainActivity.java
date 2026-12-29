package com.prashant.samurai;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Shows the scene, sets it as the wallpaper, and explains how to turn the icons on. */
public class MainActivity extends Activity {
    private static final int INK = 0xff1d0e16, CREAM = 0xfffdf0dd, SOFT = 0xffd9bfb0, RED = 0xffd93c26;
    private static final int[] ICONS = {R.drawable.ic_phone, R.drawable.ic_messages, R.drawable.ic_camera, R.drawable.ic_gallery, R.drawable.ic_internet, R.drawable.ic_music, R.drawable.ic_calendar, R.drawable.ic_mail, R.drawable.ic_maps, R.drawable.ic_weather, R.drawable.ic_home, R.drawable.ic_settings};
    private LinearLayout box; private boolean down;

    private int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        FrameLayout root = new FrameLayout(this); final Preview pv = new Preview(this); root.addView(pv, new FrameLayout.LayoutParams(-1, -1));
        ScrollView sv = new ScrollView(this); sv.setVerticalScrollBarEnabled(false); sv.setClipToPadding(false);
        sv.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent e) { if (!down && e.getActionMasked() != MotionEvent.ACTION_UP) { down = true; pv.gust(); } if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) { down = false; } return false; } });
        FrameLayout hold = new FrameLayout(this); box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(22), dp(22), dp(22), dp(26));
        GradientDrawable g = new GradientDrawable(); g.setColor(0xf21d0e16); g.setCornerRadius(dp(26)); box.setBackground(g);
        int sw = getResources().getDisplayMetrics().widthPixels, sh; android.util.DisplayMetrics dm = new android.util.DisplayMetrics(); getWindowManager().getDefaultDisplay().getRealMetrics(dm); sh = dm.heightPixels;
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.min(sw - dp(24), dp(520)), -2, Gravity.CENTER_HORIZONTAL); l.topMargin = Math.round(sh * .79f); l.bottomMargin = dp(48); hold.addView(box, l);
        sv.addView(hold, new ScrollView.LayoutParams(-1, -2)); root.addView(sv, new FrameLayout.LayoutParams(-1, -1)); setContentView(root); fill();
    }

    private TextView text(String s, float size, int col, int top) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(col); t.setLineSpacing(0, 1.15f); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(top); box.addView(t, l); return t; }
    private void head(String s, int top) { text(s, 19, CREAM, top).setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); }

    private void button(String s, boolean main, int top, View.OnClickListener c) {
        TextView t = text(s, 16.5f, CREAM, top); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(52)); t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); t.setOnClickListener(c); t.setClickable(true); t.setFocusable(true);
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(26)); if (main) { g.setColor(RED); } else { g.setColor(0x14ffffff); g.setStroke(dp(1), 0x66ffb07a); } t.setBackground(g);
    }

    private void choice(final String key, final String[] names, int top) {
        LinearLayout row = new LinearLayout(this); GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(24)); g.setColor(0x1affffff); row.setBackground(g); row.setPadding(dp(4), dp(4), dp(4), dp(4));
        int on = Player.prefs(this).getInt(key, 0);
        for (int i = 0; i < names.length; i++) {
            final int n = i; TextView t = new TextView(this); t.setText(names[i]); t.setTextSize(14); t.setMaxLines(1); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(44)); t.setTextColor(i == on ? 0xffffffff : SOFT); t.setSelected(i == on);
            if (i == on) { GradientDrawable q = new GradientDrawable(); q.setCornerRadius(dp(22)); q.setColor(RED); t.setBackground(q); }
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Player.prefs(MainActivity.this).edit().putInt(key, n).apply(); fill(); } });
            row.addView(t, new LinearLayout.LayoutParams(0, -2, names[i].length() + 3));
        }
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(top); box.addView(row, l);
    }

    private void fill() {
        box.removeAllViews();
        TextView t = text("Lone Samurai", 34, CREAM, 0); t.setTypeface(getResources().getFont(R.font.caslon)); t.setLineSpacing(0, 1);
        text("The sky follows your day. Touch the scene for a gust of wind.", 15.5f, SOFT, 4);
        button("Set as wallpaper", true, 18, new View.OnClickListener() { @Override public void onClick(View v) { setWall(); } });
        head("Time of day", 24); choice("time", new String[]{"Auto", "Morning", "Day", "Evening", "Night"}, 10);
        head("Movement", 22); choice("motion", new String[]{"Full", "Calm", "Still"}, 10);
        text("Calm and Still use less battery. Battery saver always holds it still.", 14, SOFT, 8);
        head("App icons", 26);
        GridLayout gl = new GridLayout(this); gl.setColumnCount(6); for (int id : ICONS) { ImageView im = new ImageView(this); im.setImageResource(id); im.setPadding(dp(5), dp(5), dp(5), dp(5)); GridLayout.LayoutParams q = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)); q.width = 0; q.height = dp(58); gl.addView(im, q); }
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(8); box.addView(gl, l);
        text("1. Install Good Lock from the Galaxy Store, then add Theme Park inside it.\n2. In Theme Park, create a new theme and open Icon.\n3. Choose the Lone Samurai icon pack, save it and apply it.", 15, SOFT, 10);
        button(has("com.samsung.android.themedesigner") ? "Open Theme Park" : has("com.samsung.android.goodlock") ? "Open Good Lock" : "Get Good Lock", false, 14, new View.OnClickListener() { @Override public void onClick(View v) { icons(); } });
        head("Clock", 26); text("Press and hold the home screen, tap Widgets, then find Lone Samurai.", 15, SOFT, 6);
        FrameLayout f = new FrameLayout(this); GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xff6d2028, 0xffd9542f}); g.setCornerRadius(dp(20)); f.setBackground(g); f.setPadding(dp(12), dp(12), dp(12), dp(12)); f.addView(ClockWidget.look(this, Scene.EVE).apply(this, f), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams k = new LinearLayout.LayoutParams(-1, dp(140)); k.topMargin = dp(12); box.addView(f, k);
    }

    private boolean has(String p) { return getPackageManager().getLaunchIntentForPackage(p) != null; }
    private void icons() {
        for (String p : new String[]{"com.samsung.android.themedesigner", "com.samsung.android.goodlock"}) { Intent i = getPackageManager().getLaunchIntentForPackage(p); if (i != null) { startActivity(i); return; } }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("samsungapps://ProductDetail/com.samsung.android.goodlock"))); } catch (ActivityNotFoundException e) { Toast.makeText(this, "Open the Galaxy Store and search for Good Lock.", Toast.LENGTH_LONG).show(); }
    }
    private void setWall() {
        try { startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, SamuraiWallpaper.class))); }
        catch (ActivityNotFoundException e) { try { startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); } catch (ActivityNotFoundException f) { Toast.makeText(this, "Open Settings, Wallpaper, and choose Lone Samurai.", Toast.LENGTH_LONG).show(); } }
    }

    private static class Preview extends View {
        private final Player pl; Preview(Context c) { super(c); pl = new Player(c); }
        @Override protected void onDraw(Canvas c) { int m = pl.motion(); pl.draw(c, getWidth(), getHeight(), m == 0 ? 1 : m == 1 ? .5f : 0); postInvalidateDelayed(m == 2 && !pl.fading() ? 400 : 16); }
        void gust() { pl.gust(); }
    }
}
