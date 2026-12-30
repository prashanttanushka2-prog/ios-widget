package com.prashant.motu;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** The part trained for "Hi Motu": three small networks that look at the last 16 sound fingerprints and agree on one score, 0 to 1. */
class WakeHead {
    static final int T = 16, F = 96, C = 64, D = 32;
    private final float[][][] w; /* net, tensor, values */
    private static final int[] SIZES = {F, F, 3 * F * C, C, 3 * C * C, C, 2 * C * D, D, D, 1};

    WakeHead(InputStream in) throws IOException {
        DataInputStream d = new DataInputStream(in); byte[] b = new byte[4]; d.readFully(b);
        int n = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).getInt(); if (n < 1 || n > 9) { throw new IOException("model"); }
        w = new float[n][SIZES.length][];
        for (int i = 0; i < n; i++) { for (int k = 0; k < SIZES.length; k++) { b = new byte[SIZES[k] * 4]; d.readFully(b); w[i][k] = new float[SIZES[k]]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(w[i][k]); } }
        d.close();
    }

    /** x: 16 rows of 96, oldest first */
    float score(float[][] x) { double s = 0; for (float[][] m : w) { s += 1 / (1 + Math.exp(-one(m, x))); } return (float) (s / w.length); }

    private static float[][] conv(float[][] x, float[] k, float[] b, int in) {
        float[][] o = new float[x.length - 2][C];
        for (int t = 0; t < o.length; t++) {
            float[] r = o[t]; System.arraycopy(b, 0, r, 0, C);
            for (int j = 0; j < 3; j++) { float[] v = x[t + j]; for (int f = 0; f < in; f++) { float a = v[f]; if (a == 0) { continue; } int p = (j * in + f) * C; for (int c = 0; c < C; c++) { r[c] += a * k[p + c]; } } }
            for (int c = 0; c < C; c++) { if (r[c] < 0) { r[c] = 0; } }
        }
        return o;
    }
    private static float one(float[][] m, float[][] x) {
        float[][] n = new float[T][F]; for (int t = 0; t < T; t++) { for (int f = 0; f < F; f++) { n[t][f] = (x[t][f] - m[0][f]) / m[1][f]; } }
        float[][] h = conv(conv(n, m[2], m[3], F), m[4], m[5], C); float[] z = new float[2 * C];
        for (int c = 0; c < C; c++) { float mx = h[0][c], s = 0; for (float[] r : h) { mx = Math.max(mx, r[c]); s += r[c]; } z[c] = mx; z[C + c] = s / h.length; }
        float y = m[9][0]; for (int j = 0; j < D; j++) { float a = m[7][j]; for (int i = 0; i < 2 * C; i++) { a += z[i] * m[6][i * D + j]; } if (a > 0) { y += a * m[8][j]; } }
        return y;
    }
}
