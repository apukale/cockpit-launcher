package com.wagonr.carlauncher;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Top-down map vehicle icons. */
final class CarArt {
    static final int HATCH = 0, SEDAN = 1, SUV = 2, ARROW = 3, DOT = 4;
    static final String[] NAMES = {"Hatchback", "Sedan", "SUV", "Arrow", "Dot"};
    static final int[] COLORS = {0xFF9CA3AF, 0xFFF1F5F9, 0xFFCBD5E1, 0xFF2A2F36, 0xFFC81E3A, 0xFF2563EB, 0xFFC9A24B, 0xFF2F6B4F};
    static final String[] COLOR_NAMES = {"Metallic Grey", "Pearl White", "Silky Silver", "Midnight Black", "Crimson Red", "Ocean Blue", "Warm Gold", "Forest Green"};
    private static final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF r = new RectF();
    private static final Path path = new Path();

    private static void rr(Canvas c, float l, float t, float rt, float b, float rad) { r.set(l, t, rt, b); c.drawRoundRect(r, rad, rad, p); }

    private static void body(float W, float L, float nose, float tail) {
        path.reset();
        path.moveTo(0, -L);
        path.cubicTo(W * nose, -L, W, -L + 2.5f, W, -L + 8);
        path.lineTo(W, L - 6);
        path.cubicTo(W, L - 1.5f, W * tail, L, 0, L);
        path.cubicTo(-W * tail, L, -W, L - 1.5f, -W, L - 6);
        path.lineTo(-W, -L + 8);
        path.cubicTo(-W, -L + 2.5f, -W * nose, -L, 0, -L);
        path.close();
    }

    /** Draws a vehicle centred at 0,0 pointing up, about 46 units long at scale 1. */
    static void draw(Canvas c, int kind, int color, int accent, float s) {
        c.save();
        c.scale(s, s);
        p.reset(); p.setAntiAlias(true); p.setStyle(Paint.Style.FILL);
        if (kind == ARROW) {
            path.reset(); path.moveTo(0, -15); path.lineTo(11, 12); path.lineTo(0, 7); path.lineTo(-11, 12); path.close();
            p.setColor(accent); c.drawPath(path, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0xFF0B0E11); c.drawPath(path, p);
            c.restore(); return;
        }
        if (kind == DOT) {
            p.setColor(0xFF0B0E11); c.drawCircle(0, 0, 11, p);
            p.setColor(0xFFFFFFFF); c.drawCircle(0, 0, 9.5f, p);
            p.setColor(accent); c.drawCircle(0, 0, 7, p);
            c.restore(); return;
        }
        float L = kind == SEDAN ? 26 : kind == SUV ? 24 : 21.5f;
        float W = kind == SUV ? 12 : kind == SEDAN ? 10.2f : 10.8f;
        int dark = Widgets.blend(color, 0xFF000000, 0.42f);
        int lite = Widgets.blend(color, 0xFFFFFFFF, 0.32f);
        float nose = kind == SUV ? 0.86f : kind == SEDAN ? 0.72f : 0.80f;
        float tail = kind == SEDAN ? 0.78f : 0.9f;
        body(W, L, nose, tail);
        c.save(); c.translate(1.2f, 2.2f); p.setColor(0x99000000); c.drawPath(path, p); c.restore();
        float ws = kind == SEDAN ? -11 : kind == SUV ? -13 : -12.5f;
        p.setColor(dark);
        rr(c, -W - 2.4f, ws + 3, -W + 1, ws + 5.4f, 1.1f);
        rr(c, W - 1, ws + 3, W + 2.4f, ws + 5.4f, 1.1f);
        p.setShader(new LinearGradient(-W, 0, W, 0, new int[]{dark, color, lite, color, dark}, new float[]{0f, 0.2f, 0.42f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f); p.setColor(0xDD0B0E11);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        float rw = kind == SEDAN ? 15.5f : kind == SUV ? 20.5f : 18.5f;
        float gw = W - 1.7f;
        p.setShader(new LinearGradient(0, ws, 0, rw, 0xFF2A3440, 0xFF12161B, Shader.TileMode.CLAMP));
        path.reset();
        path.moveTo(-gw + 1.2f, ws + 1.8f);
        path.quadTo(0, ws - 2.6f, gw - 1.2f, ws + 1.8f);
        path.lineTo(gw, ws + 6);
        path.lineTo(gw, rw - 2.2f);
        path.quadTo(0, rw + 1.2f, -gw, rw - 2.2f);
        path.lineTo(-gw, ws + 6);
        path.close();
        c.drawPath(path, p);
        p.setShader(null);
        p.setColor(0x38CFE0EE);
        path.reset(); path.moveTo(-gw + 2f, ws + 2.2f); path.lineTo(-1, ws + 0.4f); path.lineTo(-3.5f, ws + 5.2f); path.lineTo(-gw + 1.4f, ws + 5.6f); path.close();
        c.drawPath(path, p);
        float rt = ws + (kind == SEDAN ? 7.5f : 6.2f), rb = rw - (kind == SEDAN ? 6.5f : 3.6f);
        float rwid = gw - 1.5f;
        p.setShader(new LinearGradient(-rwid, 0, rwid, 0, new int[]{color, lite, color}, null, Shader.TileMode.CLAMP));
        rr(c, -rwid, rt, rwid, rb, 2.6f);
        p.setShader(null);
        p.setColor(Widgets.alpha(dark, 0x70));
        if (kind == SUV) {
            rr(c, -rwid + 0.8f, rt + 2, -rwid + 2f, rb - 2, 0.6f);
            rr(c, rwid - 2f, rt + 2, rwid - 0.8f, rb - 2, 0.6f);
        } else if (kind == HATCH) {
            c.drawRect(-rwid * 0.45f, rt + 3, -rwid * 0.45f + 0.6f, rb - 3, p);
            c.drawRect(rwid * 0.45f - 0.6f, rt + 3, rwid * 0.45f, rb - 3, p);
        }
        p.setColor(0xFFFFF4D6);
        rr(c, -W * nose + 1.2f, -L + 1.8f, -W * nose + 4.6f, -L + 3.6f, 0.9f);
        rr(c, W * nose - 4.6f, -L + 1.8f, W * nose - 1.2f, -L + 3.6f, 0.9f);
        p.setColor(0xFFD9343A);
        rr(c, -W * tail + 1.0f, L - 3.0f, -W * tail + 4.2f, L - 1.3f, 0.8f);
        rr(c, W * tail - 4.2f, L - 3.0f, W * tail - 1.0f, L - 1.3f, 0.8f);
        c.restore();
    }

    static class Icon extends View {
        final int kind, color, accent; final float s;
        Icon(Context ctx, int kind, int color, int accent, float s) { super(ctx); this.kind = kind; this.color = color; this.accent = accent; this.s = s; }
        @Override protected void onDraw(Canvas c) {
            c.save(); c.translate(getWidth() / 2f, getHeight() / 2f);
            CarArt.draw(c, kind, color, accent, s);
            c.restore();
        }
    }
}
