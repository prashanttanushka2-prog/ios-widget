package com.prashant.motu;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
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

import java.io.IOException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String HOME = "https://appassets.androidplatform.net/assets/index.html";
    private WebView web;
    private SpeechRecognizer sr;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean cont = false, running = false;
    private String lang = "en-US";
    private Model voskModel;
    private SpeechService voskSvc;
    private boolean voskLoading = false;
    private TextToSpeech tts;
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
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setBackgroundColor(0xFFeef2ff);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("appassets.androidplatform.net".equals(u.getHost())) { return false; }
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
            Recognizer rec = new Recognizer(voskModel, 16000.0f);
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
        public void abort() {
            runOnUiThread(new Runnable() { public void run() { killRecognizer(); } });
        }
    }
}
