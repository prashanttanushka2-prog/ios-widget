package com.prashant.motu;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Google's small speech embedding network (Apache 2.0, as packaged by openWakeWord) in plain Java: 0.08 s of sound in, one
 * fingerprint of 96 numbers out. It works row by row and remembers what it already worked out, so it needs about a tenth of
 * the usual effort and no native library.
 */
class SoundNet {
    private final float[] win, bank; private final int[] lo = new int[32], hi = new int[32];
    private final Layer[] ls; private final float[] re = new float[512], im = new float[512], cos = new float[256], sin = new float[256];
    private float[] out;

    private static class Layer { int type, kt, kf, in, ch; float[] w, b; float[][] old; int n; }

    private static float[] fl(DataInputStream d, int n) throws IOException { byte[] b = new byte[n * 4]; d.readFully(b); float[] f = new float[n]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(f); return f; }
    private static int in(DataInputStream d) throws IOException { return Integer.reverseBytes(d.readInt()); }

    SoundNet(InputStream s) throws IOException {
        DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(s, 65536)); win = fl(d, 512); bank = fl(d, 257 * 32);
        for (int m = 0; m < 32; m++) { lo[m] = 257; for (int k = 0; k < 257; k++) { if (bank[k * 32 + m] != 0) { lo[m] = Math.min(lo[m], k); hi[m] = k + 1; } } }
        int n = in(d); if (n < 5 || n > 60) { throw new IOException("model"); } ls = new Layer[n];
        for (int i = 0; i < n; i++) { Layer l = new Layer(); l.type = in(d); l.kt = in(d); l.kf = in(d); l.in = in(d); l.ch = in(d); boolean bias = in(d) == 1; if (l.type == 1) { l.w = fl(d, l.kt * l.kf * l.in * l.ch); if (bias) { l.b = fl(d, l.ch); } } l.old = new float[l.kt][]; ls[i] = l; }
        d.close(); for (int i = 0; i < 256; i++) { cos[i] = (float) Math.cos(2 * Math.PI * i / 512); sin[i] = (float) Math.sin(2 * Math.PI * i / 512); }
        reset();
    }

    void reset() { for (Layer l : ls) { l.n = 0; java.util.Arrays.fill(l.old, null); } float[] one = new float[32]; java.util.Arrays.fill(one, 1); for (int i = 0; i < 68; i++) { push(0, one.clone()); } }

    /** x: 1760 samples, the last 480 of the previous step and 1280 new ones. Returns 96 numbers. */
    float[] step(float[] x) {
        float[][] m = new float[8][32]; float top = -1e9f;
        for (int t = 0; t < 8; t++) {
            for (int i = 0; i < 512; i++) { re[i] = x[t * 160 + i] * win[i]; im[i] = 0; }
            fft(); for (int k = 0; k <= 256; k++) { re[k] = re[k] * re[k] + im[k] * im[k]; }
            for (int j = 0; j < 32; j++) { double s = 0; for (int k = lo[j]; k < hi[j]; k++) { s += re[k] * bank[k * 32 + j]; } float v = (float) (10 * Math.log10(Math.max(s, 1e-10))); m[t][j] = v; top = Math.max(top, v); }
        }
        out = null; for (float[] r : m) { for (int j = 0; j < 32; j++) { r[j] = Math.max(r[j], top - 80) / 10 + 2; } push(0, r); }
        return out;
    }

    private void fft() {
        for (int i = 1, j = 0; i < 512; i++) { int b = 256; for (; (j & b) != 0; b >>= 1) { j ^= b; } j ^= b; if (i < j) { float t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; } }
        for (int n = 2; n <= 512; n <<= 1) { int h = n / 2, s = 512 / n; for (int i = 0; i < 512; i += n) { for (int k = 0; k < h; k++) { float c = cos[k * s], d = -sin[k * s], a = re[i + k + h], b = im[i + k + h], p = a * c - b * d, q = a * d + b * c; re[i + k + h] = re[i + k] - p; im[i + k + h] = im[i + k] - q; re[i + k] += p; im[i + k] += q; } } }
    }

    /** One new row of layer at's input; each layer passes a row on as soon as it has enough of them. */
    private void push(int at, float[] row) {
        if (at == ls.length) { out = row; return; }
        Layer l = ls[at]; float[][] o = l.old;
        for (int i = 1; i < l.kt; i++) { o[i - 1] = o[i]; } o[l.kt - 1] = row; l.n++;
        if (l.n < l.kt) { return; }
        if (l.type == 2) {
            if (l.kt == 2) { l.n = 0; }
            int c = at > 0 ? chans(at) : 1, f = row.length / c / l.kf; float[] r = new float[f * c]; java.util.Arrays.fill(r, -1e9f);
            for (float[] v : o) { for (int i = 0; i < f; i++) { for (int k = 0; k < l.kf; k++) { for (int j = 0; j < c; j++) { float a = v[(i * l.kf + k) * c + j]; if (a > r[i * c + j]) { r[i * c + j] = a; } } } } }
            push(at + 1, r); return;
        }
        int nf = row.length / l.in, ch = l.ch, ci = l.in, pad = l.kf / 2; float[] r = new float[nf * ch], w = l.w, acc = new float[ch];
        for (int f = 0; f < nf; f++) {
            if (l.b != null) { System.arraycopy(l.b, 0, acc, 0, ch); } else { java.util.Arrays.fill(acc, 0); }
            for (int t = 0; t < l.kt; t++) {
                float[] v = o[t];
                for (int k = 0; k < l.kf; k++) {
                    int g = f + k - pad; if (g < 0 || g >= nf) { continue; }
                    int base = (t * l.kf + k) * ci * ch, q = g * ci, i = 0;
                    for (; i + 3 < ci; i += 4) {
                        float a = v[q + i], b = v[q + i + 1], c = v[q + i + 2], d = v[q + i + 3]; int p = base + i * ch, p1 = p + ch, p2 = p1 + ch, p3 = p2 + ch;
                        for (int j = 0; j < ch; j++) { acc[j] += a * w[p + j] + b * w[p1 + j] + c * w[p2 + j] + d * w[p3 + j]; }
                    }
                    for (; i < ci; i++) { float a = v[q + i]; int p = base + i * ch; for (int j = 0; j < ch; j++) { acc[j] += a * w[p + j]; } }
                }
            }
            if (l.b != null) { for (int j = 0; j < ch; j++) { float a = acc[j]; r[f * ch + j] = a >= 0 ? a : Math.max(a * 0.2f, -0.4f); } } else { System.arraycopy(acc, 0, r, f * ch, ch); }
        }
        push(at + 1, r);
    }
    private int chans(int at) { for (int i = at - 1; i >= 0; i--) { if (ls[i].type == 1) { return ls[i].ch; } } return 1; }
}
