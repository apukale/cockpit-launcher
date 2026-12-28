package com.wagonr.carlauncher;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Locale;

/** Weather screen: current conditions, metrics, 5-day forecast and the India cloud map. */
final class WeatherPage {
    static final String QUERY = "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
            + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m,is_day,cloud_cover"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=5";

    final MainActivity a;
    final FrameLayout view;
    final WeatherMapView map;
    TextView tempUnit, city, area, temp, cond, feels, hilo;
    ImageView condIc;
    final TextView[] mk = new TextView[4], mv = new TextView[4];
    final TextView[] dn = new TextView[5], dc = new TextView[5], dt = new TextView[5];
    final ImageView[] di = new ImageView[5];
    FrameLayout plus, minus;
    TextView cloudTv;
    View cloudDot;

    WeatherPage(MainActivity a, WeatherMapView map) {
        this.a = a; this.map = map;
        view = new FrameLayout(a);
        float T = MainActivity.TOP, LW = 572;

        FrameLayout main = a.panel();
        a.glow(main, 0.2f, 0.5f, 0.6f, 0x1C);
        LinearLayout loc = a.hbox();
        loc.addView(a.icon(IconDrawable.PIN, a.accent), a.lp(22, 22));
        city = a.tv("", 20, MainActivity.TEXT, 1);
        city.setMaxWidth(a.px(260));
        loc.addView(city, a.lpm(MainActivity.WRAP, MainActivity.WRAP, 8, 0));
        area = a.tv("", 20, MainActivity.MUTED, 0);
        LinearLayout.LayoutParams al = a.grow(MainActivity.WRAP); al.leftMargin = a.px(6);
        loc.addView(area, al);
        a.at(main, loc, 20, 14, LW - 40, 28);

        LinearLayout tr = a.hbox();
        tr.setGravity(Gravity.TOP);
        tr.setBaselineAligned(false);
        temp = a.tv("--", 124, 0xFFFFFFFF, 3);
        temp.setFontFeatureSettings("tnum");
        tr.addView(temp);
        tempUnit = a.tv("°C", 46, a.accent, 3);
        tr.addView(tempUnit, a.lpm(MainActivity.WRAP, MainActivity.WRAP, 4, 20));
        a.at(main, tr, 18, 48, 244, 146);
        a.at(main, a.line(), 262, 56, 1, 140);
        LinearLayout cr = a.hbox();
        condIc = a.icon(IconDrawable.CLOUD, a.accent);
        cr.addView(condIc, a.lp(50, 50));
        cond = a.tv("", 28, 0xFFFFFFFF, 1);
        LinearLayout.LayoutParams cl = a.grow(MainActivity.WRAP); cl.leftMargin = a.px(12);
        cr.addView(cond, cl);
        a.at(main, cr, 282, 54, LW - 300, 54);
        feels = kv(main, "Feels like", 120);
        hilo = kv(main, "High / Low", 154);
        a.at(view, main, 12, T, LW, 196);

        int[] kinds = {IconDrawable.DROP, IconDrawable.WIND, IconDrawable.UMBRELLA, IconDrawable.CLOUD};
        String[] names = {"Humidity", "Wind", "Rain chance", "Clouds"};
        float mw = (LW - 10) / 2f, mh = 70;
        for (int i = 0; i < 4; i++) {
            LinearLayout m = a.hbox();
            m.setBackground(a.rounded(MainActivity.PANEL, a.edge, 14));
            m.setPadding(a.px(16), 0, a.px(16), 0);
            m.addView(a.icon(kinds[i], a.accent), a.lp(28, 28));
            mk[i] = a.label(names[i], 14, a.labelTint);
            mk[i].setLetterSpacing(0.06f);
            LinearLayout.LayoutParams kl = a.grow(MainActivity.WRAP); kl.leftMargin = a.px(10);
            m.addView(mk[i], kl);
            mv[i] = a.tv("--", 30, 0xFFF2F5F7, 1);
            mv[i].setFontFeatureSettings("tnum");
            m.addView(mv[i]);
            a.at(view, m, 12 + (i % 2) * (mw + 10), T + 206 + (i / 2) * (mh + 10), mw, mh);
        }

        FrameLayout fc = a.panel();
        LinearLayout days = a.hbox();
        for (int i = 0; i < 5; i++) {
            if (i > 0) days.addView(a.line(), new LinearLayout.LayoutParams(Math.max(1, a.px(1)), MainActivity.MATCH));
            LinearLayout d = a.vbox();
            d.setGravity(Gravity.CENTER);
            if (i == 0) d.setBackground(a.rounded((a.accent & 0xFFFFFF) | 0x1C000000, a.accentLine, 14));
            dn[i] = a.tv("", 19, i == 0 ? a.accent : MainActivity.TEXT, 1);
            di[i] = a.icon(IconDrawable.CLOUD, i == 0 ? a.accent : a.soft);
            dc[i] = a.tv("", 14, MainActivity.MUTED, 0);
            dt[i] = a.tv("", 21, 0xFFF2F5F7, 1);
            dt[i].setFontFeatureSettings("tnum");
            d.addView(dn[i], a.lp(MainActivity.WRAP, MainActivity.WRAP));
            d.addView(di[i], a.lpm(38, 38, 0, 8));
            d.addView(dc[i], a.lpm(MainActivity.WRAP, MainActivity.WRAP, 0, 8));
            d.addView(dt[i], a.lpm(MainActivity.WRAP, MainActivity.WRAP, 0, 8));
            days.addView(d, a.grow(MainActivity.MATCH));
        }
        fc.addView(days, new FrameLayout.LayoutParams(MainActivity.MATCH, MainActivity.MATCH));
        a.at(view, fc, 12, T + 366, LW, MainActivity.PH - 366);

        FrameLayout mp = a.panel();
        if (map.getParent() != null) ((android.view.ViewGroup) map.getParent()).removeView(map);
        map.setStyle(a.scale, a.accent);
        mp.addView(map, new FrameLayout.LayoutParams(MainActivity.MATCH, MainActivity.MATCH));
        mp.setForeground(a.rounded(0, a.accentLine, 14));
        LinearLayout pill = a.hbox();
        pill.setBackground(a.rounded(0xDB0A0C0F, a.accentLine, 9));
        pill.setPadding(a.px(11), a.px(6), a.px(11), a.px(6));
        cloudDot = new View(a);
        pill.addView(cloudDot, a.lp(8, 8));
        cloudTv = a.label("Live clouds", 14, 0xFFC9D1D9);
        pill.addView(cloudTv, a.lpm(MainActivity.WRAP, MainActivity.WRAP, 8, 0));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(MainActivity.WRAP, MainActivity.WRAP, Gravity.END);
        pl.topMargin = a.px(12); pl.rightMargin = a.px(12);
        mp.addView(pill, pl);
        TextView attr = a.tv("Open-Meteo · OSM · OpenWeather", 13, MainActivity.SOFT, 0);
        attr.setBackground(a.rounded(0xDB0A0C0F, a.edge, 9));
        attr.setPadding(a.px(10), a.px(5), a.px(10), a.px(5));
        FrameLayout.LayoutParams atl = new FrameLayout.LayoutParams(MainActivity.WRAP, MainActivity.WRAP, Gravity.BOTTOM | Gravity.START);
        atl.leftMargin = a.px(12); atl.bottomMargin = a.px(12);
        mp.addView(attr, atl);

        LinearLayout zb = a.vbox();
        plus = zoomBtn(IconDrawable.PLUS, "Zoom in", 1);
        minus = zoomBtn(IconDrawable.MINUS, "Zoom out", -1);
        zb.addView(plus, a.lp(72, 72));
        zb.addView(minus, a.lpm(72, 72, 0, 12));
        FrameLayout.LayoutParams zl = new FrameLayout.LayoutParams(MainActivity.WRAP, MainActivity.WRAP, Gravity.END | Gravity.CENTER_VERTICAL);
        zl.rightMargin = a.px(14);
        mp.addView(zb, zl);
        a.at(view, mp, 596, T, 672, MainActivity.PH);
        map.setListener(this::renderMapState);
        renderMapState();
    }

    private TextView kv(FrameLayout f, String k, float y) {
        LinearLayout r = a.hbox();
        r.addView(a.label(k, 14, a.labelTint), a.grow(MainActivity.WRAP));
        TextView v = a.tv("--", 22, MainActivity.TEXT, 1);
        r.addView(v);
        a.at(f, r, 282, y, 572 - 302, 28);
        return v;
    }

    private FrameLayout zoomBtn(int kind, String desc, final int d) {
        FrameLayout b = new FrameLayout(a);
        b.setBackground(a.rounded(0xE60D1014, a.accentLine, 16));
        b.addView(a.icon(kind, a.soft), new FrameLayout.LayoutParams(a.px(34), a.px(34), Gravity.CENTER));
        b.setContentDescription(desc);
        b.setOnClickListener(v -> map.zoomBy(d));
        return b;
    }

    void renderMapState() {
        int l = map.level();
        plus.setEnabled(l < WeatherMapView.MAX_LEVEL);
        plus.setAlpha(plus.isEnabled() ? 1f : 0.35f);
        minus.setEnabled(l > 0);
        minus.setAlpha(minus.isEnabled() ? 1f : 0.35f);
        boolean ok = map.cloudsOk();
        cloudDot.setBackground(a.oval(ok ? a.accent : MainActivity.DIMTX, 0));
        cloudTv.setText(ok ? "LIVE CLOUDS" : map.cloudsTried() ? "CLOUDS UNAVAILABLE" : "LOADING CLOUDS");
    }

    static String condition(int c) {
        if (c == 0) return "Clear";
        if (c == 1) return "Mostly clear";
        if (c == 2) return "Partly cloudy";
        if (c == 3) return "Overcast";
        if (c == 45 || c == 48) return "Fog";
        if (c >= 51 && c <= 57) return "Drizzle";
        if (c >= 61 && c <= 65) return c == 65 ? "Heavy rain" : c == 63 ? "Rain" : "Light rain";
        if (c == 66 || c == 67) return "Freezing rain";
        if (c >= 71 && c <= 77) return "Snow";
        if (c >= 80 && c <= 82) return "Showers";
        if (c == 85 || c == 86) return "Snow showers";
        if (c >= 95) return "Thunderstorm";
        return "Cloudy";
    }

    static String shortCond(int c) {
        if (c == 3) return "Cloudy";
        if (c >= 95) return "Storm";
        if (c >= 61 && c <= 67) return "Rain";
        return condition(c);
    }

    static int iconFor(int c, boolean day) {
        if (c == 0) return day ? IconDrawable.SUN : IconDrawable.MOON;
        if (c <= 2) return IconDrawable.PARTLY;
        if (c == 45 || c == 48) return IconDrawable.FOG;
        if (c >= 95) return IconDrawable.STORM;
        if (c >= 51) return IconDrawable.RAIN;
        return IconDrawable.CLOUD;
    }


    static String compass(double deg) {
        String[] d = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return d[(int) Math.round(((deg % 360) + 360) % 360 / 45.0) % 8];
    }

    private CharSequence pair(String hi, String lo) {
        SpannableStringBuilder s = new SpannableStringBuilder(hi + " " + lo);
        s.setSpan(new ForegroundColorSpan(MainActivity.DIMTX), hi.length(), s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    void render(JSONObject o, String place, String sub) {
        city.setText(place.isEmpty() ? "Current location" : place);
        area.setText(sub.isEmpty() || sub.equalsIgnoreCase(place) ? "" : "· " + sub);
        if (o == null) {
            temp.setText("--");
            tempUnit.setVisibility(View.GONE);
            cond.setText("Loading…");
            return;
        }
        try {
            JSONObject c = o.getJSONObject("current");
            JSONObject d = o.getJSONObject("daily");
            String t = String.valueOf(Math.round(c.getDouble("temperature_2m")));
            temp.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (t.length() > 2 ? 96 : 124) * a.scale);
            temp.setText(t);
            tempUnit.setVisibility(View.VISIBLE);
            int code = c.optInt("weather_code", 3);
            boolean day = c.optInt("is_day", 1) == 1;
            cond.setText(condition(code));
            a.setIcon(condIc, iconFor(code, day), a.accent);
            feels.setText(Math.round(c.getDouble("apparent_temperature")) + "°C");
            JSONArray hi = d.getJSONArray("temperature_2m_max"), lo = d.getJSONArray("temperature_2m_min");
            JSONArray wc = d.getJSONArray("weather_code"), tm = d.getJSONArray("time");
            JSONArray rp = d.optJSONArray("precipitation_probability_max");
            hilo.setText(pair(Math.round(hi.getDouble(0)) + "°", "/ " + Math.round(lo.getDouble(0)) + "°"));
            mv[0].setText(a.withUnit(String.valueOf(c.optInt("relative_humidity_2m")), "%", 16));
            double w = c.optDouble("wind_speed_10m", 0);
            mk[1].setText("WIND " + compass(c.optDouble("wind_direction_10m", 0)));
            mv[1].setText(a.withUnit(String.valueOf(Math.round(a.cfg.mph ? w * 0.621371 : w)), a.cfg.mph ? "mph" : "km/h", 16));
            mv[2].setText(rp == null || rp.isNull(0) ? "--" : a.withUnit(String.valueOf(rp.optInt(0)), "%", 16));
            mv[3].setText(a.withUnit(String.valueOf(c.optInt("cloud_cover")), "%", 16));
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US), out = new SimpleDateFormat("EEE", Locale.US);
            for (int i = 0; i < 5 && i < tm.length(); i++) {
                int k = wc.optInt(i, 3);
                dn[i].setText(i == 0 ? "Today" : out.format(in.parse(tm.getString(i))));
                a.setIcon(di[i], iconFor(k, true), i == 0 ? a.accent : a.soft);
                dc[i].setText(shortCond(k));
                dt[i].setText(pair(Math.round(hi.getDouble(i)) + "°", Math.round(lo.getDouble(i)) + "°"));
            }
        } catch (Throwable ignored) {}
    }
}
