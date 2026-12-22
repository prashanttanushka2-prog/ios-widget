package com.prashant.motu;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tiny LAN-only HTTP server so a phone can control the Portal. PIN protected; private-network clients only. */
public class RemoteServer {
    public static final int PORT = 8765;
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final Context ctx;
    private ServerSocket server;
    private Thread acceptor;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private volatile String pin = "";
    private volatile boolean enabled = false;
    private volatile String state = "{}";
    private final ConcurrentLinkedQueue<String> queue = new ConcurrentLinkedQueue<String>();
    private final Map<String, int[]> fails = new HashMap<String, int[]>(); // ip -> {count, lockUntilSec}
    private byte[] pageCache;

    public interface Host { void event(String kind); }
    private volatile Host host;
    private final java.io.File photos;
    private volatile String backup = null, restore = null;
    private volatile long backupUntil = 0;

    public RemoteServer(Context c, java.io.File photoDir) { ctx = c.getApplicationContext(); photos = photoDir; }
    public void setHost(Host h) { host = h; }
    /** The sealed backup can be downloaded for 15 minutes. */
    public void offerBackup(String b) { backup = b; backupUntil = System.currentTimeMillis() + 15 * 60000L; }
    public String takenRestore() { return restore; }
    private void tell(String k) { Host h = host; if (h != null) { h.event(k); } }
    private static byte[] body(InputStream in, int len) throws IOException {
        byte[] b = new byte[len]; int got = 0;
        while (got < len) { int r = in.read(b, got, len - got); if (r < 0) { throw new IOException("short"); } got += r; }
        return b;
    }

    public synchronized void configure(boolean on, String newPin) {
        pin = newPin == null ? "" : newPin;
        enabled = on && pin.length() >= 4;
        if (enabled) { start(); } else { stop(); }
    }
    public void setState(String json) { if (json != null && json.length() < 400000) { state = json; } }
    public String poll() {
        StringBuilder sb = new StringBuilder("[");
        String c; int n = 0;
        while ((c = queue.poll()) != null && n < 20) { if (n > 0) { sb.append(','); } sb.append(c); n++; }
        return sb.append(']').toString();
    }
    public boolean running() { return server != null && !server.isClosed(); }

    private synchronized void start() {
        if (running()) { return; }
        try {
            server = new ServerSocket(PORT, 8, null);
            acceptor = new Thread(new Runnable() { public void run() { loop(); } }, "motu-remote");
            acceptor.setDaemon(true);
            acceptor.start();
        } catch (IOException e) { server = null; }
    }
    private synchronized void stop() {
        try { if (server != null) { server.close(); } } catch (IOException e) { }
        server = null; queue.clear();
    }
    private void loop() {
        final ServerSocket s = server;
        while (s != null && !s.isClosed()) {
            try {
                final Socket k = s.accept();
                k.setSoTimeout(4000);
                pool.execute(new Runnable() { public void run() { try { handle(k); } catch (Throwable t) { } finally { try { k.close(); } catch (IOException e) { } } } });
            } catch (IOException e) { break; }
        }
    }
    private static boolean privateIp(InetAddress a) { return a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress(); }

    private void handle(Socket k) throws IOException {
        if (!privateIp(k.getInetAddress())) { return; }
        InputStream in = k.getInputStream();
        ByteArrayOutputStream hb = new ByteArrayOutputStream();
        int prev = 0, cur, matched = 0;
        while (hb.size() < 8192 && (cur = in.read()) != -1) {
            hb.write(cur);
            if (cur == '\n' && prev == '\r') { matched++; } else if (cur != '\r' && cur != '\n') { matched = 0; }
            if (cur == '\n' && prev == '\r' && matched >= 2) { break; }
            prev = cur;
        }
        String[] lines = new String(hb.toByteArray(), UTF8).split("\r\n");
        if (lines.length == 0) { return; }
        String[] rl = lines[0].split(" ");
        if (rl.length < 2) { return; }
        String method = rl[0], path = rl[1];
        int q = path.indexOf('?'); if (q >= 0) { path = path.substring(0, q); }
        int len = 0; String pinHdr = "";
        for (int i = 1; i < lines.length; i++) {
            int c = lines[i].indexOf(':'); if (c < 0) { continue; }
            String h = lines[i].substring(0, c).trim().toLowerCase(), v = lines[i].substring(c + 1).trim();
            if (h.equals("content-length")) { try { len = Integer.parseInt(v); } catch (Exception e) { } }
            else if (h.equals("x-pin")) { pinHdr = v; }
        }
        OutputStream out = k.getOutputStream();
        if (method.equals("GET") && (path.equals("/") || path.equals("/index.html"))) { send(out, 200, "text/html; charset=utf-8", page()); return; }
        if (method.equals("GET") && path.equals("/manifest.json")) {
            send(out, 200, "application/manifest+json", ("{\"name\":\"Motu Remote\",\"short_name\":\"Motu\",\"start_url\":\"/\",\"display\":\"standalone\",\"background_color\":\"#04050d\",\"theme_color\":\"#04050d\",\"icons\":[{\"src\":\"/icon.svg\",\"sizes\":\"any\",\"type\":\"image/svg+xml\"}]}").getBytes(UTF8)); return;
        }
        if (method.equals("GET") && path.equals("/icon.svg")) {
            send(out, 200, "image/svg+xml", ("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 100 100'><rect width='100' height='100' rx='22' fill='#05061a'/><circle cx='50' cy='50' r='26' fill='#6a5cff'/><circle cx='42' cy='42' r='9' fill='#8ff3ff'/></svg>").getBytes(UTF8)); return;
        }
        if (!path.startsWith("/api/")) { send(out, 404, "text/plain", "Not found".getBytes(UTF8)); return; }
        String ip = k.getInetAddress().getHostAddress();
        long now = System.currentTimeMillis() / 1000;
        synchronized (fails) {
            int[] f = fails.get(ip);
            if (f != null && f[1] > now) { send(out, 429, "application/json", "{\"error\":\"locked\"}".getBytes(UTF8)); return; }
        }
        boolean ok = enabled && MessageDigest.isEqual(pin.getBytes(UTF8), pinHdr.getBytes(UTF8));
        synchronized (fails) {
            int[] f = fails.get(ip); if (f == null) { f = new int[2]; fails.put(ip, f); }
            if (ok) { f[0] = 0; } else { f[0]++; if (f[0] >= 5) { f[1] = (int) (now + 60); f[0] = 0; } }
        }
        if (!ok) { send(out, 401, "application/json", "{\"error\":\"pin\"}".getBytes(UTF8)); return; }
        if (method.equals("GET") && path.equals("/api/state")) { send(out, 200, "application/json", state.getBytes(UTF8)); return; }
        if (method.equals("POST") && path.equals("/api/cmd")) {
            if (len <= 0 || len > 4096) { send(out, 400, "application/json", "{\"error\":\"size\"}".getBytes(UTF8)); return; }
            String cmd = new String(body(in, len), UTF8).trim();
            if (!cmd.startsWith("{") || queue.size() > 40) { send(out, 400, "application/json", "{\"error\":\"bad\"}".getBytes(UTF8)); return; }
            queue.add(cmd);
            send(out, 200, "application/json", "{\"ok\":true}".getBytes(UTF8)); return;
        }
        if (method.equals("POST") && path.equals("/api/photo")) {
            String[] have = photos.list(); int n = have == null ? 0 : have.length;
            if (len <= 1000 || len > 6000000 || n >= 1000) { send(out, 400, "application/json", "{\"error\":\"size\"}".getBytes(UTF8)); return; }
            byte[] b = body(in, len);
            if ((b[0] & 0xff) != 0xff || (b[1] & 0xff) != 0xd8) { send(out, 400, "application/json", "{\"error\":\"type\"}".getBytes(UTF8)); return; }
            java.io.File f = new java.io.File(photos, "phone-" + System.currentTimeMillis() + "-" + n + ".jpg");
            OutputStream fo = new java.io.FileOutputStream(f); try { fo.write(b); } finally { fo.close(); }
            tell("photo"); send(out, 200, "application/json", "{\"ok\":true}".getBytes(UTF8)); return;
        }
        if (method.equals("GET") && path.equals("/api/backup")) {
            if (backup == null || System.currentTimeMillis() > backupUntil) { backup = null; send(out, 404, "application/json", "{\"error\":\"none\"}".getBytes(UTF8)); return; }
            send(out, 200, "application/octet-stream", backup.getBytes(UTF8)); return;
        }
        if (method.equals("POST") && path.equals("/api/restore")) {
            if (len < 60 || len > 8000000) { send(out, 400, "application/json", "{\"error\":\"size\"}".getBytes(UTF8)); return; }
            String t = new String(body(in, len), UTF8).trim();
            if (!t.startsWith("MOTU1.")) { send(out, 400, "application/json", "{\"error\":\"type\"}".getBytes(UTF8)); return; }
            restore = t; tell("restore"); send(out, 200, "application/json", "{\"ok\":true}".getBytes(UTF8)); return;
        }
        send(out, 404, "application/json", "{\"error\":\"none\"}".getBytes(UTF8));
    }
    private byte[] page() throws IOException {
        if (pageCache == null) {
            InputStream is = ctx.getAssets().open("remote.html");
            ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[4096]; int n;
            while ((n = is.read(buf)) > 0) { b.write(buf, 0, n); }
            is.close(); pageCache = b.toByteArray();
        }
        return pageCache;
    }
    private void send(OutputStream out, int code, String type, byte[] body) throws IOException {
        String st = code == 200 ? "OK" : code == 400 ? "Bad Request" : code == 401 ? "Unauthorized" : code == 404 ? "Not Found" : "Too Many Requests";
        String h = "HTTP/1.1 " + code + " " + st + "\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length + "\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n\r\n";
        out.write(h.getBytes(UTF8)); out.write(body); out.flush();
    }
}
