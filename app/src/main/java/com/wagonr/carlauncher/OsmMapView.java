package com.wagonr.carlauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.location.Address;
import android.location.Geocoder;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Live OpenStreetMap tile view centred on the car's GPS position, heading-up arrow.
 * Tiles are cached on disk (files/osm) so areas already seen keep showing offline.
 * Draws no route: the route stays in the navigation app.
 */
public class OsmMapView extends View {
    public interface StreetListener { void onStreet(String street); }

    private static final int TILE = 256;
    private static final int ZOOM = 16;
    private static final long MAX_DISK = 60L * 1024 * 1024;

    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(48);
    private final Set<String> pending = new HashSet<String>();
    private final Set<String> failed = new HashSet<String>();
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final File dir;

    private double lat = Double.NaN, lon = Double.NaN;
    private float bearing = 0f;
    private boolean hasBearing = false;
    private boolean servedFromCacheOnly = true;
    private boolean anyTile = false;
    private StreetListener streetListener;
    private String lastStreet = "";
    private double geoLat = Double.NaN, geoLon = Double.NaN;
    private long geoAt = 0;
    private boolean geoRunning = false;

    public OsmMapView(Context c) {
        super(c);
        dir = new File(c.getFilesDir(), "osm");
        if (!dir.isDirectory()) dir.mkdirs();
        // Standard OSM tiles -> dark automotive look (invert, keep hue, slightly desaturate)
        ColorMatrix inv = new ColorMatrix(new float[]{
                -0.82f, 0, 0, 0, 222,
                0, -0.82f, 0, 0, 226,
                0, 0, -0.78f, 0, 232,
                0, 0, 0, 1, 0});
        ColorMatrix sat = new ColorMatrix();
        sat.setSaturation(0.55f);
        sat.postConcat(inv);
        bmpPaint.setColorFilter(new ColorMatrixColorFilter(sat));
    }

    public void setStreetListener(StreetListener l) { streetListener = l; }
    public String getStreet() { return lastStreet; }
    public boolean hasPosition() { return !Double.isNaN(lat); }
    public boolean isOffline() {
        if (!isOnline()) return true;
        synchronized (pending) { return !failed.isEmpty() && !anyTile; }
    }
    private float unit = 1f;
    private int accent = 0xFF2DD4BF;
    public void setStyle(float unit, int accent) { this.unit = unit; this.accent = accent; invalidate(); }
    public boolean hasTiles() { return anyTile; }
    private int carKind = CarArt.HATCH, carColor = CarArt.COLORS[0];
    public void setCar(int kind, int color) { carKind = kind; carColor = color; invalidate(); }

    public void setPosition(double la, double lo, float brg, boolean bearingValid) {
        lat = la; lon = lo;
        if (bearingValid) { bearing = brg; hasBearing = true; }
        invalidate();
        maybeGeocode();
    }

    private boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return false;
        }
    }

    private static double lonToX(double lon, int z) { return (lon + 180.0) / 360.0 * (1 << z); }
    private static double latToY(double lat, int z) {
        double r = Math.toRadians(lat);
        return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * (1 << z);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float d = unit;
        c.drawColor(0xFF1B2026);
        anyTile = false;
        boolean allFromCache = true;
        if (!Double.isNaN(lat)) {
            double cx = lonToX(lon, ZOOM) * TILE, cy = latToY(lat, ZOOM) * TILE;
            // position arrow sits slightly below centre so more road ahead is visible
            float ax = w / 2f, ay = h * 0.60f;
            double left = cx - ax, top = cy - ay;
            int n = 1 << ZOOM;
            int tx0 = (int) Math.floor(left / TILE), tx1 = (int) Math.floor((left + w) / TILE);
            int ty0 = (int) Math.floor(top / TILE), ty1 = (int) Math.floor((top + h) / TILE);
            for (int ty = ty0; ty <= ty1; ty++) {
                if (ty < 0 || ty >= n) continue;
                for (int tx = tx0; tx <= tx1; tx++) {
                    int wx = ((tx % n) + n) % n;
                    String key = ZOOM + "_" + wx + "_" + ty;
                    Bitmap b = mem.get(key);
                    if (b == null) { b = loadCached(key); }
                    if (b == null) { request(key, wx, ty); continue; }
                    anyTile = true;
                    c.drawBitmap(b, (float) (tx * TILE - left), (float) (ty * TILE - top), bmpPaint);
                }
            }
            // position halo + arrow
            p.setStyle(Paint.Style.FILL);
            p.setShader(new android.graphics.RadialGradient(ax, ay, 52 * d, new int[]{(accent & 0xFFFFFF) | 0x80000000, accent & 0xFFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(ax, ay, 52 * d, p);
            p.setShader(null);
            c.save();
            c.translate(ax, ay);
            if (hasBearing) c.rotate(bearing);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * d); p.setColor((accent & 0xFFFFFF) | 0x66000000);
            c.drawCircle(0, 0, 34 * d, p);
            p.setStyle(Paint.Style.FILL);
            CarArt.draw(c, carKind, carColor, accent, 1.2f * d);
            c.restore();
        }
        if (!anyTile) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF8B949E);
            p.setTextSize(15 * d);
            p.setTextAlign(Paint.Align.CENTER);
            String msg = Double.isNaN(lat) ? "Waiting for GPS" : (isOnline() ? "Loading map…" : "Map not cached here yet");
            c.drawText(msg, w / 2f, h * 0.36f, p);
        }
    }

    /** Cached tiles are decoded straight away so the map shows immediately (and offline). */
    private Bitmap loadCached(String key) {
        synchronized (pending) { if (failed.contains(key) && !new File(dir, key + ".png").exists()) return null; }
        try {
            File f = new File(dir, key + ".png");
            if (f.length() <= 0) return null;
            byte[] data = readAll(new java.io.FileInputStream(f));
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (b != null) mem.put(key, b);
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    private void request(final String key, final int x, final int y) {
        synchronized (pending) {
            if (pending.contains(key) || failed.contains(key)) return;
            pending.add(key);
        }
        io.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                try {
                    File f = new File(dir, key + ".png");
                    byte[] data = null;
                    if (f.length() > 0) {
                        data = readAll(new java.io.FileInputStream(f));
                    } else if (isOnline()) {
                        data = download(ZOOM, x, y);
                        if (data != null) {
                            try (FileOutputStream o = new FileOutputStream(f)) { o.write(data); } catch (Throwable ignored) {}
                            servedFromCacheOnly = false;
                        }
                    }
                    if (data != null) b = BitmapFactory.decodeByteArray(data, 0, data.length);
                } catch (Throwable ignored) {}
                final Bitmap fb = b;
                ui.post(new Runnable() {
                    @Override public void run() {
                        synchronized (pending) {
                            pending.remove(key);
                            if (fb == null) failed.add(key);
                        }
                        if (fb != null) { mem.put(key, fb); invalidate(); }
                    }
                });
            }
        });
    }

    /** Retry failed tiles later (e.g. network came back). */
    public void retryFailed() {
        synchronized (pending) { failed.clear(); }
        invalidate();
    }

    private static byte[] download(int z, int x, int y) {
        HttpURLConnection cn = null;
        try {
            URL u = new URL("https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png");
            cn = (HttpURLConnection) u.openConnection();
            cn.setConnectTimeout(8000);
            cn.setReadTimeout(10000);
            cn.setRequestProperty("User-Agent", "WagonRCarLauncher/4.0 (personal car launcher)");
            if (cn.getResponseCode() != 200) return null;
            return readAll(cn.getInputStream());
        } catch (Throwable t) {
            return null;
        } finally {
            if (cn != null) cn.disconnect();
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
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

    /** Keeps the disk cache bounded (oldest files removed first). */
    public void trimCache() {
        io.execute(new Runnable() {
            @Override public void run() {
                try {
                    File[] fs = dir.listFiles();
                    if (fs == null) return;
                    long total = 0;
                    for (File f : fs) total += f.length();
                    if (total <= MAX_DISK) return;
                    java.util.Arrays.sort(fs, new java.util.Comparator<File>() {
                        @Override public int compare(File a, File b) { return Long.compare(a.lastModified(), b.lastModified()); }
                    });
                    for (File f : fs) {
                        if (total <= MAX_DISK * 3 / 4) break;
                        long l = f.length();
                        if (f.delete()) total -= l;
                    }
                } catch (Throwable ignored) {}
            }
        });
    }

    private void maybeGeocode() {
        if (Double.isNaN(lat) || geoRunning) return;
        long now = System.currentTimeMillis();
        if (!Double.isNaN(geoLat)) {
            float[] res = new float[1];
            android.location.Location.distanceBetween(geoLat, geoLon, lat, lon, res);
            if (res[0] < 40 && now - geoAt < 60000) return;
        }
        if (now - geoAt < 8000) return;
        geoRunning = true;
        geoAt = now;
        final double la = lat, lo = lon;
        io.execute(new Runnable() {
            @Override public void run() {
                String street = null;
                try {
                    if (Geocoder.isPresent()) {
                        Geocoder g = new Geocoder(getContext(), Locale.getDefault());
                        List<Address> as = g.getFromLocation(la, lo, 1);
                        if (as != null && !as.isEmpty()) {
                            Address a = as.get(0);
                            street = a.getThoroughfare();
                            if (street == null || street.equalsIgnoreCase("Unnamed Road")) street = a.getSubLocality();
                            if (street == null) street = a.getLocality();
                            if (street == null) street = a.getSubAdminArea();
                            if (street == null) street = a.getFeatureName();
                        }
                    }
                } catch (Throwable ignored) {}
                final String s = street == null ? "" : street;
                ui.post(new Runnable() {
                    @Override public void run() {
                        geoRunning = false;
                        geoLat = la; geoLon = lo;
                        if (!s.isEmpty()) lastStreet = s;
                        if (streetListener != null) streetListener.onStreet(lastStreet);
                    }
                });
            }
        });
    }
}
