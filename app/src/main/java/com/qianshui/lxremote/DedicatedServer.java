package com.qianshui.lxremote;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Build;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

public final class DedicatedServer {

    private static final DedicatedServer I = new DedicatedServer();
    public static final int PORT = 8554;
    public static final int DISCOVERY_PORT = 8555;
    public static final String PROBE = "DISCOVER|v1";
    public static final String TYPE = "LXREMOTE";
    private static final String PREF = "lxremote";
    private static final String K_PIN = "pin";

    private Context app;
    private LxRemoteService svc;
    private int pin = 2468;
    private volatile boolean running;
    private volatile boolean connected;
    private volatile String hostName = "";
    private DatagramSocket udp;
    private volatile ServerSocket server;
    private volatile Socket hostSocket;
    private volatile OutputStream hostOut;
    private final Object outLock = new Object();
    private volatile boolean shotBusy;
    private volatile long lastShotAt;
    private int[] cachedSize = new int[]{1080, 2400};

    private DedicatedServer() {
    }

    public static DedicatedServer get() {
        return I;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isConnected() {
        return connected;
    }

    public int pin() {
        return pin;
    }

    public String address() {
        return localIp() + ":" + PORT;
    }

    public static String typeOf() {
        return TYPE;
    }

    public void start(Context ctx, LxRemoteService service) {
        if (running) return;
        app = ctx.getApplicationContext();
        svc = service;
        SharedPreferences sp = app.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        pin = sp.getInt(K_PIN, 2468);
        if (pin < 1000 || pin > 9999) {
            pin = 2468;
            sp.edit().putInt(K_PIN, pin).apply();
        }
        cachedSize = svc.screenSize();
        running = true;
        Thread udpThread = new Thread(new Runnable() {
            @Override public void run() { udpLoop(); }
        }, "lxr-udp");
        udpThread.setDaemon(true);
        udpThread.start();
        Thread tcpThread = new Thread(new Runnable() {
            @Override public void run() { tcpLoop(); }
        }, "lxr-tcp");
        tcpThread.setDaemon(true);
        tcpThread.start();
        Thread frameThread = new Thread(new Runnable() {
            @Override public void run() { frameLoop(); }
        }, "lxr-frame");
        frameThread.setDaemon(true);
        frameThread.start();
    }

    public void stop() {
        running = false;
        connected = false;
        hostName = "";
        try { if (udp != null) udp.close(); } catch (Throwable ignored) {}
        try { if (server != null) server.close(); } catch (Throwable ignored) {}
        try { if (hostSocket != null) hostSocket.close(); } catch (Throwable ignored) {}
        udp = null;
        server = null;
        hostSocket = null;
        hostOut = null;
    }

    private void udpLoop() {
        try {
            DatagramSocket ds = new DatagramSocket(null);
            ds.setReuseAddress(true);
            ds.bind(new InetSocketAddress(DISCOVERY_PORT));
            udp = ds;
            byte[] buf = new byte[512];
            while (running) {
                DatagramPacket pk = new DatagramPacket(buf, buf.length);
                ds.receive(pk);
                String msg = new String(pk.getData(), pk.getOffset(), pk.getLength(), StandardCharsets.UTF_8).trim();
                if (!PROBE.equals(msg)) continue;
                String reply = "DEVICE|" + safe("LX远程专用端 · " + Build.MODEL) + "|" + safe(Build.MODEL)
                        + "|" + PORT + "|" + (connected ? "BUSY" : "IDLE") + "|" + pin + "|" + TYPE;
                byte[] rb = reply.getBytes(StandardCharsets.UTF_8);
                ds.send(new DatagramPacket(rb, rb.length, pk.getAddress(), pk.getPort()));
            }
        } catch (Throwable ignored) {
        }
    }

    private void tcpLoop() {
        try {
            ServerSocket ss = new ServerSocket();
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress(PORT));
            server = ss;
            while (running) {
                final Socket s = ss.accept();
                Thread t = new Thread(new Runnable() {
                    @Override public void run() { handle(s); }
                }, "lxr-host");
                t.setDaemon(true);
                t.start();
            }
        } catch (Throwable ignored) {
        }
    }

    private void handle(Socket s) {
        try {
            s.setTcpNoDelay(true);
            s.setSoTimeout(8000);
            InputStream is = s.getInputStream();
            OutputStream os = s.getOutputStream();
            String hello = readLine(is);
            if (hello == null) { close(s); return; }
            String[] p = split(hello);
            if (!"HELLO".equals(p[0])) {
                os.write("ERR|PROTO\n".getBytes(StandardCharsets.UTF_8));
                os.flush();
                close(s);
                return;
            }
            if (!String.valueOf(pin).equals(p[4].trim())) {
                os.write("ERR|PIN\n".getBytes(StandardCharsets.UTF_8));
                os.flush();
                close(s);
                return;
            }
            synchronized (this) {
                if (connected) {
                    os.write("ERR|BUSY\n".getBytes(StandardCharsets.UTF_8));
                    os.flush();
                    close(s);
                    return;
                }
                hostSocket = s;
                hostOut = os;
                hostName = p[1];
                connected = true;
            }
            String ok = "OK|1|" + safe("LX远程专用端 · " + Build.MODEL) + "|" + safe(Build.MODEL) + "\n";
            os.write(ok.getBytes(StandardCharsets.UTF_8));
            os.flush();
            s.setSoTimeout(0);
            try {
                while (running && connected) {
                    String line = readLine(is);
                    if (line == null) break;
                    final String[] c = split(line);
                    if ("PING".equals(c[0])) {
                        sendRaw("PONG|");
                    } else if ("CMD".equals(c[0])) {
                        String name = c[1];
                        String arg = c[2];
                        if ("STOP".equals(name)) break;
                        else if ("SH".equals(name)) {
                            final String cmd = unb64(arg);
                            Thread t = new Thread(new Runnable() {
                                @Override public void run() { handleShell(cmd); }
                            }, "lxr-sh");
                            t.setDaemon(true);
                            t.start();
                        } else if ("SNAP".equals(name)) {
                            captureNow();
                        } else if ("TOUCH".equals(name)) {
                            handleTouch(arg);
                        } else if ("NAV".equals(name)) {
                            if (svc != null) svc.dispatchNav(arg);
                        } else if ("INFO".equals(name)) {
                            int[] sz = svc != null ? svc.screenSize() : cachedSize;
                            String info = "设备：LX远程 专用端 · " + Build.MODEL + "\n型号：" + Build.MODEL
                                    + "\nAndroid：" + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
                                    + "\n屏幕：" + sz[0] + "x" + sz[1]
                                    + "\n权限：无障碍服务（手势 / 截图）、普通应用 shell（不带 root）"
                                    + "\n模式：专用端（仅用于被 LX 终端远程连接，不能当终端使用）";
                            sendRaw("INFO|" + b64(info));
                        }
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                synchronized (this) {
                    connected = false;
                    hostOut = null;
                    hostSocket = null;
                    hostName = "";
                }
                close(s);
            }
        } catch (Throwable t) {
            close(s);
        }
    }

    private void handleShell(String cmd) {
        String out;
        int code = 0;
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", cmd);
            pb.redirectErrorStream(true);
            p = pb.start();
            final Process fp = p;
            final ByteArrayOutputStream bos = new ByteArrayOutputStream();
            final int[] read = new int[1];
            Thread th = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        InputStream in = fp.getInputStream();
                        byte[] b = new byte[8192];
                        int n;
                        while ((n = in.read(b)) > 0) {
                            if (read[0] < 512 * 1024) {
                                bos.write(b, 0, Math.min(n, 512 * 1024 - read[0]));
                                read[0] += n;
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
            th.setDaemon(true);
            th.start();
            long end = System.currentTimeMillis() + 15000;
            while (System.currentTimeMillis() < end) {
                try {
                    code = p.exitValue();
                    break;
                } catch (IllegalThreadStateException e) {
                    try { Thread.sleep(30); } catch (InterruptedException ie) { break; }
                }
            }
            try { if (p.isAlive()) { p.destroyForcibly(); code = 124; } } catch (Throwable ignored) {}
            th.join(300);
            out = new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            out = "执行失败：" + t;
            code = 1;
        } finally {
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
        }
        if (out.isEmpty()) out = "(无输出)";
        if (out.length() > 200000) out = out.substring(out.length() - 200000);
        sendRaw("SHOUT|" + code + "|" + b64(out));
    }

    private void handleTouch(String arg) {
        try {
            String[] parts = arg.split(":", 3);
            if (parts.length < 3) return;
            long dur = Long.parseLong(parts[0].trim());
            String[] raw = parts[2].split(";");
            if (raw.length == 0 || raw.length > 120) return;
            float[][] pts = new float[raw.length][2];
            for (int i = 0; i < raw.length; i++) {
                String[] xy = raw[i].split(",");
                if (xy.length != 2) return;
                pts[i][0] = Float.parseFloat(xy[0].trim());
                pts[i][1] = Float.parseFloat(xy[1].trim());
            }
            if (svc != null) svc.dispatchTouch(dur, pts);
        } catch (Throwable ignored) {
        }
    }

    private void frameLoop() {
        while (running) {
            if (connected) captureNow();
            try {
                Thread.sleep(connected ? 900 : 350);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private void captureNow() {
        if (!connected) return;
        long now = System.currentTimeMillis();
        if (shotBusy || now - lastShotAt < 300) return;
        shotBusy = true;
        lastShotAt = now;
        LxRemoteService s = svc;
        if (s == null) { shotBusy = false; return; }
        s.capture(new LxRemoteService.ShotCallback() {
            @Override public void onShot(Bitmap bmp) {
                try {
                    if (bmp != null && connected) sendFrame(bmp);
                } catch (Throwable ignored) {
                } finally {
                    if (bmp != null && !bmp.isRecycled()) {
                        try { bmp.recycle(); } catch (Throwable ignored) {}
                    }
                    shotBusy = false;
                }
            }
        });
    }

    private void sendFrame(Bitmap bmp) {
        Bitmap scaled = null;
        try {
            int w = bmp.getWidth(), h = bmp.getHeight();
            int tw = Math.min(480, w);
            int th = Math.max(1, h * tw / Math.max(1, w));
            scaled = Bitmap.createScaledBitmap(bmp, tw, th, true);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, 38, bos);
            byte[] jpeg = bos.toByteArray();
            OutputStream os = hostOut;
            if (os == null || !connected) return;
            String head = "FR|" + tw + "|" + th + "|0|" + jpeg.length + "|" + System.currentTimeMillis() + "\n";
            synchronized (outLock) {
                os.write(head.getBytes(StandardCharsets.UTF_8));
                os.write(jpeg);
                os.flush();
            }
        } catch (Throwable ignored) {
        } finally {
            if (scaled != null && scaled != bmp) scaled.recycle();
        }
    }

    private void sendRaw(String line) {
        OutputStream os = hostOut;
        if (os == null || !connected) return;
        try {
            synchronized (outLock) {
                os.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
        } catch (Throwable t) {
            try { if (hostSocket != null) hostSocket.close(); } catch (Throwable ignored) {}
        }
    }

    private static String readLine(InputStream in) throws java.io.IOException {
        StringBuilder sb = new StringBuilder(64);
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') return sb.toString();
            if (b != '\r') sb.append((char) b);
            if (sb.length() > 8192) return sb.toString();
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    private static String[] split(String line) {
        String[] out = new String[10];
        int idx = 0, start = 0;
        for (int i = 0; i <= line.length(); i++) {
            if (i == line.length() || line.charAt(i) == '|') {
                if (idx < out.length) out[idx++] = line.substring(start, i);
                start = i + 1;
            }
        }
        while (idx < out.length) out[idx++] = "";
        return out;
    }

    private static String safe(String s) {
        if (s == null) return "";
        return s.replace('|', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    private static String b64(String s) {
        return Base64.encodeToString((s == null ? "" : s).getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    private static String unb64(String s) {
        try {
            return new String(Base64.decode(s == null ? "" : s, Base64.DEFAULT), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    private static void close(Socket s) {
        try { if (s != null) s.close(); } catch (Throwable ignored) {}
    }

    public String localIp() {
        try {
            ArrayList<String> ips = new ArrayList<String>();
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress ia : Collections.list(ni.getInetAddresses())) {
                    if (ia instanceof Inet4Address && !ia.isLoopbackAddress() && ia.isSiteLocalAddress()) {
                        ips.add(ia.getHostAddress());
                    }
                }
            }
            for (String s : ips) {
                if (s.startsWith("192.168.")) return s;
            }
            if (!ips.isEmpty()) return ips.get(0);
        } catch (Throwable ignored) {
        }
        return "未知";
    }
}
