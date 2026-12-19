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
    protected void onDestroy() {
        if (tts != null) { try { tts.shutdown(); } catch (Exception e) { } }
        killRecognizer();
        super.onDestroy();
    }

    private void js(final String code) {
        runOnUiThread(new Runnable() { public void run() { if (web != null) { web.evaluateJavascript(code, null); } } });
    }

    private void killRecognizer() {
        running = false;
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

    private void beginVosk() {
        final boolean c = cont;
        try {
            Recognizer rec;
            if (c) {
                rec = new Recognizer(voskModel, 16000.0f, "[\"moto\", \"motto\", \"mo to\", \"mo too\", \"mo tu\", \"mo toe\", \"motu\", \"modu\", \"moodu\", \"mootu\", \"mothu\", \"mo thu\", \"hi moto\", \"hi motto\", \"hi mo to\", \"hi mo too\", \"hi mo tu\", \"hi mo toe\", \"hi motu\", \"hi modu\", \"hi moodu\", \"hi mootu\", \"hi mothu\", \"hi mo thu\", \"hey moto\", \"hey motto\", \"hey mo to\", \"hey mo too\", \"hey mo tu\", \"hey mo toe\", \"hey motu\", \"hey modu\", \"hey moodu\", \"hey mootu\", \"hey mothu\", \"hey mo thu\", \"hello moto\", \"hello motto\", \"hello mo to\", \"hello mo too\", \"hello mo tu\", \"hello mo toe\", \"hello motu\", \"hello modu\", \"hello moodu\", \"hello mootu\", \"hello mothu\", \"hello mo thu\", \"ok moto\", \"ok motto\", \"ok mo to\", \"ok mo too\", \"ok mo tu\", \"ok mo toe\", \"ok motu\", \"ok modu\", \"ok moodu\", \"ok mootu\", \"ok mothu\", \"ok mo thu\", \"okay moto\", \"okay motto\", \"okay mo to\", \"okay mo too\", \"okay mo tu\", \"okay mo toe\", \"okay motu\", \"okay modu\", \"okay moodu\", \"okay mootu\", \"okay mothu\", \"okay mo thu\", \"namaste moto\", \"namaste motto\", \"namaste mo to\", \"namaste mo too\", \"namaste mo tu\", \"namaste mo toe\", \"namaste motu\", \"namaste modu\", \"namaste moodu\", \"namaste mootu\", \"namaste mothu\", \"namaste mo thu\", \"good morning moto\", \"good morning motto\", \"good morning mo to\", \"good morning mo too\", \"good morning mo tu\", \"good morning mo toe\", \"good morning motu\", \"good morning modu\", \"good morning moodu\", \"good morning mootu\", \"good morning mothu\", \"good morning mo thu\", \"good afternoon moto\", \"good afternoon motto\", \"good afternoon mo to\", \"good afternoon mo too\", \"good afternoon mo tu\", \"good afternoon mo toe\", \"good afternoon motu\", \"good afternoon modu\", \"good afternoon moodu\", \"good afternoon mootu\", \"good afternoon mothu\", \"good afternoon mo thu\", \"good evening moto\", \"good evening motto\", \"good evening mo to\", \"good evening mo too\", \"good evening mo tu\", \"good evening mo toe\", \"good evening motu\", \"good evening modu\", \"good evening moodu\", \"good evening mootu\", \"good evening mothu\", \"good evening mo thu\", \"hi good morning moto\", \"hi good morning motto\", \"hi good morning mo to\", \"hi good morning mo too\", \"hi good morning mo tu\", \"hi good morning mo toe\", \"hi good morning motu\", \"hi good morning modu\", \"hi good morning moodu\", \"hi good morning mootu\", \"hi good morning mothu\", \"hi good morning mo thu\", \"hey good morning moto\", \"hey good morning motto\", \"hey good morning mo to\", \"hey good morning mo too\", \"hey good morning mo tu\", \"hey good morning mo toe\", \"hey good morning motu\", \"hey good morning modu\", \"hey good morning moodu\", \"hey good morning mootu\", \"hey good morning mothu\", \"hey good morning mo thu\", \"[unk]\"]");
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

    private void doCheckUpdate() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("https://api.github.com/repos/prashanttanushka2-prog/ios-widget/releases/tags/latest").openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(15000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "Motu");
            int code = c.getResponseCode();
            if (code != 200) { updateJs("error", JSONObject.quote("GitHub answered " + code)); return; }
            JSONObject j = new JSONObject(readAll(c.getInputStream()));
            String body = j.optString("body", "");
            int latest = 0;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Build (\\d+)").matcher(body);
            if (m.find()) { latest = Integer.parseInt(m.group(1)); }
            String url = "";
            JSONArray as = j.optJSONArray("assets");
            if (as != null) { for (int i = 0; i < as.length(); i++) { JSONObject a = as.getJSONObject(i); if (a.optString("name").endsWith(".apk")) { url = a.optString("browser_download_url"); } } }
            JSONObject out = new JSONObject();
            out.put("current", versionCode()); out.put("latest", latest); out.put("url", url);
            updateJs("info", out.toString());
        } catch (Throwable e) { updateJs("error", JSONObject.quote("Could not reach GitHub (" + e.getClass().getSimpleName() + ")")); }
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
            if (c.getResponseCode() != 200) { updateJs("error", JSONObject.quote("Download failed (" + c.getResponseCode() + ")")); return; }
            long total = c.getContentLength(), got = 0; int lastPct = -1;
            InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(apk);
            byte[] buf = new byte[65536]; int r;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r); got += r;
                if (total > 0) { int pct = (int) (got * 100 / total); if (pct != lastPct && pct % 5 == 0) { lastPct = pct; updateJs("progress", String.valueOf(pct)); } }
            }
            out.close(); in.close();
            runOnUiThread(new Runnable() { public void run() {
                try {
                    if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                        updateJs("error", JSONObject.quote("Allow installs from this app in the screen that just opened, then tap Install update again."));
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                        return;
                    }
                    Uri u = androidx.core.content.FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".files", apk);
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(u, "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    updateJs("installing", "0");
                } catch (Throwable e) { updateJs("error", JSONObject.quote("This device has no installer screen. Run: adb install -r Motu.apk (" + e.getClass().getSimpleName() + ")")); }
            } });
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
            if (viewer != null) { viewer.loadUrl("about:blank"); viewer.destroy(); viewer = null; }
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
        viewer.setWebViewClient(new WebViewClient());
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
        viewer.loadUrl(url);
    }
    private class Bridge {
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
        @JavascriptInterface
        public String spotifyPackage() { return spotifyPkg(); }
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
