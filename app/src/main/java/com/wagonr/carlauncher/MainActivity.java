package com.wagonr.carlauncher;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Wagon R car launcher v4: four swipeable screens, pinned dock and built-in settings on a 1280x720 stage. */
public class MainActivity extends Activity implements MediaTrackerService.Listener {

    static final int REQ_LOCATION = 41, REQ_STORAGE = 42, REQ_IMPORT = 43;
    static final int BG = 0xFF0A0C0F, PANEL = 0xFF13171C, STROKE = 0xFF222A32, INNER = 0xFF1A2027, INNER_S = 0xFF262F38;
    static final int TEXT = 0xFFEEF1F4, SOFT = 0xFFC5CDD5, MUTED = 0xFF9AA3AD, DIMTX = 0xFF8B949E, LABEL = 0xFF7F8994, ICON = 0xFFD5DCE3;
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    static final float BAR = 64, TOP = 70, PH = 542, X = PH - 540, OV = 620 - BAR;

    SharedPreferences prefs;
    LauncherPrefs cfg;
    final Handler handler = new Handler(Looper.getMainLooper());
    float scale = 1f;
    int accent, accentBg, accentLine, onAccent, edge, soft, tintBg, tintEdge, labelTint;

    FrameLayout root, stage;
    Pager pager;
    FrameLayout[] pageViews = new FrameLayout[LauncherPrefs.PAGES];
    WeatherMapView wxMap;
    WeatherPage wxPage;
    JSONObject wxData;
    String wxArea = "";
    boolean wxFailed;
    LinearLayout dots, dock;
    FrameLayout appsCue;
    TextView appsCueTv;
    View dimOverlay;
    SettingsUi settings;
    FrameLayout drawerOverlay;

    TextView clockTv, dateTv, wxTv, wxPlace;
    ImageView wxIc, btIc, wifiIc;

    // map
    OsmMapView mapView;
    FrameLayout mapPanel;
    LinearLayout pills, gpsPill, netPill, streetChip, turnStrip;
    View gpsDot, netDot;
    TextView gpsPillTv, netPillTv, streetTv, turnDist, turnSep, turnText, etaTv;
    ImageView turnIc;

    // drive
    TextView speedTv, unitTv, tripTv, timeTv, avgTv;
    TextView speed2Tv, unit2Tv, trip2Tv, time2Tv, avg2Tv, top2Tv, headTv, altTv, gps2Tv;
    View gps2Dot;
    RadioPlayer radio;
    RadioPage radioPage;
    MediaUi m1, m2;
    LinearLayout dimBtn, btBtn;
    TextView volTv, vol2Tv;
    Widgets.Slider volSlider;
    final List<LinearLayout> sourcePills = new ArrayList<LinearLayout>();
    int lastSource = -1;

    // apps
    FrameLayout appsGrid;
    int appPage;
    final List<AppEntry> apps = new ArrayList<AppEntry>();

    // state
    int page;
    boolean navigating;
    String navTitle = "", navText = "", navSub = "", navPkg = "";
    boolean mediaPlaying, mediaHas;
    String mediaApp = "", mTitle = "", mArtist = "", mAlbum = "";
    Bitmap mArt;
    int dimLevel;

    LocationManager lm;
    boolean gpsRegistered, hasFix;
    long lastFixAt;
    float gpsSpeedKmh, topKmh, heading = -1f;
    double altitude = Double.NaN;
    Location lastLoc;
    float tripMeters;
    long tripMovingMs, tripLastTick;

    String wxText = "", wxPlaceText = "";
    long wxAt;
    boolean wxRunning;
    double wxLat = 17.385, wxLon = 78.487;
    boolean wxFromGps;
    String street = "";

    private final LocationListener locListener = new LocationListener() {
        @Override public void onLocationChanged(Location loc) { onGps(loc); }
        @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
        @Override public void onProviderEnabled(String provider) { updateSpeedUi(); }
        @Override public void onProviderDisabled(String provider) { hasFix = false; updateSpeedUi(); }
    };

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (hasFix && SystemClock.elapsedRealtime() - lastFixAt > 5000) { hasFix = false; gpsSpeedKmh = 0f; }
            refreshAll();
            maybeFetchWeather();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("launcher", MODE_PRIVATE);
        cfg = new LauncherPrefs(this);
        if (cfg.navApp.isEmpty() && prefs.getString("nav_app", null) != null && !cfg.sp.contains("config")) {
            cfg.navApp = prefs.getString("nav_app", "");
            cfg.roles[0] = cfg.navApp;
        }
        tripMeters = prefs.getFloat("trip_m", 0f);
        tripMovingMs = prefs.getLong("trip_ms", 0L);
        topKmh = prefs.getFloat("trip_top", 0f);
        dimLevel = prefs.getInt("dim4", 0);
        if (prefs.contains("wx_lat")) {
            wxLat = prefs.getFloat("wx_lat", 17.385f); wxLon = prefs.getFloat("wx_lon", 78.487f);
            wxFromGps = prefs.getBoolean("wx_gps", false);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        mapView = new OsmMapView(this);
        mapView.setStreetListener(s -> { street = s == null ? "" : s; updateStreet(); });
        mapView.setOnClickListener(v -> openNavApp());
        mapView.trimCache();
        if (prefs.contains("last_lat")) mapView.setPosition(prefs.getFloat("last_lat", 0), prefs.getFloat("last_lon", 0), 0, false);
        wxMap = new WeatherMapView(this);
        radio = new RadioPlayer(this, this::onRadioChanged);
        try {
            String cached = prefs.getString("wx_json", null);
            if (cached != null) {
                wxData = new JSONObject(cached);
                wxText = Math.round(wxData.getJSONObject("current").getDouble("temperature_2m")) + "°C";
                wxPlaceText = prefs.getString("wx_place", "");
                wxArea = prefs.getString("wx_area", "");
            }
        } catch (Throwable t) { wxData = null; wxText = ""; }
        page = cfg.home;
        loadApps();
        buildUi();
        if (!welcomed) {
            welcomed = true;
            if (cfg.welcomeEnabled) showWelcome();
        }
    }

    private static boolean welcomed;
    FrameLayout welcome;
    private final Runnable welcomeTimeout = this::dismissWelcome;

    void showWelcome() {
        removeWelcome();
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        welcome = WelcomeOverlay.build(this, cfg.driverName, cfg.carName, hour);
        welcome.setClickable(true);
        welcome.setOnClickListener(v -> dismissWelcome());
        stage.addView(welcome, new FrameLayout.LayoutParams(MATCH, MATCH));
        handler.postDelayed(welcomeTimeout, 2500);
    }

    void dismissWelcome() {
        handler.removeCallbacks(welcomeTimeout);
        final FrameLayout w = welcome;
        if (w == null) return;
        welcome = null;
        w.setOnClickListener(null);
        w.animate().alpha(0f).setDuration(350).withEndAction(() -> {
            if (w.getParent() != null) ((ViewGroup) w.getParent()).removeView(w);
        }).start();
    }

    private void removeWelcome() {
        handler.removeCallbacks(welcomeTimeout);
        if (welcome != null && welcome.getParent() != null) ((ViewGroup) welcome.getParent()).removeView(welcome);
        welcome = null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        immersive();
        loadApps();
        rebuildDock();
        rebuildApps();
        if (settings != null && settings.isOpen()) settings.render();
        MediaTrackerService.setListener(this);
        startGpsIfAllowed();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
        mapView.retryFailed();
        renderMedia();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopGps();
        handler.removeCallbacks(ticker);
        saveTrip();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(welcomeTimeout);
        MediaTrackerService.setListener(null);
        if (wxMap != null) wxMap.shutdown();
        if (radio != null) radio.release();
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onBackPressed() {
        if (welcome != null) { dismissWelcome(); return; }
        if (settings.isOpen()) { settings.back(); return; }
        if (drawerOverlay != null) { closeDrawer(); return; }
        if (page != cfg.home) goTo(cfg.home, true);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        settings.close();
        closeDrawer();
        goTo(cfg.home, false);
    }

    // ================= helpers =================

    int px(float d) { return Math.round(d * scale); }

    TextView tv(String text, float size, int color, int weight) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale);
        if (weight == 2) t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        else if (weight == 1) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        else if (weight == 3) t.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        else t.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(false);
        return t;
    }

    TextView label(String s, float size, int color) {
        TextView t = tv(s.toUpperCase(Locale.US), size, color, 1);
        t.setLetterSpacing(0.11f);
        return t;
    }

    GradientDrawable rounded(int fill, int stroke, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius * scale);
        if (stroke != 0) g.setStroke(Math.max(1, px(1)), stroke);
        return g;
    }

    GradientDrawable oval(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        if (stroke != 0) g.setStroke(Math.max(1, px(1)), stroke);
        return g;
    }

    ImageView icon(int kind, int color) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new IconDrawable(kind, color));
        return iv;
    }

    void setIcon(ImageView iv, int kind, int color) { iv.setImageDrawable(new IconDrawable(kind, color)); }

    FrameLayout panel() {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(rounded(PANEL, edge, 14));
        f.setClipToOutline(true);
        return f;
    }

    LinearLayout hbox() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    LinearLayout vbox() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }

    <T extends View> T at(FrameLayout parent, T v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w < 0 ? WRAP : px(w), h < 0 ? WRAP : px(h));
        lp.leftMargin = px(x); lp.topMargin = px(y);
        parent.addView(v, lp);
        return v;
    }

    LinearLayout.LayoutParams lp(float w, float h) {
        return new LinearLayout.LayoutParams(w == MATCH || w == WRAP ? (int) w : px(w), h == MATCH || h == WRAP ? (int) h : px(h));
    }

    LinearLayout.LayoutParams lpm(float w, float h, float l, float t) {
        LinearLayout.LayoutParams p = lp(w, h); p.leftMargin = px(l); p.topMargin = px(t); return p;
    }

    LinearLayout.LayoutParams grow(float h) {
        return new LinearLayout.LayoutParams(0, h == MATCH || h == WRAP ? (int) h : px(h), 1f);
    }

    FrameLayout centerText(TextView t) {
        FrameLayout f = new FrameLayout(this);
        f.addView(t, new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER));
        return f;
    }

    View line() { View v = new View(this); v.setBackgroundColor(Widgets.blend(PANEL, accent, 0.18f)); return v; }

    void glow(FrameLayout f, final float fx, final float fy, final float fr, final int al) {
        View g = new View(this) {
            final android.graphics.Paint gp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas c) {
                float w = getWidth(), h = getHeight(), r = Math.max(w, h) * fr;
                if (r <= 0f) return;
                gp.setShader(new android.graphics.RadialGradient(w * fx, h * fy, r, new int[]{Widgets.alpha(accent, al), Widgets.alpha(accent, 0)}, null, android.graphics.Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, gp);
            }
        };
        f.addView(g, 0, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    View fadeLine() {
        View v = new View(this);
        v.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Widgets.alpha(accent, 0x10), Widgets.alpha(accent, 0x90), Widgets.alpha(accent, 0x10)}));
        return v;
    }

    void click(View v, final Runnable r) {
        v.setOnClickListener(x -> r.run());
        v.setOnTouchListener((x, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) x.setAlpha(0.7f);
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) x.setAlpha(1f);
            return false;
        });
    }

    CharSequence withUnit(String v, String unit, float unitSize) {
        SpannableStringBuilder s = new SpannableStringBuilder(v);
        if (unit != null && !unit.isEmpty()) {
            int st = s.length();
            s.append(" ").append(unit);
            s.setSpan(new AbsoluteSizeSpan(px(unitSize)), st, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(soft), st, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new TypefaceSpan("sans-serif-medium"), st, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return s;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    void longToast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ================= build =================

    void buildUi() {
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        int W = Math.max(dm.widthPixels, dm.heightPixels), H = Math.min(dm.widthPixels, dm.heightPixels);
        scale = Math.min(W / 1280f, H / 720f);
        accent = LauncherPrefs.ACCENTS[cfg.accent];
        accentBg = Widgets.blend(PANEL, accent, 0.14f);
        accentLine = Widgets.blend(PANEL, accent, 0.38f);
        onAccent = Widgets.blend(0xFF000000, accent, 0.12f);
        edge = Widgets.blend(PANEL, accent, 0.26f);
        soft = Widgets.blend(0xFFD5DCE3, accent, 0.72f);
        tintBg = Widgets.blend(INNER, accent, 0.06f);
        tintEdge = Widgets.blend(INNER, accent, 0.24f);
        labelTint = Widgets.blend(DIMTX, accent, 0.35f);
        if (mapView.getParent() != null) ((ViewGroup) mapView.getParent()).removeView(mapView);
        removeWelcome();
        mapView.setStyle(scale, accent);
        mapView.setCar(cfg.carIcon, CarArt.COLORS[cfg.carColor]);
        sourcePills.clear();
        drawerOverlay = null;

        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        stage = new FrameLayout(this);
        stage.setBackgroundColor(BG);
        root.addView(stage, new FrameLayout.LayoutParams(px(1280), px(720), Gravity.CENTER));
        setContentView(root);

        pager = new Pager(this);
        at(stage, pager, 0, 0, 1280, 620);
        pageViews[0] = buildDrive();
        pageViews[1] = buildMediaPage();
        pageViews[2] = buildSpeedPage();
        pageViews[3] = buildAppsPage();
        wxPage = new WeatherPage(this, wxMap);
        pageViews[4] = wxPage.view;
        radioPage = new RadioPage(this, radio);
        pageViews[5] = radioPage.view;
        for (FrameLayout pv : pageViews) pager.addView(pv, new FrameLayout.LayoutParams(MATCH, MATCH));

        buildTopBar();

        settings = new SettingsUi(this);
        at(stage, settings.view, 0, BAR, 1280, OV);

        FrameLayout dockWrap = new FrameLayout(this);
        dockWrap.setBackgroundColor(Widgets.blend(0xFF0D1014, accent, 0.03f));
        View dl = fadeLine();
        dockWrap.addView(dl, new FrameLayout.LayoutParams(MATCH, Math.max(1, px(2))));
        dock = hbox();
        dock.setPadding(px(8), px(6), px(8), px(6));
        dockWrap.addView(dock, new FrameLayout.LayoutParams(MATCH, MATCH));
        at(stage, dockWrap, 0, 620, 1280, 100);

        dimOverlay = new View(this);
        dimOverlay.setBackgroundColor(0xFF000000);
        root.addView(dimOverlay, new FrameLayout.LayoutParams(MATCH, MATCH));

        if (!cfg.pages[page]) page = cfg.home;
        rebuildDock();
        rebuildApps();
        goTo(page, false);
        applyDim();
        renderMedia();
        renderNav();
        updateStreet();
        renderWeather();
        refreshAll();
    }

    void rebuild() {
        boolean open = settings.isOpen();
        int tab = settings.tab;
        buildUi();
        if (open) settings.open(tab);
    }

    void refreshAll() {
        updateClock();
        updateStatus();
        updateSpeedUi();
        updateTripUi();
        updateProgress();
        if (wxPage != null && page == 4) {
            if (wxMph != cfg.mph) { wxMph = cfg.mph; renderWeather(); }
            wxMap.setLocation(wxLat, wxLon, wxPlaceText);
            if (++wxTick % 30 == 0) wxMap.invalidate();
        }
    }

    LinearLayout wxHit;
    boolean wxMph;
    int wxTick;

    private void buildTopBar() {
        FrameLayout bar = new FrameLayout(this);
        bar.setBackgroundColor(BG);
        LinearLayout left = hbox();
        left.setGravity(Gravity.BOTTOM);
        clockTv = tv("", 33, 0xFFFFFFFF, 2);
        clockTv.setFontFeatureSettings("tnum");
        dateTv = tv("", 22, 0xFFD4DCE6, 1);
        left.addView(clockTv);
        left.addView(dateTv, lpm(WRAP, WRAP, 14, 0));
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.START | Gravity.CENTER_VERTICAL);
        l.leftMargin = px(16);
        bar.addView(left, l);

        dots = hbox();
        dots.setGravity(Gravity.CENTER);
        bar.addView(dots, new FrameLayout.LayoutParams(px(180), MATCH, Gravity.CENTER_HORIZONTAL));
        appsCue = new FrameLayout(this);
        at(bar, appsCue, 360, 0, 190, BAR);
        buildAppsCue();

        LinearLayout right = hbox();
        wxHit = hbox();
        wxHit.setPadding(px(12), 0, px(12), 0);
        wxIc = icon(IconDrawable.CLOUD, accent);
        wxHit.addView(wxIc, lp(26, 26));
        wxPlace = tv("", 22, 0xFFD4DCE6, 1);
        wxPlace.setMaxWidth(px(200));
        wxHit.addView(wxPlace, lpm(WRAP, WRAP, 10, 0));
        wxTv = tv("", 24, accent, 2);
        wxHit.addView(wxTv, lpm(WRAP, WRAP, 10, 0));
        wxHit.setContentDescription("Weather");
        click(wxHit, () -> {
            if (!cfg.pages[4]) { toast("Weather screen is off · turn it on in Settings → Screens"); return; }
            settings.close(); closeDrawer(); goTo(4, true);
        });
        right.addView(wxHit, lp(WRAP, 48));
        btIc = icon(IconDrawable.BT, 0xFFC9D1D9);
        right.addView(btIc, lpm(26, 26, 16, 0));
        wifiIc = icon(IconDrawable.WIFI, 0xFFC9D1D9);
        right.addView(wifiIc, lpm(26, 26, 16, 0));
        FrameLayout gear = new FrameLayout(this);
        FrameLayout gb = new FrameLayout(this);
        gb.setBackground(rounded(tintBg, accentLine, 12));
        gb.addView(icon(IconDrawable.GEAR, soft), new FrameLayout.LayoutParams(px(28), px(28), Gravity.CENTER));
        gear.addView(gb, new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
        gear.setContentDescription("Settings");
        click(gear, () -> { if (settings.isOpen()) settings.close(); else { closeDrawer(); settings.open(0); } });
        right.addView(gear, lpm(56, BAR, 12, 0));
        FrameLayout.LayoutParams r = new FrameLayout.LayoutParams(WRAP, MATCH, Gravity.END);
        r.rightMargin = px(8);
        bar.addView(right, r);
        View ln = fadeLine();
        bar.addView(ln, new FrameLayout.LayoutParams(MATCH, Math.max(1, px(2)), Gravity.BOTTOM));
        at(stage, bar, 0, 0, 1280, BAR);
    }

    // ================= pager =================

    List<Integer> enabledPages() {
        List<Integer> l = new ArrayList<Integer>();
        for (int i = 0; i < LauncherPrefs.PAGES; i++) if (cfg.pages[cfg.pageOrder[i]]) l.add(cfg.pageOrder[i]);
        return l;
    }

    void goTo(int target, boolean animate) {
        if (!cfg.pages[target]) target = cfg.home;
        pager.show(target, animate);
        page = target;
        renderDots();
        appsCue.setVisibility(page == 3 ? View.VISIBLE : View.GONE);
        wxMap.setActive(page == 4);
        if (page == 4) renderWeather();
    }

    void renderDots() {
        dots.removeAllViews();
        List<Integer> en = enabledPages();
        for (final int i : en) {
            FrameLayout hit = new FrameLayout(this);
            View d = new View(this);
            boolean on = i == page;
            d.setBackground(rounded(on ? accent : Widgets.blend(0xFF2A313A, accent, 0.25f), 0, 5));
            hit.addView(d, new FrameLayout.LayoutParams(px(on ? 28 : 9), px(9), Gravity.CENTER));
            hit.setContentDescription("Page " + LauncherPrefs.PAGE_NAMES[i]);
            hit.setOnClickListener(v -> { settings.close(); closeDrawer(); goTo(i, true); });
            dots.addView(hit, lp(on ? 40 : en.size() > 5 ? 24 : 26, BAR));
        }
    }

    class Pager extends FrameLayout {
        float x0, y0, offset;
        boolean dragging;
        int cur;
        /** Swipe direction for the next show(): +1 next, -1 previous, 0 unknown. */
        int stepDir;
        ValueAnimator anim;

        Pager(Context c) { super(c); setClipChildren(true); }

        void layoutPages() {
            List<Integer> en = enabledPages();
            int ci = en.indexOf(cur);
            float w = px(1280);
            int n = en.size();
            int prev = n > 0 && ci >= 0 ? (ci - 1 + n) % n : -1;
            int next = n > 0 && ci >= 0 ? (ci + 1) % n : -1;
            for (int i = 0; i < LauncherPrefs.PAGES; i++) {
                int k = en.indexOf(i);
                FrameLayout v = pageViews[i];
                if (k < 0) { v.setVisibility(GONE); continue; }
                int rel = k - ci;
                if (n >= 2 && ci >= 0) {
                    if (prev == next && k != ci) rel = offset >= 0 ? -1 : 1;
                    else if (k == prev) rel = -1;
                    else if (k == next) rel = 1;
                }
                float tx = rel * w + offset;
                v.setTranslationX(tx);
                v.setVisibility(Math.abs(tx) < w ? VISIBLE : INVISIBLE);
            }
        }

        void show(int target, boolean animate) {
            if (anim != null) anim.cancel();
            List<Integer> en = enabledPages();
            int from = en.indexOf(cur), to = en.indexOf(target);
            float w = px(1280);
            float start = offset + (from - to) * w;
            int n = en.size();
            int dir = stepDir;
            stepDir = 0;
            if (dir != 0 && n >= 2 && from >= 0 && to >= 0 && from != to) {
                boolean wrap = n == 2 || (dir > 0 && from == n - 1 && to == 0) || (dir < 0 && from == 0 && to == n - 1);
                if (wrap) start = offset - dir * w;
            }
            cur = target;
            if (!animate || from < 0) { offset = 0; layoutPages(); return; }
            settle(start);
        }

        void settle(float start) {
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(start, 0f);
            anim.setDuration(260);
            anim.setInterpolator(new DecelerateInterpolator(1.6f));
            anim.addUpdateListener(a -> { offset = (Float) a.getAnimatedValue(); layoutPages(); });
            offset = start; layoutPages();
            anim.start();
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x0 = e.getX(); y0 = e.getY(); dragging = false; break;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getX() - x0, dy = e.getY() - y0;
                    if (Math.abs(dx) > px(24) && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                        dragging = true;
                        if (anim != null) anim.cancel();
                        offset = 0;
                        return true;
                    }
                    break;
            }
            return dragging;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x0 = e.getX(); y0 = e.getY(); return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getX() - x0, dy = e.getY() - y0;
                    if (!dragging && Math.abs(dx) > px(24) && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                        dragging = true;
                        if (anim != null) anim.cancel();
                    }
                    if (dragging) {
                        if (appsSwipe(dx)) { offset = dx * 0.15f; }
                        else {
                            List<Integer> en = enabledPages();
                            int ci = en.indexOf(cur);
                            boolean edge = en.size() < 2 && ((dx > 0 && ci == 0) || (dx < 0 && ci == en.size() - 1));
                            offset = edge ? dx * 0.25f : dx;
                        }
                        layoutPages();
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (!dragging) return true;
                    dragging = false;
                    float dx = e.getX() - x0;
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(dx) > px(110)) {
                        if (appsSwipe(dx)) {
                            appPage += dx < 0 ? 1 : -1;
                            rebuildApps();
                            settle(dx < 0 ? px(80) : -px(80));
                            return true;
                        }
                        List<Integer> en = enabledPages();
                        int ci = en.indexOf(cur);
                        int dir = dx < 0 ? 1 : -1;
                        int ni = ci + dir;
                        if (en.size() >= 2 && ci >= 0) ni = (ci + dir + en.size()) % en.size();
                        if (ni >= 0 && ni < en.size()) { stepDir = dir; goTo(en.get(ni), true); return true; }
                    }
                    settle(offset);
                    return true;
                }
            }
            return true;
        }

        boolean appsSwipe(float dx) {
            if (cur != 3) return false;
            return dx < 0 ? appPage < appPageCount() - 1 : appPage > 0;
        }
    }

    // ================= drive page =================

    private FrameLayout buildDrive() {
        FrameLayout pg = new FrameLayout(this);
        float mapX = cfg.mapRight ? 570 : 12, sideX = cfg.mapRight ? 12 : 722;
        buildMap(pg, mapX);
        buildSpeedCard(pg, sideX);
        m1 = new MediaUi(false);
        at(pg, m1.card, sideX, TOP + 166, 546, 258 + X);
        buildQuick(pg, sideX);
        return pg;
    }

    private LinearLayout pill(View dot, TextView t) {
        LinearLayout l = hbox();
        l.setBackground(rounded(0xD60A0C0F, accentLine, 8));
        l.setPadding(px(10), px(5), px(10), px(5));
        l.addView(dot, lp(7, 7));
        l.addView(t, lpm(WRAP, WRAP, 6, 0));
        return l;
    }

    LinearLayout carBadgeView;

    void updateVehicle() {
        mapView.setCar(cfg.carIcon, CarArt.COLORS[cfg.carColor]);
        if (carBadgeView != null) ((TextView) carBadgeView.getChildAt(1)).setText(cfg.carName.toUpperCase(Locale.US));
    }

    LinearLayout carBadge(String name, float size) {
        LinearLayout b = hbox();
        b.setBackground(rounded(0xE00A0C0F, accentLine, 8));
        b.setPadding(px(size * 0.8f), px(size * 0.45f), px(size * 0.9f), px(size * 0.45f));
        View bar = new View(this);
        bar.setBackground(rounded(accent, 0, 2));
        b.addView(bar, lp(Math.max(3, size * 0.22f), size * 1.05f));
        TextView t = tv(name.toUpperCase(Locale.US), size, 0xFFFFFFFF, 2);
        t.setLetterSpacing(0.22f);
        t.setMaxWidth(px(size * 24));
        b.addView(t, lpm(WRAP, WRAP, size * 0.6f, 0));
        return b;
    }

    private void buildMap(FrameLayout pg, float x) {
        mapPanel = panel();
        mapPanel.addView(mapView, new FrameLayout.LayoutParams(MATCH, MATCH));
        mapPanel.setForeground(rounded(0, accentLine, 14));
        mapPanel.setOnClickListener(v -> openNavApp());

        pills = hbox();
        gpsDot = new View(this);
        gpsPillTv = label("GPS FIX", 13, 0xFFC9D1D9);
        gpsPillTv.setLetterSpacing(0.08f);
        gpsPill = pill(gpsDot, gpsPillTv);
        gpsPill.setOnClickListener(v -> askLocation());
        pills.addView(gpsPill);
        netDot = new View(this);
        netPillTv = label("OFFLINE", 13, 0xFFC9D1D9);
        netPillTv.setLetterSpacing(0.08f);
        netPill = pill(netDot, netPillTv);
        pills.addView(netPill, lpm(WRAP, WRAP, 8, 0));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP | Gravity.END);
        pl.rightMargin = px(12); pl.topMargin = px(14);
        mapPanel.addView(pills, pl);

        carBadgeView = carBadge(cfg.carName, 15);
        carBadgeView.setOnLongClickListener(v -> { showWelcome(); return true; });
        FrameLayout.LayoutParams bgl = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP | Gravity.START);
        bgl.leftMargin = px(12); bgl.topMargin = px(14);
        mapPanel.addView(carBadgeView, bgl);

        streetChip = hbox();
        streetChip.setBackground(rounded(0xDB0A0C0F, accentLine, 10));
        streetChip.setPadding(px(14), px(8), px(14), px(8));
        streetChip.addView(icon(IconDrawable.PIN, accent), lp(22, 22));
        streetTv = tv("", 20, TEXT, 1);
        streetTv.setMaxWidth(px(380));
        streetChip.addView(streetTv, lpm(WRAP, WRAP, 8, 0));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM | Gravity.START);
        sl.leftMargin = px(12); sl.bottomMargin = px(22);
        mapPanel.addView(streetChip, sl);

        TextView credit = tv("© OpenStreetMap contributors", 10, DIMTX, 0);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM | Gravity.START);
        cl.leftMargin = px(12); cl.bottomMargin = px(5);
        mapPanel.addView(credit, cl);

        etaTv = tv("", 20, 0xFFF0F6F5, 1);
        etaTv.setBackground(rounded(0xE60A0C0F, accentLine, 10));
        etaTv.setPadding(px(14), px(9), px(14), px(9));
        etaTv.setMaxWidth(px(260));
        FrameLayout.LayoutParams el = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM | Gravity.END);
        el.rightMargin = px(12); el.bottomMargin = px(22);
        mapPanel.addView(etaTv, el);

        turnStrip = hbox();
        turnStrip.setBackground(rounded(Widgets.blend(PANEL, accent, 0.2f), Widgets.blend(PANEL, accent, 0.45f), 12));
        turnStrip.setPadding(px(16), 0, px(16), 0);
        FrameLayout ar = new FrameLayout(this);
        ar.setBackground(rounded(accent, 0, 10));
        turnIc = icon(IconDrawable.TURN_RIGHT, onAccent);
        ar.addView(turnIc, new FrameLayout.LayoutParams(px(40), px(40), Gravity.CENTER));
        turnStrip.addView(ar, lp(58, 58));
        turnDist = tv("", 34, 0xFFFFFFFF, 2);
        turnStrip.addView(turnDist, lpm(WRAP, WRAP, 16, 0));
        turnSep = tv("·", 28, Widgets.blend(0xFFFFFFFF, accent, 0.4f), 1);
        turnStrip.addView(turnSep, lpm(WRAP, WRAP, 10, 0));
        turnText = tv("", 24, 0xFFEEF5F4, 1);
        turnText.setSingleLine(false);
        turnText.setMaxLines(2);
        LinearLayout.LayoutParams tl = grow(WRAP); tl.leftMargin = px(10);
        turnStrip.addView(turnText, tl);
        turnStrip.setOnClickListener(v -> {
            if (!navPkg.isEmpty() && launchPkg(navPkg)) return;
            openNavApp();
        });
        at(mapPanel, turnStrip, 12, 12, 674, 84);
        at(pg, mapPanel, x, TOP, 698, PH);
    }

    private void buildSpeedCard(FrameLayout pg, float x) {
        FrameLayout c = panel();
        glow(c, 0.18f, 0.6f, 0.42f, 0x24);
        at(c, label("Speed · GPS", 13, accent), 20, 14, -1, -1);
        LinearLayout row = hbox();
        row.setGravity(Gravity.BOTTOM);
        speedTv = tv("--", 112, 0xFFFFFFFF, 3);
        speedTv.setFontFeatureSettings("tnum");
        row.addView(speedTv);
        unitTv = tv(unit(), 22, accent, 1);
        LinearLayout.LayoutParams ul = lpm(WRAP, WRAP, 8, 0); 
        row.addView(unitTv, ul);
        at(c, row, 20, 30, 228, 126);
        at(c, line(), 250, 0, 1, 156);
        String[] keys = {"TRIP", "TIME", "AVG"};
        TextView[] vals = new TextView[3];
        for (int i = 0; i < 3; i++) {
            LinearLayout r = hbox();
            r.setPadding(px(16), 0, px(18), 0);
            r.addView(label(keys[i], 14, labelTint), grow(WRAP));
            vals[i] = tv("", 28, 0xFFF2F5F7, 1);
            vals[i].setFontFeatureSettings("tnum");
            r.addView(vals[i]);
            at(c, r, 251, i * 52, 295, 52);
            if (i > 0) at(c, line(), 251, i * 52, 295, 1);
        }
        tripTv = vals[0]; timeTv = vals[1]; avgTv = vals[2];
        c.setOnLongClickListener(v -> { resetTrip(); return true; });
        at(pg, c, x, TOP, 546, 156);
    }

    private LinearLayout quickBtn(int kind, String text, Runnable r) {
        LinearLayout q = vbox();
        q.setGravity(Gravity.CENTER);
        q.addView(icon(kind, ICON), lp(32, 32));
        q.addView(tv(text, 15, SOFT, 1), lpm(WRAP, WRAP, 0, 6));
        styleToggle(q, kind, false);
        click(q, r);
        return q;
    }

    void styleToggle(LinearLayout q, int kind, boolean on) {
        q.setBackground(rounded(on ? accentBg : tintBg, on ? accent : tintEdge, 12));
        setIcon((ImageView) q.getChildAt(0), kind, on ? accent : soft);
    }

    FrameLayout iconBtn(int kind, float size, Runnable r) { return iconBtn(kind, size, 0xFFE6EAEE, r); }

    private FrameLayout iconBtn(int kind, float size, int color, Runnable r) {
        FrameLayout f = new FrameLayout(this);
        f.addView(icon(kind, color), new FrameLayout.LayoutParams(px(size), px(size), Gravity.CENTER));
        click(f, r);
        return f;
    }

    private void buildQuick(FrameLayout pg, float x) {
        FrameLayout c = panel();
        glow(c, 0.15f, 0f, 0.6f, 0x0D);
        dimBtn = quickBtn(IconDrawable.DIM, "Dim", this::cycleDim);
        btBtn = quickBtn(IconDrawable.BT, "BT", this::openBt);
        at(c, dimBtn, 10, 10, 86, 86);
        at(c, btBtn, 104, 10, 86, 86);
        at(c, quickBtn(IconDrawable.HOTSPOT, "Hotspot", this::openHotspot), 198, 10, 86, 86);
        LinearLayout v = hbox();
        v.setBackground(rounded(tintBg, tintEdge, 12));
        v.addView(iconBtn(IconDrawable.MINUS, 30, () -> volume(-1)), lp(62, MATCH));
        v.addView(vline(), new LinearLayout.LayoutParams(Math.max(1, px(1)), MATCH));
        LinearLayout mid = hbox();
        mid.setGravity(Gravity.CENTER);
        mid.addView(icon(IconDrawable.SPEAKER, accent), lp(26, 26));
        volTv = tv("", 30, TEXT, 1);
        volTv.setFontFeatureSettings("tnum");
        mid.addView(volTv, lpm(WRAP, WRAP, 8, 0));
        v.addView(mid, grow(MATCH));
        v.addView(vline(), new LinearLayout.LayoutParams(Math.max(1, px(1)), MATCH));
        v.addView(iconBtn(IconDrawable.PLUS, 30, () -> volume(1)), lp(62, MATCH));
        at(c, v, 292, 10, 244, 86);
        at(pg, c, x, TOP + 434 + X, 546, 106);
    }

    View vline() { View v = new View(this); v.setBackgroundColor(tintEdge); return v; }

    View halo() {
        return new View(this) {
                final android.graphics.Paint hp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(android.graphics.Canvas c) {
                    float r = getWidth() / 2f;
                    if (r <= 0f) return;
                    hp.setShader(new android.graphics.RadialGradient(r, r, r, new int[]{Widgets.alpha(accent, 0x50), Widgets.alpha(accent, 0x20), Widgets.alpha(accent, 0)}, new float[]{0.5f, 0.75f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                    c.drawCircle(r, r, r, hp);
                }
            };
    }

    private ImageView roundCtrl(int kind, float size, float iconSize, boolean primary, final int key) {
        ImageView iv = icon(kind, primary ? onAccent : 0xFFE6EAEE);
        int pad = px((size - iconSize) / 2f);
        iv.setPadding(pad, pad, pad, pad);
        GradientDrawable ring = oval(tintBg, 0); ring.setStroke(Math.max(1, px(1.5f)), accentLine);
        iv.setBackground(primary ? oval(accent, 0) : ring);
        click(iv, () -> mediaKey(key));
        return iv;
    }

    class MediaUi {
        FrameLayout card;
        Widgets.Art art;
        ImageView srcIc, play;
        TextView src, title, artist, album, pos, dur;
        Widgets.Slider seek;
        final boolean big;
        final float titleW;

        MediaUi(boolean big) {
            this.big = big;
            card = panel();
            glow(card, 0.1f, 0.15f, 0.7f, 0x1C);
            art = new Widgets.Art(this.card.getContext(), accent);
            art.radius = px(big ? 16 : 12);
            FrameLayout artBox = new FrameLayout(MainActivity.this);
            artBox.setBackground(rounded(0xFF0E1820, 0, big ? 16 : 12));
            artBox.setClipToOutline(true);
            artBox.setForeground(rounded(0, accentLine, big ? 16 : 12));
            artBox.addView(art, new FrameLayout.LayoutParams(MATCH, MATCH));
            artBox.setOnClickListener(v -> openPlayerOrAccess());

            LinearLayout info = vbox();
            LinearLayout s = hbox();
            srcIc = icon(IconDrawable.MUSIC, accent);
            s.addView(srcIc, lp(big ? 18 : 15, big ? 18 : 15));
            src = label("MEDIA", big ? 16 : 13, accent);
            src.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            s.addView(src, lpm(WRAP, WRAP, 7, 0));
            info.addView(s);
            title = tv("", big ? 54 : 30, 0xFFFFFFFF, 1);
            title.setSingleLine(false);
            title.setMaxLines(2);
            title.setLineSpacing(0, 0.95f);
            info.addView(title, lpm(MATCH, WRAP, 0, big ? 10 : 5));
            artist = tv("", big ? 28 : 19, SOFT, 0);
            info.addView(artist, lpm(MATCH, WRAP, 0, big ? 6 : 3));
            album = tv("", big ? 22 : 16, DIMTX, 0);
            info.addView(album, lpm(MATCH, WRAP, 0, 2));
            info.setOnClickListener(v -> openPlayerOrAccess());

            seek = new Widgets.Slider(MainActivity.this, accent, px(big ? 10 : 8), px(big ? 12 : 9));
            seek.onChange = (f, done) -> { if (done) seekTo(f); };
            pos = tv("", big ? 18 : 15, MUTED, 0);
            dur = tv("", big ? 18 : 15, MUTED, 0);
            dur.setGravity(Gravity.END);

            if (big) {
                titleW = 666;
                at(card, info, 28, 24, 666, 190 + X / 2);
                at(card, seek, 28, 214 + X / 2, 666, 32);
                at(card, pos, 28, 250 + X / 2, 200, -1);
                at(card, dur, 494, 250 + X / 2, 200, -1);
                controls(28, 290 + X / 2, 666, 136 + X / 2, 104, 132);
                artHolder = artBox;
            } else {
                titleW = 400;
                at(card, artBox, 16, 14, 104, 104);
                at(card, info, 132, 12, 400, 112 + X);
                at(card, seek, 16, 126 + X, 514, 22);
                at(card, pos, 16, 150 + X, 120, -1);
                at(card, dur, 410, 150 + X, 120, -1);
                controls(16, 168 + X, 514, 84, 70, 82);
            }
        }
        FrameLayout artHolder;

        private void controls(float x, float y, float w, float h, float s, float p) {
            float gap = (w - 2 * s - p) / 4f;
            float cx = x + gap;
            at(card, roundCtrl(IconDrawable.PREV, s, s * 0.46f, false, KeyEvent.KEYCODE_MEDIA_PREVIOUS), cx, y + (h - s) / 2, s, s);
            cx += s + gap;
            play = roundCtrl(IconDrawable.PLAY, p, p * 0.46f, true, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            View halo = halo();
            float hs = p * 1.45f;
            at(card, halo, cx - (hs - p) / 2, y + (h - hs) / 2, hs, hs);
            at(card, play, cx, y + (h - p) / 2, p, p);
            cx += p + gap;
            at(card, roundCtrl(IconDrawable.NEXT, s, s * 0.46f, false, KeyEvent.KEYCODE_MEDIA_NEXT), cx, y + (h - s) / 2, s, s);
        }

        void setTitle(String t, boolean hasAlbum) {
            title.setText(t);
            float max = big ? 54 : 30, min = big ? 34 : 20;
            android.text.TextPaint tp = new android.text.TextPaint(title.getPaint());
            tp.setTextSize(max * scale);
            float wpx = px(titleW);
            float size = max;
            float measured = tp.measureText(t);
            if (measured > wpx) {
                // try shrinking onto one line first, then allow two lines
                float one = max * wpx / measured;
                if (one >= (big ? 44 : 25)) size = one;
                else size = Math.max(min, Math.min(big ? 38 : 22, max * 1.9f * wpx / measured));
            }
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale);
            boolean two = size < max && measured * size / max > wpx;
            boolean merge = !big && two && hasAlbum;
            if (merge) artist.setText(artist.getText() + " · " + album.getText());
            album.setVisibility(hasAlbum && !merge ? View.VISIBLE : View.GONE);
        }
    }

    // ================= media page =================

    static final String[] SRC_NAMES = {"Bluetooth", "Music", "FM Radio", "Video Player", "Streaming"};
    static final int[] SRC_ICONS = {IconDrawable.BT, IconDrawable.MUSIC, IconDrawable.RADIO, IconDrawable.VIDEO, IconDrawable.STREAM};
    static final int[] SRC_ROLES = {7, 2, 3, 4, 6};
    static final int[] ROLE_ICONS = {IconDrawable.PIN, IconDrawable.MAP, IconDrawable.MUSIC, IconDrawable.RADIO, IconDrawable.VIDEO, IconDrawable.LINK, IconDrawable.STREAM, IconDrawable.BT};

    private FrameLayout buildMediaPage() {
        FrameLayout pg = new FrameLayout(this);
        m2 = new MediaUi(true);
        FrameLayout left = panel();
        glow(left, 0.5f, 0.3f, 0.6f, 0x1C);
        at(left, m2.artHolder, 116, 18, 290, 290);
        float pw = 152, ph = 93 + X / 2, g = 12;
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout p = vbox();
            p.setGravity(Gravity.CENTER);
            p.addView(icon(SRC_ICONS[i], SOFT), lp(30, 30));
            p.addView(tv(SRC_NAMES[i], 18, SOFT, 1), lpm(WRAP, WRAP, 0, 8));
            click(p, () -> openSource(idx));
            sourcePills.add(p);
            float x, y;
            if (i < 3) { x = 21 + i * (pw + g); y = 324; }
            else { x = 21 + (pw + g) / 2 + (i - 3) * (pw + g); y = 324 + ph + g; }
            at(left, p, x, y, pw, ph);
        }
        at(pg, left, 12, TOP, 522, PH);

        LinearLayout v = hbox();
        v.setBackground(rounded(tintBg, tintEdge, 14));
        v.addView(iconBtn(IconDrawable.MINUS, 36, () -> volume(-1)), lp(110, MATCH));
        v.addView(vline(), new LinearLayout.LayoutParams(Math.max(1, px(1)), MATCH));
        LinearLayout mid = hbox();
        mid.setPadding(px(20), 0, px(20), 0);
        mid.addView(icon(IconDrawable.SPEAKER, accent), lp(30, 30));
        volSlider = new Widgets.Slider(this, accent, px(12), px(14));
        volSlider.live = true;
        volSlider.onChange = (f, done) -> setVolumeFrac(f);
        LinearLayout.LayoutParams sl = grow(MATCH); sl.leftMargin = px(12); sl.rightMargin = px(12);
        mid.addView(volSlider, sl);
        vol2Tv = tv("", 32, TEXT, 1);
        vol2Tv.setGravity(Gravity.END);
        vol2Tv.setFontFeatureSettings("tnum");
        vol2Tv.setMinWidth(px(48));
        mid.addView(vol2Tv, lp(WRAP, WRAP));
        v.addView(mid, grow(MATCH));
        v.addView(vline(), new LinearLayout.LayoutParams(Math.max(1, px(1)), MATCH));
        v.addView(iconBtn(IconDrawable.PLUS, 36, () -> volume(1)), lp(110, MATCH));
        at(m2.card, v, 28, 440 + X, 666, 78);
        at(pg, m2.card, 546, TOP, 722, PH);
        return pg;
    }

    /** The installed app for a car role, or null when none is available. */
    String roleApp(int role) {
        String chosen = cfg.roles[role];
        if (!chosen.isEmpty()) return resolve(chosen);
        switch (role) {
            case 0: {
                String r = resolve("com.google.android.apps.maps");
                if (r == null) r = resolve("app.organicmaps.web");
                if (r == null) { List<AppEntry> l = navApps(); if (!l.isEmpty()) r = l.get(0).pkg; }
                return r;
            }
            case 1: return resolve("app.organicmaps.web");
            case 2: {
                String mu = findApp(new String[]{"com.hcn.AutoMediaPlayer", "com.hcn.automediaplayer", "com.android.music",
                    "com.google.android.apps.youtube.music", "com.spotify.music", "com.miui.player", "com.google.android.music"},
                    new String[]{"music"});
                if (mu != null && mu.equals(sourcePkg(0))) {
                    mu = null;
                    for (AppEntry e : apps) {
                        if (e.label.toLowerCase(Locale.US).contains("music") && !e.pkg.equals(sourcePkg(0))) { mu = e.pkg; break; }
                    }
                }
                return mu != null ? mu : resolve("org.videolan.vlc");
            }
            case 3: return findApp(new String[]{"com.hcn.autoradio", "com.hcn.AutoRadio", "com.android.fmradio", "com.caf.fmradio", "com.mediatek.fmradio"},
                    new String[]{"fm radio", "radio", "fm"});
            case 4: return resolve("org.videolan.vlc");
            case 5: return resolve("com.zjinnova.zlink");
            case 6: return findApp(new String[]{"com.google.android.youtube", "app.revanced.android.youtube"}, new String[]{"youtube"});
            case 7: return findApp(new String[]{"com.hcn.bluetoothmusic", "com.hcn.autobluetooth", "com.hcn.btmusic"},
                    new String[]{"bt music", "bluetooth music", "bt audio", "bluetooth audio"});
        }
        return null;
    }

    String realLabel(String pkg) {
        AppEntry e = findEntry(pkg);
        return e != null ? e.label : appLabel(pkg);
    }

    String sourcePkg(int i) { return roleApp(SRC_ROLES[i]); }

    String findApp(String[] pkgs, String[] labels) {
        for (String p : pkgs) if (installed(p)) return p;
        for (String l : labels) for (AppEntry e : apps) if (e.label.toLowerCase(Locale.US).equals(l)) return e.pkg;
        for (String l : labels) {
            if (l.length() < 4) continue;
            for (AppEntry e : apps) if (e.label.toLowerCase(Locale.US).contains(l)) return e.pkg;
        }
        return null;
    }

    private void openSource(int i) {
        String pkg = sourcePkg(i);
        if (i == 0 && pkg == null) {
            lastSource = 0; renderSources(); openBt(); return;
        }
        if (pkg == null) { toast("No " + SRC_NAMES[i] + " app set · choose one in Settings → Preferences"); return; }
        lastSource = i;
        renderSources();
        launchPkg(pkg);
    }

    int activeSource() {
        if (mediaHas && !mediaApp.isEmpty()) {
            String a = mediaApp.toLowerCase(Locale.US);
            if (lastSource >= 0 && mediaApp.equals(sourcePkg(lastSource))) return lastSource;
            if (a.contains("bluetooth") || a.contains("btmusic") || a.contains(".bt")) return 0;
            for (int i = 0; i < 5; i++) if (!cfg.roles[SRC_ROLES[i]].isEmpty() && mediaApp.equals(sourcePkg(i))) return i;
            for (int i = 0; i < 5; i++) if (mediaApp.equals(sourcePkg(i))) return i;
            if (a.contains("radio")) return 2;
            if (a.contains("youtube")) return 4;
            if (a.contains("vlc")) return 3;
            return -1;
        }
        return lastSource;
    }

    void renderSources() {
        int act = activeSource();
        for (int i = 0; i < sourcePills.size(); i++) {
            LinearLayout p = sourcePills.get(i);
            boolean on = i == act;
            p.setBackground(rounded(on ? accentBg : tintBg, on ? accent : tintEdge, 12));
            setIcon((ImageView) p.getChildAt(0), SRC_ICONS[i], on ? accent : soft);
            TextView t = (TextView) p.getChildAt(1);
            t.setTextColor(on ? accent : SOFT);
        }
    }

    // ================= speed page =================

    private FrameLayout buildSpeedPage() {
        FrameLayout pg = new FrameLayout(this);
        FrameLayout l = panel();
        glow(l, 0.5f, 0.45f, 0.5f, 0x20);
        at(l, label("Speed · GPS", 13, accent), 28, 24, -1, -1);
        gps2Dot = new View(this);
        gps2Tv = label("GPS FIX", 15, 0xFFC9D1D9);
        LinearLayout badge = hbox();
        badge.setBackground(rounded(tintBg, accentLine, 8));
        badge.setPadding(px(12), px(6), px(12), px(6));
        badge.addView(gps2Dot, lp(8, 8));
        badge.addView(gps2Tv, lpm(WRAP, WRAP, 7, 0));
        badge.setOnClickListener(v -> askLocation());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.END);
        bl.rightMargin = px(24); bl.topMargin = px(18);
        l.addView(badge, bl);

        LinearLayout row = hbox();
        row.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        speed2Tv = tv("--", 280, 0xFFFFFFFF, 3);
        speed2Tv.setFontFeatureSettings("tnum");
        row.addView(speed2Tv);
        unit2Tv = tv(unit(), 36, accent, 1);
        LinearLayout.LayoutParams ul = lpm(WRAP, WRAP, 14, 0); 
        row.addView(unit2Tv, ul);
        at(l, row, 0, 70, 597, 340 + X);

        headTv = tv("--", 24, TEXT, 1);
        altTv = tv("--", 24, TEXT, 1);
        at(l, infoBox(IconDrawable.COMPASS, "HEADING", headTv), 24, 422 + X, 268, 96);
        at(l, infoBox(IconDrawable.MOUNTAIN, "ALTITUDE", altTv), 305, 422 + X, 268, 96);
        at(pg, l, 12, TOP, 597, PH);

        FrameLayout r = panel();
        String[] keys = {"TRIP", "DRIVE TIME", "AVG SPEED", "TOP SPEED"};
        TextView[] vals = new TextView[4];
        for (int i = 0; i < 4; i++) {
            LinearLayout cell = vbox();
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.setPadding(px(28), 0, px(12), 0);
            cell.addView(label(keys[i], 16, labelTint));
            vals[i] = tv("", 80, 0xFFF2F5F7, 3);
            vals[i].setFontFeatureSettings("tnum");
            cell.addView(vals[i], lpm(WRAP, WRAP, 0, 6));
            at(r, cell, (i % 2) * 324, (i / 2) * (211 + X / 2), 323, 210 + X / 2);
        }
        trip2Tv = vals[0]; time2Tv = vals[1]; avg2Tv = vals[2]; top2Tv = vals[3];
        at(r, line(), 323, 0, 1, 422 + X);
        at(r, line(), 0, 210 + X / 2, 647, 1);
        at(r, line(), 0, 422 + X, 647, 1);
        at(r, action(IconDrawable.RESET, "Reset Trip", this::resetTrip), 16, 438 + X, 615, 86);
        at(pg, r, 621, TOP, 647, PH);
        return pg;
    }

    private LinearLayout infoBox(int kind, String k, TextView v) {
        LinearLayout b = hbox();
        b.setGravity(Gravity.CENTER);
        b.setBackground(rounded(tintBg, tintEdge, 12));
        b.addView(icon(kind, accent), lp(28, 28));
        b.addView(label(k, 15, labelTint), lpm(WRAP, WRAP, 10, 0));
        b.addView(v, lpm(WRAP, WRAP, 10, 0));
        return b;
    }

    private LinearLayout action(int kind, String text, Runnable r) {
        LinearLayout a = hbox();
        a.setGravity(Gravity.CENTER);
        a.setBackground(rounded(tintBg, accentLine, 14));
        a.addView(icon(kind, accent), lp(32, 32));
        a.addView(tv(text, 24, 0xFFE6EAEE, 1), lpm(WRAP, WRAP, 14, 0));
        click(a, r);
        return a;
    }

    // ================= apps page =================

    static class AppEntry { String label, pkg; ComponentName cn; Drawable icon; }

    void loadApps() {
        apps.clear();
        try {
            PackageManager pm = getPackageManager();
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(i, 0)) {
                if (ri.activityInfo == null || getPackageName().equals(ri.activityInfo.packageName)) continue;
                AppEntry e = new AppEntry();
                e.label = String.valueOf(ri.loadLabel(pm));
                e.pkg = ri.activityInfo.packageName;
                e.cn = new ComponentName(e.pkg, ri.activityInfo.name);
                try { e.icon = ri.loadIcon(pm); } catch (Throwable ignored) {}
                apps.add(e);
            }
            Collections.sort(apps, (a, b) -> a.label.compareToIgnoreCase(b.label));
        } catch (Throwable ignored) {}
    }

    Drawable appIcon(AppEntry e) {
        if (e.icon == null) return new IconDrawable(IconDrawable.GRID, ICON);
        Drawable.ConstantState cs = e.icon.getConstantState();
        return cs != null ? cs.newDrawable(getResources()).mutate() : e.icon;
    }

    AppEntry findEntry(String pkg) {
        for (AppEntry e : apps) if (e.pkg.equals(pkg)) return e;
        return null;
    }

    int appPageCount() { return Math.max(1, (apps.size() + 7) / 8); }

    private FrameLayout buildAppsPage() {
        FrameLayout pg = new FrameLayout(this);
        appsGrid = new FrameLayout(this);
        at(pg, appsGrid, 12, TOP, 1256, PH);
        return pg;
    }

    private void buildAppsCue() {
        LinearLayout c = hbox();
        c.setGravity(Gravity.CENTER);
        FrameLayout prev = iconBtn(IconDrawable.CHEV_L, 18, soft, () -> stepApps(-1));
        prev.setContentDescription("Previous apps page");
        appsCueTv = tv("", 17, soft, 1);
        FrameLayout next = iconBtn(IconDrawable.CHEV_R, 18, soft, () -> stepApps(1));
        next.setContentDescription("Next apps page");
        c.addView(prev, lp(40, BAR));
        c.addView(appsCueTv);
        c.addView(next, lp(40, BAR));
        appsCue.addView(c, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    void stepApps(int d) {
        int n = appPageCount();
        appPage = (appPage + d + n) % n;
        rebuildApps();
    }

    void rebuildApps() {
        int n = appPageCount();
        if (appPage >= n) appPage = n - 1;
        if (appPage < 0) appPage = 0;
        appsCueTv.setText("Page " + (appPage + 1) + " of " + n);
        fillGrid(appsGrid, appPage);
        if (drawerOverlay != null) renderDrawer();
    }

    void fillGrid(FrameLayout grid, int pgIdx) { fillGrid(grid, pgIdx, PH); }

    void fillGrid(FrameLayout grid, int pgIdx, float gh) {
        grid.removeAllViews();
        float w = (1256 - 36) / 4f, h = (gh - 12) / 2f;
        for (int k = 0; k < 8; k++) {
            int i = pgIdx * 8 + k;
            if (i >= apps.size()) break;
            final AppEntry e = apps.get(i);
            LinearLayout t = vbox();
            t.setGravity(Gravity.CENTER);
            t.setBackground(rounded(PANEL, edge, 16));
            FrameLayout box = new FrameLayout(this);
            box.setBackground(rounded(INNER, tintEdge, 22));
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(appIcon(e));
            box.addView(iv, new FrameLayout.LayoutParams(px(60), px(60), Gravity.CENTER));
            t.addView(box, lp(92, 92));
            TextView lb = tv(e.label, 20, 0xFFE6EAEE, 1);
            lb.setGravity(Gravity.CENTER);
            lb.setPadding(px(12), 0, px(12), 0);
            t.addView(lb, lpm(MATCH, WRAP, 0, 18));
            click(t, () -> {
                closeDrawer();
                startSafe(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(e.cn));
            });
            t.setOnLongClickListener(v -> {
                try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + e.pkg))); } catch (Throwable ignored) {}
                return true;
            });
            at(grid, t, (k % 4) * (w + 12), (k / 4) * (h + 12), w, h);
        }
    }

    void openAllApps() {
        settings.close();
        if (cfg.pages[3]) { closeDrawer(); appPage = 0; rebuildApps(); goTo(3, true); return; }
        if (drawerOverlay != null) { closeDrawer(); return; }
        appPage = 0;
        drawerOverlay = new FrameLayout(this);
        drawerOverlay.setBackgroundColor(BG);
        drawerOverlay.setClickable(true);
        at(stage, drawerOverlay, 0, BAR, 1280, OV);
        renderDrawer();
    }

    void renderDrawer() {
        drawerOverlay.removeAllViews();
        FrameLayout g = new FrameLayout(this);
        fillGrid(g, appPage, OV - 56);
        at(drawerOverlay, g, 12, 8, 1256, OV - 56);
        LinearLayout c = hbox();
        c.setGravity(Gravity.CENTER);
        c.addView(iconBtn(IconDrawable.CHEV_L, 18, soft, () -> stepApps(-1)), lp(44, 40));
        c.addView(tv("Page " + (appPage + 1) + " of " + appPageCount(), 15, soft, 1));
        c.addView(iconBtn(IconDrawable.CHEV_R, 18, soft, () -> stepApps(1)), lp(44, 40));
        at(drawerOverlay, c, 440, OV - 44, 400, 40);
        FrameLayout close = centerText(tv("Close", 15, accent, 1));
        click(close, this::closeDrawer);
        at(drawerOverlay, close, 1168, OV - 44, 100, 40);
    }

    void closeDrawer() {
        if (drawerOverlay != null) { stage.removeView(drawerOverlay); drawerOverlay = null; }
    }

    // ================= dock =================

    boolean installed(String pkg) {
        try { return pkg != null && getPackageManager().getLaunchIntentForPackage(pkg) != null; } catch (Throwable t) { return false; }
    }

    /** Resolves a stored dock package, accepting known alternate package names of the default apps. */
    String resolve(String pkg) {
        if (LauncherPrefs.ALL_APPS.equals(pkg) || installed(pkg)) return pkg;
        String[][] alt = {
                {"app.organicmaps", "app.organicmaps.web", "app.organicmaps.beta"},
                {"com.hcn.AutoMediaPlayer", "com.hcn.automediaplayer"},
                {"com.hcn.autoradio", "com.hcn.AutoRadio"},
        };
        for (String[] g : alt) {
            boolean in = false;
            for (String s : g) if (s.equals(pkg)) in = true;
            if (in) for (String s : g) if (installed(s)) return s;
        }
        return null;
    }

    private static boolean has(String s, String... keys) {
        for (String k : keys) if (s.contains(k)) return true;
        return false;
    }

    /** Picks a matching outline icon for any app; never falls back to the app's own bitmap. */
    int dockKind(String pkg) {
        if (LauncherPrefs.ALL_APPS.equals(pkg)) return IconDrawable.GRID;
        String p = pkg == null ? "" : pkg.toLowerCase(Locale.US);
        AppEntry e = findEntry(pkg);
        String l = e == null ? "" : e.label.toLowerCase(Locale.US);
        String s = p + " " + l;
        if (has(s, "setting")) return IconDrawable.GEAR;
        if (has(s, "gps", "cockpit", "speedometer")) return IconDrawable.GAUGE;
        if (has(s, "waze")) return IconDrawable.NAV;
        if (has(s, "organicmaps", "osmand", "organic maps")) return IconDrawable.MAP;
        if (has(s, "maps", "navigation", "sygic", "mapmyindia")) return IconDrawable.PIN;
        if (has(s, "music", "spotify", "poweramp", "aimp", "mediaplayer", "audio")) return IconDrawable.MUSIC;
        if (has(s, "radio") || l.equals("fm") || l.startsWith("fm ") || p.contains(".fm")) return IconDrawable.RADIO;
        if (has(s, "youtube", "newpipe")) return IconDrawable.STREAM;
        if (has(s, "vlc", "videolan", "mxtech", "video", "mx player")) return IconDrawable.VIDEO;
        if (has(s, "zlink", "carlink", "car link", "headunit", "head unit", "android auto", "gearhead", "carplay")
                || l.equals("auto") || p.contains(".auto")) return IconDrawable.LINK;
        if (has(s, "chrome", "chromium", "firefox", "browser", "ulaa", "brave")) return IconDrawable.GLOBE;
        if (has(s, "camera", "dashcam")) return IconDrawable.CAMERA;
        if (has(s, "files", "documentsui", "explorer", "file manager")) return IconDrawable.FOLDER;
        if (has(s, "gallery", "photos")) return IconDrawable.IMAGE;
        if (has(s, "contacts")) return IconDrawable.USER;
        if (has(s, "dialer", "phone")) return IconDrawable.PHONE;
        if (has(s, "bluetooth")) return IconDrawable.BT;
        return IconDrawable.APP;
    }

    String dockLabel(String pkg) {
        if (LauncherPrefs.ALL_APPS.equals(pkg)) return "All apps";
        return realLabel(pkg);
    }

    String slotLabel(int slot) {
        int r = cfg.dockRole[slot];
        return r >= 0 ? LauncherPrefs.DOCK_NAMES[r] : dockLabel(cfg.dock[slot]);
    }

    /** Installed app a dock slot launches, or null. */
    String slotApp(int slot) {
        int r = cfg.dockRole[slot];
        if (r < 0) return resolve(cfg.dock[slot]);
        String app = roleApp(r);
        if (app == null || !cfg.roles[r].isEmpty() || app.equals(resolve(cfg.dock[slot]))) return app;
        // An automatic fallback is not repeated on the dock when another slot already opens that app.
        for (int i = 0; i < 7; i++) {
            if (i == slot || cfg.hidden[i]) continue;
            int o = cfg.dockRole[i];
            String other = o >= 0 && !cfg.roles[o].isEmpty() ? roleApp(o) : resolve(cfg.dock[i]);
            if (app.equals(other)) return null;
        }
        return app;
    }

    /** App shown for a slot in Dock Slots settings. */
    String slotShown(int slot) {
        int r = cfg.dockRole[slot];
        return r >= 0 ? roleApp(r) : resolve(cfg.dock[slot]);
    }

    ImageView slotIcon(int slot, int color) {
        int r = cfg.dockRole[slot];
        if (r >= 0) return icon(ROLE_ICONS[r], color);
        String res = resolve(cfg.dock[slot]);
        return dockIcon(res != null ? res : cfg.dock[slot], color);
    }

    ImageView dockIcon(String pkg, int color) { return icon(dockKind(pkg), color); }

    void rebuildDock() {
        dock.removeAllViews();
        for (int i = 0; i < 7; i++) {
            if (cfg.hidden[i]) continue;
            final String pkg = slotApp(i);
            if (pkg == null) continue;
            final int slot = i;
            LinearLayout d = vbox();
            d.setGravity(Gravity.CENTER);
            GradientDrawable dg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Widgets.blend(0xFF161B21, accent, 0.10f), 0xFF14181D});
            dg.setCornerRadius(14 * scale); dg.setStroke(Math.max(1, px(1)), Widgets.blend(0xFF161B21, accent, 0.24f));
            d.setBackground(dg);
            d.addView(slotIcon(slot, soft), lp(38, 38));
            TextView t = tv(slotLabel(slot), 15, 0xFFE6EAEE, 1);
            t.setGravity(Gravity.CENTER);
            t.setPadding(px(6), 0, px(6), 0);
            d.addView(t, lpm(MATCH, WRAP, 0, 7));
            click(d, () -> {
                if (LauncherPrefs.ALL_APPS.equals(pkg)) { openAllApps(); return; }
                settings.close();
                closeDrawer();
                launchPkg(pkg);
            });
            d.setOnLongClickListener(v -> {
                closeDrawer();
                settings.openSlot(slot);
                return true;
            });
            LinearLayout.LayoutParams p = grow(MATCH);
            if (dock.getChildCount() > 0) p.leftMargin = px(8);
            dock.addView(d, p);
        }
        if (dock.getChildCount() == 0) {
            FrameLayout t = centerText(tv("Dock is empty · tap to set up dock slots", 18, MUTED, 1));
            t.setBackground(rounded(0xFF161B21, edge, 14));
            click(t, () -> settings.open(2));
            dock.addView(t, grow(MATCH));
        }
    }

    boolean startSafe(Intent i) {
        try {
            Intent c = new Intent(i);
            c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(c);
            return true;
        } catch (Throwable t) {
            toast("Could not open app");
            return false;
        }
    }

    boolean launchPkg(String pkg) {
        Intent li = pkg == null ? null : getPackageManager().getLaunchIntentForPackage(pkg);
        return li != null && startSafe(li);
    }

    // ================= clock / status / weather =================

    void updateClock() {
        Date now = new Date();
        clockTv.setText(new SimpleDateFormat(cfg.clock24 ? "HH:mm" : "h:mm a", Locale.US).format(now));
        dateTv.setText(new SimpleDateFormat("EEE, d MMM", Locale.US).format(now));
    }


    void updateStatus() {
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            boolean on = ba != null && ba.isEnabled();
            boolean connected = false;
            if (on) {
                try {
                    connected = ba.getProfileConnectionState(android.bluetooth.BluetoothProfile.HEADSET) == BluetoothAdapter.STATE_CONNECTED
                            || ba.getProfileConnectionState(android.bluetooth.BluetoothProfile.A2DP) == BluetoothAdapter.STATE_CONNECTED;
                } catch (Throwable ignored) {}
            }
            setIcon(btIc, IconDrawable.BT, connected ? accent : on ? soft : 0xFF5B646E);
            styleToggle(btBtn, IconDrawable.BT, on);
        } catch (Throwable ignored) {}
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            boolean on = wm != null && wm.isWifiEnabled();
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
            boolean conn = ni != null && ni.isConnected();
            setIcon(wifiIc, IconDrawable.WIFI, conn ? accent : on ? soft : 0xFF5B646E);
        } catch (Throwable ignored) {}
        renderVolume();
        boolean off = mapView.isOffline();
        netPillTv.setText(off ? "OFFLINE" : "ONLINE");
        netDot.setBackground(oval(off ? DIMTX : accent, 0));
    }

    void onWeatherModeChanged() {
        if (cfg.wxAuto && lastLoc != null) {
            wxLat = lastLoc.getLatitude(); wxLon = lastLoc.getLongitude(); wxFromGps = true;
        }
        saveWx();
        wxAt = 0;
        maybeFetchWeather();
    }

    void saveWx() {
        prefs.edit().putFloat("wx_lat", (float) wxLat).putFloat("wx_lon", (float) wxLon).putBoolean("wx_gps", wxFromGps).apply();
    }

    void renderWeather() {
        wxTv.setText(wxText);
        wxPlace.setText(wxText.isEmpty() ? "" : wxPlaceText);
        wxIc.setVisibility(wxText.isEmpty() ? View.GONE : View.VISIBLE);
        wxHit.setBackground(wxText.isEmpty() ? null : rounded(Widgets.blend(BG, accent, 0.05f), edge, 12));
        wxHit.setVisibility(wxText.isEmpty() ? View.GONE : View.VISIBLE);
        wxPlace.setVisibility(wxText.isEmpty() || wxPlaceText.isEmpty() ? View.GONE : View.VISIBLE);
        if (wxPage != null) {
            wxPage.render(wxData, wxPlaceText, wxArea);
            wxMap.setLocation(wxLat, wxLon, wxPlaceText);
        }
    }

    void maybeFetchWeather() {
        long now = System.currentTimeMillis();
        long wait = wxData == null || wxFailed ? 60_000L : 20 * 60_000L;
        if (wxRunning || (wxAt != 0 && now - wxAt < wait)) return;
        wxRunning = true;
        final double la = wxLat, lo = wxLon;
        final boolean gps = wxFromGps;
        new Thread(() -> {
            JSONObject data = null;
            String place = null, sub = null;
            HttpURLConnection cn = null;
            try {
                cn = (HttpURLConnection) new URL(String.format(Locale.US, WeatherPage.QUERY, la, lo)).openConnection();
                cn.setConnectTimeout(8000); cn.setReadTimeout(8000);
                JSONObject o = new JSONObject(new String(WeatherMapView.readAll(cn.getInputStream()), "UTF-8"));
                o.getJSONObject("current").getDouble("temperature_2m");
                o.getJSONObject("daily");
                data = o;
            } catch (Throwable ignored) {
            } finally { if (cn != null) cn.disconnect(); }
            try {
                if (android.location.Geocoder.isPresent()) {
                    List<android.location.Address> as = new android.location.Geocoder(MainActivity.this, Locale.getDefault()).getFromLocation(la, lo, 1);
                    if (as != null && !as.isEmpty()) {
                        android.location.Address ad = as.get(0);
                        place = ad.getLocality();
                        if (place == null) place = ad.getSubAdminArea();
                        if (place == null) place = ad.getAdminArea();
                        sub = ad.getSubLocality();
                        if (sub == null) sub = ad.getThoroughfare();
                        if (sub != null && sub.equalsIgnoreCase("Unnamed Road")) sub = null;
                    }
                }
            } catch (Throwable ignored) {}
            final JSONObject d = data;
            final String pl = place, sb = sub;
            handler.post(() -> {
                wxRunning = false;
                wxAt = System.currentTimeMillis();
                wxFailed = d == null;
                if (d != null) {
                    wxData = d;
                    wxText = Math.round(d.optJSONObject("current").optDouble("temperature_2m")) + "°C";
                    if (pl != null) { wxPlaceText = pl; wxArea = sb == null ? "" : sb; }
                    else if (!gps) { wxPlaceText = "Hyderabad"; wxArea = ""; }
                    prefs.edit().putString("wx_json", d.toString()).putString("wx_place", wxPlaceText).putString("wx_area", wxArea).apply();
                }
                renderWeather();
            });
        }, "weather").start();
    }

    // ================= GPS =================

    boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    void askLocation() {
        if (!hasLocationPermission()) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
        } else if (!hasFix) {
            try { startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); } catch (Throwable t) { toast("Waiting for GPS fix"); }
        } else toast("GPS fix active");
    }

    private void startGpsIfAllowed() {
        if (!hasLocationPermission()) {
            if (!prefs.getBoolean("loc_asked", false)) {
                prefs.edit().putBoolean("loc_asked", true).apply();
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
            }
            return;
        }
        if (gpsRegistered) return;
        if (lm == null) lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, locListener, Looper.getMainLooper());
            gpsRegistered = true;
        } catch (Throwable t) { gpsRegistered = false; }
        try {
            Location last = null;
            for (String pr : lm.getAllProviders()) {
                Location l = lm.getLastKnownLocation(pr);
                if (l != null && (last == null || l.getTime() > last.getTime())) last = l;
            }
            if (last != null && !hasFix) {
                mapView.setPosition(last.getLatitude(), last.getLongitude(), last.getBearing(), false);
                if (last.hasAltitude()) altitude = last.getAltitude();
                if (last.hasBearing()) heading = last.getBearing();
                if (cfg.wxAuto && !wxFromGps) {
                    wxLat = last.getLatitude(); wxLon = last.getLongitude(); wxFromGps = true; wxAt = 0; saveWx();
                }
            }
        } catch (Throwable ignored) {}
    }

    private void stopGps() {
        if (gpsRegistered && lm != null) {
            try { lm.removeUpdates(locListener); } catch (Throwable ignored) {}
        }
        gpsRegistered = false;
        tripLastTick = 0L;
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == REQ_LOCATION) {
            if (hasLocationPermission()) startGpsIfAllowed();
            else toast("Location denied – GPS speed and map stay off");
        } else if (req == REQ_STORAGE) {
            settings.afterStoragePermission();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMPORT && res == RESULT_OK && data != null && data.getData() != null) settings.importUri(data.getData());
    }

    private void onGps(Location loc) {
        long now = SystemClock.elapsedRealtime();
        hasFix = true;
        lastFixAt = now;
        float kmh;
        if (loc.hasSpeed()) kmh = loc.getSpeed() * 3.6f;
        else if (lastLoc != null) {
            float dt = (loc.getTime() - lastLoc.getTime()) / 1000f;
            kmh = dt > 0 ? (lastLoc.distanceTo(loc) / dt) * 3.6f : 0f;
        } else kmh = 0f;
        if (kmh < 1.5f) kmh = 0f;
        if (kmh > 250f) kmh = gpsSpeedKmh;
        gpsSpeedKmh = kmh;
        if (kmh > topKmh) topKmh = kmh;
        if (lastLoc != null) {
            float d = lastLoc.distanceTo(loc);
            float acc = loc.hasAccuracy() ? loc.getAccuracy() : 20f;
            if (kmh > 0f && d < 500f && d > Math.min(acc * 0.3f, 3f)) tripMeters += d;
            if (!loc.hasBearing() && kmh > 3f && d > 3f) heading = (lastLoc.bearingTo(loc) + 360f) % 360f;
        }
        if (loc.hasBearing() && (kmh > 3f || heading < 0)) heading = loc.getBearing();
        if (loc.hasAltitude()) altitude = loc.getAltitude();
        lastLoc = new Location(loc);
        if (tripLastTick != 0L && kmh > 3f) {
            long delta = now - tripLastTick;
            if (delta < 10000) tripMovingMs += delta;
        }
        tripLastTick = now;
        mapView.setPosition(loc.getLatitude(), loc.getLongitude(), loc.getBearing(), loc.hasBearing() && kmh > 3f);
        if (cfg.wxAuto) {
            float[] dist = new float[1];
            Location.distanceBetween(wxLat, wxLon, loc.getLatitude(), loc.getLongitude(), dist);
            if (!wxFromGps || dist[0] > 10000) wxAt = 0;
            wxLat = loc.getLatitude(); wxLon = loc.getLongitude(); wxFromGps = true;
        }
        updateSpeedUi();
        updateTripUi();
    }

    String unit() { return cfg.mph ? "mph" : "km/h"; }
    float spd(float kmh) { return cfg.mph ? kmh * 0.621371f : kmh; }
    String dist(float meters) { return String.format(Locale.US, "%.1f", cfg.mph ? meters / 1609.344f : meters / 1000f); }
    String dunit() { return cfg.mph ? "mi" : "km"; }

    void updateSpeedUi() {
        int s = Math.round(spd(gpsSpeedKmh));
        String txt = hasFix ? String.valueOf(s) : "--";
        speedTv.setText(txt);
        speed2Tv.setText(txt);
        speedTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, (txt.length() > 2 ? 88 : 112) * scale);
        speed2Tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, (txt.length() > 2 ? 210 : 280) * scale);
        unitTv.setText(unit()); unit2Tv.setText(unit());
        String g = !hasLocationPermission() ? "GPS OFF" : hasFix ? "GPS FIX" : "NO FIX";
        int dc = hasFix ? accent : 0xFFE0A045;
        gpsPillTv.setText(g); gps2Tv.setText(g);
        gpsDot.setBackground(oval(dc, 0)); gps2Dot.setBackground(oval(dc, 0));
        if (heading >= 0) {
            String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
            int deg = Math.round(heading) % 360;
            headTv.setText(dirs[Math.round(deg / 45f) % 8] + " · " + deg + "°");
        } else headTv.setText("--");
        if (!Double.isNaN(altitude)) altTv.setText(withUnit(String.valueOf(Math.round(cfg.mph ? altitude * 3.28084 : altitude)), cfg.mph ? "ft" : "m", 18));
        else altTv.setText("--");
    }

    void updateTripUi() {
        long mins = tripMovingMs / 60000L;
        String time = String.format(Locale.US, "%02d:%02d", mins / 60, mins % 60);
        float hours = tripMovingMs / 3600000f;
        String avg = hours > 0.005f ? String.valueOf(Math.round(spd((tripMeters / 1000f) / hours))) : "--";
        String top = String.valueOf(Math.round(spd(topKmh)));
        tripTv.setText(withUnit(dist(tripMeters), dunit(), 16));
        timeTv.setText(time);
        avgTv.setText(withUnit(avg, unit(), 16));
        trip2Tv.setText(withUnit(dist(tripMeters), dunit(), 24));
        time2Tv.setText(time);
        avg2Tv.setText(withUnit(avg, unit(), 24));
        top2Tv.setText(withUnit(top, unit(), 24));
    }

    void resetTrip() {
        tripMeters = 0f; tripMovingMs = 0L; topKmh = 0f;
        saveTrip();
        updateTripUi();
        toast("Trip reset");
    }

    private void saveTrip() {
        SharedPreferences.Editor e = prefs.edit().putFloat("trip_m", tripMeters).putLong("trip_ms", tripMovingMs).putFloat("trip_top", topKmh);
        if (lastLoc != null) e.putFloat("last_lat", (float) lastLoc.getLatitude()).putFloat("last_lon", (float) lastLoc.getLongitude());
        e.apply();
        saveWx();
    }

    // ================= media =================

    void onRadioChanged() {
        if (radioPage != null) radioPage.render();
        if (m1 != null) renderMedia();
    }

    boolean radioOnCard() {
        return radio != null && radio.onCard && !(mediaHas && mediaPlaying);
    }

    private void mediaKey(int code) {
        if (radioOnCard()) {
            if (code == KeyEvent.KEYCODE_MEDIA_PREVIOUS) radio.step(-1);
            else if (code == KeyEvent.KEYCODE_MEDIA_NEXT) radio.step(1);
            else radio.toggle();
            return;
        }
        try { if (MediaTrackerService.transport(code)) return; } catch (Throwable ignored) {}
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            long t = SystemClock.uptimeMillis();
            am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0));
            am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0));
        } catch (Throwable e) {
            toast("Media control not available");
        }
    }

    private void seekTo(float f) {
        long[] pr = MediaTrackerService.progress();
        if (pr[1] <= 0) return;
        if (!MediaTrackerService.seekTo((long) (pr[1] * f))) toast("This player does not allow seeking");
    }

    private void openPlayerOrAccess() {
        if (radioOnCard()) { if (cfg.pages[5]) goTo(5, true); return; }
        if (!MediaTrackerService.isEnabled(this)) {
            try { startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
            catch (Throwable t) { toast("Enable Notification access for Cockpit Launcher in Settings"); }
            return;
        }
        String pkg = MediaTrackerService.activeApp();
        if (pkg != null && launchPkg(pkg)) return;
        if (page == 0 && cfg.pages[1]) goTo(1, true);
        else if (pkg == null) toast("Pick a source to start music");
    }

    String appLabel(String pkg) {
        if (TextUtils.isEmpty(pkg)) return "";
        try {
            PackageManager pm = getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Throwable t) { return pkg; }
    }

    @Override
    public void onMediaChanged(String title, String artist, String album, String app, boolean playing, boolean hasSession, Bitmap art) {
        mTitle = title == null ? "" : title; mArtist = artist == null ? "" : artist; mAlbum = album == null ? "" : album;
        mediaApp = app == null ? "" : app; mediaPlaying = playing; mediaHas = hasSession; mArt = art;
        if (radio != null && radio.onCard && !radio.active() && hasSession && playing) radio.onCard = false;
        if (m1 != null) renderMedia();
    }

    void renderMedia() {
        String src, title, artist, album = "";
        Bitmap art = null;
        int kind = IconDrawable.MUSIC;
        boolean playing = false;
        boolean rad = radioOnCard();
        if (rad) {
            RadioPlayer.Station st = radio.current();
            src = "RADIO · " + RadioPlayer.STATE_NAMES[radio.state];
            title = st.name; artist = st.tag; kind = IconDrawable.RADIO; playing = radio.active();
        } else if (!MediaTrackerService.isEnabled(this)) {
            src = "MEDIA"; title = "Now Playing"; artist = "Tap to allow notification access";
        } else if (!mediaHas || (mTitle.isEmpty() && mArtist.isEmpty())) {
            src = "MEDIA"; title = "Nothing playing"; artist = "Start music in any player";
        } else {
            int s = activeSource();
            String lbl = s == 0 ? "BLUETOOTH" : s > 0 ? SRC_NAMES[s].toUpperCase(Locale.US) : appLabel(mediaApp).toUpperCase(Locale.US);
            if (lbl.isEmpty()) lbl = "MEDIA";
            if (s >= 0) kind = SRC_ICONS[s];
            src = lbl + (mediaPlaying ? " · PLAYING" : " · PAUSED");
            title = mTitle.isEmpty() ? "Unknown title" : mTitle;
            artist = mArtist.isEmpty() ? appLabel(mediaApp) : mArtist;
            album = mAlbum;
            art = mArt;
            playing = mediaPlaying;
        }
        for (MediaUi m : new MediaUi[]{m1, m2}) {
            m.src.setText(src);
            setIcon(m.srcIc, kind, accent);
            m.artist.setText(artist);
            m.album.setText(album);
            m.setTitle(title, !album.isEmpty());
            m.art.set(art);
            setIcon(m.play, playing ? (rad ? IconDrawable.STOP : IconDrawable.PAUSE) : IconDrawable.PLAY, onAccent);
        }
        renderSources();
        updateProgress();
    }

    private static String fmt(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    void updateProgress() {
        if (radioOnCard()) {
            for (MediaUi m : new MediaUi[]{m1, m2}) {
                m.seek.touchable = false;
                m.seek.set(radio.state == RadioPlayer.LIVE ? 1f : 0f);
                m.pos.setText(RadioPlayer.STATE_NAMES[radio.state]);
                m.dur.setText("");
            }
            return;
        }
        long[] pr = mediaHas ? MediaTrackerService.progress() : new long[]{-1, 0};
        boolean ok = pr[0] >= 0 && pr[1] > 0;
        for (MediaUi m : new MediaUi[]{m1, m2}) {
            m.seek.touchable = ok;
            m.seek.set(ok ? pr[0] / (float) pr[1] : 0f);
            m.pos.setText(ok ? fmt(pr[0]) : "0:00");
            m.dur.setText(ok ? fmt(pr[1]) : "--:--");
        }
    }

    // ================= navigation =================

    @Override
    public void onNavChanged(String title, String text, String sub, String pkg, boolean active) {
        navTitle = title == null ? "" : title;
        navText = text == null ? "" : text;
        navSub = sub == null ? "" : sub;
        navPkg = pkg == null ? "" : pkg;
        navigating = active;
        if (turnStrip != null) renderNav();
    }

    void renderNav() {
        turnStrip.setVisibility(navigating ? View.VISIBLE : View.GONE);
        carBadgeView.setVisibility(navigating ? View.GONE : View.VISIBLE);
        FrameLayout.LayoutParams pl = (FrameLayout.LayoutParams) pills.getLayoutParams();
        pl.topMargin = px(navigating ? 108 : 14);
        pills.setLayoutParams(pl);
        boolean eta = navigating && !navSub.isEmpty();
        etaTv.setVisibility(eta ? View.VISIBLE : View.GONE);
        streetTv.setMaxWidth(px(eta ? 300 : 420));
        if (!navigating) return;
        String main = navTitle, sub = navText;
        if (main.isEmpty()) { main = sub; sub = ""; }
        boolean shortMain = main.length() <= 10;
        if (shortMain) {
            turnDist.setVisibility(View.VISIBLE);
            turnDist.setText(main);
            turnSep.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
            turnText.setText(sub);
        } else {
            turnDist.setVisibility(View.GONE);
            turnSep.setVisibility(View.GONE);
            turnText.setText(sub.isEmpty() ? main : main + " · " + sub);
        }
        LinearLayout.LayoutParams tl = (LinearLayout.LayoutParams) turnText.getLayoutParams();
        tl.leftMargin = px(shortMain ? 10 : 16);
        turnText.setLayoutParams(tl);
        String l = (navTitle + " " + navText).toLowerCase(Locale.US);
        setIcon(turnIc, l.contains("left") ? IconDrawable.TURN_LEFT : l.contains("right") ? IconDrawable.TURN_RIGHT : IconDrawable.STRAIGHT, onAccent);
        etaTv.setText(navSub);
    }

    void updateStreet() {
        if (streetChip == null) return;
        streetTv.setText(street);
        streetChip.setVisibility(street.isEmpty() ? View.GONE : View.VISIBLE);
    }

    List<AppEntry> navApps() {
        List<AppEntry> out = new ArrayList<AppEntry>();
        List<String> seen = new ArrayList<String>();
        String[] known = {"com.google.android.apps.maps", "app.organicmaps", "app.organicmaps.web", "app.organicmaps.beta", "com.waze",
                "net.osmand", "net.osmand.plus", "com.here.app.maps", "com.sygic.aura", "com.mapmyindia.maps"};
        for (String k : known) {
            AppEntry e = findEntry(k);
            if (e == null && installed(k)) { e = new AppEntry(); e.pkg = k; e.label = appLabel(k); }
            if (e != null && !seen.contains(k)) { out.add(e); seen.add(k); }
        }
        try {
            Intent g = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="));
            for (ResolveInfo ri : getPackageManager().queryIntentActivities(g, 0)) {
                if (ri.activityInfo == null) continue;
                String p = ri.activityInfo.packageName;
                AppEntry e = findEntry(p);
                if (e != null && !seen.contains(p)) { out.add(e); seen.add(p); }
            }
        } catch (Throwable ignored) {}
        return out;
    }

    String navDefault() {
        String r = roleApp(0);
        if (r != null) return r;
        List<AppEntry> l = navApps();
        return l.isEmpty() ? null : l.get(0).pkg;
    }

    void openNavApp() {
        String p = navDefault();
        if (p != null && launchPkg(p)) return;
        Intent g = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="));
        if (g.resolveActivity(getPackageManager()) != null) startSafe(g);
        else toast("No navigation app installed");
    }

    // ================= quick controls =================

    private void cycleDim() {
        dimLevel = (dimLevel + 1) % 3;
        prefs.edit().putInt("dim4", dimLevel).apply();
        applyDim();
    }

    void applyDim() {
        float target = LauncherPrefs.DIM_STRENGTH[cfg.dimPreset];
        float b = dimLevel == 0 ? 1f : dimLevel == 1 ? (1f + target) / 2f : target;
        try {
            WindowManager.LayoutParams w = getWindow().getAttributes();
            w.screenBrightness = dimLevel == 0 ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : b;
            getWindow().setAttributes(w);
        } catch (Throwable ignored) {}
        float overlay = dimLevel == 0 ? 0f : (1f - b) * 0.6f;
        dimOverlay.setAlpha(overlay);
        dimOverlay.setVisibility(overlay > 0f ? View.VISIBLE : View.GONE);
        styleToggle(dimBtn, IconDrawable.DIM, dimLevel != 0);
    }

    void openBt() {
        try { startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
        catch (Throwable t) { toast("Bluetooth settings not available"); }
    }

    private void openHotspot() {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.setComponent(new ComponentName("com.android.settings", "com.android.settings.TetherSettings"));
            startActivity(i);
            return;
        } catch (Throwable ignored) {}
        try { startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS)); }
        catch (Throwable t) { toast("Hotspot settings not available"); }
    }

    AudioManager audio() { return (AudioManager) getSystemService(AUDIO_SERVICE); }

    void volume(int dir) {
        try {
            audio().adjustStreamVolume(AudioManager.STREAM_MUSIC, dir > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
            renderVolume();
        } catch (Throwable t) { toast("Volume control not available"); }
    }

    private void setVolumeFrac(float f) {
        try {
            AudioManager am = audio();
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int v = Math.round(f * max);
            if (v != am.getStreamVolume(AudioManager.STREAM_MUSIC)) am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0);
            renderVolume();
        } catch (Throwable t) { toast("Volume control not available"); }
    }

    void renderVolume() {
        try {
            AudioManager am = audio();
            int v = am.getStreamVolume(AudioManager.STREAM_MUSIC), max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            volTv.setText(String.valueOf(v));
            vol2Tv.setText(String.valueOf(v));
            if (radioPage != null) radioPage.vol.setText(String.valueOf(v));
            volSlider.set(v / (float) max);
        } catch (Throwable ignored) {}
    }
}
