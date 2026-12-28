package com.prashant.motu;

/**
 * Decides when someone starts and stops talking, one 0.1 s slice at a time.
 * Everything is measured against the room itself, never a fixed loudness, so a quiet or
 * far-away microphone works the same as a loud one.
 */
class SpeechGate {
    static final int WAIT = 0, TALK = 1, DONE = 2, NONE = 3;
    double noise, peak = 0;
    int state = WAIT, voiced = 0;
    boolean unsure = false;
    private final int skip, maxWait;
    private int frames = 0, talk = 0, quiet = 0, recent = 0;

    /** room: usual background level (0 if unknown). skip: slices to ignore while the tone plays. maxWait: slices to wait for a voice. */
    SpeechGate(double room, int skip, int maxWait) { noise = room; this.skip = skip; this.maxWait = maxWait; }

    int feed(double r) {
        if (state == DONE || state == NONE) { return state; }
        frames++;
        if (frames <= skip) { return state; }
        if (noise <= 0) { noise = Math.max(1, r); }
        if (r < noise) { noise = Math.max(1, noise * 0.6 + r * 0.4); } else if (state == WAIT) { noise = Math.min(r, noise * 1.01); }
        if (state == WAIT) {
            peak = Math.max(peak, r);
            recent = ((recent << 1) | (r > Math.max(noise * 1.9, noise + 25) ? 1 : 0)) & 15;
            if (Integer.bitCount(recent) >= 3) { state = TALK; voiced = 3; talk = 0; quiet = 0; peak = r; }
            else if (frames - skip >= maxWait) { unsure = peak > Math.max(noise * 1.45, noise + 14); state = unsure ? DONE : NONE; }
        } else {
            talk++; peak = Math.max(peak * 0.995, r);
            if (r > Math.max(Math.max(noise * 1.5, noise + 15), peak * 0.12)) { voiced++; quiet = 0; } else { quiet++; }
            if (quiet >= 12) {
                /* a short click or the end of the tone is not a command: keep waiting for the person */
                if (voiced < 5 && frames - skip < maxWait) { state = WAIT; recent = 0; peak = 0; } else { state = DONE; }
            }
            if (talk >= 130) { state = DONE; }
        }
        return state;
    }

    static double rms(byte[] b) {
        double s = 0; int n = b.length / 2;
        for (int i = 0; i < n; i++) { int v = (short) ((b[i * 2] & 0xff) | (b[i * 2 + 1] << 8)); s += (double) v * v; }
        return n == 0 ? 0 : Math.sqrt(s / n);
    }

    /** Takes out rumble and brings a faint recording up to a normal speaking level. */
    static byte[] louder(byte[] pcm) {
        int n = pcm.length / 2; if (n < 160) { return pcm; }
        double[] y = new double[n]; double px = 0, py = 0; int[] hist = new int[512];
        for (int i = 0; i < n; i++) {
            double v = (short) ((pcm[i * 2] & 0xff) | (pcm[i * 2 + 1] << 8));
            py = 0.965 * (py + v - px); px = v; y[i] = py;
            hist[(int) Math.min(511, Math.abs(py) / 64)]++;
        }
        int left = Math.max(1, n / 250), k = 511;
        while (k > 0 && (left -= hist[k]) > 0) { k--; }
        double g = Math.max(1, Math.min(30, 17000.0 / ((k + 1) * 64)));
        byte[] o = new byte[n * 2];
        for (int i = 0; i < n; i++) { int v = (int) Math.max(-32000, Math.min(32000, y[i] * g)); o[i * 2] = (byte) (v & 0xff); o[i * 2 + 1] = (byte) ((v >> 8) & 0xff); }
        return o;
    }
}
