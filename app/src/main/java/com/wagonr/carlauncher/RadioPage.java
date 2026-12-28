package com.wagonr.carlauncher;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Internet radio screen. */
final class RadioPage {
    final MainActivity a;
    final RadioPlayer r;
    final FrameLayout view;
    TextView status, name, sub, vol;
    View dot;
    ImageView play;
    final FrameLayout[] tabs = new FrameLayout[RadioPlayer.CATEGORIES.length];
    final TextView[] tabTv = new TextView[RadioPlayer.CATEGORIES.length];
    FrameLayout grid;

    RadioPage(MainActivity a, RadioPlayer r) {
        this.a = a; this.r = r;
        view = new FrameLayout(a);
        float T = MainActivity.TOP, PH = MainActivity.PH, LW = 522;

        FrameLayout l = a.panel();
        a.glow(l, 0.15f, 0.1f, 0.7f, 0x1C);
        LinearLayout hd = a.hbox();
        hd.addView(a.icon(IconDrawable.RADIO, a.accent), a.lp(18, 18));
        TextView eb = a.label("Internet Radio", 15, a.accent);
        eb.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        hd.addView(eb, a.lpm(MainActivity.WRAP, MainActivity.WRAP, 8, 0));
        a.at(l, hd, 24, 22, -1, -1);
        LinearLayout pill = a.hbox();
        pill.setBackground(a.rounded(a.tintBg, a.accentLine, 8));
        pill.setPadding(a.px(12), a.px(6), a.px(12), a.px(6));
        dot = new View(a);
        pill.addView(dot, a.lp(8, 8));
        status = a.label("STOPPED", 14, 0xFFC9D1D9);
        pill.addView(status, a.lpm(MainActivity.WRAP, MainActivity.WRAP, 7, 0));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(MainActivity.WRAP, MainActivity.WRAP, Gravity.END);
        pl.rightMargin = a.px(22); pl.topMargin = a.px(16);
        l.addView(pill, pl);

        LinearLayout info = a.vbox();
        info.setGravity(Gravity.CENTER_VERTICAL);
        name = a.tv("", 42, 0xFFFFFFFF, 2);
        name.setSingleLine(false);
        name.setMaxLines(2);
        name.setLineSpacing(0, 0.95f);
        info.addView(name, a.lp(MainActivity.MATCH, MainActivity.WRAP));
        sub = a.tv("", 22, MainActivity.SOFT, 0);
        info.addView(sub, a.lpm(MainActivity.MATCH, MainActivity.WRAP, 0, 8));
        a.at(l, info, 24, 58, LW - 48, 140);

        float s = 84, p = 112, w = LW - 48, y = 206;
        float gap = (w - 2 * s - p) / 4f;
        float cx = 24 + gap;
        a.at(l, ctrl(IconDrawable.PREV, s, false, () -> r.step(-1)), cx, y + (p - s) / 2, s, s);
        cx += s + gap;
        play = ctrl(IconDrawable.PLAY, p, true, r::toggle);
        float hs = p * 1.45f;
        a.at(l, a.halo(), cx - (hs - p) / 2, y - (hs - p) / 2, hs, hs);
        a.at(l, play, cx, y, p, p);
        cx += p + gap;
        a.at(l, ctrl(IconDrawable.NEXT, s, false, () -> r.step(1)), cx, y + (p - s) / 2, s, s);

        LinearLayout v = a.hbox();
        v.setBackground(a.rounded(a.tintBg, a.tintEdge, 14));
        v.addView(a.iconBtn(IconDrawable.MINUS, 32, () -> a.volume(-1)), a.lp(110, MainActivity.MATCH));
        v.addView(a.vline(), new LinearLayout.LayoutParams(Math.max(1, a.px(1)), MainActivity.MATCH));
        LinearLayout mid = a.hbox();
        mid.setGravity(Gravity.CENTER);
        mid.addView(a.icon(IconDrawable.SPEAKER, a.accent), a.lp(28, 28));
        vol = a.tv("", 30, MainActivity.TEXT, 1);
        vol.setFontFeatureSettings("tnum");
        mid.addView(vol, a.lpm(MainActivity.WRAP, MainActivity.WRAP, 10, 0));
        v.addView(mid, a.grow(MainActivity.MATCH));
        v.addView(a.vline(), new LinearLayout.LayoutParams(Math.max(1, a.px(1)), MainActivity.MATCH));
        v.addView(a.iconBtn(IconDrawable.PLUS, 32, () -> a.volume(1)), a.lp(110, MainActivity.MATCH));
        a.at(l, v, 24, 356, w, 74);

        LinearLayout fm = a.hbox();
        fm.setGravity(Gravity.CENTER);
        fm.setBackground(a.rounded(a.tintBg, a.accentLine, 14));
        fm.addView(a.icon(IconDrawable.RADIO, a.accent), a.lp(28, 28));
        fm.addView(a.tv("Open Car FM", 22, 0xFFE6EAEE, 1), a.lpm(MainActivity.WRAP, MainActivity.WRAP, 12, 0));
        a.click(fm, () -> {
            String pkg = a.roleApp(3);
            if (pkg == null) { a.toast("No FM Radio app set · choose one in Settings → Preferences"); return; }
            r.yield();
            a.launchPkg(pkg);
        });
        a.at(l, fm, 24, 444, w, 76);
        a.at(view, l, 12, T, LW, PH);

        float RW = 722;
        FrameLayout rc = a.panel();
        int n = RadioPlayer.CATEGORIES.length;
        float tg = 8, tw = (RW - 40 - (n - 1) * tg) / n;
        for (int i = 0; i < n; i++) {
            final int k = i;
            tabTv[i] = a.tv(RadioPlayer.CATEGORIES[i], 18, MainActivity.SOFT, 1);
            tabs[i] = a.centerText(tabTv[i]);
            a.click(tabs[i], () -> r.setCategory(k));
            a.at(rc, tabs[i], 20 + i * (tw + tg), 18, tw, 54);
        }
        grid = new FrameLayout(a);
        a.at(rc, grid, 20, 90, RW - 40, PH - 108);
        a.at(view, rc, 546, T, RW, PH);
        render();
    }

    private ImageView ctrl(int kind, float size, boolean primary, Runnable act) {
        ImageView iv = a.icon(kind, primary ? a.onAccent : 0xFFE6EAEE);
        int pad = a.px(size * 0.27f);
        iv.setPadding(pad, pad, pad, pad);
        GradientDrawable ring = a.oval(a.tintBg, 0);
        ring.setStroke(Math.max(1, a.px(1.5f)), a.accentLine);
        iv.setBackground(primary ? a.oval(a.accent, 0) : ring);
        a.click(iv, act);
        return iv;
    }

    void render() {
        RadioPlayer.Station st = r.current();
        status.setText(RadioPlayer.STATE_NAMES[r.state]);
        int dc = r.state == RadioPlayer.LIVE ? a.accent : r.state == RadioPlayer.BUFFERING ? a.soft
                : r.state == RadioPlayer.ERROR ? 0xFFE0A045 : MainActivity.DIMTX;
        dot.setBackground(a.oval(dc, 0));
        name.setText(st.name);
        name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (st.name.length() > 18 ? 36 : 42) * a.scale);
        sub.setText(r.state == RadioPlayer.ERROR ? "Stream unavailable · try another station" : st.tag);
        a.setIcon(play, r.active() ? IconDrawable.STOP : IconDrawable.PLAY, a.onAccent);
        play.setContentDescription(r.active() ? "Stop radio" : "Play radio");
        LauncherPrefs cfg = a.cfg;
        if (!cfg.radioVisible[r.category]) r.category = cfg.firstVisibleRadio();
        int vis = Math.max(1, cfg.radioVisibleCount());
        float RW2 = 722, tg2 = 8, tw2 = (RW2 - 40 - (vis - 1) * tg2) / vis;
        int shown = 0;
        for (int p = 0; p < LauncherPrefs.LANGS; p++) {
            int i = cfg.radioOrder[p];
            if (!cfg.radioVisible[i]) { tabs[i].setVisibility(View.GONE); continue; }
            tabs[i].setVisibility(View.VISIBLE);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tabs[i].getLayoutParams();
            lp.leftMargin = a.px(20 + shown * (tw2 + tg2));
            lp.topMargin = a.px(18);
            lp.width = a.px(tw2);
            lp.height = a.px(54);
            tabs[i].setLayoutParams(lp);
            shown++;
            boolean on = i == r.category;
            tabs[i].setBackground(a.rounded(on ? a.accentBg : a.tintBg, on ? a.accent : a.tintEdge, 27));
            tabTv[i].setTextColor(on ? a.accent : MainActivity.SOFT);
        }
        grid.removeAllViews();
        int cnt = RadioPlayer.STATIONS[r.category].length;
        float gw = 682, gh = MainActivity.PH - 108, g = 12;
        float cw = (gw - g) / 2, ch = (gh - 2 * g) / 3;
        for (int i = 0; i < cnt; i++) {
            final int k = i, c = r.category;
            boolean on = c == r.stationCat && i == r.stationIdx;
            LinearLayout t = a.hbox();
            t.setPadding(a.px(18), 0, a.px(14), 0);
            t.setBackground(a.rounded(on ? a.accentBg : a.tintBg, on ? a.accent : a.tintEdge, 14));
            LinearLayout col = a.vbox();
            TextView n = a.tv(LauncherPrefs.station(c, i).name, 22, on ? 0xFFFFFFFF : MainActivity.TEXT, on ? 2 : 1);
            n.setSingleLine(false);
            n.setMaxLines(2);
            n.setText(LauncherPrefs.station(c, k).name);
            col.addView(n, a.lp(MainActivity.MATCH, MainActivity.WRAP));
            col.addView(a.tv(LauncherPrefs.station(c, i).tag, 16, on ? a.soft : MainActivity.MUTED, 0), a.lpm(MainActivity.MATCH, MainActivity.WRAP, 0, 6));
            t.addView(col, a.grow(MainActivity.WRAP));
            if (on) {
                View d = new View(a);
                d.setBackground(a.oval(r.active() ? a.accent : a.soft, 0));
                t.addView(d, a.lpm(12, 12, 10, 0));
            }
            a.click(t, () -> r.play(c, k));
            a.at(grid, t, (i % 2) * (cw + g), (i / 2) * (ch + g), cw, ch);
        }
    }
}
