package com.wagonr.carlauncher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Crisp line-style vector icons drawn on a 24x24 grid (no bitmap assets). */
public class IconDrawable extends Drawable {
    public static final int NAV = 1, GAUGE = 2, MUSIC = 3, PREV = 4, NEXT = 5, PLAY = 6, PAUSE = 7,
            HOME = 8, SEARCH = 9, TURN_RIGHT = 10, DIM = 11, PHONE = 12, THEMES = 13, MAP = 14,
            RADIO = 15, CAR = 16, GRID = 17, SIGNAL = 18, CHIP = 19, CLOCK = 20, PIN = 21, BT = 22, WIFI = 23, HOTSPOT = 24, VOL_DOWN = 25, VOL_UP = 26,
            CLOUD = 27, PHONE_SMALL = 28, LINK = 29, YT = 30, CONE = 31, TURN_LEFT = 32, STRAIGHT = 33,
            GEAR = 34, MINUS = 35, PLUS = 36, SPEAKER = 37, RESET = 38, HUD = 39, COMPASS = 40, MOUNTAIN = 41,
            SWAP = 42, UP = 43, DOWN = 44, EYE = 45, EYE_OFF = 46, CHEV_L = 47, CHEV_R = 48, EXPORT = 49, IMPORT = 50, CLOSE = 51, CHECK = 52, VIDEO = 53, STREAM = 54, GLOBE = 55, CAMERA = 56, FOLDER = 57, IMAGE = 58, USER = 59, APP = 60, SUN = 61, PARTLY = 62, RAIN = 63, DROP = 64, WIND = 65, UMBRELLA = 66, MOON = 67, STORM = 68, FOG = 69, STOP = 70;

    private final int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int color;
    private int alpha = 255;

    public IconDrawable(int kind, int color) {
        this.kind = kind;
        this.color = color;
    }

    public void setTint(int c) { color = c; invalidateSelf(); }

    private void cloud(Canvas c, Path path, float tx, float ty, float sc) {
        c.save();
        c.translate(tx, ty); c.scale(sc, sc);
        float w = p.getStrokeWidth(); p.setStrokeWidth(w / sc);
        path.reset();
        path.moveTo(7, 18.5f); path.lineTo(17.5f, 18.5f);
        path.cubicTo(22.5f, 18.5f, 22.8f, 11.5f, 17.9f, 10.9f);
        path.cubicTo(16.5f, 4, 7.8f, 4, 6.8f, 9.8f);
        path.cubicTo(1, 10.2f, 1.3f, 18.5f, 7, 18.5f);
        path.close();
        c.drawPath(path, p);
        p.setStrokeWidth(w);
        c.restore();
    }

    @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    @Override
    public void draw(Canvas c) {
        RectF b = new RectF(getBounds());
        float s = Math.min(b.width(), b.height()) / 24f;
        c.save();
        c.translate(b.centerX() - 12 * s, b.centerY() - 12 * s);
        c.scale(s, s);
        p.setColor(color);
        p.setAlpha(alpha);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        Path path = new Path();
        switch (kind) {
            case NAV:
                path.moveTo(3, 11); path.lineTo(21, 3); path.lineTo(13, 21); path.lineTo(11, 13); path.close();
                c.drawPath(path, p);
                break;
            case GAUGE:
                c.drawArc(new RectF(3, 4, 21, 22), 160, 220, false, p);
                c.drawLine(12, 13, 16.5f, 8.5f, p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(12, 13, 1.4f, p);
                break;
            case MUSIC:
                c.drawLine(9, 17.5f, 9, 5.5f, p); c.drawLine(9, 5.5f, 19, 3.5f, p); c.drawLine(19, 3.5f, 19, 15.5f, p);
                c.drawCircle(6.8f, 17.5f, 2.3f, p);
                c.drawCircle(16.8f, 15.5f, 2.3f, p);
                break;
            case PREV:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(18, 5); path.lineTo(8, 12); path.lineTo(18, 19); path.close(); c.drawPath(path, p);
                c.drawRoundRect(new RectF(5, 5, 7, 19), 1, 1, p);
                break;
            case NEXT:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(6, 5); path.lineTo(16, 12); path.lineTo(6, 19); path.close(); c.drawPath(path, p);
                c.drawRoundRect(new RectF(17, 5, 19, 19), 1, 1, p);
                break;
            case PLAY:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(8, 5); path.lineTo(19, 12); path.lineTo(8, 19); path.close(); c.drawPath(path, p);
                break;
            case STOP:
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(6.5f, 6.5f, 17.5f, 17.5f), 1.5f, 1.5f, p);
                break;
            case PAUSE:
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(7, 5, 10.5f, 19), 1, 1, p);
                c.drawRoundRect(new RectF(13.5f, 5, 17, 19), 1, 1, p);
                break;
            case HOME:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(3, 11); path.lineTo(12, 3.5f); path.lineTo(21, 11); path.lineTo(19, 11); path.lineTo(19, 20);
                path.lineTo(14, 20); path.lineTo(14, 14); path.lineTo(10, 14); path.lineTo(10, 20); path.lineTo(5, 20);
                path.lineTo(5, 11); path.close();
                c.drawPath(path, p);
                break;
            case SEARCH:
                c.drawCircle(10.5f, 10.5f, 6.5f, p);
                c.drawLine(15.5f, 15.5f, 20.5f, 20.5f, p);
                break;
            case TURN_RIGHT:
                path.moveTo(6, 20); path.lineTo(6, 11); path.quadTo(6, 8, 9, 8); path.lineTo(18, 8);
                c.drawPath(path, p);
                path.reset(); path.moveTo(14, 4); path.lineTo(18.5f, 8); path.lineTo(14, 12);
                c.drawPath(path, p);
                break;
            case DIM:
                c.drawCircle(12, 12, 4, p);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45);
                    float x1 = 12 + (float) Math.cos(a) * 7, y1 = 12 + (float) Math.sin(a) * 7;
                    float x2 = 12 + (float) Math.cos(a) * 9.5f, y2 = 12 + (float) Math.sin(a) * 9.5f;
                    c.drawLine(x1, y1, x2, y2, p);
                }
                break;
            case PHONE:
                path.moveTo(6.5f, 3.5f); path.lineTo(9.5f, 3.5f); path.lineTo(11, 8); path.lineTo(9, 9.5f);
                path.quadTo(10.5f, 13.5f, 14.5f, 15); path.lineTo(16, 13); path.lineTo(20.5f, 14.5f);
                path.lineTo(20.5f, 17.5f); path.quadTo(20.5f, 20.5f, 17.5f, 20.5f);
                path.quadTo(4, 20, 3.5f, 6.5f); path.quadTo(3.5f, 3.5f, 6.5f, 3.5f);
                c.drawPath(path, p);
                break;
            case THEMES:
                c.drawCircle(12, 12, 8.5f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(8.5f, 9, 1.5f, p); c.drawCircle(12.5f, 7, 1.5f, p); c.drawCircle(16, 10, 1.5f, p);
                c.drawCircle(15, 15, 1.5f, p);
                break;
            case MAP:
                path.moveTo(3, 6); path.lineTo(9, 4); path.lineTo(15, 6); path.lineTo(21, 4); path.lineTo(21, 18);
                path.lineTo(15, 20); path.lineTo(9, 18); path.lineTo(3, 20); path.close();
                c.drawPath(path, p);
                c.drawLine(9, 4, 9, 18, p); c.drawLine(15, 6, 15, 20, p);
                break;
            case RADIO:
                c.drawRoundRect(new RectF(3, 8, 21, 20), 2, 2, p);
                c.drawLine(5, 8, 17, 3.5f, p);
                c.drawCircle(8.5f, 14, 2.4f, p);
                c.drawLine(14, 12.5f, 18, 12.5f, p); c.drawLine(14, 15.5f, 18, 15.5f, p);
                break;
            case CAR:
                path.moveTo(4, 16); path.lineTo(4, 12.5f); path.lineTo(6, 11.5f); path.lineTo(8, 7.5f);
                path.quadTo(8.5f, 6.5f, 10, 6.5f); path.lineTo(15, 6.5f); path.quadTo(16.5f, 6.5f, 17.5f, 8);
                path.lineTo(19, 11.5f); path.lineTo(20.5f, 12.5f); path.lineTo(20.5f, 16); path.lineTo(4, 16);
                c.drawPath(path, p);
                c.drawCircle(7.5f, 16.5f, 1.8f, p); c.drawCircle(17, 16.5f, 1.8f, p);
                break;
            case GRID:
                p.setStyle(Paint.Style.STROKE);
                for (int r = 0; r < 2; r++) for (int col = 0; col < 2; col++) {
                    c.drawRoundRect(new RectF(4 + col * 9, 4 + r * 9, 11 + col * 9, 11 + r * 9), 1.5f, 1.5f, p);
                }
                break;
            case SIGNAL:
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(3, 15, 6, 20), 1, 1, p);
                c.drawRoundRect(new RectF(8, 11, 11, 20), 1, 1, p);
                c.drawRoundRect(new RectF(13, 7, 16, 20), 1, 1, p);
                c.drawRoundRect(new RectF(18, 3, 21, 20), 1, 1, p);
                break;
            case CHIP:
                c.drawRoundRect(new RectF(6, 6, 18, 18), 2, 2, p);
                c.drawRoundRect(new RectF(9.5f, 9.5f, 14.5f, 14.5f), 1, 1, p);
                for (int i = 0; i < 3; i++) {
                    float o = 8.5f + i * 3.5f;
                    c.drawLine(o, 3, o, 6, p); c.drawLine(o, 18, o, 21, p);
                    c.drawLine(3, o, 6, o, p); c.drawLine(18, o, 21, o, p);
                }
                break;
            case CLOCK:
                c.drawCircle(12, 12, 8.5f, p);
                c.drawLine(12, 7, 12, 12, p); c.drawLine(12, 12, 15.5f, 14, p);
                break;
            case PIN:
                path.moveTo(12, 21); path.cubicTo(6, 14, 5, 11, 5, 9.5f);
                path.arcTo(new RectF(5, 2.5f, 19, 16.5f), 180, 180, false);
                path.cubicTo(19, 11, 18, 14, 12, 21);
                c.drawPath(path, p);
                c.drawCircle(12, 9.5f, 2.5f, p);
                break;
            case BT:
                path.moveTo(7, 7.5f); path.lineTo(17, 16.5f); path.lineTo(12, 21); path.lineTo(12, 3);
                path.lineTo(17, 7.5f); path.lineTo(7, 16.5f);
                c.drawPath(path, p);
                break;
            case WIFI:
                c.drawArc(new RectF(-2, 1, 26, 29), 225, 90, false, p);
                c.drawArc(new RectF(2.5f, 5.5f, 21.5f, 24.5f), 225, 90, false, p);
                c.drawArc(new RectF(7, 10, 17, 20), 225, 90, false, p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(12, 19, 1.3f, p);
                break;
            case HOTSPOT:
                c.drawCircle(12, 12, 1.8f, p);
                c.drawArc(new RectF(6.6f, 6.6f, 17.4f, 17.4f), 130, 100, false, p);
                c.drawArc(new RectF(6.6f, 6.6f, 17.4f, 17.4f), -50, 100, false, p);
                c.drawArc(new RectF(2.7f, 2.7f, 21.3f, 21.3f), 130, 100, false, p);
                c.drawArc(new RectF(2.7f, 2.7f, 21.3f, 21.3f), -50, 100, false, p);
                break;
            case VOL_DOWN:
            case VOL_UP:
                path.moveTo(4, 9.5f); path.lineTo(7.5f, 9.5f); path.lineTo(12, 5.5f); path.lineTo(12, 18.5f);
                path.lineTo(7.5f, 14.5f); path.lineTo(4, 14.5f); path.close();
                c.drawPath(path, p);
                c.drawLine(15.5f, 12, 21, 12, p);
                if (kind == VOL_UP) c.drawLine(18.25f, 9.25f, 18.25f, 14.75f, p);
                break;
            case CLOUD:
                path.moveTo(7, 18); path.lineTo(17.5f, 18);
                path.arcTo(new RectF(14, 11, 21, 18), 90, -180, false);
                path.arcTo(new RectF(6.5f, 5.5f, 17.5f, 15), -20, -160, false);
                path.arcTo(new RectF(2.8f, 9.6f, 11.2f, 18), 200, -130, false);
                c.drawPath(path, p);
                break;
            case PHONE_SMALL:
                c.drawRoundRect(new RectF(7, 2.5f, 17, 21.5f), 2, 2, p);
                c.drawLine(11, 18.5f, 13, 18.5f, p);
                break;
            case LINK:
                c.save(); c.rotate(-45, 12, 12);
                c.drawRoundRect(new RectF(2.5f, 8.5f, 13.5f, 15.5f), 3.5f, 3.5f, p);
                c.drawRoundRect(new RectF(10.5f, 8.5f, 21.5f, 15.5f), 3.5f, 3.5f, p);
                c.restore();
                break;
            case YT:
                c.drawRoundRect(new RectF(2.5f, 5.5f, 21.5f, 18.5f), 4, 4, p);
                path.moveTo(10, 9); path.lineTo(10, 15); path.lineTo(15, 12); path.close();
                c.drawPath(path, p);
                break;
            case CONE:
                path.moveTo(9.5f, 3); path.lineTo(14.5f, 3); path.lineTo(19, 20); path.lineTo(5, 20); path.close();
                c.drawPath(path, p);
                c.drawLine(8.3f, 8, 15.7f, 8, p); c.drawLine(7, 13, 17, 13, p); c.drawLine(3.5f, 20.5f, 20.5f, 20.5f, p);
                break;
            case TURN_LEFT:
                path.moveTo(18, 20); path.lineTo(18, 11); path.quadTo(18, 8, 15, 8); path.lineTo(6, 8);
                c.drawPath(path, p);
                path.reset(); path.moveTo(10, 4); path.lineTo(5.5f, 8); path.lineTo(10, 12);
                c.drawPath(path, p);
                break;
            case GEAR:
                c.drawCircle(12, 12, 3, p);
                for (int i = 0; i < 16; i++) {
                    double a = Math.toRadians(i * 22.5);
                    float r = (i % 2 == 0) ? 9.5f : 7.3f;
                    float x = 12 + (float) Math.cos(a) * r, y = 12 + (float) Math.sin(a) * r;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close(); c.drawPath(path, p);
                break;
            case MINUS:
                p.setStrokeWidth(2.2f); c.drawLine(5, 12, 19, 12, p); break;
            case PLUS:
                p.setStrokeWidth(2.2f); c.drawLine(5, 12, 19, 12, p); c.drawLine(12, 5, 12, 19, p); break;
            case SPEAKER:
                path.moveTo(3.5f, 9.5f); path.lineTo(7, 9.5f); path.lineTo(12, 5); path.lineTo(12, 19);
                path.lineTo(7, 14.5f); path.lineTo(3.5f, 14.5f); path.close(); c.drawPath(path, p);
                c.drawArc(new RectF(11, 8.5f, 17, 15.5f), -50, 100, false, p);
                c.drawArc(new RectF(10, 5, 21, 19), -50, 100, false, p);
                break;
            case RESET:
                c.drawArc(new RectF(4, 4, 20, 20), 200, 300, false, p);
                path.moveTo(4, 4); path.lineTo(4.5f, 9); path.lineTo(9.5f, 8.5f); c.drawPath(path, p);
                break;
            case HUD:
                path.moveTo(6, 6); path.lineTo(18, 6); path.lineTo(21, 18); path.lineTo(3, 18); path.close(); c.drawPath(path, p);
                c.drawLine(12, 15, 12, 9, p);
                path.reset(); path.moveTo(9.5f, 11.5f); path.lineTo(12, 9); path.lineTo(14.5f, 11.5f); c.drawPath(path, p);
                break;
            case COMPASS:
                c.drawCircle(12, 12, 9, p);
                path.moveTo(15.5f, 8.5f); path.lineTo(13.5f, 13.5f); path.lineTo(8.5f, 15.5f); path.lineTo(10.5f, 10.5f); path.close();
                c.drawPath(path, p);
                break;
            case MOUNTAIN:
                path.moveTo(2.5f, 19); path.lineTo(9, 7); path.lineTo(13, 13.5f); path.lineTo(15.5f, 10); path.lineTo(21.5f, 19); path.close();
                c.drawPath(path, p);
                break;
            case SWAP:
                c.drawLine(4, 8, 20, 8, p); c.drawLine(16, 4.5f, 20, 8, p); c.drawLine(16, 11.5f, 20, 8, p);
                c.drawLine(20, 16, 4, 16, p); c.drawLine(8, 12.5f, 4, 16, p); c.drawLine(8, 19.5f, 4, 16, p);
                break;
            case UP:
                path.moveTo(6, 15); path.lineTo(12, 9); path.lineTo(18, 15); c.drawPath(path, p); break;
            case DOWN:
                path.moveTo(6, 9); path.lineTo(12, 15); path.lineTo(18, 9); c.drawPath(path, p); break;
            case CHEV_L:
                path.moveTo(15, 6); path.lineTo(9, 12); path.lineTo(15, 18); c.drawPath(path, p); break;
            case CHEV_R:
                path.moveTo(9, 6); path.lineTo(15, 12); path.lineTo(9, 18); c.drawPath(path, p); break;
            case EYE:
            case EYE_OFF:
                path.moveTo(2.5f, 12); path.quadTo(12, 1.5f, 21.5f, 12); path.quadTo(12, 22.5f, 2.5f, 12); c.drawPath(path, p);
                c.drawCircle(12, 12, 2.8f, p);
                if (kind == EYE_OFF) c.drawLine(4, 4, 20, 20, p);
                break;
            case EXPORT:
                c.drawLine(12, 15, 12, 3.5f, p); c.drawLine(7.5f, 8, 12, 3.5f, p); c.drawLine(16.5f, 8, 12, 3.5f, p);
                path.moveTo(4, 14); path.lineTo(4, 20); path.lineTo(20, 20); path.lineTo(20, 14); c.drawPath(path, p);
                break;
            case IMPORT:
                c.drawLine(12, 3.5f, 12, 15, p); c.drawLine(7.5f, 10.5f, 12, 15, p); c.drawLine(16.5f, 10.5f, 12, 15, p);
                path.moveTo(4, 14); path.lineTo(4, 20); path.lineTo(20, 20); path.lineTo(20, 14); c.drawPath(path, p);
                break;
            case CLOSE:
                c.drawLine(6, 6, 18, 18, p); c.drawLine(18, 6, 6, 18, p); break;
            case CHECK:
                path.moveTo(5, 12.5f); path.lineTo(10, 17.5f); path.lineTo(19, 7); c.drawPath(path, p); break;
            case VIDEO:
                c.drawRoundRect(new RectF(3, 4, 21, 20), 2.5f, 2.5f, p);
                c.drawLine(7, 4, 7, 20, p); c.drawLine(17, 4, 17, 20, p);
                c.drawLine(3, 9.3f, 7, 9.3f, p); c.drawLine(3, 14.7f, 7, 14.7f, p);
                c.drawLine(17, 9.3f, 21, 9.3f, p); c.drawLine(17, 14.7f, 21, 14.7f, p);
                path.moveTo(10.3f, 9.2f); path.lineTo(10.3f, 14.8f); path.lineTo(14.5f, 12); path.close();
                c.drawPath(path, p);
                break;
            case STREAM:
                c.drawRoundRect(new RectF(2.5f, 6.5f, 21.5f, 19.5f), 2.5f, 2.5f, p);
                c.drawLine(8, 2.5f, 12, 6.5f, p); c.drawLine(16, 2.5f, 12, 6.5f, p);
                path.moveTo(10, 10); path.lineTo(10, 16); path.lineTo(15, 13); path.close();
                c.drawPath(path, p);
                break;
            case GLOBE:
                c.drawCircle(12, 12, 9, p);
                c.drawOval(new RectF(8, 3, 16, 21), p);
                c.drawLine(3, 12, 21, 12, p);
                break;
            case CAMERA:
                path.moveTo(3, 8); path.lineTo(7.5f, 8); path.lineTo(9, 5); path.lineTo(15, 5); path.lineTo(16.5f, 8);
                path.lineTo(21, 8); path.lineTo(21, 19.5f); path.lineTo(3, 19.5f); path.close();
                c.drawPath(path, p);
                c.drawCircle(12, 13.5f, 3.5f, p);
                break;
            case FOLDER:
                path.moveTo(3, 5.5f); path.lineTo(9, 5.5f); path.lineTo(11, 8); path.lineTo(21, 8);
                path.lineTo(21, 19); path.lineTo(3, 19); path.close();
                c.drawPath(path, p);
                break;
            case IMAGE:
                c.drawRoundRect(new RectF(3, 4, 21, 20), 2.5f, 2.5f, p);
                c.drawCircle(8.5f, 9.5f, 1.6f, p);
                path.moveTo(4, 18); path.lineTo(10, 13); path.lineTo(13.5f, 16); path.lineTo(16, 13.5f); path.lineTo(20.5f, 18);
                c.drawPath(path, p);
                break;
            case USER:
                c.drawCircle(12, 8, 4, p);
                path.moveTo(4.5f, 20.5f); path.cubicTo(4.5f, 13, 19.5f, 13, 19.5f, 20.5f);
                c.drawPath(path, p);
                break;
            case APP:
                c.drawRoundRect(new RectF(4, 4, 20, 20), 4, 4, p);
                c.drawCircle(12, 12, 3, p);
                break;
            case SUN:
                c.drawCircle(12, 12, 4.2f, p);
                for (int i = 0; i < 8; i++) {
                    double an = Math.PI / 4 * i;
                    float dx = (float) Math.cos(an), dy = (float) Math.sin(an);
                    c.drawLine(12 + dx * 7.3f, 12 + dy * 7.3f, 12 + dx * 9.5f, 12 + dy * 9.5f, p);
                }
                break;
            case MOON:
                path.moveTo(20, 14.5f); path.cubicTo(14, 16.5f, 7.5f, 10, 9.5f, 4); path.cubicTo(1, 6.5f, 3, 21, 12.5f, 20.5f);
                path.cubicTo(16, 20.3f, 19, 18, 20, 14.5f); path.close();
                c.drawPath(path, p);
                break;
            case PARTLY:
                c.drawLine(8.5f, 2.5f, 8.5f, 4, p); c.drawLine(2.5f, 8.5f, 4, 8.5f, p);
                c.drawLine(4.3f, 4.3f, 5.4f, 5.4f, p); c.drawLine(12.7f, 4.3f, 11.6f, 5.4f, p);
                c.drawArc(new RectF(5.5f, 5.5f, 11.5f, 11.5f), 150, 190, false, p);
                cloud(c, path, 3, 3, 0.85f);
                break;
            case RAIN:
                cloud(c, path, 0, -4, 1f);
                c.drawLine(8, 17.5f, 7, 20.5f, p); c.drawLine(12.5f, 17.5f, 11.5f, 20.5f, p); c.drawLine(17, 17.5f, 16, 20.5f, p);
                break;
            case STORM:
                cloud(c, path, 0, -4, 1f);
                path.reset(); path.moveTo(13, 15.5f); path.lineTo(10.5f, 19); path.lineTo(13.5f, 19); path.lineTo(11.5f, 22);
                c.drawPath(path, p);
                break;
            case FOG:
                cloud(c, path, 0, -4, 1f);
                c.drawLine(5, 18, 19, 18, p); c.drawLine(8, 21, 16, 21, p);
                break;
            case DROP:
                path.moveTo(12, 3.5f); path.cubicTo(15.5f, 8, 18, 11.1f, 18, 14.3f); path.cubicTo(18, 22.3f, 6, 22.3f, 6, 14.3f);
                path.cubicTo(6, 11.1f, 8.5f, 8, 12, 3.5f); path.close();
                c.drawPath(path, p);
                break;
            case WIND:
                path.moveTo(3, 9); path.lineTo(14, 9); path.cubicTo(18, 9, 18, 3, 14, 3); path.cubicTo(12.5f, 3, 11.3f, 4, 11, 5.5f);
                path.moveTo(3, 13); path.lineTo(18, 13); path.cubicTo(22, 13, 22, 19, 18, 19); path.cubicTo(16.5f, 19, 15.3f, 18, 15, 16.5f);
                path.moveTo(3, 17); path.lineTo(10, 17);
                c.drawPath(path, p);
                break;
            case UMBRELLA:
                path.moveTo(3, 12); path.cubicTo(3, 0, 21, 0, 21, 12); path.close();
                c.drawPath(path, p);
                path.reset(); path.moveTo(12, 12); path.lineTo(12, 18.5f); path.cubicTo(12, 21.5f, 16, 21.5f, 16, 18.5f);
                c.drawPath(path, p);
                break;
            case STRAIGHT:
                c.drawLine(12, 20, 12, 5, p);
                path.moveTo(7, 10); path.lineTo(12, 4.5f); path.lineTo(17, 10);
                c.drawPath(path, p);
                break;
        }
        c.restore();
    }
}
