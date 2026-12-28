package com.wagonr.carlauncher;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

final class WelcomeOverlay {
    static FrameLayout build(final MainActivity a, String driver, String car, int hour) {
        FrameLayout f = new FrameLayout(a);
        View bg = new View(a) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), h = getHeight();
                p.setShader(new LinearGradient(0, 0, 0, h, 0xFF0C0F13, 0xFF07090B, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(new RadialGradient(w / 2, h * 0.30f, w * 0.42f, new int[]{Widgets.alpha(a.accent, 0x38), Widgets.alpha(a.accent, 0x10), Widgets.alpha(a.accent, 0)}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(new LinearGradient(0, 0, w, h, new int[]{0x0AFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x06FFFFFF}, new float[]{0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1, a.scale));
                for (int i = 1; i <= 3; i++) {
                    p.setColor(Widgets.alpha(a.accent, 0x22 - i * 5));
                    c.drawCircle(w / 2, a.px(196), a.px(70 + i * 46), p);
                }
                p.setStyle(Paint.Style.FILL);
            }
        };
        f.addView(bg, new FrameLayout.LayoutParams(MainActivity.MATCH, MainActivity.MATCH));

        FrameLayout emblem = new FrameLayout(a);
        GradientDrawable ring = a.oval(Widgets.blend(0xFF0E1116, a.accent, 0.10f), 0);
        ring.setStroke(Math.max(2, a.px(2)), a.accent);
        emblem.setBackground(ring);
        emblem.addView(new CarArt.Icon(a, a.cfg.carIcon, CarArt.COLORS[a.cfg.carColor], a.accent, 2.3f * a.scale), new FrameLayout.LayoutParams(MainActivity.MATCH, MainActivity.MATCH));
        a.at(f, emblem, 570, 126, 140, 140);

        String g = hour < 12 ? "Good morning," : hour < 17 ? "Good afternoon," : "Good evening,";
        a.at(f, a.centerText(a.tv(g, 28, 0xFFC5CDD5, 0)), 0, 300, 1280, 40);
        TextView name = a.tv(driver, 64, 0xFFFFFFFF, 2);
        float nw = name.getPaint().measureText(driver), maxW = a.px(1160);
        if (nw > maxW) name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 64 * a.scale * maxW / nw);
        name.setMaxWidth(a.px(1200));
        a.at(f, a.centerText(name), 0, 344, 1280, 84);
        a.at(f, a.fadeLine(), 440, 448, 400, 2);
        FrameLayout bw = new FrameLayout(a);
        bw.addView(a.carBadge(car, 20), new FrameLayout.LayoutParams(MainActivity.WRAP, MainActivity.WRAP, Gravity.CENTER));
        a.at(f, bw, 0, 472, 1280, 48);
        TextView credit = a.tv("COCKPIT LAUNCHER  ·  BY APUKALE", 15, Widgets.blend(MainActivity.DIMTX, a.accent, 0.55f), 1);
        credit.setLetterSpacing(0.18f); credit.setGravity(Gravity.CENTER);
        a.at(f, credit, 0, 540, 1280, 26);
        a.at(f, a.centerText(a.tv("Tap anywhere to continue", 16, MainActivity.DIMTX, 0)), 0, 650, 1280, 30);
        return f;
    }
}
