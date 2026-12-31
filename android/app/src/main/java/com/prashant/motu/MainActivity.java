package com.prashant.motu;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognitionService;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.media.AudioManager;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.SpeechService;
import org.vosk.android.StorageService;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String HOME = "https://appassets.androidplatform.net/assets/index.html";
    private WebView web;
    private android.widget.FrameLayout root;
    private android.widget.LinearLayout viewerBox;
    private WebView viewer;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private SpeechRecognizer sr;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean cont = false, running = false;
    private String lang = "en-US";
    private Model voskModel;
    private SpeechService voskSvc;
    private boolean voskLoading = false;
    private TextToSpeech tts;
    private android.speech.tts.Voice enVoice = null;
    private boolean hiActive = false;
    private boolean ttsOk = false;
    private String ttsEngine = "none";
    private final ArrayList<String> ttsQueue = new ArrayList<String>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        }
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .addPathHandler("/face/", new WebViewAssetLoader.PathHandler() {
                    public WebResourceResponse handle(String path) {
                        try {
                            File f = faceFile();
                            if (!f.isFile()) { return null; }
                            return new WebResourceResponse("image/jpeg", null, new FileInputStream(f));
                        } catch (Exception e) { return null; }
                    }
                })
                .addPathHandler("/photos/", new WebViewAssetLoader.PathHandler() {
                    public WebResourceResponse handle(String path) {
                        try {
                            String n = path.replace("/", "");
                            File f = new File(photoDir(), n);
                            if (!f.isFile()) { return null; }
                            String l = n.toLowerCase(Locale.US);
                            String mime = l.endsWith(".png") ? "image/png" : (l.endsWith(".webp") ? "image/webp" : (l.endsWith(".gif") ? "image/gif" : "image/jpeg"));
                            return new WebResourceResponse(mime, null, new FileInputStream(f));
                        } catch (Exception e) { return null; }
                    }
                }).build();
        initErrLog(); runInit = true;
        live = this;
        new Thread(new Runnable() { public void run() { try { Thread.sleep(1500); } catch (InterruptedException e) { } loadNet(); } }).start();
        web = new WebView(this);
        root = new android.widget.FrameLayout(this);
        root.addView(web, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setBackgroundColor(0xFFeef2ff);
        try { s.setUserAgentString(s.getUserAgentString().replace("; wv", "")); } catch (Exception e) { }
        try { android.webkit.CookieManager.getInstance().setAcceptCookie(true); android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true); } catch (Exception e) { }
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                logErr(Build.VERSION.SDK_INT >= 26 && d != null && d.didCrash() ? "The screen engine crashed; Motu restarted itself" : "The screen engine ran out of memory; Motu restarted itself");
                try { root.removeView(web); web.destroy(); } catch (Exception e) { } web = null;
                recreate(); return true;
            }
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override
            public void onPageStarted(WebView v, String url, android.graphics.Bitmap fav) {
                if (url != null && url.startsWith("motu://")) {
                    v.stopLoading();
                    Uri u = Uri.parse(url); String q = u.getEncodedQuery();
                    v.loadUrl(HOME + (q != null ? "?spcb=" + Uri.encode(q) : ""));
                }
            }
            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, android.webkit.WebResourceError err) {
                Uri u = r.getUrl();
                if (u != null && "motu".equals(u.getScheme())) {
                    String q = u.getEncodedQuery();
                    v.loadUrl(HOME + (q != null ? "?spcb=" + Uri.encode(q) : ""));
                }
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("motu".equals(u.getScheme())) {
                    String q = u.getEncodedQuery();
                    v.loadUrl(HOME + (q != null ? "?spcb=" + Uri.encode(q) : ""));
                    return true;
                }
                if ("appassets.androidplatform.net".equals(u.getHost())) { return false; }
                String hh = u.getHost() == null ? "" : u.getHost();
                if (hh.endsWith("spotify.com") || hh.endsWith("scdn.co") || hh.endsWith("spotifycdn.com") || hh.endsWith("facebook.com") || hh.endsWith("google.com") || hh.endsWith("apple.com")) { return false; }
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) { }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest req) {
                runOnUiThread(new Runnable() { public void run() { req.grant(req.getResources()); } });
            }
        });
        web.addJavascriptInterface(new Bridge(), "MotuNative");
        initTts();
        web.loadUrl(HOME);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        try {
            Uri d = intent.getData();
            if (d != null && "motu".equals(d.getScheme())) {
                String q = d.getEncodedQuery();
                web.loadUrl(HOME + (q != null ? "?spcb=" + Uri.encode(q) : ""));
            }
        } catch (Exception e) { }
    }

    @Override
    public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    public void onBackPressed() {
        if (customView != null) { closeViewerUi(); return; }
        if (viewer != null) { if (viewer.canGoBack()) { viewer.goBack(); } else { closeViewerUi(); } return; }
        if (web != null && web.canGoBack()) { web.goBack(); } else { super.onBackPressed(); }
    }

    @Override
    protected void onDestroy() { if (live == this) { live = null; }
        if (tts != null) { try { tts.shutdown(); } catch (Exception e) { } }
        killRecognizer();
        if (remote != null) { remote.configure(false, ""); }
        super.onDestroy();
    }

    private void js(final String code) {
        runOnUiThread(new Runnable() { public void run() { if (web != null) { web.evaluateJavascript(code, null); } } });
    }

    private void killRecognizer() {
        running = false; cloudRun = false; stopPv();
        Thread ct = cloudTh;
        if (ct != null && ct.isAlive() && Thread.currentThread() != ct) { try { ct.join(600); } catch (Exception e) { } }
        if (voskSvc != null) { try { voskSvc.cancel(); voskSvc.shutdown(); } catch (Exception e) { } voskSvc = null; }
        h.removeCallbacksAndMessages(null);
        if (sr != null) {
            try { sr.setRecognitionListener(null); sr.cancel(); sr.destroy(); } catch (Exception e) { }
            sr = null;
        }
    }

    private void listen() {
        if (!running) { return; }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            running = false; js("window.__motuSR.onerror('not-allowed');window.__motuSR.onend();"); return;
        }
        if (sr == null) {
            ComponentName cn = findService();
            if (cn != null) {
                try { sr = SpeechRecognizer.createSpeechRecognizer(this, cn); } catch (Exception e) { sr = null; }
            }
            if (sr == null && SpeechRecognizer.isRecognitionAvailable(this)) {
                try { sr = SpeechRecognizer.createSpeechRecognizer(this); } catch (Exception e) { sr = null; }
            }
        }
        if (sr == null) { startVosk(); return; }
        sr.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) { js("window.__motuSR.onstart();"); }
            public void onBeginningOfSpeech() { }
            public void onRmsChanged(float v) { }
            public void onBufferReceived(byte[] b) { }
            public void onEndOfSpeech() { }
            public void onEvent(int t, Bundle p) { }
            public void onPartialResults(Bundle p) { emit(p, false); }
            public void onResults(Bundle p) {
                emit(p, true);
                finishOrRestart(300);
            }
            public void onError(int code) {
                if (code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    if (cont && running) { finishOrRestart(300); return; }
                    js("window.__motuSR.onerror('no-speech');");
                } else if (code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                    if (cont && running) { finishOrRestart(1200); return; }
                    js("window.__motuSR.onerror('aborted');");
                } else if (code == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    js("window.__motuSR.onerror('not-allowed');");
                } else if (code == SpeechRecognizer.ERROR_AUDIO) {
                    js("window.__motuSR.onerror('audio-capture');");
                } else if (code == SpeechRecognizer.ERROR_NETWORK || code == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || code == SpeechRecognizer.ERROR_SERVER) {
                    js("window.__motuSR.onerror('network');");
                } else {
                    js("window.__motuSR.onerror('aborted');");
                }
                running = false;
                js("window.__motuSR.onend();");
            }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        try { sr.startListening(i); } catch (Exception e) { running = false; js("window.__motuSR.onerror('aborted');window.__motuSR.onend();"); }
    }

    private void initTts() {
        ttsQueue.clear();
        ttsQueue.add("");
        try {
            List<ResolveInfo> l = getPackageManager().queryIntentServices(new Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0);
            for (ResolveInfo r : l) { if (r.serviceInfo != null) { ttsQueue.add(r.serviceInfo.packageName); } }
        } catch (Exception e) { }
        nextTts();
    }

    private void nextTts() {
        if (ttsQueue.isEmpty()) { ttsOk = false; ttsEngine = "none found"; return; }
        final String eng = ttsQueue.remove(0);
        try {
            tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
                public void onInit(int status) {
                    if (status == TextToSpeech.SUCCESS) {
                        try { tts.setLanguage(Locale.US); } catch (Exception e) { }
                        try {
                            android.speech.tts.Voice best = null;
                            for (android.speech.tts.Voice vv : tts.getVoices()) {
                                if (vv == null || vv.getLocale() == null || !"en".equals(vv.getLocale().getLanguage())) { continue; }
                                if (vv.getFeatures() != null && vv.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) { continue; }
                                if (best == null || vv.getQuality() > best.getQuality()) { best = vv; }
                            }
                            if (best != null) { tts.setVoice(best); enVoice = best; }
                            tts.setSpeechRate(0.92f);
                            tts.setPitch(1.0f);
                        } catch (Exception e) { }
                        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                            public void onStart(String id) { }
                            public void onDone(String id) { js("window.__motuTTS&&window.__motuTTS.done(" + JSONObject.quote(id) + ");"); }
                            public void onError(String id) { js("window.__motuTTS&&window.__motuTTS.done(" + JSONObject.quote(id) + ");"); }
                        });
                        ttsOk = true;
                        ttsEngine = eng.length() == 0 ? "default" : eng;
                    } else {
                        try { tts.shutdown(); } catch (Exception e) { }
                        tts = null; ttsOk = false;
                        runOnUiThread(new Runnable() { public void run() { nextTts(); } });
                    }
                }
            }, eng.length() == 0 ? null : eng);
        } catch (Exception e) { runOnUiThread(new Runnable() { public void run() { nextTts(); } }); }
    }

    private String jsonField(String s, String name) {
        try { return new JSONObject(s).optString(name, ""); } catch (Exception e) { return ""; }
    }

    private void emitText(String t, boolean fin) {
        js("window.__motuSR.onresult(" + JSONObject.quote(t) + "," + fin + ");");
    }

    private void endVosk() {
        running = false;
        final SpeechService svc = voskSvc;
        voskSvc = null;
        if (svc != null) {
            h.post(new Runnable() { public void run() { try { svc.cancel(); svc.shutdown(); } catch (Exception e) { } } });
        }
        js("window.__motuSR.onend();");
    }


    private boolean cloudNoNet() {
        try { android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE); android.net.NetworkInfo ni = cm.getActiveNetworkInfo(); return ni == null || !ni.isConnected(); } catch (Exception e) { return false; }
    }
    private volatile String cloudKey = "";
    private volatile String cloudProv = "openai";
    private volatile String cloudErr = "";
    private volatile boolean cloudRun = false;

    private byte[] wavOf(byte[] pcm) {
        int n = pcm.length;
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + n).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()); b.putInt(36 + n); b.put("WAVE".getBytes()); b.put("fmt ".getBytes()); b.putInt(16); b.putShort((short) 1); b.putShort((short) 1);
        b.putInt(16000); b.putInt(32000); b.putShort((short) 2); b.putShort((short) 16); b.put("data".getBytes()); b.putInt(n); b.put(pcm);
        return b.array();
    }

    private String googleTranscribe(byte[] wav) {
        java.net.HttpURLConnection c = null;
        try {
            c = (java.net.HttpURLConnection) new java.net.URL("https://speech.googleapis.com/v1/speech:recognize?key=" + java.net.URLEncoder.encode(cloudKey, "UTF-8")).openConnection();
            c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(8000); c.setReadTimeout(20000);
            c.setRequestProperty("Content-Type", "application/json");
            JSONObject cfg = new JSONObject();
            cfg.put("encoding", "LINEAR16"); cfg.put("sampleRateHertz", 16000); cfg.put("languageCode", "en-IN"); cfg.put("maxAlternatives", 1);
            org.json.JSONArray ph = new org.json.JSONArray();
            String[] words = {"Motu", "Spotify", "ghazal", "ghazals", "bhajan", "bhajans", "Arijit Singh", "Jagjit Singh", "Lata Mangeshkar", "Kishore Kumar", "Mohammed Rafi", "Atif Aslam", "play ghazal on Spotify", "play bhajan radio", "remind me to", "set an alarm for", "wake me at", "set a timer for", "add to the shopping list", "how is traffic to work", "good night", "good morning", "stop", "next song", "pause"};
            for (String w : words) { ph.put(w); }
            org.json.JSONObject sc = new org.json.JSONObject(); sc.put("phrases", ph); sc.put("boost", 15);
            org.json.JSONArray scs = new org.json.JSONArray(); scs.put(sc); cfg.put("speechContexts", scs);
            JSONObject body = new JSONObject(); body.put("config", cfg);
            JSONObject au = new JSONObject(); au.put("content", android.util.Base64.encodeToString(wav, android.util.Base64.NO_WRAP)); body.put("audio", au);
            java.io.OutputStream o = c.getOutputStream(); o.write(body.toString().getBytes("UTF-8")); o.flush(); o.close();
            int code = c.getResponseCode();
            java.io.InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream(); byte[] buf = new byte[4096]; int r;
            while (in != null && (r = in.read(buf)) > 0) { bo.write(buf, 0, r); }
            String resp = bo.toString("UTF-8");
            if (code >= 200 && code < 300) {
                JSONObject jo = new JSONObject(resp);
                org.json.JSONArray rs = jo.optJSONArray("results");
                if (rs == null || rs.length() == 0) { return ""; }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < rs.length(); i++) { org.json.JSONArray al = rs.getJSONObject(i).optJSONArray("alternatives"); if (al != null && al.length() > 0) { sb.append(al.getJSONObject(0).optString("transcript", "")).append(' '); } }
                return sb.toString().trim();
            }
            String em = "Google speech error " + code;
            try { em = new JSONObject(resp).getJSONObject("error").optString("message", em); } catch (Exception e2) { }
            cloudErr = "HTTP " + code + ": " + em;
            return null;
        } catch (Exception e) { return null; } finally { if (c != null) { c.disconnect(); } }
    }

    private String cloudTranscribe(byte[] wav) { return cloudTranscribe(wav, null); }

    private String cloudTranscribe(byte[] wav, String pr) { return cloudTranscribe(wav, pr, 20000); }

    /** Whisper invents text for noise. Drop results it was itself unsure about. */
    private String confident(String json) {
        try {
            JSONObject o = new JSONObject(json);
            org.json.JSONArray sg = o.optJSONArray("segments");
            if (sg == null || sg.length() == 0) { return o.optString("text", "").trim(); }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < sg.length(); i++) {
                JSONObject g = sg.getJSONObject(i);
                double ns = g.optDouble("no_speech_prob", 0), lp = g.optDouble("avg_logprob", 0), cr = g.optDouble("compression_ratio", 1);
                if ((ns > 0.85 && lp < -1.0) || lp < -1.7 || cr > 2.6) { continue; }
                sb.append(g.optString("text", ""));
            }
            String t = sb.toString().trim();
            String n = t.toLowerCase(Locale.US).replaceAll("[^a-z ]+", "").trim();
            if (n.equals("you") || n.equals("thanks for watching") || n.equals("thank you for watching") || n.startsWith("subtitles by")) { return ""; }
            return t;
        } catch (Exception e) { return json.trim(); }
    }

    private String cloudTranscribe(byte[] wav, String pr, int readMs) { return cloudTranscribe(wav, pr, readMs, false); }
    /** wake check: Latin letters only, and the raw text, since an accented "Motu" always scores low */
    private String cloudTranscribe(byte[] wav, String pr, int readMs, boolean wakeCheck) {
        if ("google".equals(cloudProv)) { return googleTranscribe(wav); }
        if (!"groq".equals(cloudProv)) { return cloudOnce(wav, pr, readMs, wakeCheck, "whisper-1"); }
        if (wakeCheck) {
            String w = cloudOnce(wav, pr, readMs, true, "whisper-large-v3-turbo");
            return w == null && cloudErr.startsWith("HTTP 429") ? cloudOnce(wav, pr, readMs, true, "whisper-large-v3") : w; /* separate free limit */
        }
        /* commands use the most accurate model; the quick one is the spare */
        String t = cloudOnce(wav, pr, readMs, false, "whisper-large-v3");
        return t == null && cloudErr.matches("(?s)HTTP (?:400|404|429|5\\d\\d).*") ? cloudOnce(wav, pr, readMs, false, "whisper-large-v3-turbo") : t;
    }
    /** "en" keeps an Indian accent from being written down in Hindi or Urdu script; "auto" lets Whisper decide */
    private volatile String hearLang = "en";
    private void heardLog(String kind, String text, double level, double room) { js("window.__motuHeard&&window.__motuHeard(" + JSONObject.quote(kind) + "," + JSONObject.quote(text == null ? "" : text) + "," + Math.round(level) + "," + Math.round(room) + ");"); }
    /** Used when the speech service cannot be reached: reads the same recording, so nobody has to repeat it. */
    private String offlineText(byte[] pcm) {
        if (voskModel == null) { return null; }
        Recognizer rec = null;
        try { rec = new Recognizer(voskModel, 16000.0f); rec.acceptWaveForm(pcm, pcm.length); return jsonField(rec.getFinalResult(), "text"); }
        catch (Throwable e) { return null; } finally { if (rec != null) { try { rec.close(); } catch (Throwable e) { } } }
    }
    private String cloudOnce(byte[] wav, String pr, int readMs, boolean wakeCheck, String model) {
        java.net.HttpURLConnection c = null;
        try {
            String bd = "----motu" + System.currentTimeMillis();
            boolean gq = "groq".equals(cloudProv);
            c = (java.net.HttpURLConnection) new java.net.URL(gq ? "https://api.groq.com/openai/v1/audio/transcriptions" : "https://api.openai.com/v1/audio/transcriptions").openConnection();
            c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(Math.min(8000, readMs)); c.setReadTimeout(readMs);
            c.setRequestProperty("Authorization", "Bearer " + cloudKey);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + bd);
            java.io.OutputStream o = c.getOutputStream();
            String prompt = pr != null ? pr : "Motu, Spotify, YouTube, ghazal, bhajan, Bollywood, Punjabi, Arijit Singh, Jagjit Singh, Lata Mangeshkar, Kishore Kumar" + (vocab.length() > 0 ? ", " + vocab : "") + ".";
            String[][] f = {{"model", model}, {"response_format", "verbose_json"}, {"temperature", "0"}, {"prompt", prompt}};
            if (wakeCheck || !"auto".equals(hearLang)) { f = java.util.Arrays.copyOf(f, 5); f[4] = new String[]{"language", "en"}; }
            for (String[] kv : f) { o.write(("--" + bd + "\r\nContent-Disposition: form-data; name=\"" + kv[0] + "\"\r\n\r\n" + kv[1] + "\r\n").getBytes("UTF-8")); }
            o.write(("--" + bd + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.wav\"\r\nContent-Type: audio/wav\r\n\r\n").getBytes());
            o.write(wav); o.write(("\r\n--" + bd + "--\r\n").getBytes()); o.flush(); o.close();
            int code = c.getResponseCode();
            java.io.InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream(); byte[] buf = new byte[4096]; int r;
            while (in != null && (r = in.read(buf)) > 0) { bo.write(buf, 0, r); }
            if (code >= 200 && code < 300) { return wakeCheck ? new JSONObject(bo.toString("UTF-8")).optString("text", "").trim() : confident(bo.toString("UTF-8")); }
            String body = bo.toString("UTF-8"); String em = "";
            try { em = new JSONObject(body).getJSONObject("error").optString("message", ""); } catch (Exception e2) { }
            cloudErr = "HTTP " + code + (em.length() > 0 ? ": " + em : "");
            return null;
        } catch (Exception e) { cloudErr = String.valueOf(e); return null; } finally { if (c != null) { c.disconnect(); } }
    }



    private String pvKey = "";
    private ai.picovoice.porcupine.PorcupineManager pvMgr = null;
    private volatile boolean pvBad = false;

    private boolean hasPvFile() {
        try { String[] l = getAssets().list(""); if (l != null) { for (String s : l) { if ("motu.ppn".equals(s)) { return true; } } } } catch (Exception e) { }
        return false;
    }

    private void stopPv() {
        if (pvMgr != null) {
            try { pvMgr.stop(); } catch (Exception e) { }
            try { pvMgr.delete(); } catch (Exception e) { }
            pvMgr = null;
        }
    }

    private boolean startPv() {
        if (pvKey.length() == 0 || pvBad || !hasPvFile()) { return false; }
        try {
            stopPv();
            pvMgr = new ai.picovoice.porcupine.PorcupineManager.Builder()
                    .setAccessKey(pvKey)
                    .setKeywordPath("motu.ppn")
                    .setSensitivity(0.7f)
                    .build(getApplicationContext(), new ai.picovoice.porcupine.PorcupineManagerCallback() {
                        public void invoke(int keywordIndex) {
                            runOnUiThread(new Runnable() { public void run() {
                                if (!running) { return; }
                                stopPv();
                                js("window.__motuSR.onstart();");
                                emitText("hi motu", true);
                            } });
                        }
                    });
            pvMgr.start();
            js("window.__motuSR.onstart();window.__motuPv&&window.__motuPv(true,'Listening for Hi Motu on this device');");
            return true;
        } catch (Exception e) {
            pvBad = true; stopPv();
            js("window.__motuPv&&window.__motuPv(false," + JSONObject.quote(String.valueOf(e.getMessage())) + ");");
            return false;
        }
    }

    private volatile boolean micBusy = false;
    private volatile Thread cloudTh = null;
    private volatile int cloudGen = 0;
    private volatile long wakeBlockedUntil = 0;
    private volatile boolean wakeTx = false;
    private int wakeReqs = 0; private double wakeSecs = 0; private int wakeDay = -1;

    private void waitMic() {
        long t0 = System.currentTimeMillis();
        while (micBusy && System.currentTimeMillis() - t0 < 1800) { try { Thread.sleep(40); } catch (Exception e) { } }
        micBusy = true;
    }

    private boolean wakeAllowed(double secs) {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int d = cal.get(java.util.Calendar.DAY_OF_YEAR);
        if (d != wakeDay) { wakeDay = d; wakeReqs = 0; wakeSecs = 0; }
        if (wakeReqs >= 1500 || wakeSecs >= 22000) {
            cal.add(java.util.Calendar.DAY_OF_YEAR, 1); cal.set(java.util.Calendar.HOUR_OF_DAY, 0); cal.set(java.util.Calendar.MINUTE, 5);
            wakeBlockedUntil = cal.getTimeInMillis(); return false;
        }
        wakeReqs++; wakeSecs += secs; return true;
    }

    /* ===== on-device wake word (WakeSpotter) ===== */
    private WakeSpotter spotter = null;
    private volatile boolean spotBad = false, wakeMuted = false;
    private volatile long wakeMuteUntil = 0;
    private volatile String wakeMode = "balanced", famWords = "", vocab = "";
    private WakeSpotter.Teacher teacher = null;
    private volatile double ambient = 0;
    private final java.util.ArrayDeque<Long> verifyTimes = new java.util.ArrayDeque<Long>();

    private void wakeLog(String kind, String text) { js("window.__motuWakeLog&&window.__motuWakeLog(" + JSONObject.quote(kind) + "," + JSONObject.quote(text == null ? "" : text) + ");"); }

    /* why the last second opinion could not be had; shown in the listening log */
    private volatile String checkWhy = "";
    private int checkDay = -1, checkCount = 0, checkFails = 0;
    /**
     * Second-opinion budget. Groq's free plan allows 20 a minute and 2,000 a day for this model.
     * TV talk passes the first ear often, so clips that only that ear liked may use part of the
     * budget; clips the stricter ear also liked are nearly always sent.
     */
    private boolean mayVerify(boolean ear) {
        long now = System.currentTimeMillis();
        if (cloudKey.length() == 0) { checkWhy = "no speech key is saved"; return false; }
        if (cloudNoNet()) { checkWhy = "no internet"; return false; }
        if (now < wakeBlockedUntil) { return false; } /* keeps the reason noted when it was paused */
        int d = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR);
        if (d != checkDay) { checkDay = d; checkCount = 0; }
        while (!verifyTimes.isEmpty() && now - verifyTimes.peekFirst() > 3600000L) { verifyTimes.removeFirst(); }
        int lately = 0; for (Long v : verifyTimes) { if (now - v < 60000L) { lately++; } }
        if (lately >= (ear ? 18 : 11) || verifyTimes.size() >= (ear ? 600 : 260) || checkCount >= (ear ? 1900 : 1500)) { checkWhy = "too much talking to check it all"; return false; }
        verifyTimes.addLast(now); checkCount++; return true;
    }
    /** Pauses the second check only when the service really said so, and only as long as needed. */
    private void checkFailed() {
        String e = cloudErr; long now = System.currentTimeMillis(); checkFails++;
        if (e.startsWith("HTTP 401") || e.startsWith("HTTP 403")) { checkWhy = "the speech key was refused"; wakeBlockedUntil = now + 10 * 60000L; }
        else if (e.startsWith("HTTP 429")) { checkWhy = "the speech service's free limit was reached"; wakeBlockedUntil = now + (checkFails > 2 ? 10 * 60000L : 45000L); }
        else if (e.startsWith("HTTP")) { checkWhy = "speech service error " + e.substring(5, Math.min(8, e.length())); }
        else { checkWhy = "the speech service was too slow"; }
    }

    private static byte[] pcmBytes(java.util.List<short[]> l) {
        int n = 0; for (short[] a : l) { n += a.length; }
        byte[] o = new byte[n * 2]; int k = 0;
        for (short[] a : l) { for (short v : a) { o[k++] = (byte) (v & 0xff); o[k++] = (byte) ((v >> 8) & 0xff); } }
        return o;
    }
    private static float[] pcmFloats(java.util.List<short[]> l) {
        int n = 0; for (short[] a : l) { n += a.length; }
        float[] o = new float[n]; int k = 0;
        for (short[] a : l) { for (short v : a) { o[k++] = v / 32768f; } }
        return o;
    }
    private static double rmsOf(short[] a) { double s = 0; for (short v : a) { s += (double) v * v; } return a.length == 0 ? 0 : Math.sqrt(s / a.length); }
    private static short[] readChunk(android.media.AudioRecord ar) {
        short[] b = new short[1600]; int k = 0;
        while (k < b.length) { int n = ar.read(b, k, b.length - k); if (n <= 0) { return null; } k += n; }
        return b;
    }

    /** Teach Motu: record one short clip on its own and learn how it was said. No audio is kept. */
    private void doTeach(final String id) {
        cloudRun = true; final int gen = ++cloudGen;
        new Thread(new Runnable() { public void run() {
            cloudTh = Thread.currentThread(); android.media.AudioRecord ar = null; String out = "{\"err\":\"Could not use the microphone.\"}";
            try {
                loadNet(); if (net == null && spotBad) { throw new RuntimeException("engine"); }
                if (net == null && teacher == null) { teacher = new WakeSpotter.Teacher(getAssets()); }
                waitMic();
                int min = android.media.AudioRecord.getMinBufferSize(16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
                ar = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC, 16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 32000));
                if (ar.getState() != android.media.AudioRecord.STATE_INITIALIZED) { throw new RuntimeException("audio"); }
                ar.startRecording(); js("window.__motuTeach&&window.__motuTeach(" + JSONObject.quote(id) + ",{go:1});");
                java.util.LinkedList<short[]> clip = new java.util.LinkedList<short[]>();
                for (int i = 0; i < 28 && gen == cloudGen; i++) { short[] c = readChunk(ar); if (c != null) { clip.add(c); } }
                ar.stop(); ar.release(); ar = null; micBusy = false;
                if (gen != cloudGen) { return; }
                if (net != null) { out = new JSONObject().put("text", "").put("tokens", "").put("score", net.clip(clip)).toString(); }
                else {
                String[] r = teacher.hear(pcmFloats(clip));
                out = new JSONObject().put("text", r[0]).put("tokens", r[1]).toString(); }
            } catch (Throwable e) { if (spotBad) { out = "{\"err\":\"The on-device wake word is not running on this device.\"}"; } }
            try { if (ar != null) { ar.release(); } } catch (Exception e) { }
            micBusy = false; cloudRun = false;
            js("window.__motuTeach&&window.__motuTeach(" + JSONObject.quote(id) + "," + out + ");");
        } }).start();
    }

    /* ===== problems log: survives a crash ===== */
    private File errFile() { return new File(getFilesDir(), "motu-errors.txt"); }
    private synchronized void logErr(String what) {
        try {
            String w = what.replaceAll("(?:sk|gsk|ghp|github_pat|AIza)[A-Za-z0-9_\\-]{8,}", "[key]").replaceAll("[\\r\\n]+", " | ");
            if (w.length() > 900) { w = w.substring(0, 900); }
            File f = errFile(); if (f.length() > 60000) { File o = new File(getFilesDir(), "motu-errors-old.txt"); o.delete(); f.renameTo(o); }
            java.io.FileWriter fw = new java.io.FileWriter(f, true);
            fw.write(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new java.util.Date()) + "  [" + versionCode() + "] " + w + "\n"); fw.close();
        } catch (Throwable t) { }
    }
    private void initErrLog() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) { logErr("App crash: " + android.util.Log.getStackTraceString(e)); if (prev != null) { prev.uncaughtException(t, e); } }
        });
        /* native crashes and freezes leave no trace of their own, so note an unclean exit */
        android.content.SharedPreferences sp = getSharedPreferences("motu_run", MODE_PRIVATE);
        if (sp.getBoolean("front", false)) { logErr("Motu stopped unexpectedly last time (crash, freeze, power cut or update)"); }
        sp.edit().putBoolean("front", true).apply();
    }

    /* ===== encrypted backup (PBKDF2 + AES-GCM) ===== */
    private static javax.crypto.spec.SecretKeySpec backupKey(String pass, byte[] salt) throws Exception {
        javax.crypto.SecretKeyFactory f = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
        return new javax.crypto.spec.SecretKeySpec(f.generateSecret(new javax.crypto.spec.PBEKeySpec(pass.toCharArray(), salt, 210000, 256)).getEncoded(), "AES");
    }
    static String seal(String text, String pass) throws Exception {
        byte[] salt = new byte[16], iv = new byte[12]; java.security.SecureRandom r = new java.security.SecureRandom(); r.nextBytes(salt); r.nextBytes(iv);
        javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        c.init(javax.crypto.Cipher.ENCRYPT_MODE, backupKey(pass, salt), new javax.crypto.spec.GCMParameterSpec(128, iv));
        byte[] ct = c.doFinal(text.getBytes("UTF-8"));
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(28 + ct.length); b.put(salt).put(iv).put(ct);
        return "MOTU1." + android.util.Base64.encodeToString(b.array(), android.util.Base64.NO_WRAP);
    }
    static String unseal(String blob, String pass) throws Exception {
        blob = blob.trim(); if (!blob.startsWith("MOTU1.")) { throw new Exception("format"); }
        byte[] a = android.util.Base64.decode(blob.substring(6), android.util.Base64.DEFAULT);
        javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        c.init(javax.crypto.Cipher.DECRYPT_MODE, backupKey(pass, java.util.Arrays.copyOfRange(a, 0, 16)), new javax.crypto.spec.GCMParameterSpec(128, java.util.Arrays.copyOfRange(a, 16, 28)));
        return new String(c.doFinal(a, 28, a.length - 28), "UTF-8");
    }

    /* ===== calendar feed: download and keep only what can still matter ===== */
    private void doFetchIcs(String url, String id) {
        int st = 0; String text = "";
        try {
            url = url.trim().replaceFirst("(?i)^webcal://", "https://");
            if (!url.toLowerCase(Locale.US).startsWith("https://")) { throw new Exception("https"); }
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(12000); c.setReadTimeout(30000); c.setRequestProperty("User-Agent", "Motu");
            st = c.getResponseCode();
            if (st == 200) { text = IcsTrim.trim(new java.io.InputStreamReader(c.getInputStream(), "UTF-8"), System.currentTimeMillis()); }
        } catch (Throwable e) { st = 0; text = ""; }
        js("window.__motuHttp&&window.__motuHttp(" + JSONObject.quote(id) + "," + st + "," + JSONObject.quote(text) + ");");
    }

    /* ===== the detector trained for "Hi Motu" ===== */
    private WakeNet net = null;
    private boolean netBad = false;
    private volatile float taught = 0; /* how strongly this family's own calls score; 0 = not taught */
    /** A native crash cannot be caught, so after two unfinished starts the older listener is used until the next update. */
    private synchronized void loadNet() {
        if (net != null || netBad) { return; }
        android.content.SharedPreferences sp = getSharedPreferences("motu_net", MODE_PRIVATE); String ver = "t" + versionCode(); int tries = sp.getInt(ver, 0);
        if (tries >= 2) { netBad = true; logErr("The trained wake word is off after failed starts"); return; }
        sp.edit().clear().putInt(ver, tries + 1).commit();
        try {
            WakeNet.Files fs = new WakeNet.Files() { public java.io.InputStream open(String f) throws java.io.IOException { return getAssets().open(f); } };
            WakeNet n = new WakeNet(fs); long t0 = System.nanoTime(); float[] r = n.selfTest(fs); long ms = (System.nanoTime() - t0) / 1000000;
            android.util.Log.i("MotuWake", "self-test yes=" + r[0] + " no=" + r[1] + " ms=" + ms);
            if (r[0] > 0.8f && r[1] < 0.3f) { net = n; } else { netBad = true; logErr("The trained wake word gave wrong results: " + r[0] + ", " + r[1]); }
        } catch (Throwable t) { netBad = true; android.util.Log.e("MotuWake", "could not start", t); logErr("The trained wake word could not start: " + t); }
        sp.edit().clear().commit();
    }
    private void loadSpotter() throws Exception {
        if (spotter != null) { return; }
        /* same guard for the older listener */
        android.content.SharedPreferences sp = getSharedPreferences("motu_wake", MODE_PRIVATE);
        String ver = "t" + getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        int tries = sp.getInt(ver, 0);
        if (tries >= 2) { spotBad = true; wakeLog("engine", "On-device wake word is off after a failed start"); throw new RuntimeException("spotter"); }
        sp.edit().clear().putInt(ver, tries + 1).commit();
        try { WakeSpotter ws = new WakeSpotter(getAssets()); ws.feed(new float[16000]); ws.confirm(new float[16000]); spotter = ws; sp.edit().clear().commit(); }
        catch (Throwable t) { spotBad = true; sp.edit().clear().commit(); wakeLog("engine", "On-device wake word could not start: " + t); throw new RuntimeException("spotter"); }
    }
    private float ask() { float b = "easy".equals(wakeMode) ? 0.15f : "strict".equals(wakeMode) ? 0.5f : 0.25f; return taught > 0 ? Math.max(0.1f, Math.min(b, taught * 0.7f)) : b; }
    private float sure() { float b = "easy".equals(wakeMode) ? 0.75f : "strict".equals(wakeMode) ? 9f : 0.9f; return taught > 0 && b < 1 ? Math.max(0.7f, Math.min(b, taught)) : b; }
    private float alone() { float b = "easy".equals(wakeMode) ? 0.5f : "strict".equals(wakeMode) ? 0.93f : 0.7f; return taught > 0 ? Math.max(0.45f, Math.min(b, taught * 0.9f)) : b; }
    /** People pause before they call; a TV that keeps talking does not. */
    private static boolean afterPause(java.util.List<short[]> ring) {
        int n = ring.size(); if (n < 20) { return true; }
        double loud = 0; double[] pre = new double[8]; int i = 0, k = 0;
        for (short[] c : ring) { double r = rmsOf(c); if (i >= n - 14) { loud = Math.max(loud, r); } else if (i >= n - 22 && k < 8) { pre[k++] = r; } i++; }
        if (k == 0) { return true; } double[] p = java.util.Arrays.copyOf(pre, k); java.util.Arrays.sort(p); return p[k / 2] < loud * 0.25;
    }
    private static String pct(float p) { return Math.round(p * 100) + "% sure"; }

    private void spotWake() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { listen(); return; }
        cloudRun = true;
        final int gen = ++cloudGen;
        new Thread(new Runnable() { public void run() {
            cloudTh = Thread.currentThread();
            android.media.AudioRecord ar = null;
            boolean fail = false;
            try {
                waitMic();
                if (gen != cloudGen) { micBusy = false; return; }
                loadNet();
                if (net == null) { loadSpotter(); spotter.setWords(famWords); spotter.reset(); } else { net.reset(); }
                int min = android.media.AudioRecord.getMinBufferSize(16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
                /* 8 s buffer: nothing the person says is lost while a clip is being checked */
                ar = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC, 16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 256000));
                if (ar.getState() != android.media.AudioRecord.STATE_INITIALIZED) { throw new RuntimeException("audio"); }
                ar.startRecording();
                if (gen == cloudGen) { js("window.__motuSR.onstart();"); wakeLog("engine", "ok"); }
                java.util.LinkedList<short[]> ring = new java.util.LinkedList<short[]>();
                boolean wasMuted = false; long coolUntil = 0; int bad = 0;
                while (cloudRun && running && gen == cloudGen) {
                    short[] c = readChunk(ar);
                    if (c == null) { if (++bad > 20) { throw new RuntimeException("audio"); } Thread.sleep(50); continue; }
                    bad = 0;
                    long now = System.currentTimeMillis();
                    if (wakeMuted || now < wakeMuteUntil) { wasMuted = true; continue; }
                    if (wasMuted) { wasMuted = false; ring.clear(); earReset(); }
                    double r = rmsOf(c); ambient = ambient <= 0 ? r : (r < ambient ? ambient * 0.9 + r * 0.1 : ambient * 0.985 + r * 0.015);
                    ring.add(c); if (ring.size() > 28) { ring.removeFirst(); }
                    String hit = ""; float pk = 0;
                    if (net != null) { pk = net.feed(c); if (pk > ask()) { hit = "HI_MOTU"; } } else { hit = spotter.feed(pcmFloats(java.util.Collections.singletonList(c))); }
                    if (hit.length() == 0 || now < coolUntil) { continue; }
                    coolUntil = now + 1500;
                    java.util.LinkedList<short[]> after = new java.util.LinkedList<short[]>();
                    for (int i = 0; i < 3 && cloudRun && gen == cloudGen && !(net != null && pk > sure() && afterPause(ring)); i++) { short[] d = readChunk(ar); if (d != null) { ring.add(d); after.add(d); if (net != null) { pk = Math.max(pk, net.feed(d)); } } }
                    if (!cloudRun || !running || gen != cloudGen) { break; }
                    boolean ok, ear; String how, t = null; float[] clip = null;
                    if (net != null && pk > sure() && afterPause(ring)) { ok = true; how = pct(pk); }
                    else {
                        /* not certain, or in the middle of other talk: the speech service gets a say */
                        if (net != null) { ear = pk > 0.5f; } else { clip = pcmFloats(ring); ear = spotter.confirm(clip); }
                        if (mayVerify(ear)) {
                            t = cloudTranscribe(wavOf(SpeechGate.louder(pcmBytes(ring))), "A quiet conversation at home.", 4000, true);
                            if (t == null) { checkFailed(); } else { checkFails = 0; }
                        }
                        if (net != null) {
                            ok = t != null ? WakeSpotter.agreed(t, pk, "easy".equals(wakeMode)) : pk > alone();
                            how = ok ? pct(pk) + (t != null ? ", checked" : "") : (t == null ? "only " + pct(pk) + ". Second check skipped: " + checkWhy : (t.length() > 0 ? t : "no clear words") + " (" + pct(pk) + ")");
                        } else if (t != null) {
                            ok = WakeSpotter.called(t, ear) || ("easy".equals(wakeMode) && WakeSpotter.soundsLikeMotu(t));
                            if ("strict".equals(wakeMode)) { ok = ok && ear; }
                            how = ok ? "checked" : (t.length() > 0 ? t : "no clear words");
                        } else {
                            ok = ear && ("easy".equals(wakeMode) || spotter.confirmAlone(clip, "strict".equals(wakeMode))); how = ok ? "clear" : "not clear enough. Second check skipped: " + checkWhy;
                        }
                    }
                    if (!cloudRun || !running || gen != cloudGen) { break; }
                    if (wakeMuted) { continue; }
                    if (!ok) { wakeLog("ignored", how); ring.clear(); earReset(); continue; }
                    wakeLog("woke", how);
                    js("window.__motuWakeHit&&window.__motuWakeHit();");
                    String cmd = cloudKey.length() > 0 && !cloudNoNet() ? sameBreath(ar, after, gen) : "";
                    if (!cloudRun || !running || gen != cloudGen) { break; }
                    emitText(WakeSpotter.greeting(hit) + (cmd.length() > 0 ? " " + cmd : ""), true);
                    ring.clear(); earReset(); coolUntil = System.currentTimeMillis() + 1500;
                }
            } catch (Throwable e) { fail = true; }
            try { if (ar != null) { try { ar.stop(); } catch (Exception e3) { } ar.release(); } } catch (Exception e2) { }
            micBusy = false;
            if (fail && gen == cloudGen) { cloudRun = false; h.postDelayed(new Runnable() { public void run() { if (running) { startWakeEngine(); } } }, 1500); }
        } }).start();
    }

    private void earReset() { if (net != null) { net.reset(); } else if (spotter != null) { spotter.reset(); } }

    /** "Hi Motu play some ghazals" in one go: if the person keeps talking, take that as the command. */
    private String sameBreath(android.media.AudioRecord ar, java.util.List<short[]> after, int gen) {
        java.util.LinkedList<short[]> clip = new java.util.LinkedList<short[]>(after);
        SpeechGate g = new SpeechGate(ambient, 0, 13);
        for (short[] a : after) { g.feed(rmsOf(a)); }
        while (cloudRun && running && gen == cloudGen && g.state != SpeechGate.DONE && g.state != SpeechGate.NONE) {
            short[] c = readChunk(ar); if (c == null) { break; }
            clip.add(c); g.feed(rmsOf(c));
        }
        if (g.state != SpeechGate.DONE || g.unsure || g.voiced < 5 || !cloudRun || gen != cloudGen) { return ""; }
        byte[] pcm = SpeechGate.louder(pcmBytes(clip));
        String t = cloudTranscribe(wavOf(pcm), null, 10000);
        if (t == null) { heardLog("error", cloudErr, g.peak, g.noise); t = offlineText(pcm); if (t == null) { return ""; } }
        heardLog(t.trim().length() > 0 ? "heard" : "unclear", t.trim(), g.peak, g.noise);
        t = t.trim();
        /* the tail of the wake phrase can leak in */
        t = t.replaceFirst("(?i)^(?:(?:hi|hey|hello)[ ,]+)?(?:motu|moto|matu|to|too|two|tu)[ ,.!]+", "").trim();
        return t.length() < 3 ? "" : t;
    }

    private void startWakeEngine() {
        if (startPv()) { return; }
        if (!spotBad) { spotWake(); return; }
        if (cloudKey.length() > 0 && !cloudNoNet() && System.currentTimeMillis() > wakeBlockedUntil) { cloudWake(); return; }
        listen();
    }

    private void cloudWake() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { listen(); return; }
        cloudRun = true;
        final int gen = ++cloudGen;
        new Thread(new Runnable() { public void run() {
            cloudTh = Thread.currentThread();
            android.media.AudioRecord ar = null;
            boolean fail = false;
            try {
                waitMic();
                if (gen != cloudGen) { micBusy = false; return; }
                int min = android.media.AudioRecord.getMinBufferSize(16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
                ar = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC, 16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 8192));
                if (ar.getState() != android.media.AudioRecord.STATE_INITIALIZED) { throw new RuntimeException("audio"); }
                ar.startRecording();
                if (gen == cloudGen) { js("window.__motuSR.onstart();"); }
                short[] chunk = new short[1600];
                java.io.ByteArrayOutputStream pcm = new java.io.ByteArrayOutputStream();
                java.util.LinkedList<byte[]> pre = new java.util.LinkedList<byte[]>();
                double floor = -1; boolean speech = false; int loud = 0; long startV = 0, lastV = 0;
                while (cloudRun && running && gen == cloudGen) {
                    int n = ar.read(chunk, 0, chunk.length); if (n <= 0) { continue; }
                    double sum = 0; for (int i = 0; i < n; i++) { sum += (double) chunk[i] * chunk[i]; }
                    double rms = Math.sqrt(sum / n);
                    byte[] bytes = new byte[n * 2]; for (int i = 0; i < n; i++) { bytes[i * 2] = (byte) (chunk[i] & 0xff); bytes[i * 2 + 1] = (byte) ((chunk[i] >> 8) & 0xff); }
                    long now = System.currentTimeMillis();
                    if (floor < 0) { floor = rms; }
                    double thr = Math.max(1500, floor * 3.5);
                    if (!speech) {
                        floor = floor * 0.96 + rms * 0.04;
                        pre.add(bytes); if (pre.size() > 3) { pre.removeFirst(); }
                        if (rms > thr) { loud++; } else { loud = 0; }
                        if (loud >= 2) { speech = true; startV = now; lastV = now; for (byte[] b : pre) { pcm.write(b, 0, b.length); } pre.clear(); }
                    } else {
                        pcm.write(bytes, 0, bytes.length);
                        if (rms > thr * 0.7) { lastV = now; }
                        if (now - lastV > 700 || now - startV > 4500) {
                            final byte[] seg = pcm.toByteArray(); pcm.reset(); speech = false; loud = 0;
                            double secs = seg.length / 32000.0;
                            if (secs >= 0.8 && secs <= 4.2 && !wakeTx) {
                                if (!wakeAllowed(secs)) { fail = true; break; }
                                wakeTx = true;
                                new Thread(new Runnable() { public void run() {
                                    String t = null;
                                    try { t = cloudTranscribe(wavOf(seg), "A quiet conversation at home."); } catch (Exception e) { }
                                    wakeTx = false;
                                    if (gen != cloudGen || !running) { return; }
                                    if (t == null) {
                                        if (cloudErr.startsWith("HTTP 429") || cloudErr.startsWith("HTTP 401") || cloudErr.startsWith("HTTP 403")) { wakeBlockedUntil = System.currentTimeMillis() + 20 * 60000; cloudRun = false; h.postDelayed(new Runnable() { public void run() { if (running) { listen(); } } }, 600); }
                                        js("window.__motuStt&&window.__motuStt('wake',false," + JSONObject.quote(cloudErr) + ");");
                                    } else if (t.length() > 0 && t.toLowerCase().matches("(?s).*(mo+h?[ \\-]?[td]{1,2}h?[ou]{1,2}|mutu|mhotu).*")) { emitText(t, true); }
                                } }).start();
                            }
                        }
                    }
                }
            } catch (Exception e) { fail = true; }
            try { if (ar != null) { try { ar.stop(); } catch (Exception e3) { } ar.release(); } } catch (Exception e2) { }
            micBusy = false;
            if (fail && gen == cloudGen) { cloudRun = false; h.postDelayed(new Runnable() { public void run() { if (running) { listen(); } } }, 600); }
        } }).start();
    }

    private void cloudListen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { running = false; js("window.__motuSR.onerror('not-allowed');window.__motuSR.onend();"); return; }
        cloudRun = true;
        final int mygen = ++cloudGen;
        new Thread(new Runnable() { public void run() {
            cloudTh = Thread.currentThread();
            android.media.AudioRecord ar = null;
            boolean fell = false;
            try {
                waitMic();
                if (mygen != cloudGen) { micBusy = false; return; }
                int min = android.media.AudioRecord.getMinBufferSize(16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
                ar = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC, 16000, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 64000));
                if (ar.getState() != android.media.AudioRecord.STATE_INITIALIZED) { throw new RuntimeException("audio"); }
                ar.startRecording();
                js("window.__motuSR.onstart();");
                java.io.ByteArrayOutputStream pcm = new java.io.ByteArrayOutputStream();
                java.util.LinkedList<byte[]> pre = new java.util.LinkedList<byte[]>();
                /* the first 0.3 s only holds Motu's own tone */
                SpeechGate g = new SpeechGate(ambient, 3, 80);
                boolean speech = false; int bad = 0;
                while (cloudRun && running && mygen == cloudGen) {
                    short[] c = readChunk(ar);
                    if (c == null) { if (++bad > 20) { throw new RuntimeException("audio"); } Thread.sleep(50); continue; }
                    byte[] bytes = pcmBytes(java.util.Collections.singletonList(c));
                    int st = g.feed(rmsOf(c));
                    if (st == SpeechGate.TALK && !speech) { speech = true; js("var hh=document.getElementById('heard');if(hh){hh.textContent='I can hear you...';}"); }
                    pre.add(bytes); if (!speech && pre.size() > 85) { pre.removeFirst(); }
                    if (st == SpeechGate.WAIT && speech) { speech = false; }
                    if (st == SpeechGate.DONE || st == SpeechGate.NONE) { break; }
                }
                for (byte[] b : pre) { pcm.write(b, 0, b.length); }
                try { ar.stop(); } catch (Exception e) { }
                ar.release(); ar = null; micBusy = false;
                if (!cloudRun || !running || mygen != cloudGen) { return; }
                if (g.state != SpeechGate.DONE) { heardLog("quiet", "", g.peak, g.noise); cloudRun = false; running = false; js("window.__motuSR.onerror('no-speech');window.__motuSR.onend();"); return; }
                js("var hh=document.getElementById('heard');if(hh){hh.textContent='Thinking...';}");
                byte[] clip = SpeechGate.louder(pcm.toByteArray());
                String txt = cloudTranscribe(wavOf(clip), null, 12000);
                if (!cloudRun) { return; }
                cloudRun = false;
                js("window.__motuStt&&window.__motuStt(" + JSONObject.quote(cloudProv) + "," + (txt != null) + "," + JSONObject.quote(txt == null ? cloudErr : "") + ");");
                if (txt == null) { heardLog("error", cloudErr, g.peak, g.noise); String off = offlineText(clip); if (off != null && off.length() > 0) { txt = off; } }
                if (txt == null) { fell = true; }
                else {
                    running = false;
                    heardLog(txt.length() > 0 ? "heard" : "unclear", txt, g.peak, g.noise);
                    if (txt.length() > 0) { emitText(txt, true); } else { js("window.__motuSR.onerror('" + (g.unsure ? "no-speech" : "unclear") + "');"); }
                    js("window.__motuSR.onend();"); return;
                }
            } catch (Exception e) {
                cloudRun = false; try { if (ar != null) { ar.release(); } } catch (Exception e2) { }
                micBusy = false; fell = true;
            }
            if (fell) {
                js("var hh=document.getElementById('heard');if(hh){hh.textContent='Smart listening failed, using offline voice.';}");
                runOnUiThread(new Runnable() { public void run() { if (running) { startVosk(); } } });
            }
        } }).start();
    }

    private void startVosk() {
        if (voskModel == null) {
            if (voskLoading) { return; }
            voskLoading = true;
            js("var hh=document.getElementById('heard');if(hh){hh.textContent='Preparing offline voice (first time only)...';}");
            StorageService.unpack(this, "model-en-us", "model",
                new StorageService.Callback<Model>() {
                    public void onComplete(Model m) { voskModel = m; voskLoading = false; if (running) { beginVosk(); } }
                },
                new StorageService.Callback<IOException>() {
                    public void onComplete(IOException e) { voskLoading = false; fallbackActivity(); }
                });
            return;
        }
        beginVosk();
    }


    private String wakeGrammar() {
        String[] greet = {"hi", "hey", "hello", "ok", "okay", "namaste", "good morning", "gud morning", "good afternoon", "good evening", "high", "hay"};
        String[] vari = {"moto", "motto", "mo to", "mo too", "mo tu", "mo toe", "motu", "modu", "moodu", "mootu", "mothu", "mo thu", "mottu"};
        String[] decoy = {"hi there", "hey there", "hello there", "hi mom", "hey mom", "hi mommy", "hi dad", "hi baby", "hey baby", "hi buddy", "good morning", "good night", "good evening", "good afternoon", "how are you", "what is that", "what are you doing", "come here", "let us go", "thank you", "i love you", "no no no", "yes please", "okay then", "all right", "not now", "play", "stop", "music", "the", "and", "you", "what", "why", "who", "where", "when", "that", "this", "is", "it", "to", "more", "motor", "mother", "mode", "mood", "moon", "most", "mom", "mama", "papa", "daddy", "baby", "water", "food", "milk", "tv", "phone", "door", "car", "bye", "wow", "oh", "uh", "um", "yeah", "yes", "no", "please", "sorry", "look", "see", "come", "go", "want", "give", "take", "eat", "drink", "sleep", "wake up", "sit down", "clean up", "i do not know", "let me see", "just a minute", "one two three", "turn it off", "turn it on", "louder", "quieter", "hot", "cold", "big", "small", "red", "blue", "mickey", "movie", "motion", "moment", "monday", "morning", "money", "monkey", "mouth", "mouse", "move", "much", "mud", "mug", "mute", "motel", "mojo", "mocha", "model", "modem", "module"};
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (String g : greet) { for (String v : vari) { if (!first) { sb.append(", "); } first = false; sb.append("\"").append(g).append(' ').append(v).append("\""); } }
        for (String d : decoy) { sb.append(", \"").append(d).append("\""); }
        sb.append(", \"[unk]\"]");
        return sb.toString();
    }

    private void beginVosk() {
        final boolean c = cont;
        try {
            Recognizer rec;
            if (c) {
                rec = new Recognizer(voskModel, 16000.0f, wakeGrammar());
            } else {
                rec = new Recognizer(voskModel, 16000.0f);
            }
            voskSvc = new SpeechService(rec, 16000.0f);
            org.vosk.android.RecognitionListener l = new org.vosk.android.RecognitionListener() {
                public void onPartialResult(String hyp) {
                    String t = jsonField(hyp, "partial");
                    if (t.length() > 0) { emitText(t, false); }
                }
                public void onResult(String hyp) {
                    String t = jsonField(hyp, "text");
                    if (t.length() == 0) { return; }
                    emitText(t, true);
                    if (!c) { endVosk(); }
                }
                public void onFinalResult(String hyp) {
                    String t = jsonField(hyp, "text");
                    if (t.length() > 0 && running) { emitText(t, true); }
                    endVosk();
                }
                public void onError(Exception e) { js("window.__motuSR.onerror('audio-capture');"); endVosk(); }
                public void onTimeout() { js("window.__motuSR.onerror('no-speech');"); endVosk(); }
            };
            js("window.__motuSR.onstart();");
            if (c) { voskSvc.startListening(l); } else { voskSvc.startListening(l, 9000); }
        } catch (IOException e) {
            voskSvc = null;
            fallbackActivity();
        }
    }

    private ComponentName findService() {
        try {
            List<ResolveInfo> l = getPackageManager().queryIntentServices(new Intent(RecognitionService.SERVICE_INTERFACE), 0);
            ComponentName any = null;
            for (ResolveInfo r : l) {
                if (r.serviceInfo == null) { continue; }
                ComponentName c = new ComponentName(r.serviceInfo.packageName, r.serviceInfo.name);
                if (r.serviceInfo.packageName.contains("google")) { return c; }
                if (any == null) { any = c; }
            }
            return any;
        } catch (Exception e) { return null; }
    }

    private Intent speechIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        return i;
    }

    private void fallbackActivity() {
        Intent i = speechIntent();
        if (!cont && i.resolveActivity(getPackageManager()) != null) {
            try {
                js("window.__motuSR.onstart();");
                startActivityForResult(i, 77);
                return;
            } catch (Exception e) { }
        }
        running = false;
        js("window.__motuSR.onerror('service-not-allowed');window.__motuSR.onend();");
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 78) { importPicked(res, data); return; }
        if (req == 79) { importFace(res, data); return; }
        if (req != 77) { return; }
        running = false;
        if (res == RESULT_OK && data != null) {
            ArrayList<String> l = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (l != null && l.size() > 0) { js("window.__motuSR.onresult(" + JSONObject.quote(l.get(0)) + ",true);"); }
        }
        js("window.__motuSR.onend();");
    }

    private void finishOrRestart(long delay) {
        if (cont && running) {
            h.postDelayed(new Runnable() { public void run() { listen(); } }, delay);
        } else {
            running = false;
            js("window.__motuSR.onend();");
        }
    }

    private void emit(Bundle p, boolean fin) {
        ArrayList<String> l = p.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (l != null && l.size() > 0) {
            js("window.__motuSR.onresult(" + JSONObject.quote(l.get(0)) + "," + fin + ");");
        }
    }


    private File faceFile() {
        File d = getExternalFilesDir(null);
        if (d == null) { d = getFilesDir(); }
        return new File(d, "face.jpg");
    }

    private void importFace(int res, final Intent data) {
        if (res != RESULT_OK || data == null || data.getData() == null) { js("window.__motuFace&&window.__motuFace.done(false);"); return; }
        final Uri u = data.getData();
        new Thread(new Runnable() { public void run() {
            boolean ok = false;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                InputStream in = getContentResolver().openInputStream(u);
                BitmapFactory.decodeStream(in, null, o); in.close();
                int k = 1;
                while (o.outWidth / (k * 2) >= 1000 && o.outHeight / (k * 2) >= 1000) { k *= 2; }
                o = new BitmapFactory.Options(); o.inSampleSize = k;
                in = getContentResolver().openInputStream(u);
                Bitmap b = BitmapFactory.decodeStream(in, null, o); in.close();
                if (b != null) {
                    int rot = 0;
                    try {
                        InputStream in2 = getContentResolver().openInputStream(u);
                        android.media.ExifInterface ex = new android.media.ExifInterface(in2);
                        int ori = ex.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1);
                        if (ori == 6) { rot = 90; } else if (ori == 3) { rot = 180; } else if (ori == 8) { rot = 270; }
                        in2.close();
                    } catch (Throwable e) { }
                    if (rot != 0) {
                        android.graphics.Matrix m = new android.graphics.Matrix(); m.postRotate(rot);
                        b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
                    }
                    int side = Math.min(b.getWidth(), b.getHeight());
                    int x0 = (b.getWidth() - side) / 2, y0 = Math.max(0, (b.getHeight() - side) / 3);
                    if (y0 + side > b.getHeight()) { y0 = b.getHeight() - side; }
                    Bitmap sq = Bitmap.createBitmap(b, x0, y0, side, side);
                    Bitmap sm = Bitmap.createScaledBitmap(sq, 512, 512, true);
                    OutputStream out = new FileOutputStream(faceFile());
                    sm.compress(Bitmap.CompressFormat.JPEG, 90, out); out.close();
                    ok = true;
                }
            } catch (Throwable e) { ok = false; }
            js("window.__motuFace&&window.__motuFace.done(" + ok + ");");
        } }).start();
    }

    private File photoDir() {
        File d = getExternalFilesDir("photos");
        if (d == null) { d = new File(getFilesDir(), "photos"); }
        if (!d.exists()) { d.mkdirs(); }
        return d;
    }

    private void importPicked(int res, final Intent data) {
        if (res != RESULT_OK || data == null) { js("window.__motuPhotos&&window.__motuPhotos.done(0);"); return; }
        final ArrayList<Uri> uris = new ArrayList<Uri>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) { uris.add(data.getClipData().getItemAt(i).getUri()); }
        } else if (data.getData() != null) { uris.add(data.getData()); }
        new Thread(new Runnable() { public void run() {
            int n = 0;
            for (Uri u : uris) {
                try {
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    InputStream in = getContentResolver().openInputStream(u);
                    BitmapFactory.decodeStream(in, null, o); in.close();
                    int k = 1;
                    while (o.outWidth / (k * 2) >= 1600 || o.outHeight / (k * 2) >= 1600) { k *= 2; }
                    o = new BitmapFactory.Options(); o.inSampleSize = k;
                    in = getContentResolver().openInputStream(u);
                    Bitmap b = BitmapFactory.decodeStream(in, null, o); in.close();
                    if (b == null) { continue; }
                    File f = new File(photoDir(), "p" + System.currentTimeMillis() + "_" + n + ".jpg");
                    OutputStream out = new FileOutputStream(f);
                    b.compress(Bitmap.CompressFormat.JPEG, 86, out); out.close(); b.recycle();
                    n++;
                } catch (Throwable e) { }
            }
            js("window.__motuPhotos&&window.__motuPhotos.done(" + n + ");");
        } }).start();
    }

    private SharedPreferences prefs() { return getSharedPreferences("motu", Context.MODE_PRIVATE); }

    private int versionCode() {
        try { PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0); return pi.versionCode; } catch (Exception e) { return 0; }
    }

    private String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int r; long tot = 0;
        while ((r = in.read(buf)) > 0 && tot < 3000000) { bo.write(buf, 0, r); tot += r; }
        return bo.toString("UTF-8");
    }

    private void updateJs(String fn, String jsonArg) { js("window.__motuUpd&&window.__motuUpd." + fn + "(" + jsonArg + ");"); }

    private String updTok() { return getSharedPreferences("motu_upd", MODE_PRIVATE).getString("t", ""); }

    private void doCheckUpdate() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com/repos/prashanttanushka2-prog/ios-widget/releases/tags/latest").openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(15000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "Motu");
            String tok = updTok(); if (tok.length() > 0) { c.setRequestProperty("Authorization", "Bearer " + tok); }
            int code = c.getResponseCode();
            if (code != 200) { updateJs("error", JSONObject.quote(code == 401 ? "The update token was rejected or has expired. Add a new one." : code == 404 ? (tok.length() > 0 ? "The update token cannot see the repository." : "The repository is private. Add an update token below.") : "GitHub answered " + code)); return; }
            JSONObject j = new JSONObject(readAll(c.getInputStream()));
            String body = j.optString("body", "");
            int latest = 0;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Build (\\d+)").matcher(body);
            if (m.find()) { latest = Integer.parseInt(m.group(1)); }
            String url = "";
            JSONArray as = j.optJSONArray("assets");
            if (as != null) { for (int i = 0; i < as.length(); i++) { JSONObject a = as.getJSONObject(i); if (a.optString("name").endsWith(".apk")) { url = tok.length() > 0 ? a.optString("url") : a.optString("browser_download_url"); } } }
            JSONObject out = new JSONObject();
            out.put("current", versionCode()); out.put("latest", latest); out.put("url", url);
            updateJs("info", out.toString());
        } catch (Throwable e) { updateJs("error", JSONObject.quote("Could not reach GitHub (" + e.getClass().getSimpleName() + ")")); }
    }

    /* Install-screen launcher. Some devices (the Portal) silently drop the first request, so we watch for Motu losing focus and retry. */
    private volatile boolean upPaused = false;
    /** true while this copy of Motu is running, so the daily alarm only opens it when it is not */
    static volatile MainActivity live = null;
    void dailyDue() { js("window.__motuDaily&&window.__motuDaily()"); }
    @Override protected void onPause() { upPaused = true; super.onPause(); }
    @Override protected void onStop() { getSharedPreferences("motu_run", MODE_PRIVATE).edit().putBoolean("front", false).apply(); super.onStop(); }
    @Override protected void onStart() { super.onStart(); if (runInit) { getSharedPreferences("motu_run", MODE_PRIVATE).edit().putBoolean("front", true).apply(); } }
    private boolean runInit = false;

    private void launchInstall(final File apk, final int attempt) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                updateJs("error", JSONObject.quote("Allow installs from this app in the screen that just opened, then tap Install update again."));
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                return;
            }
            Uri u = androidx.core.content.FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".files", apk);
            Intent i = new Intent(attempt == 0 ? Intent.ACTION_VIEW : Intent.ACTION_INSTALL_PACKAGE);
            i.setDataAndType(u, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            if (attempt > 0) { i.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true); }
            upPaused = false;
            startActivity(i);
            updateJs("installing", "0");
            if (attempt < 2) {
                final int next = attempt + 1;
                getWindow().getDecorView().postDelayed(new Runnable() { public void run() {
                    if (!upPaused) { updateJs("installing", "1"); launchInstall(apk, next); }
                } }, 3500);
            }
        } catch (Throwable e) { updateJs("error", JSONObject.quote("This device has no installer screen. Run: adb install -r Motu.apk (" + e.getClass().getSimpleName() + ")")); }
    }

    private void doInstallUpdate(String url) {
        try {
            File dir = getExternalFilesDir("update");
            if (dir == null) { dir = new File(getCacheDir(), "update"); }
            dir.mkdirs();
            final File apk = new File(dir, "Motu-update.apk");
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "Motu");
            if (url.startsWith("https://api.github.com/")) {
                /* private repo: GitHub answers with a short-lived link; the token must not follow it there */
                c.setInstanceFollowRedirects(false); c.setRequestProperty("Accept", "application/octet-stream");
                String tok = updTok(); if (tok.length() > 0) { c.setRequestProperty("Authorization", "Bearer " + tok); }
                int rc = c.getResponseCode();
                if (rc >= 300 && rc < 400) { String to = c.getHeaderField("Location"); c.disconnect(); c = (HttpURLConnection) new URL(to).openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setRequestProperty("User-Agent", "Motu"); }
            }
            if (c.getResponseCode() != 200) { updateJs("error", JSONObject.quote("Download failed (" + c.getResponseCode() + ")")); return; }
            long total = c.getContentLength(), got = 0; int lastPct = -1;
            InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(apk);
            byte[] buf = new byte[65536]; int r;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r); got += r;
                if (total > 0) { int pct = (int) (got * 100 / total); if (pct != lastPct && pct % 5 == 0) { lastPct = pct; updateJs("progress", String.valueOf(pct)); } }
            }
            out.close(); in.close();
            runOnUiThread(new Runnable() { public void run() { launchInstall(apk, 0); } });
        } catch (Throwable e) { updateJs("error", JSONObject.quote("Download failed (" + e.getClass().getSimpleName() + ")")); }
    }

    private void doHttp(String method, String url, String headers, String body, String id) {
        int status = 0; String text = "";
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(12000);
            c.setRequestMethod(method);
            JSONObject hj = new JSONObject(headers == null || headers.length() == 0 ? "{}" : headers);
            java.util.Iterator<String> it = hj.keys();
            while (it.hasNext()) { String k = it.next(); c.setRequestProperty(k, hj.optString(k)); }
            if (body != null && body.length() > 0 && !"GET".equals(method)) {
                c.setDoOutput(true);
                OutputStream o = c.getOutputStream(); o.write(body.getBytes("UTF-8")); o.close();
            }
            status = c.getResponseCode();
            InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in != null) { text = readAll(in); }
        } catch (Throwable e) { status = 0; text = ""; }
        js("window.__motuHttp&&window.__motuHttp(" + JSONObject.quote(id) + "," + status + "," + JSONObject.quote(text) + ");");
    }

    private void closeViewerUi() {
        try {
            if (customView != null) { root.removeView(customView); customView = null; if (customCb != null) { customCb.onCustomViewHidden(); } }
            if (viewerBox != null) { root.removeView(viewerBox); viewerBox = null; }
            if (viewer != null) { viewer.loadUrl("about:blank"); viewer.destroy(); viewer = null; js("window.__motuViewer&&window.__motuViewer(false);"); }
            android.webkit.CookieManager.getInstance().flush();
        } catch (Exception e) { }
    }
    private android.widget.TextView barBtn(String t, View.OnClickListener l) {
        android.widget.TextView b = new android.widget.TextView(this);
        b.setText(t); b.setTextColor(0xFFFFFFFF); b.setTextSize(18); b.setGravity(android.view.Gravity.CENTER);
        b.setPadding(40, 0, 40, 0); b.setOnClickListener(l);
        return b;
    }
    private void showViewer(String url) {
        closeViewerUi();
        viewerBox = new android.widget.LinearLayout(this);
        viewerBox.setOrientation(android.widget.LinearLayout.VERTICAL);
        viewerBox.setBackgroundColor(0xFF000000);
        android.widget.LinearLayout bar = new android.widget.LinearLayout(this);
        bar.setBackgroundColor(0xFF1B1F5A);
        bar.addView(barBtn("\u25C0  Back", new View.OnClickListener() { public void onClick(View v) { if (viewer != null && viewer.canGoBack()) { viewer.goBack(); } else { closeViewerUi(); } } }), new android.widget.LinearLayout.LayoutParams(-2, -1));
        bar.addView(barBtn("Reload", new View.OnClickListener() { public void onClick(View v) { if (viewer != null) { viewer.reload(); } } }), new android.widget.LinearLayout.LayoutParams(-2, -1));
        android.view.View sp = new android.view.View(this);
        bar.addView(sp, new android.widget.LinearLayout.LayoutParams(0, -1, 1f));
        bar.addView(barBtn("Close  \u2715", new View.OnClickListener() { public void onClick(View v) { closeViewerUi(); } }), new android.widget.LinearLayout.LayoutParams(-2, -1));
        viewerBox.addView(bar, new android.widget.LinearLayout.LayoutParams(-1, 96));
        viewer = new WebView(this);
        WebSettings ws = viewer.getSettings();
        ws.setJavaScriptEnabled(true); ws.setDomStorageEnabled(true); ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setLoadWithOverviewMode(true); ws.setUseWideViewPort(true); ws.setSupportMultipleWindows(false);
        ws.setUserAgentString("Mozilla/5.0 (Linux; Android 10; Portal) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36");
        android.webkit.CookieManager cm = android.webkit.CookieManager.getInstance();
        cm.setAcceptCookie(true); cm.setAcceptThirdPartyCookies(viewer, true);
        viewer.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith("https://") || u.startsWith("http://")) { return false; }
                /* "open the app" links: use the web page they carry, never leave a broken-link error on screen */
                if (u.startsWith("intent:")) { try { String f = Intent.parseUri(u, Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url"); if (f != null && f.startsWith("https://")) { v.loadUrl(f); } } catch (Exception e) { } }
                return true;
            }
            @Override public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                viewer = null; if (viewerBox != null) { root.removeView(viewerBox); viewerBox = null; }
                try { v.destroy(); } catch (Exception e) { }
                js("window.__motuViewer&&window.__motuViewer(false);"); return true;
            }
        });
        viewer.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(final PermissionRequest req) { runOnUiThread(new Runnable() { public void run() { try { req.grant(req.getResources()); } catch (Exception e) { } } }); }
            @Override public void onShowCustomView(View v, CustomViewCallback cb) {
                if (customView != null) { cb.onCustomViewHidden(); return; }
                customView = v; customCb = cb;
                root.addView(v, new android.widget.FrameLayout.LayoutParams(-1, -1));
            }
            @Override public void onHideCustomView() {
                if (customView != null) { root.removeView(customView); customView = null; if (customCb != null) { customCb.onCustomViewHidden(); } }
            }
        });
        viewerBox.addView(viewer, new android.widget.LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(viewerBox, new android.widget.FrameLayout.LayoutParams(-1, -1));
        js("window.__motuViewer&&window.__motuViewer(true);");
        viewer.loadUrl(url);
    }
    private RemoteServer remote;
    private String localIp() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> en = java.net.NetworkInterface.getNetworkInterfaces();
            while (en.hasMoreElements()) {
                java.util.Enumeration<java.net.InetAddress> ad = en.nextElement().getInetAddresses();
                while (ad.hasMoreElements()) {
                    java.net.InetAddress a = ad.nextElement();
                    if (!a.isLoopbackAddress() && a instanceof java.net.Inet4Address && a.isSiteLocalAddress()) { return a.getHostAddress(); }
                }
            }
        } catch (Exception e) { }
        return "";
    }

    private class Bridge {
        @JavascriptInterface
        public void remoteConfig(boolean on, String pin) {
            if (remote == null) { remote = new RemoteServer(MainActivity.this, photoDir()); }
            remote.setHost(new RemoteServer.Host() { public void event(String kind) { js("window.__motuRemote&&window.__motuRemote(" + JSONObject.quote(kind) + ");"); } });
            remote.configure(on, pin);
        }
        @JavascriptInterface
        public void remoteState(String json) { if (remote != null) { remote.setState(json); } }
        @JavascriptInterface
        public String remotePoll() { return remote == null ? "[]" : remote.poll(); }
        @JavascriptInterface
        public String remoteInfo() {
            return "{\"ip\":\"" + localIp() + "\",\"port\":" + RemoteServer.PORT + ",\"running\":" + (remote != null && remote.running()) + "}";
        }
        @JavascriptInterface
        public int setVolume(int pct) {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int v = Math.max(0, Math.min(max, Math.round(max * pct / 100f)));
            try { am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0); } catch (Exception e) { }
            return am.getStreamVolume(AudioManager.STREAM_MUSIC);
        }
        @JavascriptInterface
        public boolean ttsReady() { return ttsOk && tts != null; }
        @JavascriptInterface
        public String ttsInfo() {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            int v = am.getStreamVolume(AudioManager.STREAM_MUSIC), m = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            return "native " + ttsEngine + ", media volume " + v + "/" + m;
        }
        @JavascriptInterface
        public void speak(final String text, final String id) {
            runOnUiThread(new Runnable() { public void run() {
                if (tts == null) { return; }
                Bundle p = new Bundle();
                p.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
                if (hiActive) { try { tts.setLanguage(Locale.US); if (enVoice != null) { tts.setVoice(enVoice); } } catch (Exception e) { } hiActive = false; }
                int r = tts.speak(text, TextToSpeech.QUEUE_FLUSH, p, id);
                if (r != TextToSpeech.SUCCESS) { js("window.__motuTTS&&window.__motuTTS.done(" + JSONObject.quote(id) + ");"); }
            } });
        }
        @JavascriptInterface
        public void setCloudStt(String k) { cloudKey = k == null ? "" : k.trim(); cloudProv = "openai"; }
        @JavascriptInterface
        public void setCloudStt2(String prov, String k) { cloudKey = k == null ? "" : k.trim(); cloudProv = prov == null ? "openai" : prov; }
        @JavascriptInterface
        public boolean hasHindi() {
            try { return tts != null && tts.isLanguageAvailable(new Locale("hi", "IN")) >= TextToSpeech.LANG_AVAILABLE; } catch (Exception e) { return false; }
        }
        @JavascriptInterface
        public void speakLang(final String text, final String id, final String lg) {
            runOnUiThread(new Runnable() { public void run() {
                if (tts == null) { return; }
                Bundle p = new Bundle();
                p.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
                try { int lr = tts.setLanguage(new Locale(lg, "IN")); hiActive = true; if (lr < TextToSpeech.LANG_AVAILABLE) { js("window.__motuTTS&&window.__motuTTS.done(" + JSONObject.quote(id) + ");"); return; } } catch (Exception e) { }
                int r = tts.speak(text, TextToSpeech.QUEUE_FLUSH, p, id);
                if (r != TextToSpeech.SUCCESS) { js("window.__motuTTS&&window.__motuTTS.done(" + JSONObject.quote(id) + ");"); }
            } });
        }
        @JavascriptInterface
        public void cancel() {
            runOnUiThread(new Runnable() { public void run() { if (tts != null) { try { tts.stop(); } catch (Exception e) { } } } });
        }
        @JavascriptInterface
        public String info() {
            ComponentName c = findService();
            boolean act = speechIntent().resolveActivity(getPackageManager()) != null;
            return "recognizer: " + (c == null ? "none" : c.getPackageName()) + ", voice dialog: " + (act ? "yes" : "no") + ", Android " + Build.VERSION.SDK_INT;
        }
        @JavascriptInterface
        public void start(final String l, final boolean c) {
            runOnUiThread(new Runnable() { public void run() {
                killRecognizer();
                lang = (l == null || l.length() == 0) ? "en-US" : l;
                cont = c; running = true;
                if (!c && cloudKey.length() > 0 && !cloudNoNet()) { cloudListen(); return; }
                if (c) { startWakeEngine(); return; }
                listen();
            } });
        }
        @JavascriptInterface
        public void stop() {
            runOnUiThread(new Runnable() { public void run() {
                cont = false;
                if (voskSvc != null) { try { voskSvc.stop(); } catch (Exception e) { } }
                else if (sr != null) { try { sr.stopListening(); } catch (Exception e) { } }
            } });
        }
        @JavascriptInterface
        public void openAudioOutput() {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = new Intent("com.android.settings.panel.action.MEDIA_OUTPUT");
                    i.putExtra("com.android.settings.panel.extra.PACKAGE_NAME", getPackageName());
                    startActivity(i);
                } catch (Exception e) {
                    try { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); } catch (Exception e2) { }
                }
            } });
        }
        @JavascriptInterface
        public void openBluetooth() {
            runOnUiThread(new Runnable() { public void run() {
                try { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); } catch (Exception e) { }
            } });
        }
        @JavascriptInterface
        public void openApp(final String pkg) {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
                    if (i == null) { i = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg)); }
                    startActivity(i);
                } catch (Exception e) { }
            } });
        }
        @JavascriptInterface
        public String photoList() {
            JSONArray a = new JSONArray();
            File[] fs = photoDir().listFiles();
            if (fs != null) {
                java.util.Arrays.sort(fs);
                for (File f : fs) {
                    String n = f.getName().toLowerCase(Locale.US);
                    if (f.isFile() && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp") || n.endsWith(".gif"))) { a.put(f.getName()); }
                }
            }
            return a.toString();
        }
        @JavascriptInterface
        public String photoPath() { return photoDir().getAbsolutePath(); }
        @JavascriptInterface
        public void pickPhotos() {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.setType("image/*");
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    if (i.resolveActivity(getPackageManager()) == null) { js("window.__motuPhotos&&window.__motuPhotos.fail('nopicker');"); return; }
                    startActivityForResult(i, 78);
                } catch (Exception e) { js("window.__motuPhotos&&window.__motuPhotos.fail('nopicker');"); }
            } });
        }
        @JavascriptInterface
        public int clearPhotos() {
            int n = 0; File[] fs = photoDir().listFiles();
            if (fs != null) { for (File f : fs) { if (f.isFile() && f.delete()) { n++; } } }
            return n;
        }
        @JavascriptInterface
        public void http(final String method, final String url, final String headers, final String body, final String id) {
            new Thread(new Runnable() { public void run() { doHttp(method, url, headers, body, id); } }).start();
        }
        @JavascriptInterface
        public int versionCode() { return MainActivity.this.versionCode(); }
        @JavascriptInterface
        public void checkUpdate() { new Thread(new Runnable() { public void run() { doCheckUpdate(); } }).start(); }
        @JavascriptInterface
        public void installUpdate(final String url) { new Thread(new Runnable() { public void run() { doInstallUpdate(url); } }).start(); }
        @JavascriptInterface
        public void setBoot(boolean on) { prefs().edit().putBoolean("boot", on).apply(); }
        @JavascriptInterface
        public boolean getBoot() { return prefs().getBoolean("boot", false); }
        @JavascriptInterface
        public boolean canOverlay() { return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(MainActivity.this); }
        @JavascriptInterface
        public void openOverlaySettings() {
            runOnUiThread(new Runnable() { public void run() {
                try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); } catch (Exception e) { }
            } });
        }
        @JavascriptInterface
        public boolean getHomeMode() {
            return getPackageManager().getComponentEnabledSetting(new ComponentName(MainActivity.this, "com.prashant.motu.HomeAlias")) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        }
        @JavascriptInterface
        public void setHomeMode(final boolean on) {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    getPackageManager().setComponentEnabledSetting(new ComponentName(MainActivity.this, "com.prashant.motu.HomeAlias"),
                        on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
                    if (on) {
                        Intent i = new Intent(Intent.ACTION_MAIN); i.addCategory(Intent.CATEGORY_HOME);
                        startActivity(i);
                    }
                } catch (Exception e) { }
            } });
        }
        @JavascriptInterface
        public boolean hasApp(String pkg) {
            try { return getPackageManager().getLaunchIntentForPackage(pkg) != null; } catch (Exception e) { return false; }
        }
        private String spotifyPkg() {
            try {
                String known = "com.facebook.aloha.spotifystandalone";
                getPackageManager().getPackageInfo(known, 0);
                return known;
            } catch (Exception e) { }
            try {
                Intent v = new Intent(Intent.ACTION_VIEW, Uri.parse("spotify:"));
                android.content.pm.ResolveInfo ri = getPackageManager().resolveActivity(v, 0);
                if (ri != null && ri.activityInfo != null) { return ri.activityInfo.packageName; }
            } catch (Exception e) { }
            try {
                java.util.List<android.content.pm.ApplicationInfo> l = getPackageManager().getInstalledApplications(0);
                for (int i = 0; i < l.size(); i++) {
                    String p = l.get(i).packageName;
                    if (p != null && p.toLowerCase().contains("spotify") && getPackageManager().getLaunchIntentForPackage(p) != null) { return p; }
                }
            } catch (Exception e) { }
            return "";
        }
        private String findAppPkg(String keys) {
            try {
                android.content.pm.PackageManager pm = getPackageManager();
                String[] ks = keys.toLowerCase().split(",");
                for (int i = 0; i < ks.length; i++) {
                    String k = ks[i].trim();
                    if (k.indexOf('.') > 0 && k.indexOf(' ') < 0) {
                        try { pm.getPackageInfo(k, 0); if (pm.getLaunchIntentForPackage(k) != null) { return k; } } catch (Exception e) { }
                    }
                }
                java.util.List<android.content.pm.ApplicationInfo> l = pm.getInstalledApplications(0);
                for (int j = 0; j < l.size(); j++) {
                    android.content.pm.ApplicationInfo ai = l.get(j);
                    String p = ai.packageName.toLowerCase();
                    String lab = "";
                    try { lab = pm.getApplicationLabel(ai).toString().toLowerCase(); } catch (Exception e) { }
                    for (int i = 0; i < ks.length; i++) {
                        String k = ks[i].trim();
                        if (k.length() == 0 || (k.indexOf('.') > 0 && k.indexOf(' ') < 0)) { continue; }
                        if ((p.contains(k) || lab.contains(k)) && pm.getLaunchIntentForPackage(ai.packageName) != null) { return ai.packageName; }
                    }
                }
            } catch (Exception e) { }
            return "";
        }
        @JavascriptInterface
        public String findApp(String keys) { return findAppPkg(keys); }
        @JavascriptInterface
        public boolean launchApp(String keys) {
            final String pkg = findAppPkg(keys);
            if (pkg.length() == 0) { return false; }
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
                    if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }
                } catch (Exception e) { }
            } });
            return true;
        }
        @JavascriptInterface
        public void openViewer(final String url) {
            if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) { return; }
            runOnUiThread(new Runnable() { public void run() { try { showViewer(url); } catch (Exception e) { } } });
        }
        @JavascriptInterface
        public void closeViewer() { runOnUiThread(new Runnable() { public void run() { closeViewerUi(); } }); }
        /* ===== playing through the Portal's own Spotify app, whatever account it uses ===== */
        private AudioManager sound() { return (AudioManager) getSystemService(AUDIO_SERVICE); }
        private void key(int code) {
            try { AudioManager am = sound(); am.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code)); am.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code)); } catch (Exception e) { }
        }
        @JavascriptInterface
        public boolean musicActive() { try { return sound().isMusicActive(); } catch (Exception e) { return false; } }
        /** a phone or video call is going on */
        @JavascriptInterface
        public boolean inCall() { try { int m = sound().getMode(); return m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION || m == AudioManager.MODE_RINGTONE; } catch (Exception e) { return false; } }
        @JavascriptInterface
        public void mediaKey(String k) {
            key("pause".equals(k) ? android.view.KeyEvent.KEYCODE_MEDIA_PAUSE : "next".equals(k) ? android.view.KeyEvent.KEYCODE_MEDIA_NEXT : "prev".equals(k) ? android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS : android.view.KeyEvent.KEYCODE_MEDIA_PLAY);
        }
        /** back to Motu after another app was opened for a moment */
        @JavascriptInterface
        public void front() {
            runOnUiThread(new Runnable() { public void run() { try { Intent i = new Intent(MainActivity.this, MainActivity.class); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT); startActivity(i); } catch (Exception e) { } } });
        }
        private boolean go(Intent i) { try { if (getPackageManager().resolveActivity(i, 0) == null) { return false; } i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); return true; } catch (Exception e) { return false; } }
        private void played(String how) { front(); js("window.__spApp&&window.__spApp('" + how + "')"); }
        /**
         * Asks the Spotify app to play. First with Android's "play this song" request, which starts at once; if nothing is heard,
         * by opening the link and pressing play. Answers playing, pressed (something started after pressing play) or silent.
         */
        @JavascriptInterface
        public boolean spotifyPlay(final String uri, final String words) {
            final String pkg = spotifyPkg(); if (pkg.length() == 0) { return false; }
            final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            final boolean link = uri != null && uri.startsWith("spotify:");
            final Runnable byLink = new Runnable() { public void run() {
                if (!link) { played("silent"); return; }
                Intent v = new Intent(Intent.ACTION_VIEW, Uri.parse(uri)); v.setPackage(pkg);
                if (!go(v)) { played("silent"); return; }
                h.postDelayed(new Runnable() { public void run() {
                    if (musicActive()) { played("playing"); return; }
                    key(android.view.KeyEvent.KEYCODE_MEDIA_PLAY);
                    h.postDelayed(new Runnable() { public void run() { played(musicActive() ? "pressed" : "silent"); } }, 4000);
                } }, 7000);
            } };
            if (musicActive()) { key(android.view.KeyEvent.KEYCODE_MEDIA_PAUSE); }
            h.postDelayed(new Runnable() { public void run() {
                Intent s = new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH); s.setPackage(pkg);
                s.putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*"); s.putExtra(android.app.SearchManager.QUERY, words == null ? "" : words);
                if (words == null || words.length() == 0 || !go(s)) { byLink.run(); return; }
                h.postDelayed(new Runnable() { public void run() { if (musicActive()) { played("playing"); } else { byLink.run(); } } }, 9000);
            } }, 900);
            return true;
        }
        /** When the next daily song is due, so Motu is opened for it even if it was closed. 0 clears it. */
        @JavascriptInterface
        public void dailyAt(String ms) {
            try {
                long at = Long.parseLong(ms); android.app.AlarmManager am = (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
                android.app.PendingIntent p = android.app.PendingIntent.getBroadcast(MainActivity.this, 517, new Intent(MainActivity.this, DailyReceiver.class), android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
                am.cancel(p); if (at <= System.currentTimeMillis()) { return; }
                try { am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, p); } catch (SecurityException e) { am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, p); }
            } catch (Exception e) { }
        }
        @JavascriptInterface
        public String spotifyPackage() { return spotifyPkg(); }
        /** Android only lets the owner clear another app's data, so this opens the page where that button is */
        @JavascriptInterface
        public boolean spotifyAppInfo() {
            final String pkg = spotifyPkg(); if (pkg.length() == 0) { return false; }
            final Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (getPackageManager().resolveActivity(i, 0) == null) { return false; }
            runOnUiThread(new Runnable() { public void run() { try { startActivity(i); } catch (Exception e) { js("window.__spInfoFail&&window.__spInfoFail()"); } } });
            return true;
        }
        /** forgets the Spotify web sign-in inside Motu only; every other site's sign-in is left alone */
        @JavascriptInterface
        public void spotifyWebClear() {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    android.webkit.CookieManager cm = android.webkit.CookieManager.getInstance(); String[] hosts = {"accounts.spotify.com", "open.spotify.com", "www.spotify.com", "challenge.spotify.com"};
                    for (String h : hosts) {
                        String u = "https://" + h + "/", all = cm.getCookie(u); if (all == null) { continue; }
                        for (String c : all.split(";")) {
                            int q = c.indexOf('='); String n = (q < 0 ? c : c.substring(0, q)).trim(); if (n.length() == 0) { continue; }
                            String gone = n + "=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Secure";
                            cm.setCookie(u, gone); cm.setCookie(u, gone + "; Domain=.spotify.com"); cm.setCookie(u, gone + "; Domain=." + h);
                        }
                    }
                    cm.flush();
                } catch (Exception e) { }
            } });
        }
        @JavascriptInterface
        public boolean openSpotify(final String uri) {
            final String pkg = spotifyPkg();
            if (pkg.length() == 0) { return false; }
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = null;
                    if (uri != null && uri.length() > 0) {
                        Intent v = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                        v.setPackage(pkg);
                        if (getPackageManager().resolveActivity(v, 0) != null) { i = v; }
                    }
                    if (i == null) { i = getPackageManager().getLaunchIntentForPackage(pkg); }
                    if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }
                } catch (Exception e) { }
            } });
            return true;
        }
        @JavascriptInterface
        public void openUrl(final String url) {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    js("var m=document.getElementById('foodmsg');if(m){m.textContent='No browser or app on this device can open that link.';m.className='msg err';}");
                }
            } });
        }
        @JavascriptInterface
        public void pickFace() {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.setType("image/*");
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    if (i.resolveActivity(getPackageManager()) == null) { js("window.__motuFace&&window.__motuFace.fail('" + faceFile().getAbsolutePath() + "');"); return; }
                    startActivityForResult(i, 79);
                } catch (Exception e) { js("window.__motuFace&&window.__motuFace.fail('" + faceFile().getAbsolutePath() + "');"); }
            } });
        }
        @JavascriptInterface
        public void setWakeKey(String k) { pvKey = k == null ? "" : k.trim(); pvBad = false; }
        @JavascriptInterface
        public void wakeMode(String m) { wakeMode = "strict".equals(m) || "easy".equals(m) ? m : "balanced"; }
        @JavascriptInterface
        public void setHear(String l) { hearLang = "auto".equals(l) ? "auto" : "en"; }
        @JavascriptInterface
        public void wakeMute(boolean on) { wakeMuted = on; if (!on) { wakeMuteUntil = System.currentTimeMillis() + 500; } }
        @JavascriptInterface
        public String wakeEngine() { return pvMgr != null ? "picovoice" : (net != null ? "trained" : spotBad ? "fallback" : "device"); }
        @JavascriptInterface
        public void wakeTaught(float v) { taught = v > 0 && v <= 1 ? v : 0; }
        @JavascriptInterface
        public void wakeWords(String lines) { famWords = lines == null ? "" : lines; }
        @JavascriptInterface
        public void setVocab(String v) { vocab = v == null ? "" : v.replaceAll("[^\\p{L}\\p{M} ,'\\-]", "").trim(); if (vocab.length() > 300) { vocab = vocab.substring(0, 300); } }
        @JavascriptInterface
        public void teach(final String id) { runOnUiThread(new Runnable() { public void run() { killRecognizer(); doTeach(id); } }); }
        @JavascriptInterface
        public void teachDone() { runOnUiThread(new Runnable() { public void run() { killRecognizer(); if (teacher != null && !micBusy) { try { teacher.close(); } catch (Throwable e) { } teacher = null; } } }); }
        @JavascriptInterface
        public void setUpdateToken(String t) { getSharedPreferences("motu_upd", MODE_PRIVATE).edit().putString("t", t == null ? "" : t.trim()).apply(); }
        @JavascriptInterface
        public boolean hasUpdateToken() { return updTok().length() > 0; }
        @JavascriptInterface
        public void logError(String t) { logErr("Page: " + (t == null ? "" : t)); }
        @JavascriptInterface
        public String errorLog() { try { FileInputStream in = new FileInputStream(errFile()); String t = readAll(in); in.close(); return t.length() > 12000 ? t.substring(t.length() - 12000) : t; } catch (Throwable e) { return ""; } }
        @JavascriptInterface
        public void clearErrors() { errFile().delete(); new File(getFilesDir(), "motu-errors-old.txt").delete(); }
        @JavascriptInterface
        public void backupMake(final String json, final String pass) {
            new Thread(new Runnable() { public void run() {
                boolean ok = false;
                try { String b = seal(json, pass); if (remote == null) { remote = new RemoteServer(MainActivity.this, photoDir()); } remote.offerBackup(b); ok = true; } catch (Throwable e) { logErr("Backup failed: " + e); }
                js("window.__motuBackup&&window.__motuBackup('made'," + ok + ");");
            } }).start();
        }
        @JavascriptInterface
        public void backupOpen(final String pass) {
            new Thread(new Runnable() { public void run() {
                String t = null; try { String b = remote == null ? null : remote.takenRestore(); if (b != null) { t = unseal(b, pass); } } catch (Throwable e) { }
                js("window.__motuBackup&&window.__motuBackup('open'," + (t == null ? "null" : JSONObject.quote(t)) + ");");
            } }).start();
        }
        @JavascriptInterface
        public void fetchIcs(final String url, final String id) { new Thread(new Runnable() { public void run() { doFetchIcs(url, id); } }).start(); }
        @JavascriptInterface
        public void setBrightness(final int pct) {
            runOnUiThread(new Runnable() { public void run() { android.view.WindowManager.LayoutParams a = getWindow().getAttributes(); a.screenBrightness = pct < 0 ? -1f : Math.max(1, Math.min(100, pct)) / 100f; getWindow().setAttributes(a); } });
        }
        @JavascriptInterface
        public boolean hasWakeFile() { return hasPvFile(); }
        @JavascriptInterface
        public boolean hasFace() { return faceFile().isFile(); }
        @JavascriptInterface
        public void clearFace() { try { faceFile().delete(); } catch (Exception e) { } }
        @JavascriptInterface
        public String wifiInfo() {
            try {
                android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                android.net.wifi.WifiInfo wi = wm.getConnectionInfo();
                JSONObject o = new JSONObject();
                String ssid = wi.getSSID() == null ? "" : wi.getSSID().replace("\"", "");
                boolean unknown = ssid.length() == 0 || ssid.contains("unknown ssid");
                o.put("ssid", unknown ? "" : ssid);
                o.put("needLoc", unknown && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED);
                o.put("rssi", wi.getRssi());
                o.put("level", android.net.wifi.WifiManager.calculateSignalLevel(wi.getRssi(), 5));
                o.put("link", wi.getLinkSpeed());
                o.put("connected", wi.getNetworkId() != -1);
                return o.toString();
            } catch (Throwable e) { return "{}"; }
        }
        @JavascriptInterface
        public void askLocation() {
            runOnUiThread(new Runnable() { public void run() {
                try { requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 2); } catch (Exception e) { }
            } });
        }
        @JavascriptInterface
        public void abort() {
            runOnUiThread(new Runnable() { public void run() { killRecognizer(); } });
        }
    }
}
