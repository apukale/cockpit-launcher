package com.wagonr.carlauncher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Dark OSM map of India with live OpenWeatherMap cloud cover and a marker on the current location. */
final class WeatherMapView extends View {
    static final int TILE = 256;
    static final double INDIA_NORTH = 35.5, INDIA_SOUTH = 8.0, INDIA_WEST = 68.1, INDIA_EAST = 97.4;
    static final int BASE_Z = 5, MAX_LEVEL = 4;
    static final long CLOUD_MS = 3L * 60 * 60 * 1000L, OSM_MS = 14L * 24 * 60 * 60 * 1000L;
    static final long MAX_DISK = 24L * 1024 * 1024;
    private static final double K = 0.92;

    interface Listener { void onMapState(); }

    private static final class Tile { Bitmap bmp; boolean clouds; long at; }

    private final File dir;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(4);
    private final LruCache<String, Tile> mem = new LruCache<String, Tile>(48);
    private final HashSet<String> pending = new HashSet<String>();
    private final HashMap<String, Long> failed = new HashMap<String, Long>();
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF dst = new RectF();
    private final android.graphics.Rect srcR = new android.graphics.Rect();

    private float unit = 1f;
    private int accent = 0xFF2DD4BF;
    private double lat = 17.385, lon = 78.487;
    private String label = "";
    private volatile int level;
    private boolean active;
    private Listener listener;
    private boolean cloudsOk, cloudsTried;

    // camera: normalized world centre and pixels per world unit
    private double camX, camY, camS;
    private boolean camInit;
    private ValueAnimator anim;

    WeatherMapView(Context c) {
        super(c);
        dir = new File(c.getCacheDir(), "wxtiles");
        if (!dir.isDirectory()) dir.mkdirs();
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        io.execute(this::trim);
    }

    void setListener(Listener l) { listener = l; }
    void setStyle(float u, int a) { unit = u; accent = a; invalidate(); }
    int level() { return level; }
    boolean cloudsOk() { return cloudsOk; }
    boolean cloudsTried() { return cloudsTried; }

    void setActive(boolean on) {
        if (active == on) return;
        active = on;
        if (on) invalidate();
    }

    void setLocation(double la, double lo, String name) {
        boolean moved = Math.abs(la - lat) > 0.002 || Math.abs(lo - lon) > 0.002;
        String n = name == null ? "" : name;
        if (!moved && n.equals(label)) return;
        if (moved) { lat = la; lon = lo; }
        label = n;
        if (moved && level > 0 && anim == null) snap();
        invalidate();
    }

    void zoomBy(int d) {
        int nl = Math.max(0, Math.min(MAX_LEVEL, level + d));
        if (nl == level) return;
        level = nl;
        if (getWidth() == 0) { camInit = false; notifyState(); return; }
        final double fx = camX, fy = camY, fs = camS;
        final double[] t = target();
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(320);
        anim.setInterpolator(new DecelerateInterpolator(1.5f));
        anim.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            camS = fs * Math.pow(t[2] / fs, f);
            camX = fx + (t[0] - fx) * f;
            camY = fy + (t[1] - fy) * f;
            if (f >= 1f) anim = null;
            invalidate();
        });
        anim.start();
        notifyState();
    }

    private void notifyState() { if (listener != null) listener.onMapState(); }

    static double mx(double lon) { return (lon + 180) / 360; }
    static double my(double lat) {
        double r = Math.toRadians(Math.max(-85, Math.min(85, lat)));
        return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2;
    }

    private double[] target() {
        double x0 = mx(INDIA_WEST), x1 = mx(INDIA_EAST), y0 = my(INDIA_NORTH), y1 = my(INDIA_SOUTH);
        double inset = 14 * unit;
        double s = Math.min((getWidth() - 2 * inset) / (x1 - x0), (getHeight() - 2 * inset) / (y1 - y0));
        if (level == 0) return new double[]{(x0 + x1) / 2, (y0 + y1) / 2, s};
        return new double[]{mx(lon), my(lat), s * (1 << level)};
    }

    private void snap() {
        if (getWidth() == 0) return;
        double[] t = target();
        camX = t[0]; camY = t[1]; camS = t[2];
        camInit = true;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (anim != null) { anim.cancel(); anim = null; }
        snap();
    }

    @Override protected void onDraw(Canvas c) {
        int W = getWidth(), H = getHeight();
        c.drawColor(0xFF15171B);
        if (W == 0 || H == 0) return;
        if (!camInit) snap();
        int z = BASE_Z + level;
        if (anim != null) {
            // While animating, keep the lower zoom underneath so nothing flashes empty.
            int lo = Math.max(BASE_Z, Math.min(z, (int) Math.floor(Math.log(camS / target0()) / Math.log(2) + 0.01) + BASE_Z));
            if (lo != z) drawLayer(c, lo, W, H, false);
        }
        drawLayer(c, z, W, H, active);
        c.drawColor(0x28000000);
        drawMarker(c, W, H);
    }

    private double target0() {
        double inset = 14 * unit;
        return Math.min((getWidth() - 2 * inset) / (mx(INDIA_EAST) - mx(INDIA_WEST)), (getHeight() - 2 * inset) / (my(INDIA_SOUTH) - my(INDIA_NORTH)));
    }

    private void drawLayer(Canvas c, int z, int W, int H, boolean load) {
        int n = 1 << z;
        double size = camS / n;
        double ox = W / 2.0 - camX * camS, oy = H / 2.0 - camY * camS;
        int x0 = (int) Math.floor(-ox / size), x1 = (int) Math.floor((W - ox) / size);
        int y0 = Math.max(0, (int) Math.floor(-oy / size)), y1 = Math.min(n - 1, (int) Math.floor((H - oy) / size));
        for (int ty = y0; ty <= y1; ty++) for (int tx = x0; tx <= x1; tx++) {
            int wx = ((tx % n) + n) % n;
            String k = z + "_" + wx + "_" + ty;
            Tile t = mem.get(k);
            if (load) {
                long now = System.currentTimeMillis();
                if (t == null || now - t.at > (t.clouds ? CLOUD_MS : 120_000L)) request(k, z, wx, ty, now);
            }
            float l = (float) (ox + tx * size), tp = (float) (oy + ty * size);
            dst.set(l, tp, (float) (l + size) + 0.5f, (float) (tp + size) + 0.5f);
            if (t != null) { c.drawBitmap(t.bmp, null, dst, bmpPaint); continue; }
            // Placeholder: stretch the matching part of a lower-zoom tile already in memory.
            for (int up = 1; z - up >= BASE_Z; up++) {
                Tile par = mem.get((z - up) + "_" + (wx >> up) + "_" + (ty >> up));
                if (par == null) continue;
                int parts = 1 << up, bw = par.bmp.getWidth() / parts, bh = par.bmp.getHeight() / parts;
                int sx = (wx & (parts - 1)) * bw, sy = (ty & (parts - 1)) * bh;
                srcR.set(sx, sy, sx + bw, sy + bh);
                c.drawBitmap(par.bmp, srcR, dst, bmpPaint);
                break;
            }
        }
    }

    private void drawMarker(Canvas c, int W, int H) {
        float x = (float) ((mx(lon) - camX) * camS + W / 2.0), y = (float) ((my(lat) - camY) * camS + H / 2.0);
        if (x < -40 || y < -40 || x > W + 40 || y > H + 40) return;
        float halo = 40 * unit;
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(x, y, halo, new int[]{(accent & 0xFFFFFF) | 0xA0000000, accent & 0xFFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, halo, p);
        p.setShader(null);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, 10 * unit, p);
        p.setColor(accent);
        c.drawCircle(x, y, 7 * unit, p);
        if (label.isEmpty()) return;
        text.setTextSize(19 * unit);
        String s = label.length() > 18 ? label.substring(0, 17) + "…" : label;
        float tw = text.measureText(s), pad = 12 * unit, h = 34 * unit;
        float l = x + 18 * unit;
        if (l + tw + 2 * pad > W - 100 * unit) l = x - 18 * unit - tw - 2 * pad;
        dst.set(l, y - h / 2, l + tw + 2 * pad, y + h / 2);
        p.setColor(0xDB0A0C0F);
        c.drawRoundRect(dst, 9 * unit, 9 * unit, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, unit));
        p.setColor((accent & 0xFFFFFF) | 0x8C000000);
        c.drawRoundRect(dst, 9 * unit, 9 * unit, p);
        p.setStyle(Paint.Style.FILL);
        text.setColor(0xFFEEF1F4);
        Paint.FontMetrics fm = text.getFontMetrics();
        c.drawText(s, l + pad, y - (fm.ascent + fm.descent) / 2, text);
    }

    private void request(final String k, final int z, final int x, final int y, long now) {
        if (pending.contains(k)) return;
        Long f = failed.get(k);
        if (f != null && now - f < 30_000L) return;
        pending.add(k);
        io.execute(() -> {
            if (z != BASE_Z + level) { ui.post(() -> pending.remove(k)); return; }
            Tile t = null;
            try { t = load(k, z, x, y); } catch (Throwable ignored) {}
            final Tile done = t;
            ui.post(() -> {
                pending.remove(k);
                if (done == null) { failed.put(k, System.currentTimeMillis()); return; }
                failed.remove(k);
                mem.put(k, done);
                boolean changed = !cloudsTried || (done.clouds && !cloudsOk);
                cloudsTried = true;
                if (done.clouds) cloudsOk = true;
                if (changed) notifyState();
                invalidate();
            });
        });
    }

    private Tile load(String k, int z, int x, int y) {
        byte[] osm = cached("osm" + k + ".png", OSM_MS, "https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png");
        if (osm == null) return null;
        Bitmap b = BitmapFactory.decodeByteArray(osm, 0, osm.length);
        if (b == null) return null;
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        b.recycle();
        for (int i = 0; i < px.length; i++) px[i] = darkPixel(px[i]);
        Tile t = new Tile();
        t.bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        t.bmp.setPixels(px, 0, w, 0, 0, w, h);
        String key = BuildConfig.OPENWEATHERMAP_API_KEY;
        if (keyUsable(key)) {
            File cf = new File(dir, "clouds" + k + ".png");
            if (cf.length() == 0) {
                final Tile early = new Tile();
                early.bmp = t.bmp.copy(Bitmap.Config.ARGB_8888, false);
                early.at = System.currentTimeMillis();
                ui.post(() -> { if (mem.get(k) == null) { mem.put(k, early); invalidate(); } });
            }
            byte[] cl = cached("clouds" + k + ".png", CLOUD_MS,
                    "https://tile.openweathermap.org/map/clouds_new/" + z + "/" + x + "/" + y + ".png?appid=" + key);
            if (cl != null) {
                Bitmap cb = BitmapFactory.decodeByteArray(cl, 0, cl.length);
                if (cb != null) {
                    new Canvas(t.bmp).drawBitmap(cb, null, new RectF(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
                    cb.recycle();
                    t.clouds = true;
                }
            }
        }
        t.at = System.currentTimeMillis();
        return t;
    }

    static boolean keyUsable(String key) {
        if (key == null || key.length() < 16 || key.length() > 64) return false;
        for (int i = 0; i < key.length(); i++) {
            char ch = key.charAt(i);
            if (!((ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z'))) return false;
        }
        return true;
    }

    static int darkPixel(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        if (r - g > 12 && b - g > 8 && r < 235) return 0xFFE8C4FF;
        double or = K * 255 - K * (-0.574 * r + 1.43 * g + 0.144 * b) + 4;
        double og = K * 255 - K * (0.426 * r + 0.43 * g + 0.144 * b) + 6;
        double ob = K * 255 - K * (0.426 * r + 1.43 * g - 0.856 * b) + 18;
        double gr = (or + og + ob) / 3;
        or = or * 0.7 + gr * 0.3; og = og * 0.7 + gr * 0.3; ob = ob * 0.7 + gr * 0.3;
        return 0xFF000000 | (clamp(or) << 16) | (clamp(og) << 8) | clamp(ob);
    }

    private static int clamp(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }

    private byte[] cached(String name, long maxAge, String url) {
        File f = new File(dir, name);
        byte[] old = null;
        if (f.length() > 0) {
            try { old = readAll(new FileInputStream(f)); } catch (Throwable ignored) {}
            if (old != null && System.currentTimeMillis() - f.lastModified() < maxAge) return old;
        }
        byte[] data = download(url);
        if (data == null) return old;
        File tmp = new File(dir, name + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(data); } catch (Throwable ignored) {}
        if (!tmp.renameTo(f)) tmp.delete();
        return data;
    }

    private static byte[] download(String url) {
        HttpURLConnection cn = null;
        try {
            cn = (HttpURLConnection) new URL(url).openConnection();
            cn.setConnectTimeout(8000);
            cn.setReadTimeout(10000);
            cn.setRequestProperty("User-Agent", "WagonRCarLauncher/4.3 (personal car launcher)");
            if (cn.getResponseCode() != 200) return null;
            return readAll(cn.getInputStream());
        } catch (Throwable t) {
            return null;
        } finally {
            if (cn != null) cn.disconnect();
        }
    }

    static byte[] readAll(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
            return bo.toByteArray();
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    private void trim() {
        try {
            File[] fs = dir.listFiles();
            if (fs == null) return;
            long total = 0;
            for (File f : fs) total += f.length();
            if (total <= MAX_DISK) return;
            java.util.Arrays.sort(fs, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
            for (File f : fs) {
                if (total <= MAX_DISK * 3 / 4) break;
                long l = f.length();
                if (f.delete()) total -= l;
            }
        } catch (Throwable ignored) {}
    }

    void shutdown() { io.shutdownNow(); }
}
