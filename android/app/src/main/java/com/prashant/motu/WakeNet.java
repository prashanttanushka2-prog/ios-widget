package com.prashant.motu;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Hears "Hi Motu", on this device only. SoundNet turns sound into fingerprints; WakeHead, trained for this one phrase in
 * Indian, Hindi, Nepali, Malayalam, Urdu, British and American voices, scores them every 0.08 s.
 */
class WakeNet {
    /** where the model files come from; the app passes its assets, the build's own test passes a folder */
    interface Files { InputStream open(String name) throws java.io.IOException; }
    private static final int HOP = 1280;
    private final SoundNet ears;
    private final WakeHead head;

    /* what has been heard so far */
    private final float[] raw = new float[1760], part = new float[HOP];
    private final float[][] seen = new float[WakeHead.T][];
    private int have = 0, steps = 0; private double lv = 0, g = 1; private float p1 = 0, p2 = 0;

    private static byte[] all(InputStream in) throws java.io.IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0) { o.write(b, 0, n); } in.close(); return o.toByteArray(); }

    WakeNet(Files am) throws java.io.IOException { head = new WakeHead(am.open("ww/motu.bin")); ears = new SoundNet(am.open("ww/ears.bin")); reset(); }

    void reset() {
        java.util.Arrays.fill(raw, 0); ears.reset();
        have = 0; steps = 0; lv = 0; g = 1; p1 = 0; p2 = 0;
    }

    /** Feed sound of any length; returns the best score reached in it. Three looks in a row must agree, so one odd moment does not count. */
    float feed(short[] x) {
        float best = 0;
        for (short v : x) { part[have++] = v; if (have == HOP) { have = 0; best = Math.max(best, step()); } }
        return best;
    }

    private float step() {
        double s = 0; for (float v : part) { s += (double) v * v; }
        lv = Math.max(Math.sqrt(s / HOP), lv * 0.97); double to = Math.min(8, Math.max(1, 1500 / Math.max(lv, 1)));
        System.arraycopy(raw, HOP, raw, 0, 480);
        /* turn down at once, turn up gently: a sudden voice after silence must not be distorted */
        for (int i = 0; i < HOP; i++) { double k = to < g ? to : g + (to - g) * i / HOP; raw[480 + i] = (float) Math.max(-32000, Math.min(32000, part[i] * k)); }
        g = to;
        System.arraycopy(seen, 1, seen, 0, WakeHead.T - 1); seen[WakeHead.T - 1] = ears.step(raw);
        if (++steps < WakeHead.T) { return 0; }
        float p = head.score(seen), m = Math.min(p, Math.min(p1, p2)); p2 = p1; p1 = p; return m;
    }

    /** Best score in one finished clip, with silence around it. */
    float clip(java.util.List<short[]> c) {
        reset(); feed(new short[HOP * 16]); float b = 0; for (short[] a : c) { b = Math.max(b, feed(a)); } b = Math.max(b, feed(new short[HOP * 4])); reset(); return b;
    }

    /** Plays a built-in "Hi Motu" and a look-alike to itself, so a phone or Portal that computes it wrongly is noticed. */
    float[] selfTest(Files am) throws java.io.IOException { return new float[]{clip(java.util.Collections.singletonList(pcm(am, "ww/yes.raw"))), clip(java.util.Collections.singletonList(pcm(am, "ww/no.raw")))}; }
    private static short[] pcm(Files am, String f) throws java.io.IOException { byte[] b = all(am.open(f)); short[] o = new short[b.length / 2]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(o); return o; }
}
