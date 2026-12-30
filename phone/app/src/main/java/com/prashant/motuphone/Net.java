package com.prashant.motuphone;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.Iterator;
import org.json.JSONObject;

/** Web calls for the page. Plain http is allowed only to a private address on the same network, which is where the Portal is. */
class Net {
    final int code; final String text;
    private Net(int c, String t) { code = c; text = t; }

    static Net call(String method, String url, String headers, String body) {
        HttpURLConnection c = null;
        try {
            URL u = new URL(url); boolean lan = false;
            if (u.getProtocol().equals("http")) { if (!u.getHost().matches("[0-9.]+") || !InetAddress.getByName(u.getHost()).isSiteLocalAddress()) { return new Net(0, "blocked"); } lan = true; }
            else if (!u.getProtocol().equals("https")) { return new Net(0, "blocked"); }
            c = (HttpURLConnection) u.openConnection(); c.setInstanceFollowRedirects(!lan); c.setRequestMethod(method); c.setConnectTimeout(lan ? 2500 : 12000); c.setReadTimeout(lan ? 6000 : 45000);
            JSONObject h = new JSONObject(headers == null || headers.isEmpty() ? "{}" : headers); for (Iterator<String> i = h.keys(); i.hasNext(); ) { String k = i.next(); c.setRequestProperty(k, h.getString(k)); }
            if (body != null && !body.isEmpty()) { byte[] b = body.getBytes("UTF-8"); c.setDoOutput(true); c.setFixedLengthStreamingMode(b.length); c.getOutputStream().write(b); }
            int st = c.getResponseCode(); InputStream in = st >= 400 ? c.getErrorStream() : c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream();
            if (in != null) { byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0 && o.size() < 9000000) { o.write(b, 0, n); } in.close(); }
            return new Net(st, o.toString("UTF-8"));
        } catch (Exception e) { return new Net(0, ""); } finally { if (c != null) { c.disconnect(); } }
    }

    /** opens a locked Motu backup made on the Portal (same format there) */
    static String unseal(String blob, String pass) throws Exception {
        blob = blob.trim(); if (!blob.startsWith("MOTU1.")) { throw new Exception("format"); }
        byte[] a = android.util.Base64.decode(blob.substring(6), android.util.Base64.DEFAULT);
        javax.crypto.SecretKeyFactory f = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
        byte[] k = f.generateSecret(new javax.crypto.spec.PBEKeySpec(pass.toCharArray(), java.util.Arrays.copyOfRange(a, 0, 16), 210000, 256)).getEncoded();
        javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding"); c.init(javax.crypto.Cipher.DECRYPT_MODE, new javax.crypto.spec.SecretKeySpec(k, "AES"), new javax.crypto.spec.GCMParameterSpec(128, java.util.Arrays.copyOfRange(a, 16, 28)));
        return new String(c.doFinal(a, 28, a.length - 28), "UTF-8");
    }
}
