package com.prashant.motu;

import android.content.res.AssetManager;
import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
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

    public WakeSpotter(AssetManager am) {
        loose = make(am, 4f, 0.03f, 8);
        strict = make(am, 3f, 0.06f, 4);
        st = loose.createStream("");
    }

    private static KeywordSpotter make(AssetManager am, float score, float thr, int paths) {
        OnlineTransducerModelConfig t = new OnlineTransducerModelConfig();
        t.setEncoder("kws/encoder" + M + ".int8.onnx");
        t.setDecoder("kws/decoder" + M + ".onnx");
        t.setJoiner("kws/joiner" + M + ".int8.onnx");
        OnlineModelConfig m = new OnlineModelConfig();
        m.setTransducer(t); m.setTokens("kws/tokens.txt"); m.setNumThreads(1); m.setProvider("cpu"); m.setModelType("zipformer2");
        KeywordSpotterConfig c = new KeywordSpotterConfig();
        c.setModelConfig(m); c.setKeywordsFile("kws/keywords.txt"); c.setKeywordsScore(score); c.setKeywordsThreshold(thr); c.setMaxActivePaths(paths); c.setNumTrailingBlanks(1);
        return new KeywordSpotter(am, c);
    }

    public void reset() { st.release(); st = loose.createStream(""); }

    /** Feed live audio; returns the matched phrase or "". */
    public String feed(float[] x) {
        st.acceptWaveform(x, 16000);
        String hit = "";
        while (loose.isReady(st)) {
            loose.decode(st);
            String k = loose.getResult(st).getKeyword();
            if (k != null && k.length() > 0) { hit = k; loose.reset(st); }
        }
        return hit;
    }

    /** Second, stricter look at a short clip. */
    public boolean confirm(float[] clip) {
        OnlineStream s = strict.createStream("");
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

    private static final Pattern LIKE = Pattern.compile("(?:^| )(?:[hk]?[aeiy]{0,3})?m{1,2}(?:a|o|u|oo|ow|oe|oh|ah|aw)h? ?(?:t|tt|d|ch|tch|rt)(?:u|o|oo|i|y|ou|us|wo|ue)(?= |$)");
    private static final Pattern NOT = Pattern.compile("\\b(?:matthew|mother|motor|more|mom|most|move|mow|moe|motion|mode|modi)\\b");

    /** Whisper rarely spells Motu correctly (Matu, Mochu, Mati), so accept what it sounds like. */
    public static boolean soundsLikeMotu(String t) {
        if (t == null) { return false; }
        String s = t.toLowerCase(java.util.Locale.US).replaceAll("[^a-z0-9 ]+", " ").replaceAll("\\s+", " ").trim().replace(" 2", " tu");
        return s.length() > 0 && s.split(" ").length <= 6 && LIKE.matcher(s).find() && !NOT.matcher(s).find();
    }

    public static String greeting(String kw) {
        String k = kw == null ? "" : kw;
        return k.startsWith("GOOD_MORNING") ? "good morning motu" : k.startsWith("GOOD_AFTERNOON") ? "good afternoon motu" : k.startsWith("GOOD_EVENING") ? "good evening motu" : "hi motu";
    }
}
