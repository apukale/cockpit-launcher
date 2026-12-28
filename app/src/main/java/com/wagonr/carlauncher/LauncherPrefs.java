package com.wagonr.carlauncher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/** All user-configurable launcher settings, stored in SharedPreferences. */
final class LauncherPrefs {
    static final String ALL_APPS = "all_apps";
    static final String[] DEFAULT_DOCK = {
            "com.google.android.apps.maps", "app.organicmaps", "com.hcn.AutoMediaPlayer",
            "com.hcn.autoradio", "org.videolan.vlc", "com.zjinnova.zlink", ALL_APPS};
    static final String[] ROLE_KEYS = {"maps", "offlineMaps", "music", "radio", "video", "carLink", "streaming", "bluetooth"};
    static final String[] ROLE_NAMES = {"Maps", "Offline Maps", "Music", "FM Radio", "Video Player", "Car Link", "Streaming", "Bluetooth"};
    static final String[] DOCK_NAMES = {"Maps", "Offline Maps", "Music", "FM Radio", "Video", "Car Link", "Streaming", "Bluetooth"};
    static final int ROLES = ROLE_KEYS.length;
    static final String[] PAGE_NAMES = {"Drive", "Media", "Speed & Trip", "Apps", "Weather", "Radio"};
    static final int PAGES = PAGE_NAMES.length;
    static final int[] ACCENTS = {0xFF14B8A6, 0xFF60A5FA, 0xFFF59E0B, 0xFFEF4444, 0xFF22D3EE, 0xFFA78BFA, 0xFF84CC16, 0xFFFB7185, 0xFFEAB308, 0xFFE2E8F0};
    static final String[] ACCENT_NAMES = {"Emerald Teal", "Ice Blue", "Night Amber", "Crimson Sport", "Arctic Cyan", "Royal Violet", "Volt Lime", "Sunset Coral", "Champagne Gold", "Glacier White"};
    static final String[] DIM_NAMES = {"Light", "Medium", "Strong"};
    static final float[] DIM_STRENGTH = {0.55f, 0.35f, 0.15f};

    final SharedPreferences sp;
    final String[] dock = new String[7];
    final boolean[] hidden = new boolean[7];
    final boolean[] pages = new boolean[PAGES];
    /** Swipe order of page IDs. */
    final int[] pageOrder = new int[PAGES];
    /** Chosen app per role; empty means the automatic default. */
    final String[] roles = new String[ROLES];
    /** Role linked to each dock slot, or -1 when the slot is independent. */
    final int[] dockRole = new int[7];
    int home;
    boolean mapRight;
    int accent;
    int dimPreset;
    String navApp;
    boolean clock24;
    boolean mph;
    boolean wxAuto;
    static final String DEFAULT_DRIVER = "Lokesh Khatokar", DEFAULT_CAR = "Wagon R";
    String driverName, carName;
    boolean welcomeEnabled;
    int carIcon, carColor;
    static final int LANGS = 5, SLOTS = 6;
    static LauncherPrefs live;
    /** Display order of radio language tabs (category ids). */
    final int[] radioOrder = new int[LANGS];
    final boolean[] radioVisible = new boolean[LANGS];
    /** Custom station overrides; null means the built-in default. [cat][slot][0]=name, [1]=tag, [2]=url */
    final String[][][] radioCustom = new String[LANGS][SLOTS][];

    static RadioPlayer.Station station(int cat, int idx) {
        RadioPlayer.Station d = RadioPlayer.STATIONS[cat][idx];
        if (live == null) return d;
        String[] o = live.radioCustom[cat][idx];
        if (o == null) return d;
        return new RadioPlayer.Station(o[0], o[1], o[2]);
    }

    void radioDefaults() {
        for (int i = 0; i < LANGS; i++) { radioOrder[i] = i; radioVisible[i] = true; }
        for (int c = 0; c < LANGS; c++) for (int i = 0; i < SLOTS; i++) radioCustom[c][i] = null;
    }

    int radioVisibleCount() {
        int n = 0;
        for (boolean b : radioVisible) if (b) n++;
        return n;
    }

    int firstVisibleRadio() {
        for (int i = 0; i < LANGS; i++) if (radioVisible[radioOrder[i]]) return radioOrder[i];
        return 0;
    }

    void resetRadioStations() {
        for (int c = 0; c < LANGS; c++) for (int i = 0; i < SLOTS; i++) radioCustom[c][i] = null;
    }

    static String clean(String v, String def, int max) {
        String s = v == null ? "" : v.trim().replaceAll("\\s+", " ");
        if (s.isEmpty()) return def;
        return s.length() > max ? s.substring(0, max).trim() : s;
    }

    LauncherPrefs(Context c) {
        sp = c.getSharedPreferences("LauncherPrefs", Context.MODE_PRIVATE);
        live = this;
        load();
    }

    void defaults() {
        for (int i = 0; i < 7; i++) { dock[i] = DEFAULT_DOCK[i]; hidden[i] = false; dockRole[i] = i < 6 ? i : -1; }
        for (int i = 0; i < ROLES; i++) roles[i] = "";
        for (int i = 0; i < PAGES; i++) { pages[i] = true; pageOrder[i] = i; }
        home = 0; mapRight = false; accent = 0; dimPreset = 1; navApp = "";
        clock24 = false; mph = false; wxAuto = true;
        driverName = DEFAULT_DRIVER; carName = DEFAULT_CAR; welcomeEnabled = true; carIcon = CarArt.HATCH; carColor = 0;
        radioDefaults();
    }

    void load() {
        defaults();
        String json = sp.getString("config", null);
        if (json != null) {
            try { fromJson(new JSONObject(json)); } catch (Throwable t) { defaults(); }
        }
    }

    void save() {
        try {
            sp.edit().putString("config", toJson().toString())
                    .putString("driver_name", driverName).putString("car_name", carName)
                    .putBoolean("welcome_enabled", welcomeEnabled).putInt("car_icon", carIcon)
                    .putInt("car_color", carColor).putInt("accent", accent).apply();
        } catch (Throwable ignored) {}
    }

    JSONObject toJson() throws Exception {
        JSONObject o = new JSONObject();
        o.put("version", 4);
        JSONArray d = new JSONArray();
        for (int i = 0; i < 7; i++) {
            JSONObject s = new JSONObject();
            s.put("app", dock[i]);
            s.put("hidden", hidden[i]);
            s.put("role", dockRole[i]);
            d.put(s);
        }
        o.put("dock", d);
        JSONObject r = new JSONObject();
        for (int i = 0; i < ROLES; i++) r.put(ROLE_KEYS[i], roles[i]);
        o.put("apps", r);
        JSONArray p = new JSONArray();
        for (int i = 0; i < PAGES; i++) p.put(pages[i]);
        o.put("pages", p);
        JSONArray po = new JSONArray();
        for (int i = 0; i < PAGES; i++) po.put(pageOrder[i]);
        o.put("pageOrder", po);
        o.put("home", home);
        o.put("mapRight", mapRight);
        o.put("accent", accent);
        o.put("dimPreset", dimPreset);
        o.put("navApp", navApp);
        o.put("clock24", clock24);
        o.put("mph", mph);
        o.put("wxAuto", wxAuto);
        o.put("driver_name", driverName);
        o.put("car_name", carName);
        o.put("welcome_enabled", welcomeEnabled);
        o.put("car_icon", carIcon);
        o.put("car_color", carColor);
        JSONArray ro = new JSONArray();
        JSONArray rv = new JSONArray();
        for (int i = 0; i < LANGS; i++) { ro.put(radioOrder[i]); rv.put(radioVisible[i]); }
        o.put("radioTabOrder", ro);
        o.put("radioTabVisible", rv);
        JSONArray rs = new JSONArray();
        for (int c = 0; c < LANGS; c++) {
            JSONArray row = new JSONArray();
            for (int i = 0; i < SLOTS; i++) {
                String[] v = radioCustom[c][i];
                if (v == null) row.put(JSONObject.NULL);
                else {
                    JSONObject st = new JSONObject();
                    st.put("name", v[0]); st.put("tag", v[1]); st.put("url", v[2]);
                    row.put(st);
                }
            }
            rs.put(row);
        }
        o.put("radioStations", rs);
        return o;
    }

    void fromJson(JSONObject o) {
        defaults();
        JSONArray d = o.optJSONArray("dock");
        if (d != null) for (int i = 0; i < 7 && i < d.length(); i++) {
            JSONObject s = d.optJSONObject(i);
            if (s == null) continue;
            String a = s.optString("app", DEFAULT_DOCK[i]);
            dock[i] = a.isEmpty() ? DEFAULT_DOCK[i] : a;
            hidden[i] = s.optBoolean("hidden", false);
            if (s.has("role")) dockRole[i] = clamp(s.optInt("role", -1), -1, ROLES - 1);
            else {
                dockRole[i] = -1;
                for (int k = 0; k < 6; k++) if (DEFAULT_DOCK[k].equals(dock[i])) dockRole[i] = k;
            }
        }
        JSONArray p = o.optJSONArray("pages");
        if (p != null) for (int i = 0; i < PAGES && i < p.length(); i++) pages[i] = p.optBoolean(i, true);
        JSONArray po = o.optJSONArray("pageOrder");
        if (po != null) {
            boolean[] seen = new boolean[PAGES];
            int n = 0;
            for (int i = 0; i < po.length(); i++) {
                int id = po.optInt(i, -1);
                if (id >= 0 && id < PAGES && !seen[id]) { seen[id] = true; pageOrder[n++] = id; }
            }
            for (int id = 0; id < PAGES; id++) if (!seen[id]) pageOrder[n++] = id;
        }
        home = clamp(o.optInt("home", 0), 0, PAGES - 1);
        mapRight = o.optBoolean("mapRight", false);
        accent = clamp(o.optInt("accent", 0), 0, ACCENTS.length - 1);
        dimPreset = clamp(o.optInt("dimPreset", 1), 0, 2);
        navApp = o.optString("navApp", "");
        JSONObject r = o.optJSONObject("apps");
        if (r != null) for (int i = 0; i < ROLES; i++) roles[i] = r.optString(ROLE_KEYS[i], "");
        else roles[0] = navApp;
        clock24 = o.optBoolean("clock24", false);
        mph = o.optBoolean("mph", false);
        wxAuto = o.optBoolean("wxAuto", true);
        driverName = clean(o.optString("driver_name", DEFAULT_DRIVER), DEFAULT_DRIVER, 32);
        carName = clean(o.optString("car_name", DEFAULT_CAR), DEFAULT_CAR, 20);
        welcomeEnabled = o.optBoolean("welcome_enabled", true);
        carIcon = clamp(o.optInt("car_icon", CarArt.HATCH), 0, CarArt.NAMES.length - 1);
        carColor = clamp(o.optInt("car_color", 0), 0, CarArt.COLORS.length - 1);
        JSONArray ro = o.optJSONArray("radioTabOrder");
        if (ro != null) {
            boolean[] seen = new boolean[LANGS];
            int n = 0;
            for (int i = 0; i < ro.length(); i++) {
                int id = ro.optInt(i, -1);
                if (id >= 0 && id < LANGS && !seen[id]) { seen[id] = true; radioOrder[n++] = id; }
            }
            for (int id = 0; id < LANGS; id++) if (!seen[id]) radioOrder[n++] = id;
        }
        JSONArray rv = o.optJSONArray("radioTabVisible");
        if (rv != null) for (int i = 0; i < LANGS && i < rv.length(); i++) radioVisible[i] = rv.optBoolean(i, true);
        if (radioVisibleCount() == 0) radioVisible[radioOrder[0]] = true;
        JSONArray rs = o.optJSONArray("radioStations");
        if (rs != null) for (int c = 0; c < LANGS && c < rs.length(); c++) {
            JSONArray row = rs.optJSONArray(c);
            if (row == null) continue;
            for (int i = 0; i < SLOTS && i < row.length(); i++) {
                JSONObject st = row.optJSONObject(i);
                if (st == null) { radioCustom[c][i] = null; continue; }
                String nm = st.optString("name", "").trim();
                String tg = st.optString("tag", "").trim();
                String ur = st.optString("url", "").trim();
                if (nm.isEmpty() || ur.isEmpty()) radioCustom[c][i] = null;
                else radioCustom[c][i] = new String[]{nm, tg, ur};
            }
        }
        normalize();
    }

    int slotForRole(int role) {
        for (int i = 0; i < 7; i++) if (dockRole[i] == role) return i;
        return -1;
    }

    /** Assigns an app to a role and to the dock slot linked with it. */
    void setRole(int role, String pkg) {
        roles[role] = pkg;
        if (role == 0) navApp = pkg;
        int s = slotForRole(role);
        if (s < 0 && role < 6 && dockRole[role] < 0) { s = role; dockRole[s] = role; }
        if (s >= 0) { dock[s] = pkg; hidden[s] = false; }
    }

    void normalize() {
        int first = -1;
        for (int i = 0; i < PAGES; i++) if (pages[pageOrder[i]]) { first = pageOrder[i]; break; }
        if (first < 0) { pages[0] = true; first = 0; }
        if (!pages[home]) home = first;
    }

    int enabledCount() {
        int n = 0;
        for (boolean b : pages) if (b) n++;
        return n;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
