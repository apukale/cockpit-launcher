package com.wagonr.carlauncher;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Built-in settings screen. */
final class SettingsUi {
    static final String FILE = "wagonr-launcher-config.json";
    static final String[] TABS = {"Look & Layout", "Screens", "Dock Slots", "Radio", "Preferences", "Backup", "About"};
    static final int[] TAB_ICONS = {IconDrawable.GEAR, IconDrawable.MAP, IconDrawable.GRID, IconDrawable.RADIO, IconDrawable.COMPASS, IconDrawable.RESET, IconDrawable.APP};

    final MainActivity a;
    final LauncherPrefs c;
    final FrameLayout view;
    int tab;
    int focusSlot = -1;
    int radioLang;
    FrameLayout picker;
    boolean pendingExport;
    String backupNote = "";

    SettingsUi(MainActivity a) {
        this.a = a; this.c = a.cfg;
        view = new FrameLayout(a);
        view.setBackgroundColor(MainActivity.BG);
        view.setClickable(true);
        view.setVisibility(View.GONE);
    }

    boolean isOpen() { return view.getVisibility() == View.VISIBLE; }
    void open(int t) { tab = t; focusSlot = -1; picker = null; view.setVisibility(View.VISIBLE); a.appsCue.setVisibility(View.GONE); render(); }
    void openSlot(int slot) { open(2); focusSlot = slot; render(); }
    void close() { if (picker != null) hideKeyboard(); view.setVisibility(View.GONE); view.removeAllViews(); picker = null; focusSlot = -1; a.appsCue.setVisibility(a.page == 3 ? View.VISIBLE : View.GONE); }
    void back() { if (picker != null) { hideKeyboard(); picker = null; render(); } else close(); }

    void commit() { c.normalize(); c.save(); a.rebuildDock(); a.renderMedia(); a.refreshAll(); render(); }

    void render() {
        view.removeAllViews();
        LinearLayout side = a.vbox();
        side.setBackground(a.rounded(MainActivity.PANEL, a.edge, 14));
        side.setPadding(a.px(12), a.px(16), a.px(12), a.px(12));
        TextView h = a.label("Settings", 13, a.soft);
        h.setPadding(a.px(20), a.px(4), 0, a.px(12));
        side.addView(h);
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            boolean on = i == tab;
            LinearLayout r = a.hbox();
            r.setPadding(a.px(20), 0, a.px(12), 0);
            if (on) r.setBackground(a.rounded(a.accentBg, a.accent, 12));
            r.addView(a.icon(TAB_ICONS[i], on ? a.accent : Widgets.blend(MainActivity.DIMTX, a.accent, 0.45f)), a.lp(30, 30));
            r.addView(a.tv(TABS[i], 22, on ? a.accent : MainActivity.SOFT, 1), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 16, 0));
            a.click(r, () -> { tab = t; focusSlot = -1; picker = null; render(); });
            side.addView(r, a.lpm(MainActivity.MATCH, 58, 0, i == 0 ? 0 : 4));
        }
        a.at(view, side, 12, 6, 280, MainActivity.PH);

        FrameLayout pane = a.panel();
        a.glow(pane, 0.1f, 0f, 0.5f, 0x10);
        a.at(view, pane, 304, 6, 964, MainActivity.PH);
        a.at(pane, a.tv(TABS[tab], 24, MainActivity.TEXT, 1), 20, 18, -1, -1);
        String[] hints = {"Changes apply immediately", "Swipe between enabled screens", "Assign any installed app to any of the 7 slots",
                "Language tabs and station streams", "Pick the app for each role · dock updates too", "Keep your setup across updates", "Cockpit Launcher · created by apukale"};
        TextView hint = a.tv(hints[tab], 16, MainActivity.DIMTX, 0);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(MainActivity.WRAP, MainActivity.WRAP, Gravity.END);
        hl.rightMargin = a.px(20); hl.topMargin = a.px(23);
        pane.addView(hint, hl);

        FrameLayout body = new FrameLayout(a);
        a.at(pane, body, 20, 56, 924, 396);
        switch (tab) {
            case 0: lookTab(body); break;
            case 1: screensTab(body); break;
            case 2: dockTab(body); break;
            case 3: radioTab(body); break;
            case 4: prefsTab(body); break;
            case 5: backupTab(body); break;
            default: aboutTab(body);
        }

        a.at(pane, a.line(), 0, 462, 964, 1);
        LinearLayout bar = a.hbox();
        bar.setPadding(a.px(20), 0, a.px(20), 0);
        bar.addView(a.label("Map side", 13, a.soft));
        bar.addView(seg(new String[]{"Left", "Right"}, c.mapRight ? 1 : 0, this::setMapSide), a.lpm(MainActivity.WRAP, 48, 12, 0));
        bar.addView(a.label("Accent", 13, a.soft), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 26, 0));
        LinearLayout chip = a.hbox();
        chip.setBackground(a.rounded(a.tintBg, a.accentLine, 10));
        chip.setPadding(a.px(12), 0, a.px(14), 0);
        View cd = new View(a); cd.setBackground(a.oval(a.accent, 0));
        chip.addView(cd, a.lp(18, 18));
        chip.addView(a.tv(LauncherPrefs.ACCENT_NAMES[c.accent], 17, MainActivity.TEXT, 1), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 10, 0));
        a.click(chip, () -> { tab = 0; render(); });
        bar.addView(chip, a.lpm(MainActivity.WRAP, 44, 12, 0));
        bar.addView(new View(a), a.grow(1));
        FrameLayout done = a.centerText(a.tv("Done", 22, a.onAccent, 2));
        done.setBackground(a.rounded(a.accent, 0, 12));
        a.click(done, this::close);
        bar.addView(done, a.lp(118, 52));
        a.at(pane, bar, 0, 463, 964, MainActivity.PH - 463);

        if (picker != null) view.addView(picker, new FrameLayout.LayoutParams(MainActivity.MATCH, MainActivity.MATCH));
    }

    interface Pick { void pick(int i); }

    LinearLayout seg(String[] opts, int sel, Pick p) {
        LinearLayout s = a.hbox();
        s.setBackground(a.rounded(a.tintBg, a.accentLine, 10));
        s.setClipToOutline(true);
        s.setPadding(a.px(1), a.px(1), a.px(1), a.px(1));
        for (int i = 0; i < opts.length; i++) {
            final int k = i;
            FrameLayout t = a.centerText(a.tv(opts[i], 18, i == sel ? a.accent : MainActivity.MUTED, 1));
            t.setPadding(a.px(20), 0, a.px(20), 0);
            if (i == sel) t.setBackgroundColor(Widgets.blend(MainActivity.PANEL, a.accent, 0.22f));
            a.click(t, () -> p.pick(k));
            s.addView(t, a.lp(MainActivity.WRAP, MainActivity.MATCH));
        }
        return s;
    }

    void setMapSide(int i) { c.mapRight = i == 1; c.save(); a.rebuild(); }

    LinearLayout btn(int kind, String text, Runnable r) {
        LinearLayout b = a.hbox();
        b.setGravity(Gravity.CENTER);
        b.setBackground(a.rounded(a.tintBg, kind == IconDrawable.UP || kind == IconDrawable.DOWN ? a.accentLine : a.tintEdge, 10));
        if (kind != 0) b.addView(a.icon(kind, a.soft), a.lp(22, 22));
        if (text != null) b.addView(a.tv(text, 17, MainActivity.ICON, 1), a.lpm(MainActivity.WRAP, MainActivity.WRAP, kind != 0 ? 8 : 0, 0));
        if (r != null) a.click(b, r); else b.setAlpha(0.35f);
        return b;
    }

    LinearLayout row() {
        LinearLayout r = a.hbox();
        r.setBackground(a.rounded(0xFF161B21, a.tintEdge, 12));
        r.setPadding(a.px(16), 0, a.px(12), 0);
        return r;
    }

    // ---------- dock ----------

    void dockTab(FrameLayout body) {
        float h = (396 - 6 * 8) / 7f;
        for (int i = 0; i < 7; i++) {
            final int s = i;
            LinearLayout r = row();
            if (i == focusSlot) r.setBackground(a.rounded(a.accentBg, a.accent, 12));
            r.addView(a.label("Slot " + (i + 1), 15, a.labelTint), a.lp(76, MainActivity.WRAP));
            String res = a.slotShown(i);
            int role = c.dockRole[i];
            LinearLayout app = a.hbox();
            app.addView(a.slotIcon(i, a.soft), a.lp(28, 28));
            TextView name = a.tv(role >= 0 ? LauncherPrefs.ROLE_NAMES[role] : a.dockLabel(c.dock[i]), 21, MainActivity.TEXT, 1);
            name.setMaxWidth(a.px(190));
            app.addView(name, a.lpm(MainActivity.WRAP, MainActivity.WRAP, 12, 0));
            String sub = res == null ? "Not set" : role >= 0 ? a.realLabel(res) : "";
            if (role >= 0 && sub.equals(LauncherPrefs.ROLE_NAMES[role])) sub = "";
            if (c.hidden[i] && res != null) sub = sub.isEmpty() ? "hidden" : sub + " · hidden";
            else if (res != null && a.slotApp(i) == null) sub = sub + " · already in dock";
            if (!sub.isEmpty()) {
                LinearLayout.LayoutParams sl = a.grow(MainActivity.WRAP); sl.leftMargin = a.px(12);
                app.addView(a.tv(sub, 16, res == null ? 0xFFE0A045 : MainActivity.DIMTX, 0), sl);
            }
            if (c.hidden[i] || res == null) app.setAlpha(0.6f);
            r.addView(app, a.grow(MainActivity.MATCH));
            r.addView(btn(IconDrawable.SWAP, "Choose app", () -> openPicker(s)), a.lpm(150, 42, 10, 0));
            r.addView(btn(IconDrawable.UP, null, i == 0 ? null : () -> move(s, -1)), a.lpm(52, 42, 10, 0));
            r.addView(btn(IconDrawable.DOWN, null, i == 6 ? null : () -> move(s, 1)), a.lpm(52, 42, 10, 0));
            r.addView(btn(c.hidden[i] ? IconDrawable.EYE : IconDrawable.EYE_OFF, c.hidden[i] ? "Show" : "Hide",
                    () -> { c.hidden[s] = !c.hidden[s]; commit(); }), a.lpm(100, 42, 10, 0));
            a.at(body, r, 0, i * (h + 8), 924, h);
        }
    }

    void move(int i, int d) {
        int j = i + d;
        String t = c.dock[i]; c.dock[i] = c.dock[j]; c.dock[j] = t;
        boolean h = c.hidden[i]; c.hidden[i] = c.hidden[j]; c.hidden[j] = h;
        int r = c.dockRole[i]; c.dockRole[i] = c.dockRole[j]; c.dockRole[j] = r;
        if (focusSlot == i) focusSlot = j;
        commit();
    }

    interface AppPick { void pick(String pkg); }

    void openPicker(final int slot) {
        final int role = c.dockRole[slot];
        String title = role >= 0 ? LauncherPrefs.ROLE_NAMES[role] + " (Slot " + (slot + 1) + ")" : "Slot " + (slot + 1);
        appPicker("Choose app for " + title, a.slotShown(slot), true, role, pkg -> {
            if (role >= 0 && !LauncherPrefs.ALL_APPS.equals(pkg)) c.setRole(role, pkg);
            else { c.dockRole[slot] = -1; c.dock[slot] = pkg; c.hidden[slot] = false; }
        });
    }

    void openRolePicker(final int role) {
        appPicker("Choose app for " + LauncherPrefs.ROLE_NAMES[role], a.roleApp(role), false, role, pkg -> c.setRole(role, pkg));
    }

    void appPicker(String title, String current, boolean withAll, int role, final AppPick pick) {
        picker = new FrameLayout(a);
        picker.setBackgroundColor(0xE60A0C0F);
        picker.setClickable(true);
        FrameLayout box = a.panel();
        a.at(picker, box, 140, 6, 1000, MainActivity.PH);
        a.at(box, a.tv(title, 24, MainActivity.TEXT, 1), 24, 20, 800, -1);
        a.at(box, btn(IconDrawable.CLOSE, "Cancel", () -> { picker = null; render(); }), 846, 12, 134, 46);
        ScrollView sv = new ScrollView(a);
        LinearLayout list = a.vbox();
        sv.addView(list);
        a.at(box, sv, 20, 72, 960, MainActivity.PH - 88);
        java.util.ArrayList<MainActivity.AppEntry> order = new java.util.ArrayList<MainActivity.AppEntry>();
        MainActivity.AppEntry curE = current == null ? null : a.findEntry(current);
        if (curE != null) order.add(curE);
        if (role == 0 || role == 1) for (MainActivity.AppEntry e : a.navApps()) {
            MainActivity.AppEntry f = a.findEntry(e.pkg);
            if (f != null && !order.contains(f)) order.add(f);
        }
        for (MainActivity.AppEntry e : a.apps) if (!order.contains(e)) order.add(e);
        int off = withAll ? 1 : 0;
        LinearLayout line = null;
        for (int i = 0; i < order.size() + off; i++) {
            if (i % 3 == 0) { line = a.hbox(); list.addView(line, a.lpm(MainActivity.MATCH, 72, 0, i == 0 ? 0 : 10)); }
            MainActivity.AppEntry e = i < off ? null : order.get(i - off);
            final String pkg = e == null ? LauncherPrefs.ALL_APPS : e.pkg;
            LinearLayout it = a.hbox();
            it.setPadding(a.px(14), 0, a.px(12), 0);
            boolean cur = pkg.equals(current);
            it.setBackground(a.rounded(cur ? a.accentBg : MainActivity.INNER, cur ? a.accent : a.tintEdge, 12));
            ImageView iv;
            if (e == null) iv = a.icon(IconDrawable.GRID, a.soft);
            else { iv = new ImageView(a); iv.setImageDrawable(a.appIcon(e)); }
            it.addView(iv, a.lp(40, 40));
            LinearLayout.LayoutParams tl = a.grow(MainActivity.WRAP); tl.leftMargin = a.px(12);
            it.addView(a.tv(e == null ? "All apps" : e.label, 19, MainActivity.TEXT, 1), tl);
            a.click(it, () -> { pick.pick(pkg); picker = null; commit(); });
            line.addView(it, a.lpm(313, 72, i % 3 == 0 ? 0 : 10, 0));
        }
        render();
    }

    LinearLayout setting(FrameLayout body, float y, float h, String title, String sub) {
        LinearLayout r = row();
        r.setPadding(a.px(20), 0, a.px(16), 0);
        LinearLayout col = a.vbox();
        col.addView(a.tv(title, 22, MainActivity.TEXT, 1));
        if (sub != null) col.addView(a.tv(sub, 15, MainActivity.DIMTX, 0), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 0, 4));
        r.addView(col, a.grow(MainActivity.WRAP));
        a.at(body, r, 0, y, 924, h);
        return r;
    }

    void screensTab(FrameLayout body) {
        String[] subs = {"Map, speed, media and quick controls", "Full-screen player and sources", "Drive computer and trip stats", "Car-sized app grid", "Forecast and India cloud map", "Internet radio presets"};
        for (int i = 0; i < LauncherPrefs.PAGES; i++) {
            final int pos = i, k = c.pageOrder[i];
            LinearLayout r = setting(body, i * 67, 61, LauncherPrefs.PAGE_NAMES[k], subs[k]);
            r.addView(btn(IconDrawable.UP, null, i == 0 ? null : () -> movePage(pos, -1)), a.lpm(52, 46, 10, 0));
            r.addView(btn(IconDrawable.DOWN, null, i == LauncherPrefs.PAGES - 1 ? null : () -> movePage(pos, 1)), a.lpm(52, 46, 10, 0));
            boolean home = c.home == k;
            LinearLayout hb = btn(home ? IconDrawable.CHECK : 0, home ? "Home page" : "Set as Home", () -> {
                c.pages[k] = true; c.home = k; commit();
            });
            if (home) {
                hb.setBackground(a.rounded(a.accentBg, a.accent, 10));
                a.setIcon((ImageView) hb.getChildAt(0), IconDrawable.CHECK, a.accent);
                ((TextView) hb.getChildAt(1)).setTextColor(a.accent);
            }
            r.addView(hb, a.lpm(170, 46, 16, 0));
            r.addView(seg(new String[]{"On", "Off"}, c.pages[k] ? 0 : 1, v -> {
                boolean on = v == 0;
                if (!on && c.pages[k] && c.enabledCount() == 1) { a.toast("Keep at least one screen on"); return; }
                c.pages[k] = on;
                c.normalize();
                a.goTo(a.page, false);
                a.appsCue.setVisibility(View.GONE);
                commit();
            }), a.lpm(MainActivity.WRAP, 46, 16, 0));
        }
    }

    void movePage(int i, int d) {
        int j = i + d;
        if (j < 0 || j >= LauncherPrefs.PAGES) return;
        int t = c.pageOrder[i]; c.pageOrder[i] = c.pageOrder[j]; c.pageOrder[j] = t;
        a.goTo(a.page, false);
        a.appsCue.setVisibility(View.GONE);
        commit();
    }

    void lookTab(FrameLayout body) {
        FrameLayout acc = new FrameLayout(a);
        acc.setBackground(a.rounded(0xFF161B21, a.tintEdge, 12));
        a.at(body, acc, 0, 0, 924, 128);
        a.at(acc, a.label("Accent Color", 13, a.soft), 16, 10, -1, -1);
        TextView cur = a.tv(LauncherPrefs.ACCENT_NAMES[c.accent], 15, a.accent, 1);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(MainActivity.WRAP, MainActivity.WRAP, Gravity.END);
        cl.rightMargin = a.px(16); cl.topMargin = a.px(8);
        acc.addView(cur, cl);
        int[] order = {2, 1, 0, 3, 4, 5, 6, 7, 8, 9};
        for (int n = 0; n < 10; n++) {
            final int k = order[n];
            boolean on = k == c.accent;
            int col = LauncherPrefs.ACCENTS[k];
            LinearLayout t = a.hbox();
            t.setPadding(a.px(8), 0, a.px(6), 0);
            t.setBackground(a.rounded(on ? a.accentBg : MainActivity.INNER, on ? col : a.tintEdge, 10));
            FrameLayout sw = new FrameLayout(a);
            if (on) {
                android.graphics.drawable.GradientDrawable ring = a.oval(0, 0);
                ring.setStroke(Math.max(2, a.px(2)), col);
                sw.setBackground(ring);
            }
            View d = new View(a);
            d.setBackground(a.oval(col, 0));
            sw.addView(d, new FrameLayout.LayoutParams(a.px(on ? 14 : 20), a.px(on ? 14 : 20), Gravity.CENTER));
            t.addView(sw, a.lp(24, 24));
            t.addView(a.tv(LauncherPrefs.ACCENT_NAMES[k], 14, on ? col : MainActivity.SOFT, 1), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 7, 0));
            a.click(t, () -> { c.accent = k; c.save(); a.rebuild(); });
            a.at(acc, t, 12 + (n % 5) * 181, 32 + (n / 5) * 46, 176, 40);
        }

        FrameLayout vd = new FrameLayout(a);
        vd.setBackground(a.rounded(0xFF161B21, a.tintEdge, 12));
        a.at(body, vd, 0, 136, 924, 206);
        a.at(vd, a.label("Vehicle & Driver", 13, a.soft), 16, 10, -1, -1);

        a.at(vd, field("Driver Name", c.driverName, IconDrawable.USER, () -> editName(true)), 12, 32, 330, 54);
        a.at(vd, field("Car Name", c.carName, IconDrawable.CAR, () -> editName(false)), 350, 32, 250, 54);
        LinearLayout wt = a.hbox();
        wt.setBackground(a.rounded(MainActivity.INNER, a.tintEdge, 10));
        wt.setPadding(a.px(12), 0, a.px(8), 0);
        TextView wl = a.tv("Welcome Screen\non Startup", 14, MainActivity.TEXT, 1);
        wl.setSingleLine(false); wl.setMaxLines(2); wl.setLineSpacing(a.px(2), 1f);
        wt.addView(wl, a.grow(MainActivity.WRAP));
        wt.addView(seg(new String[]{"On", "Off"}, c.welcomeEnabled ? 0 : 1, v -> { c.welcomeEnabled = v == 0; commit(); }), a.lpm(MainActivity.WRAP, 38, 8, 0));
        a.at(vd, wt, 608, 32, 304, 54);

        a.at(vd, a.tv("Map Car Icon", 14, MainActivity.MUTED, 1), 16, 96, -1, -1);
        for (int i = 0; i < 5; i++) {
            final int k = i;
            boolean on = i == c.carIcon;
            LinearLayout t = a.hbox();
            t.setGravity(Gravity.CENTER);
            t.setBackground(a.rounded(on ? a.accentBg : MainActivity.INNER, on ? a.accent : a.tintEdge, 10));
            t.addView(new CarArt.Icon(a, i, CarArt.COLORS[c.carColor], a.accent, 0.66f * a.scale), a.lp(24, 38));
            t.addView(a.tv(CarArt.NAMES[i], 15, on ? a.accent : MainActivity.SOFT, 1), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 8, 0));
            a.click(t, () -> { c.carIcon = k; a.updateVehicle(); commit(); });
            a.at(vd, t, 12 + i * 181, 116, 176, 40);
        }
        a.at(vd, a.tv("Car Color", 14, MainActivity.MUTED, 1), 16, 172, -1, -1);
        for (int i = 0; i < 8; i++) {
            FrameLayout sw = new FrameLayout(a);
            final int k = i;
            boolean on = i == c.carColor;
            sw.setContentDescription(CarArt.COLOR_NAMES[i]);
            a.click(sw, () -> { c.carColor = k; a.updateVehicle(); commit(); });
            if (on) {
                android.graphics.drawable.GradientDrawable ring = a.oval(0, 0);
                ring.setStroke(Math.max(2, a.px(2)), a.accent);
                sw.setBackground(ring);
            }
            View d = new View(a);
            int col = CarArt.COLORS[i];
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{Widgets.blend(col, 0xFFFFFFFF, 0.3f), col, Widgets.blend(col, 0xFF000000, 0.3f)});
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setStroke(Math.max(1, a.px(1)), 0x55FFFFFF);
            d.setBackground(g);
            sw.addView(d, new FrameLayout.LayoutParams(a.px(on ? 22 : 26), a.px(on ? 22 : 26), Gravity.CENTER));
            a.at(vd, sw, 110 + i * 44, 164, 32, 32);
        }
        a.at(vd, a.tv(CarArt.COLOR_NAMES[c.carColor], 15, MainActivity.TEXT, 1), 470, 171, -1, -1);

        LinearLayout r = row();
        r.setPadding(a.px(16), 0, a.px(8), 0);
        r.addView(a.tv("Night Dim", 17, MainActivity.TEXT, 1), a.grow(MainActivity.WRAP));
        a.at(body, r, 0, 350, 924, 46);
        r.addView(seg(LauncherPrefs.DIM_NAMES, c.dimPreset, v -> { c.dimPreset = v; a.applyDim(); commit(); }), a.lp(MainActivity.WRAP, 36));
    }

    LinearLayout field(String k, String v, int kind, Runnable r) {
        LinearLayout f = a.hbox();
        f.setBackground(a.rounded(MainActivity.INNER, a.accentLine, 10));
        f.setPadding(a.px(12), 0, a.px(12), 0);
        f.addView(a.icon(kind, a.soft), a.lp(22, 22));
        LinearLayout col = a.vbox();
        col.addView(a.tv(k, 12, a.labelTint, 1));
        col.addView(a.tv(v, 18, MainActivity.TEXT, 1), a.lpm(MainActivity.MATCH, MainActivity.WRAP, 0, 3));
        LinearLayout.LayoutParams cl = a.grow(MainActivity.WRAP); cl.leftMargin = a.px(10);
        f.addView(col, cl);
        f.addView(a.tv("Edit", 14, a.soft, 1), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 6, 0));
        f.setContentDescription("Edit " + k);
        a.click(f, r);
        return f;
    }

    void editName(final boolean driver) {
        picker = new FrameLayout(a);
        picker.setBackgroundColor(0xE60A0C0F);
        picker.setClickable(true);
        FrameLayout box = a.panel();
        a.at(picker, box, 290, 8, 700, 196);
        a.at(box, a.tv(driver ? "Driver Name" : "Car Name", 22, MainActivity.TEXT, 1), 24, 18, -1, -1);
        final android.widget.EditText in = new android.widget.EditText(a);
        in.setSingleLine(true);
        in.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        in.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(driver ? 32 : 20)});
        in.setText(driver ? c.driverName : c.carName);
        in.setSelection(in.length());
        in.setTextColor(0xFFFFFFFF);
        in.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 24 * a.scale);
        in.setBackground(a.rounded(MainActivity.INNER, a.accent, 10));
        in.setPadding(a.px(14), 0, a.px(14), 0);
        a.at(box, in, 24, 58, 652, 56);
        final Runnable save = () -> {
            String v = in.getText().toString();
            if (driver) c.driverName = LauncherPrefs.clean(v, LauncherPrefs.DEFAULT_DRIVER, 32);
            else c.carName = LauncherPrefs.clean(v, LauncherPrefs.DEFAULT_CAR, 20);
            hideKeyboard();
            picker = null;
            a.updateVehicle();
            commit();
        };
        in.setOnEditorActionListener((v, id, e) -> {
            if (id == android.view.inputmethod.EditorInfo.IME_ACTION_DONE || (e != null && e.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER && e.getAction() == android.view.KeyEvent.ACTION_DOWN)) { save.run(); return true; }
            return false;
        });
        a.at(box, btn(IconDrawable.CLOSE, "Cancel", () -> { hideKeyboard(); picker = null; render(); }), 396, 132, 134, 46);
        FrameLayout ok = a.centerText(a.tv("Save", 20, a.onAccent, 2));
        ok.setBackground(a.rounded(a.accent, 0, 10));
        a.click(ok, save);
        a.at(box, ok, 542, 132, 134, 46);
        render();
        in.requestFocus();
        in.postDelayed(() -> {
            android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(in, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }, 150);
    }


    void radioChanged() {
        c.save();
        if (a.radio != null && !c.radioVisible[a.radio.category]) a.radio.category = c.firstVisibleRadio();
        if (a.radioPage != null) a.radioPage.render();
        a.renderMedia();
        render();
    }

    void radioTab(FrameLayout body) {
        FrameLayout top = new FrameLayout(a);
        top.setBackground(a.rounded(0xFF161B21, a.tintEdge, 12));
        a.at(body, top, 0, 0, 924, 156);
        a.at(top, a.label("Language Tabs", 13, a.soft), 16, 8, -1, -1);
        a.at(top, a.tv("Show, hide and reorder the tabs on the Radio screen", 14, MainActivity.DIMTX, 0), 150, 8, -1, -1);
        float gap = 8, cw = (924 - 24 - 4 * gap) / 5f;
        for (int p = 0; p < LauncherPrefs.LANGS; p++) {
            final int pos = p, id = c.radioOrder[p];
            boolean vis = c.radioVisible[id];
            FrameLayout cell = new FrameLayout(a);
            cell.setBackground(a.rounded(vis ? a.accentBg : MainActivity.INNER, vis ? a.accentLine : a.tintEdge, 10));
            TextView nm = a.tv(RadioPlayer.CATEGORIES[id], 18, vis ? MainActivity.TEXT : MainActivity.DIMTX, 1);
            nm.setGravity(Gravity.CENTER);
            a.at(cell, nm, 0, 4, cw, 28);
            LinearLayout mv = a.hbox();
            LinearLayout lb = btn(IconDrawable.CHEV_L, null, pos == 0 ? null : () -> moveRadioTab(pos, -1));
            LinearLayout rb = btn(IconDrawable.CHEV_R, null, pos == LauncherPrefs.LANGS - 1 ? null : () -> moveRadioTab(pos, 1));
            mv.addView(lb, a.lp(52, 36));
            mv.addView(rb, a.lpm(52, 36, 8, 0));
            a.at(cell, mv, (cw - 112) / 2f, 34, 112, 36);
            LinearLayout tg = btn(vis ? IconDrawable.EYE_OFF : IconDrawable.EYE, vis ? "Hide" : "Show", () -> {
                if (c.radioVisible[id] && c.radioVisibleCount() == 1) { a.toast("Keep at least one language tab on"); return; }
                c.radioVisible[id] = !c.radioVisible[id];
                radioChanged();
            });
            a.at(cell, tg, (cw - 104) / 2f, 76, 104, 36);
            a.at(top, cell, 12 + p * (cw + gap), 32, cw, 116);
        }

        FrameLayout bot = new FrameLayout(a);
        bot.setBackground(a.rounded(0xFF161B21, a.tintEdge, 12));
        a.at(body, bot, 0, 164, 924, 232);
        a.at(bot, a.label("Channels", 13, a.soft), 16, 12, -1, -1);
        LinearLayout pills = a.hbox();
        pills.setBackground(a.rounded(a.tintBg, a.accentLine, 10));
        pills.setPadding(a.px(2), a.px(2), a.px(2), a.px(2));
        for (int p = 0; p < LauncherPrefs.LANGS; p++) {
            final int id = c.radioOrder[p];
            boolean on = id == radioLang;
            FrameLayout t = a.centerText(a.tv(RadioPlayer.CATEGORIES[id], 16, on ? a.accent : MainActivity.MUTED, 1));
            t.setPadding(a.px(12), 0, a.px(12), 0);
            if (on) t.setBackground(a.rounded(Widgets.blend(MainActivity.PANEL, a.accent, 0.22f), 0, 8));
            a.click(t, () -> { radioLang = id; render(); });
            pills.addView(t, a.lp(MainActivity.WRAP, MainActivity.MATCH));
        }
        a.at(bot, pills, 110, 6, 560, 40);
        a.at(bot, btn(IconDrawable.RESET, "Reset Defaults", () -> { c.resetRadioStations(); radioChanged(); a.toast("Radio stations restored"); }), 724, 6, 184, 40);

        float g = 8, gw = 924 - 24, ch = 54;
        float sw = (gw - g) / 2f;
        for (int i = 0; i < LauncherPrefs.SLOTS; i++) {
            final int slot = i, lang = radioLang;
            RadioPlayer.Station st = LauncherPrefs.station(lang, slot);
            LinearLayout cell = a.hbox();
            cell.setPadding(a.px(12), 0, a.px(8), 0);
            cell.setBackground(a.rounded(MainActivity.INNER, a.tintEdge, 10));
            LinearLayout col = a.vbox();
            col.addView(a.tv((slot + 1) + "  " + st.name, 18, MainActivity.TEXT, 1));
            col.addView(a.tv(st.tag, 14, MainActivity.MUTED, 0), a.lpm(MainActivity.MATCH, MainActivity.WRAP, 0, 2));
            cell.addView(col, a.grow(MainActivity.WRAP));
            cell.addView(btn(0, "Edit", () -> editStation(lang, slot)), a.lp(78, 40));
            a.at(bot, cell, 12 + (i % 2) * (sw + g), 50 + (i / 2) * (ch + 5), sw, ch);
        }
    }

    void moveRadioTab(int pos, int d) {
        int j = pos + d;
        if (j < 0 || j >= LauncherPrefs.LANGS) return;
        int t = c.radioOrder[pos]; c.radioOrder[pos] = c.radioOrder[j]; c.radioOrder[j] = t;
        radioChanged();
    }

    void editStation(final int lang, final int slot) {
        final RadioPlayer.Station st = LauncherPrefs.station(lang, slot);
        picker = new FrameLayout(a);
        picker.setBackgroundColor(0xE60A0C0F);
        picker.setClickable(true);
        FrameLayout box = a.panel();
        a.at(picker, box, 250, 4, 780, 330);
        a.at(box, a.tv("Edit " + RadioPlayer.CATEGORIES[lang] + " Station " + (slot + 1), 22, MainActivity.TEXT, 1), 24, 12, 700, -1);
        final android.widget.EditText[] ins = new android.widget.EditText[3];
        String[] labels = {"Station Name", "Subtitle / Freq", "Stream URL"};
        String[] vals = {st.name, st.tag, st.url};
        for (int i = 0; i < 3; i++) {
            a.at(box, a.tv(labels[i], 13, a.labelTint, 1), 24, 46 + i * 74, 300, -1);
            android.widget.EditText in = new android.widget.EditText(a);
            in.setSingleLine(true);
            in.setInputType(i == 2 ? android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI
                    : android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            in.setText(vals[i]);
            in.setTextColor(0xFFFFFFFF);
            in.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 20 * a.scale);
            in.setBackground(a.rounded(MainActivity.INNER, a.accentLine, 10));
            in.setPadding(a.px(12), 0, a.px(12), 0);
            a.at(box, in, 24, 66 + i * 74, 732, 46);
            ins[i] = in;
        }
        a.at(box, btn(IconDrawable.CLOSE, "Cancel", () -> { hideKeyboard(); picker = null; render(); }), 478, 276, 134, 44);
        FrameLayout ok = a.centerText(a.tv("Save", 20, a.onAccent, 2));
        ok.setBackground(a.rounded(a.accent, 0, 10));
        a.click(ok, () -> {
            String nm = ins[0].getText().toString().trim();
            String tg = ins[1].getText().toString().trim();
            String ur = ins[2].getText().toString().trim();
            if (nm.isEmpty() || ur.isEmpty()) { a.toast("Station name and stream URL are required"); return; }
            RadioPlayer.Station d = RadioPlayer.STATIONS[lang][slot];
            if (nm.equals(d.name) && tg.equals(d.tag) && ur.equals(d.url)) c.radioCustom[lang][slot] = null;
            else c.radioCustom[lang][slot] = new String[]{nm, tg, ur};
            hideKeyboard();
            picker = null;
            radioChanged();
        });
        a.at(box, ok, 622, 276, 134, 44);
        render();
    }

    void hideKeyboard() {
        android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(view.getWindowToken(), 0);
    }

    void prefsTab(FrameLayout body) {
        float w = 457, h = 72, g = 8;
        for (int i = 0; i < LauncherPrefs.ROLES; i++) {
            final int k = i;
            LinearLayout r = row();
            r.setPadding(a.px(14), 0, a.px(10), 0);
            r.addView(a.icon(MainActivity.ROLE_ICONS[i], a.accent), a.lp(28, 28));
            LinearLayout col = a.vbox();
            col.addView(a.tv(LauncherPrefs.ROLE_NAMES[i], 19, MainActivity.TEXT, 1));
            String pkg = a.roleApp(i);
            LinearLayout as = a.hbox();
            String lbl = pkg != null ? a.realLabel(pkg) : i == 7 ? "Bluetooth settings" : "Not set";
            as.addView(a.tv(lbl, 15, pkg != null || i == 7 ? MainActivity.MUTED : 0xFFE0A045, 0), a.lp(MainActivity.WRAP, MainActivity.WRAP));
            col.addView(as, a.lpm(MainActivity.MATCH, MainActivity.WRAP, 0, 5));
            LinearLayout.LayoutParams cl = a.grow(MainActivity.WRAP); cl.leftMargin = a.px(12);
            r.addView(col, cl);
            r.addView(btn(0, "Choose app", () -> openRolePicker(k)), a.lpm(124, 44, 8, 0));
            a.click(r, () -> openRolePicker(k));
            a.at(body, r, (i % 2) * (w + 10), (i / 2) * (h + g), w, h);
        }
        float y = 4 * (h + g) + 4, tw = (924 - 20) / 3f, th = 396 - y;
        toggleCell(body, 0, y, tw, th, "Clock", seg(new String[]{"12h", "24h"}, c.clock24 ? 1 : 0, v -> { c.clock24 = v == 1; commit(); }));
        toggleCell(body, tw + 10, y, tw, th, "Speed", seg(new String[]{"km/h", "mph"}, c.mph ? 1 : 0, v -> { c.mph = v == 1; commit(); }));
        toggleCell(body, 2 * (tw + 10), y, tw, th, "Weather GPS", seg(new String[]{"On", "Off"}, c.wxAuto ? 0 : 1, v -> {
            c.wxAuto = v == 0; c.save(); a.onWeatherModeChanged(); commit();
        }));
    }

    void toggleCell(FrameLayout body, float x, float y, float w, float h, String title, View ctl) {
        LinearLayout r = row();
        r.setPadding(a.px(14), 0, a.px(10), 0);
        r.addView(a.tv(title, 17, MainActivity.TEXT, 1), a.grow(MainActivity.WRAP));
        r.addView(ctl, a.lp(MainActivity.WRAP, 44));
        a.at(body, r, x, y, w, h);
    }

    void aboutTab(FrameLayout body) {
        FrameLayout card = new FrameLayout(a);
        card.setBackground(a.rounded(MainActivity.INNER, MainActivity.INNER_S, 16));
        a.at(body, card, 0, 0, 924, 396);

        FrameLayout emblem = new FrameLayout(a);
        android.graphics.drawable.GradientDrawable ring = a.oval(Widgets.blend(0xFF0E1116, a.accent, 0.10f), 0);
        ring.setStroke(Math.max(2, a.px(2)), a.accent);
        emblem.setBackground(ring);
        emblem.addView(new CarArt.Icon(a, c.carIcon, CarArt.COLORS[c.carColor], a.accent, 1.5f * a.scale), new FrameLayout.LayoutParams(MainActivity.MATCH, MainActivity.MATCH));
        a.at(card, emblem, 36, 34, 92, 92);

        String vn = "5.0"; int vc = 14;
        try { android.content.pm.PackageInfo pi = a.getPackageManager().getPackageInfo(a.getPackageName(), 0); vn = pi.versionName; vc = pi.versionCode; } catch (Throwable ignored) {}
        a.at(card, a.tv("Cockpit Launcher", 34, MainActivity.TEXT, 2), 152, 32, -1, -1);
        a.at(card, a.tv("Version " + vn + "  ·  versionCode " + vc, 18, a.accent, 1), 154, 80, -1, -1);
        a.at(card, a.tv("Created by apukale", 20, MainActivity.SOFT, 1), 154, 108, -1, -1);

        a.at(card, a.line(), 36, 150, 852, 1);
        a.at(card, a.label("GitHub", 13, a.soft), 36, 168, -1, -1);
        TextView gh = a.tv("https://github.com/apukale/cockpit-launcher", 20, a.accent, 1);
        a.click(gh, () -> { try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/apukale/cockpit-launcher"))); } catch (Throwable t) { a.toast("No browser available"); } });
        a.at(card, gh, 36, 190, -1, -1);

        a.at(card, a.label("About", 13, a.soft), 36, 236, -1, -1);
        String[] lines = {
            "A lightweight car home screen built for 1280×720 Android 9+ head units.",
            "100% pure Java  ·  about 110 KB  ·  zero ads, zero telemetry.",
            "Swipe screens with infinite cycling, pinned dock, live radio, weather and maps."};
        for (int i = 0; i < lines.length; i++) a.at(card, a.tv(lines[i], 18, MainActivity.SOFT, 0), 36, 260 + i * 28, -1, -1);

        a.at(card, a.label("Package", 13, a.soft), 36, 356, -1, -1);
        a.at(card, a.tv(a.getPackageName() + "   ·   Android " + android.os.Build.VERSION.RELEASE + " (API " + android.os.Build.VERSION.SDK_INT + ")", 16, MainActivity.MUTED, 0), 120, 353, -1, -1);
    }

    void backupTab(FrameLayout body) {
        bigAction(body, 0, IconDrawable.EXPORT, "Export Config", "Save settings as " + FILE, this::exportConfig);
        bigAction(body, 312, IconDrawable.IMPORT, "Import Config", "Load a saved settings file", this::importConfig);
        bigAction(body, 624, IconDrawable.RESET, "Reset to Defaults", "Restore the original v4 setup", () -> {
            c.defaults(); c.save(); a.onWeatherModeChanged(); a.rebuild(); a.toast("Settings reset to defaults");
        });
        TextView n = a.tv(backupNote.isEmpty() ? "Exports go to Download/" + FILE : backupNote, 17, MainActivity.MUTED, 0);
        n.setSingleLine(false);
        n.setMaxLines(3);
        a.at(body, n, 4, 300, 916, -1);
    }

    void bigAction(FrameLayout body, float x, int kind, String title, String sub, Runnable r) {
        LinearLayout b = a.vbox();
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(a.px(16), a.px(52), a.px(16), 0);
        b.setBackground(a.rounded(a.tintBg, a.accentLine, 14));
        b.addView(a.icon(kind, a.accent), a.lp(48, 48));
        b.addView(a.tv(title, 24, MainActivity.TEXT, 1), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 0, 18));
        TextView s = a.tv(sub, 15, MainActivity.DIMTX, 0);
        s.setSingleLine(false); s.setMaxLines(2); s.setGravity(Gravity.CENTER);
        b.addView(s, a.lpm(MainActivity.MATCH, MainActivity.WRAP, 0, 8));
        a.click(b, r);
        a.at(body, b, x, 20, 300, 250);
    }

    File publicFile() { return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FILE); }
    File privateFile() { File d = a.getExternalFilesDir(null); return new File(d != null ? d : a.getFilesDir(), FILE); }

    boolean needStorage() {
        return Build.VERSION.SDK_INT <= 28 && a.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED;
    }

    void afterStoragePermission() {
        if (pendingExport) writeExport(); else readImport();
    }

    void exportConfig() {
        pendingExport = true;
        if (needStorage()) { a.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, MainActivity.REQ_STORAGE); return; }
        writeExport();
    }

    void writeExport() {
        String path = null;
        try {
            byte[] data = c.toJson().toString(2).getBytes("UTF-8");
            if (Build.VERSION.SDK_INT >= 29) {
                try { path = writeMediaStore(data); } catch (Throwable ignored) {}
            }
            if (path == null) {
                try {
                    File f = publicFile();
                    f.getParentFile().mkdirs();
                    write(new FileOutputStream(f), data);
                    path = f.getAbsolutePath();
                } catch (Throwable ignored) {}
            }
            if (path == null) {
                File f = privateFile();
                write(new FileOutputStream(f), data);
                path = f.getAbsolutePath();
            }
            backupNote = "Exported to " + path;
            a.longToast("Config saved: " + path);
        } catch (Throwable t) {
            backupNote = "Export failed: " + t.getMessage();
            a.longToast(backupNote);
        }
        if (isOpen()) render();
    }

    Uri findMediaStore() {
        Uri col = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        Cursor cu = a.getContentResolver().query(col, new String[]{MediaStore.MediaColumns._ID},
                MediaStore.MediaColumns.DISPLAY_NAME + "=?", new String[]{FILE}, MediaStore.MediaColumns.DATE_MODIFIED + " DESC");
        if (cu == null) return null;
        try {
            if (cu.moveToFirst()) return android.content.ContentUris.withAppendedId(col, cu.getLong(0));
        } finally { cu.close(); }
        return null;
    }

    String writeMediaStore(byte[] data) throws Exception {
        ContentResolver cr = a.getContentResolver();
        Uri u = findMediaStore();
        if (u == null) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, FILE);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            u = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        }
        if (u == null) return null;
        write(cr.openOutputStream(u, "wt"), data);
        String name = FILE;
        Cursor cu = cr.query(u, new String[]{MediaStore.MediaColumns.DISPLAY_NAME}, null, null, null);
        if (cu != null) { if (cu.moveToFirst()) name = cu.getString(0); cu.close(); }
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), name).getAbsolutePath();
    }

    static void write(OutputStream o, byte[] d) throws Exception {
        try { o.write(d); o.flush(); } finally { o.close(); }
    }

    static String read(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[4096]; int r;
            while ((r = in.read(b)) > 0) { bo.write(b, 0, r); if (bo.size() > 200000) throw new Exception("File too large"); }
            return bo.toString("UTF-8");
        } finally { in.close(); }
    }

    void importConfig() {
        pendingExport = false;
        if (needStorage()) { a.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, MainActivity.REQ_STORAGE); return; }
        readImport();
    }

    void readImport() {
        String json = null, from = null;
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Uri u = findMediaStore();
                if (u != null) { json = read(a.getContentResolver().openInputStream(u)); from = publicFile().getAbsolutePath(); }
            } catch (Throwable ignored) {}
        }
        for (File f : new File[]{publicFile(), privateFile()}) {
            if (json != null) break;
            try { if (f.exists()) { json = read(new FileInputStream(f)); from = f.getAbsolutePath(); } } catch (Throwable ignored) {}
        }
        if (json != null) { apply(json, from); return; }
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            a.startActivityForResult(i, MainActivity.REQ_IMPORT);
        } catch (Throwable t) {
            backupNote = "No saved config found at " + publicFile().getAbsolutePath();
            a.longToast(backupNote);
            if (isOpen()) render();
        }
    }

    void importUri(Uri u) {
        try { apply(read(a.getContentResolver().openInputStream(u)), String.valueOf(u.getLastPathSegment())); }
        catch (Throwable t) { a.longToast("Import failed: " + t.getMessage()); }
    }

    void apply(String json, String from) {
        try {
            JSONObject o = new JSONObject(json);
            if (!o.has("dock")) throw new Exception("Not a launcher config");
            c.fromJson(o); c.save();
            a.onWeatherModeChanged();
            a.rebuild();
            a.settings.backupNote = "Imported from " + from;
            a.settings.open(5);
            a.longToast("Config imported");
        } catch (Throwable t) {
            backupNote = "Import failed: " + t.getMessage();
            a.longToast(backupNote);
            if (isOpen()) render();
        }
    }
}
