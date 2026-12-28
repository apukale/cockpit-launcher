package com.wagonr.carlauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

final class Widgets {
    private Widgets() {}

    static int blend(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static int alpha(int c, int a) { return (c & 0x00FFFFFF) | ((a & 255) << 24); }

    /** Horizontal slider: track, accent fill, light knob. */
    static class Slider extends View {
        interface OnChange { void onChange(float frac, boolean done); }
        float frac;
        boolean touchable = true;
        boolean live;
        boolean dragging;
        OnChange onChange;
        final int accent;
        final float track, knob;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Slider(Context c, int accent, float track, float knob) {
            super(c);
            this.accent = accent; this.track = track; this.knob = knob;
        }

        void set(float f) {
            if (dragging) return;
            frac = Math.max(0f, Math.min(1f, f));
            invalidate();
        }

        private float x0() { return knob; }
        private float x1() { return getWidth() - knob; }

        @Override protected void onDraw(Canvas c) {
            float cy = getHeight() / 2f;
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(track);
            p.setColor(blend(0xFF1C2229, accent, 0.14f));
            c.drawLine(x0(), cy, x1(), cy, p);
            float kx = x0() + (x1() - x0()) * frac;
            if (frac > 0f) {
                p.setColor(accent);
                c.drawLine(x0(), cy, kx, cy, p);
            }
            if (touchable || frac > 0f) {
                p.setColor(blend(0xFFFFFFFF, accent, 0.15f));
                c.drawCircle(kx, cy, knob, p);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!touchable) return false;
            float f = Math.max(0f, Math.min(1f, (e.getX() - x0()) / Math.max(1f, x1() - x0())));
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    frac = f; invalidate();
                    if (live && onChange != null) onChange.onChange(f, false);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    frac = f; invalidate();
                    if (live && onChange != null) onChange.onChange(f, false);
                    return true;
                case MotionEvent.ACTION_UP:
                    frac = f; dragging = false; invalidate();
                    if (onChange != null) onChange.onChange(f, true);
                    performClick();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    return true;
            }
            return true;
        }

        @Override public boolean performClick() { return super.performClick(); }
    }

    /** Album art with a drawn disc fallback. */
    static class Art extends View {
        Bitmap bmp;
        float radius;
        private final android.graphics.Path clip = new android.graphics.Path();
        final int accent;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Rect srcR = new Rect();
        private final RectF dst = new RectF();

        Art(Context c, int accent) { super(c); this.accent = accent; }

        void set(Bitmap b) { bmp = b; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            clip.reset();
            dst.set(0, 0, w, h);
            clip.addRoundRect(dst, radius, radius, android.graphics.Path.Direction.CW);
            c.clipPath(clip);
            if (bmp != null && !bmp.isRecycled()) {
                int bw = bmp.getWidth(), bh = bmp.getHeight();
                int s = Math.min(bw, bh);
                srcR.set((bw - s) / 2, (bh - s) / 2, (bw + s) / 2, (bh + s) / 2);
                dst.set(0, 0, w, h);
                c.drawBitmap(bmp, srcR, dst, p);
                return;
            }
            p.setShader(new LinearGradient(0, 0, w, h, blend(0xFF13171C, accent, 0.30f), blend(0xFF0E1116, accent, 0.06f), Shader.TileMode.CLAMP));
            p.setStyle(Paint.Style.FILL);
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);
            float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) * 0.23f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, w * 0.016f));
            p.setColor(alpha(accent, 0xB0));
            c.drawCircle(cx, cy, r, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(alpha(accent, 0xD0));
            c.drawCircle(cx, cy, r * 0.3f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(2.5f, w * 0.022f));
            p.setColor(blend(0xFFFFFFFF, accent, 0.15f));
            float nx = cx + r * 0.55f, top = cy - r * 0.95f;
            c.drawLine(nx, cy + r * 0.1f, nx, top, p);
            dst.set(nx - r * 0.45f, top, nx + r * 0.45f, top + r * 0.9f);
            c.drawArc(dst, -90, 80, false, p);
            p.setStyle(Paint.Style.FILL);
        }
    }
}
