package com.prashant.motuphone;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import androidx.webkit.WebViewAssetLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

/** The phone side of Motu: a page over the moving scene, with a bridge to the microphone, voice, calendar, reminders and music. */
public class MainActivity extends Activity {
    private static MainActivity me;
    private static final String HOME = "https://appassets.androidplatform.net/assets/index.html";
    private final Handler ui = new Handler(Looper.getMainLooper()); private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private WebView web; private SceneView scene; private SpeechRecognizer ear; private TextToSpeech tts; private boolean ttsOk, ready; private int said; private String pending = "";

    static void poke() { final MainActivity a = me; if (a != null) { a.js("window.__poke&&__poke()"); } }
    private void js(final String s) { ui.post(new Runnable() { @Override public void run() { if (web != null) { web.evaluateJavascript(s, null); } } }); }
    private void call(String fn, String... a) { StringBuilder b = new StringBuilder("window." + fn + "&&" + fn + "("); for (int i = 0; i < a.length; i++) { b.append(i > 0 ? "," : "").append(JSONObject.quote(a[i])); } js(b.append(")").toString()); }

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); me = this; getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0); getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        FrameLayout root = new FrameLayout(this); scene = new SceneView(this); root.addView(scene, new FrameLayout.LayoutParams(-1, -1));
        web = new WebView(this); web.setBackgroundColor(0); web.setOverScrollMode(View.OVER_SCROLL_NEVER); web.setVerticalScrollBarEnabled(false); root.addView(web, new FrameLayout.LayoutParams(-1, -1)); setContentView(root);
        web.getSettings().setJavaScriptEnabled(true); web.getSettings().setDomStorageEnabled(true); web.getSettings().setTextZoom(100); web.getSettings().setAllowFileAccess(false); web.getSettings().setAllowContentAccess(false);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder().addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return loader.shouldInterceptRequest(r.getUrl()); }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { if (r.getUrl().toString().startsWith(HOME)) { return false; } go(r.getUrl().toString()); return true; }
            @Override public void onPageFinished(WebView v, String u) { ready = true; insets(); if (!pending.isEmpty()) { js(pending); pending = ""; } }
        });
        web.addJavascriptInterface(new Bridge(), "N");
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
                int t = i.getSystemWindowInsetTop(), bt = i.getSystemWindowInsetBottom(); boolean key = Build.VERSION.SDK_INT >= 30 ? i.isVisible(WindowInsets.Type.ime()) : bt > dp(140); top = t; bottom = key ? 0 : bt;
                FrameLayout.LayoutParams l = (FrameLayout.LayoutParams) web.getLayoutParams(); int m = key ? bt : 0; if (l.bottomMargin != m) { l.bottomMargin = m; web.setLayoutParams(l); } insets(); return i;
            }
        });
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() { @Override public void onInit(int s) { ttsOk = s == TextToSpeech.SUCCESS; } });
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() { @Override public void onStart(String i) { } @Override public void onDone(String i) { call("__said", i); } @Override public void onError(String i) { call("__said", i); } });
        web.loadUrl(HOME); opened(getIntent());
    }
    private int top, bottom;
    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
    private void insets() { if (!ready) { return; } float d = getResources().getDisplayMetrics().density; js("document.documentElement.style.setProperty('--top','" + Math.round(top / d) + "px');document.documentElement.style.setProperty('--bot','" + Math.round(bottom / d) + "px')"); }

    /** how Motu was started: the side key, a shared link, or a reminder */
    private void opened(Intent i) {
        String a = i == null ? null : i.getAction(), s = "";
        if (Intent.ACTION_ASSIST.equals(a) || Intent.ACTION_VOICE_COMMAND.equals(a)) { s = "window.__talk&&__talk()"; }
        else if (Intent.ACTION_SEND.equals(a) && i.getStringExtra(Intent.EXTRA_TEXT) != null) { String t = i.getStringExtra(Intent.EXTRA_TEXT); s = "window.__shared&&__shared(" + JSONObject.quote(t.length() > 2000 ? t.substring(0, 2000) : t) + ")"; }
        else if (i != null && "day".equals(i.getStringExtra("page"))) { s = "window.__page&&__page('day')"; }
        if (s.isEmpty()) { return; } if (ready) { js(s); } else { pending = s; }
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); opened(i); }
    @Override protected void onResume() { super.onResume(); web.onResume(); scene.run(true); js("window.__poke&&__poke()"); }
    @Override protected void onPause() { super.onPause(); if (ear != null) { ear.cancel(); } js("window.__ear&&__ear('stop','')"); web.onPause(); scene.run(false); }
    @Override protected void onDestroy() { if (me == this) { me = null; } if (ear != null) { ear.destroy(); } if (tts != null) { tts.shutdown(); } pool.shutdownNow(); web.destroy(); web = null; super.onDestroy(); }
    @Override public void onBackPressed() { web.evaluateJavascript("window.__back?__back():false", new android.webkit.ValueCallback<String>() { @Override public void onReceiveValue(String v) { if (!"true".equals(v)) { moveTaskToBack(true); } } }); }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] g) { super.onRequestPermissionsResult(q, p, g); js("window.__perm&&__perm(" + q + "," + (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) + ")"); }

    private boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    private boolean start(Intent i) { try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { return false; } }
    /** web pages, phone numbers and maps only; anything else from the page is refused */
    private boolean go(String u) {
        if (!u.matches("(?is)(https?|tel|geo|mailto|google\\.navigation|spotify|samsungapps):.*")) { return false; }
        Intent i = new Intent(u.startsWith("tel:") ? Intent.ACTION_DIAL : Intent.ACTION_VIEW, Uri.parse(u)); return start(i);
    }

    private void listenNow(String lang) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { call("__ear", "err", "none"); return; }
        if (tts != null) { tts.stop(); } if (ear != null) { ear.destroy(); } ear = SpeechRecognizer.createSpeechRecognizer(this);
        ear.setRecognitionListener(new RecognitionListener() {
            private String one(Bundle b) { ArrayList<String> a = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return a == null || a.isEmpty() ? "" : a.get(0); }
            @Override public void onReadyForSpeech(Bundle b) { call("__ear", "ready", ""); } @Override public void onBeginningOfSpeech() { } @Override public void onBufferReceived(byte[] b) { } @Override public void onEndOfSpeech() { call("__ear", "end", ""); } @Override public void onEvent(int t, Bundle b) { }
            @Override public void onRmsChanged(float r) { js("window.__lvl&&__lvl(" + Math.max(0, Math.min(1, (r + 2) / 12)) + ")"); }
            @Override public void onPartialResults(Bundle b) { String s = one(b); if (!s.isEmpty()) { call("__ear", "part", s); } }
            @Override public void onResults(Bundle b) { call("__ear", "final", one(b)); }
            @Override public void onError(int e) { call("__ear", "err", e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ? "quiet" : e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ? "net" : e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ? "perm" : e >= 12 ? "lang" : "other"); }
        });
        ear.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1));
    }
    private void place(String id, Location l) { call("__loc", id, l == null ? "" : l.getLatitude() + "," + l.getLongitude()); }

    /** everything the page may ask of the phone */
    private class Bridge {
        @JavascriptInterface public int phase() { return scene.phase(); }
        @JavascriptInterface public void scene(final float x, final float y) { ui.post(new Runnable() { @Override public void run() { scene.place(x, y); } }); }
        @JavascriptInterface public void gust() { ui.post(new Runnable() { @Override public void run() { scene.gust(); } }); }
        @JavascriptInterface public void look(String key, int v) { if (key.equals("time") || key.equals("motion")) { Player.prefs(MainActivity.this).edit().putInt(key, v).apply(); ui.post(new Runnable() { @Override public void run() { scene.invalidate(); } }); } }
        @JavascriptInterface public String version() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; } }

        @JavascriptInterface public boolean may(String k) { return k.equals("mic") ? has(Manifest.permission.RECORD_AUDIO) : k.equals("cal") ? has(Manifest.permission.READ_CALENDAR) : k.equals("loc") ? has(Manifest.permission.ACCESS_COARSE_LOCATION) : k.equals("note") ? Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS) : k.equals("media") && String.valueOf(Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners")).contains(getPackageName()); }
        @JavascriptInterface public void ask(final String k) { ui.post(new Runnable() { @Override public void run() {
            if (k.equals("mic")) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1); } else if (k.equals("cal")) { requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 2); } else if (k.equals("loc")) { requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}, 3); }
            else if (k.equals("note") && Build.VERSION.SDK_INT >= 33) { requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4); } else if (k.equals("media")) { start(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
            else if (k.equals("app")) { start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
            else if (k.equals("assist")) { if (!start(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))) { start(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)); } }
        } }); }
        @JavascriptInterface public boolean isAssist() { if (Build.VERSION.SDK_INT < 29) { return false; } RoleManager r = (RoleManager) getSystemService(ROLE_SERVICE); return r != null && r.isRoleHeld(RoleManager.ROLE_ASSISTANT); }

        @JavascriptInterface public void listen(final String lang) { ui.post(new Runnable() { @Override public void run() { listenNow(lang.equals("hi") ? "hi-IN" : "en-IN"); } }); }
        @JavascriptInterface public void hush() { ui.post(new Runnable() { @Override public void run() { if (ear != null) { ear.cancel(); } if (tts != null) { tts.stop(); } } }); }
        @JavascriptInterface public void finish() { ui.post(new Runnable() { @Override public void run() { if (ear != null) { ear.stopListening(); } } }); }
        @JavascriptInterface public boolean speak(String t) {
            if (!ttsOk) { return false; } boolean hi = t.matches("(?s).*[\\u0900-\\u097F].*"); int r = tts.setLanguage(hi ? new Locale("hi", "IN") : new Locale("en", "IN")); if (r < 0) { tts.setLanguage(hi ? Locale.getDefault() : Locale.US); }
            return tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "s" + (++said)) == TextToSpeech.SUCCESS;
        }

        @JavascriptInterface public void http(final String id, final String m, final String url, final String h, final String body) { try { pool.execute(new Runnable() { @Override public void run() { Net r = Net.call(m, url, h, body); js("window.__http&&__http(" + JSONObject.quote(id) + "," + r.code + "," + JSONObject.quote(r.text) + ")"); } }); } catch (java.util.concurrent.RejectedExecutionException e) { /* the app is closing */ } }
        @JavascriptInterface public void unseal(final String id, final String blob, final String pass) { pool.execute(new Runnable() { @Override public void run() { String t = ""; try { t = Net.unseal(blob, pass); } catch (Exception e) { /* wrong password or damaged file; the page says so */ } js("window.__http&&__http(" + JSONObject.quote(id) + "," + (t.isEmpty() ? 0 : 200) + "," + JSONObject.quote(t) + ")"); } }); }

        @JavascriptInterface public String events(int days) {
            JSONArray o = new JSONArray(); if (!may("cal")) { return "[]"; }
            java.util.Calendar d = java.util.Calendar.getInstance(); d.set(java.util.Calendar.HOUR_OF_DAY, 0); d.set(java.util.Calendar.MINUTE, 0); d.set(java.util.Calendar.SECOND, 0); d.set(java.util.Calendar.MILLISECOND, 0); long from = d.getTimeInMillis();
            Uri.Builder u = CalendarContract.Instances.CONTENT_URI.buildUpon(); ContentUris.appendId(u, from - 43200000L); ContentUris.appendId(u, from + days * 86400000L);
            try (Cursor c = getContentResolver().query(u.build(), new String[]{"title", "begin", "end", "allDay", "eventLocation", "event_id"}, "visible=1", null, "begin ASC")) {
                while (c != null && c.moveToNext() && o.length() < 150) { o.put(new JSONObject().put("t", c.isNull(0) ? "Busy" : c.getString(0)).put("a", c.getLong(1)).put("b", c.getLong(2)).put("d", c.getInt(3) == 1).put("l", c.isNull(4) ? "" : c.getString(4)).put("id", c.getLong(5))); }
            } catch (Exception e) { return "[]"; }
            return o.toString();
        }
        @JavascriptInterface public void openEvent(String id, String a, String b) { start(new Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, Long.parseLong(id))).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, Long.parseLong(a)).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, Long.parseLong(b))); }
        @JavascriptInterface public void newEvent(String title, String at) { Intent i = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, title); long t = Long.parseLong(at); if (t > 0) { i.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, t).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, t + 3600000); } start(i); }

        @JavascriptInterface public void remind(String id, String at, String title, String every, boolean timer) { Reminder.set(MainActivity.this, id, Long.parseLong(at), title, every, timer); }
        @JavascriptInterface public void forget(String id) { Reminder.cancel(MainActivity.this, id); }
        @JavascriptInterface public String reminders() { JSONObject o = new JSONObject(); for (Map.Entry<String, ?> e : Reminder.store(MainActivity.this).getAll().entrySet()) { try { o.put(e.getKey(), new JSONObject((String) e.getValue())); } catch (Exception x) { /* skip a damaged entry */ } } return o.toString(); }

        @SuppressLint("MissingPermission")
        @JavascriptInterface public void where(final String id) {
            if (!may("loc")) { place(id, null); return; }
            ui.post(new Runnable() { @Override public void run() {
                final LocationManager m = (LocationManager) getSystemService(LOCATION_SERVICE); Location best = null; List<String> ps = m.getProviders(true);
                try { for (String p : ps) { Location l = m.getLastKnownLocation(p); if (l != null && (best == null || l.getTime() > best.getTime())) { best = l; } } } catch (Exception e) { best = null; }
                if (best != null && System.currentTimeMillis() - best.getTime() < 300000 || ps.isEmpty()) { place(id, best); return; }
                final Location last = best; final boolean[] done = {false}; String p = ps.contains(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER : ps.contains(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER : ps.get(0);
                final LocationListener ll = new LocationListener() { @Override public void onLocationChanged(Location l) { if (!done[0]) { done[0] = true; m.removeUpdates(this); place(id, l); } } @Override public void onProviderDisabled(String s) { } @Override public void onProviderEnabled(String s) { } @Override public void onStatusChanged(String s, int i, Bundle b) { } };
                try { m.requestSingleUpdate(p, ll, Looper.getMainLooper()); } catch (Exception e) { done[0] = true; place(id, last); return; }
                ui.postDelayed(new Runnable() { @Override public void run() { if (!done[0]) { done[0] = true; m.removeUpdates(ll); place(id, last); } } }, 9000);
            } });
        }

        @JavascriptInterface public void media(String op) {
            int k = op.equals("next") ? KeyEvent.KEYCODE_MEDIA_NEXT : op.equals("prev") ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : op.equals("pause") ? KeyEvent.KEYCODE_MEDIA_PAUSE : op.equals("play") ? KeyEvent.KEYCODE_MEDIA_PLAY : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
            AudioManager a = (AudioManager) getSystemService(AUDIO_SERVICE); a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, k)); a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, k));
        }
        @JavascriptInterface public String playing() {
            if (!may("media")) { return ""; }
            try {
                MediaSessionManager m = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
                for (MediaController c : m.getActiveSessions(new ComponentName(MainActivity.this, NowPlaying.class))) {
                    MediaMetadata d = c.getMetadata(); PlaybackState s = c.getPlaybackState(); if (d == null || d.getString(MediaMetadata.METADATA_KEY_TITLE) == null) { continue; } String ar = d.getString(MediaMetadata.METADATA_KEY_ARTIST), app = "";
                    try { app = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(c.getPackageName(), 0)).toString(); } catch (Exception e) { /* the name is only decoration */ }
                    return new JSONObject().put("t", d.getString(MediaMetadata.METADATA_KEY_TITLE)).put("a", ar == null ? "" : ar).put("on", s != null && s.getState() == PlaybackState.STATE_PLAYING).put("app", app).toString();
                }
            } catch (Exception e) { return ""; }
            return "";
        }

        @JavascriptInterface public boolean open(String u) { return go(u); }
        @JavascriptInterface public boolean hasApp(String p) { return getPackageManager().getLaunchIntentForPackage(p) != null; }
        @JavascriptInterface public boolean app(String p) { Intent i = getPackageManager().getLaunchIntentForPackage(p); return i != null && start(i); }
        /** finds an installed app by the name people say */
        @JavascriptInterface public boolean appNamed(String name) {
            String n = name.toLowerCase(Locale.US).trim(); PackageManager pm = getPackageManager(); String part = null; if (n.length() < 2) { return false; }
            for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) { String l = r.loadLabel(pm).toString().toLowerCase(Locale.US); if (l.equals(n)) { return app(r.activityInfo.packageName); } if (part == null && n.length() > 3 && l.contains(n)) { part = r.activityInfo.packageName; } }
            return part != null && app(part);
        }
    }
}
