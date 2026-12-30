package com.prashant.motu;

import android.content.res.AssetManager;
import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizer;
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OnlineRecognizerResult;
import com.k2fsa.sherpa.onnx.OnlineStream;
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig;
import java.util.regex.Pattern;

/**
 * On-device "Hi Motu" spotter (sherpa-onnx, Apache 2.0). No key, no network.
 * A loose pass runs all the time; when it fires, a strict pass re-checks the last few seconds.
 */
public class WakeSpotter {
    private static final String M = "-epoch-12-avg-2-chunk-16-left-64";
    private final KeywordSpotter loose, strict;
    private OnlineStream st;
    private final AssetManager assets;
    private KeywordSpotter sure = null, fair = null; /* only when the speech service cannot be asked */
    private double lv = 0, g = 1;
    private volatile String words = "", clearWords = "";

    /** Household pronunciations learned by Teach Motu: lines of model tokens. Applied on the next reset(). */
    public void setWords(String lines) {
        StringBuilder sb = new StringBuilder(), cl = new StringBuilder();
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (String l : (lines == null ? "" : lines).split("\n")) {
            l = l.trim();
            if (l.length() < 3 || l.length() > 60 || !l.matches("[\u2581A-Z' ]+") || !seen.add(l) || seen.size() > 40) { continue; }
            if (sb.length() > 0) { sb.append('/'); }
            sb.append(l).append(" @HI_FAMILY");
            /* the always-on first check only gets the ones that read like Motu: odd spellings there made it miss more, not less */
            if (usable(l.replace(" ", "").replace('\u2581', ' '))) { if (cl.length() > 0) { cl.append('/'); } cl.append(l).append(" @HI_FAMILY"); }
        }
        clearWords = cl.toString(); words = sb.toString();
    }

    public WakeSpotter(AssetManager am) {
        /* keywords.txt also holds sound-alikes such as "high motor": they may suggest a wake, never decide it */
        /* tuned on 1.6 h of TV-style talk: eager here, because nothing wakes Motu without a second check */
        loose = make(am, "kws/keywords.txt", 6f, 0.01f, 8);
        strict = make(am, "kws/keywords_clear.txt", 3f, 0.06f, 4);
        st = loose.createStream("");
        assets = am;
    }

    private static OnlineModelConfig model() {
        OnlineTransducerModelConfig t = new OnlineTransducerModelConfig();
        t.setEncoder("kws/encoder" + M + ".int8.onnx");
        t.setDecoder("kws/decoder" + M + ".onnx");
        t.setJoiner("kws/joiner" + M + ".int8.onnx");
        OnlineModelConfig m = new OnlineModelConfig();
        m.setTransducer(t); m.setTokens("kws/tokens.txt"); m.setNumThreads(1); m.setProvider("cpu"); m.setModelType("zipformer2");
        return m;
    }

    private static KeywordSpotter make(AssetManager am, String file, float score, float thr, int paths) {
        OnlineModelConfig m = model();
        KeywordSpotterConfig c = new KeywordSpotterConfig();
        c.setModelConfig(m); c.setKeywordsFile(file); c.setKeywordsScore(score); c.setKeywordsThreshold(thr); c.setMaxActivePaths(paths); c.setNumTrailingBlanks(1);
        return new KeywordSpotter(am, c);
    }

    public void reset() { st.release(); st = loose.createStream(clearWords); }

    /** Feed live audio; returns the matched phrase or "". */
    public String feed(float[] x) {
        st.acceptWaveform(boost(x), 16000);
        String hit = "";
        while (loose.isReady(st)) {
            loose.decode(st);
            String k = loose.getResult(st).getKeyword();
            if (k != null && k.length() > 0) { hit = k; loose.reset(st); }
        }
        return hit;
    }

    /** Slow automatic volume: follows the loudest talking of the last few seconds, so a far voice arrives at a normal level. */
    private float[] boost(float[] x) {
        double s = 0; for (float v : x) { s += (double) v * v; }
        lv = Math.max(Math.sqrt(s / Math.max(1, x.length)) * 32768, lv * 0.97);
        double to = Math.min(30, Math.max(1, 1500 / Math.max(lv, 1))); float[] o = new float[x.length];
        for (int i = 0; i < x.length; i++) { o[i] = (float) Math.max(-0.98, Math.min(0.98, x[i] * (g + (to - g) * i / Math.max(1, x.length - 1)))); }
        g = to; return o;
    }
    /** Same idea for one finished clip. */
    static float[] level(float[] x) {
        float[] a = new float[x.length]; for (int i = 0; i < x.length; i++) { a[i] = Math.abs(x[i]); }
        java.util.Arrays.sort(a); double s = 0; int n = Math.max(1, a.length / 4); for (int i = a.length - n; i < a.length; i++) { if (i >= 0) { s += (double) a[i] * a[i]; } }
        double k = Math.min(30, Math.max(1, 1800 / Math.max(1, Math.sqrt(s / n) * 32768))); float[] o = new float[x.length];
        for (int i = 0; i < x.length; i++) { o[i] = (float) Math.max(-0.98, Math.min(0.98, x[i] * k)); }
        return o;
    }

    /** Second, stricter look at a short clip. */
    public boolean confirm(float[] clip) { return check(strict, clip); }
    /**
     * No second opinion available. 0.3 heard only 9 of 50 Indian-accented calls in tests, 0.1 heard 32 of 50
     * with 4 instead of 2 mistakes in 150 look-alike sentences, so 0.3 is kept for strict mode only.
     */
    public boolean confirmAlone(float[] clip, boolean strictMode) {
        if (strictMode) { if (sure == null) { sure = make(assets, "kws/keywords_clear.txt", 3f, 0.3f, 4); } return check(sure, clip); }
        if (fair == null) { fair = make(assets, "kws/keywords_clear.txt", 3f, 0.1f, 4); }
        return check(fair, clip);
    }
    private boolean check(KeywordSpotter strict, float[] clip0) {
        float[] clip = level(clip0);
        OnlineStream s = strict.createStream(words);
        try {
            s.acceptWaveform(new float[4000], 16000); s.acceptWaveform(clip, 16000); s.acceptWaveform(new float[4800], 16000); s.inputFinished();
            while (strict.isReady(s)) {
                strict.decode(s);
                String k = strict.getResult(s).getKeyword();
                if (k != null && k.length() > 0) { return true; }
            }
            return false;
        } finally { s.release(); }
    }

    /** Hears how one person says the wake phrase. Loaded only while teaching. */
    public static class Teacher {
        private final OnlineRecognizer r;
        public Teacher(AssetManager am) {
            OnlineRecognizerConfig c = new OnlineRecognizerConfig();
            c.setModelConfig(model()); c.setDecodingMethod("greedy_search");
            r = new OnlineRecognizer(am, c);
        }
        /**
         * returns {text, tokens}. The person was asked to say it, so what they said is right by definition: this English-only
         * model writes an Indian "Hi Motu" as "he move" or "I model", and that is exactly the pattern worth keeping.
         * tokens is "" only when there is nothing Motu-like in it at all.
         */
        public String[] hear(float[] clip0) {
            float[] clip = level(clip0);
            OnlineStream s = r.createStream("");
            try {
                s.acceptWaveform(new float[4000], 16000); s.acceptWaveform(clip, 16000); s.acceptWaveform(new float[8000], 16000); s.inputFinished();
                while (r.isReady(s)) { r.decode(s); }
                OnlineRecognizerResult o = r.getResult(s);
                StringBuilder tk = new StringBuilder();
                for (String t : o.getTokens()) { if (tk.length() > 0) { tk.append(' '); } tk.append(t.trim().length() == 0 ? "\u2581" : t.replace(' ', '\u2581')); }
                String text = o.getText().trim();
                boolean ok = usable(text) || teachable(text);
                return new String[]{text, ok ? tk.toString() : ""};
            } finally { s.release(); }
        }
        public void close() { r.release(); }
    }

    static boolean teachable(String text) {
        String t = text.toLowerCase(java.util.Locale.US).trim();
        return t.length() >= 5 && t.length() <= 22 && t.split(" ").length <= 5 && t.matches(".*[a-z].*m ?[aeiou].*[a-z].*")
            && !t.matches(".*\\b(?:mom\\w*|mum\\w*|morning|home|come|time|some\\w*|much|must|most|maybe|minutes?|music|money|my|me|make|man|movie)\\b.*");
    }

    static boolean usable(String text) {
        String t = text.toLowerCase(java.util.Locale.US).trim();
        int n = t.split(" ").length;
        /* an Indian "Hi Motu" is often heard as "high modu", "pi motor" or "he model" */
        return t.matches("(?:h[a-z]*|p[aei][a-z]?|okay|good (?:morning|evening|afternoon)) .+") && n >= 2 && n <= 5 && (soundsLikeMotu(t) || t.matches(".+ (?:modu|model|motor|mortu|more (?:to|do|two|too)|mutu|muto|mo do)"));
    }

    private static final Pattern LIKE = Pattern.compile("(?:^| )(?:[hk]?[aeiy]{0,3})?m{1,2}(?:a|o|u|oo|ow|oe|oh|ah|aw)h?r? ?(?:t|tt|d|ch|tch)(?:u|o|oo|i|y|ou|us|wo|ue)(?= |$)");
    private static final Pattern NOT = Pattern.compile("\\b(?:matthew|mother|motor|more|mom|most|move|mow|moe|motion|mode|modi)\\b");

    /** Whisper rarely spells Motu correctly (Matu, Mochu, Mati), so accept what it sounds like. */
    public static boolean soundsLikeMotu(String t) {
        if (t == null) { return false; }
        String s = t.toLowerCase(java.util.Locale.US).replaceAll("[^a-z0-9 ]+", " ").replaceAll("\\s+", " ").trim().replace(" 2", " tu");
        return s.length() > 0 && s.split(" ").length <= 6 && LIKE.matcher(s).find() && !NOT.matcher(s).find();
    }

    private static final String GREET = "(?:hi|hey|hello|hei|hai|high|okay|ok|aloh|allo|good (?:morning|evening|afternoon))";
    private static final Pattern CALL = Pattern.compile("(?:^| )" + GREET + " (?:ma tu|mo tu|mo to|mo too|m[aou]{1,2}h?r?(?:t|tt|d|dd|ch|tch)h?(?:u|o|oo|i|y|ie|ou|ey|a))(?= |$)");
    private static final Pattern NEAR = Pattern.compile("^(?:.* )?" + GREET + " m[aou]\\w{0,2}(?:t|d|g|s)\\w{0,5}$");
    private static final Pattern BAD = Pattern.compile(" (?:most|must|mister|mom|mum|move|mouth|months?|mustard)$");
    /** "Hi Moi", "Hey Moo": the end of the name got lost */
    private static final Pattern CUT = Pattern.compile("^" + GREET + " m(?:o|oi|oy|ou|oo|oe|u|ue|ui|ot|ut|oth|uth)$");

    /**
     * Was Motu really called? t is what the speech service wrote for the clip, ear is the on-device second check.
     * A greeting followed by a Motu-like name is enough. A looser name ("Hey Martin") counts only if the ear agrees.
     */
    public static boolean called(String t, boolean ear) {
        if (t == null) { return false; }
        String s = t.toLowerCase(java.util.Locale.US).replaceAll("[^a-z0-9 ]+", " ").replaceAll("\\s+", " ").trim().replace(" 2", " tu");
        if (s.length() == 0) { return false; }
        int n = s.split(" ").length;
        if (n <= 4 && soundsLikeMotu(t) && s.matches("(?:\\w*m|" + GREET + ").*")) { return true; }
        java.util.regex.Matcher m = CALL.matcher(s);
        if (m.find() && !NOT.matcher(m.group()).find()) { return true; }
        if (ear && CUT.matcher(s).matches()) { return true; }
        return ear && n <= 9 && NEAR.matcher(s).matches() && !BAD.matcher(s).find();
    }

    private static final Pattern OPEN = Pattern.compile("^" + GREET + " m[a-z]{1,7}(?: .*)?$");
    private static final Pattern OTHER = Pattern.compile("^(?:" + GREET + "|good (?:morning|evening|afternoon)) (?:mom\\w*|mum\\w*|mama|mam|madam|mohit|mohan|mona|monu|marty|martin|matthew|mark|mike|mister|mother|mia|maya|molly|my|me|more|most|much|move\\w*|moving|make|may|maybe|might|must|men|man|made)(?= |$)");
    /**
     * WakeNet was trained on the call itself, so its score decides most of the time. The words of the speech service only
     * settle the unsure ones, and stop a sure one when they plainly say something else.
     */
    public static boolean agreed(String t, float score, boolean easy) {
        String s = t == null ? "" : t.toLowerCase(java.util.Locale.US).replaceAll("[^a-z0-9 ]+", " ").replaceAll("\\s+", " ").trim();
        if (OTHER.matcher(s).find()) { return false; }
        if (called(s, true) || ((easy || score >= 0.5f) && soundsLikeMotu(s))) { return true; }
        /* what it writes when it could not make anything out */
        boolean blank = s.length() == 0 || s.matches("(?:thank you(?: .{0,16})?|thanks|you|bye|okay|ok|oh|so|the|hi|hey|hello|a quiet conversation at home)");
        if (blank) { return score >= (easy ? 0.6f : 0.75f); }
        if (OPEN.matcher(s).matches()) { return score >= 0.5f; }
        return score >= 0.9f && s.split(" ").length <= 3;
    }

    public static String greeting(String kw) {
        String k = kw == null ? "" : kw;
        return k.startsWith("GOOD_MORNING") ? "good morning motu" : k.startsWith("GOOD_AFTERNOON") ? "good afternoon motu" : k.startsWith("GOOD_EVENING") ? "good evening motu" : "hi motu";
    }
}
