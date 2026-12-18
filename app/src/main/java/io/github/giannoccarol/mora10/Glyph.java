/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import java.util.HashMap;

/**
 * The launcher's own line icons, drawn from short path descriptions on a 24x24 grid.
 *
 * All shapes here are original artwork made for this project.
 *
 * Path syntax (absolute coordinates): M x y, L x y, H x, V y, C x1 y1 x2 y2 x y, Z,
 * O cx cy r (circle), E cx cy rx ry (ellipse), R l t r b radius (rounded rectangle).
 * A leading "F:" means the shape is filled instead of stroked.
 */
public final class Glyph extends Drawable {
    public static final String PHONE =
            "F:M6.6 3.5 L9.2 3.5 L10.6 7.3 L8.7 8.8 C9.9 11.5 12.5 14.1 15.2 15.3 L16.7 13.4 L20.5 14.8 "
                    + "L20.5 17.4 C20.5 19.1 19.1 20.5 17.4 20.5 C9.7 20.5 3.5 14.3 3.5 6.6 C3.5 4.9 4.9 3.5 6.6 3.5 Z";
    public static final String SEARCH = "O10.5 10.5 6.5 M15.3 15.3 L20.5 20.5";
    public static final String CAMERA = "R3 7 21 19.5 2 M8 7 L9.5 4.5 L14.5 4.5 L16 7 O12 13.2 3.6";
    public static final String HUB = "M8.5 6 H20 M8.5 12 H20 M8.5 18 H20 O4.6 6 0.6 O4.6 12 0.6 O4.6 18 0.6";
    public static final String FRAMES = "R4 4 10.5 10.5 1 R13.5 4 20 10.5 1 R4 13.5 10.5 20 1 R13.5 13.5 20 20 1";
    public static final String CLOSE = "M6 6 L18 18 M18 6 L6 18";
    public static final String COMPOSE = "M4.5 19.5 L5.6 15.4 L15.5 5.5 L18.5 8.5 L8.6 18.4 Z M13.5 7.5 L16.5 10.5";
    public static final String REPLY = "M10 6 L4 12 L10 18 M4 12 L14 12 C17.9 12 20 14.5 20 18.5";
    public static final String TRASH =
            "M5 7 H19 M9 7 V4.5 H15 V7 M6.5 7 L7.5 20 H16.5 L17.5 7 M10 10.5 V16.5 M14 10.5 V16.5";
    public static final String CHECK = "M5 12.5 L10 17.5 L19.5 7";
    public static final String MORE = "F:O12 5 1.7 O12 12 1.7 O12 19 1.7";
    public static final String BACK = "M14.5 5 L7.5 12 L14.5 19";
    public static final String FORWARD = "M9.5 5 L16.5 12 L9.5 19";
    public static final String GEAR =
            "O12 12 3 O12 12 7 M12 2.5 V5 M12 19 V21.5 M2.5 12 H5 M19 12 H21.5 M5.3 5.3 L7 7 M17 17 L18.7 18.7 "
                    + "M18.7 5.3 L17 7 M7 17 L5.3 18.7";
    public static final String SMS = "M4 5 H20 V16 H11.5 L6.5 20 V16 H4 Z";
    public static final String MAIL = "R3.5 6 20.5 18 1.5 M4 7 L12 13 L20 7";
    public static final String BELL = "M6 17 V11 C6 7.7 8.7 5 12 5 C15.3 5 18 7.7 18 11 V17 M4.5 17 H19.5 M10.5 20 H13.5";
    public static final String INFO = "O12 12 8.5 M12 11 V16.5 O12 7.8 0.4";
    public static final String SEND = "M4 12 L20 5 L14.5 20 L11.5 13.5 Z M11.5 13.5 L20 5";
    public static final String LIST = "M4 6 H20 M4 12 H20 M4 18 H20";
    public static final String PERSON = "O12 8.5 3.5 M5 20 C5 16 8 14 12 14 C16 14 19 16 19 20";
    public static final String GLOBE = "O12 12 8.5 E12 12 3.8 8.5 M3.5 12 H20.5";
    public static final String CLOCK = "O12 12 8.5 M12 7 V12 L15.5 14";
    public static final String OPEN = "M13 5 H19 V11 M19 5 L11 13 M17 14 V19 H5 V7 H10";
    public static final String MUTE = BELL + " M4.5 4 L19.5 20";
    public static final String IMAGE = "R3.5 5 20.5 19 1.5 M4 16 L9 11 L13 15 L16 12.5 L20 16.5 O15.5 9 1.2";
    public static final String FOLDER = "M3.5 7 H10 L12 9.5 H20.5 V19 H3.5 Z";
    public static final String PLUS = "M12 5 V19 M5 12 H19";
    public static final String FLAG = "M6 20 V4.5 M6 5 H18 L15.5 9 L18 13 H6";
    public static final String NOTE = "R5 3.5 19 20.5 1.5 M8 8 H16 M8 12 H16 M8 16 H13";
    public static final String PIN =
            "M12 21 C12 21 5.5 14.5 5.5 10 C5.5 6.4 8.4 3.5 12 3.5 C15.6 3.5 18.5 6.4 18.5 10 C18.5 14.5 12 21 12 21 Z "
                    + "O12 10 2.5";
    public static final String UNREAD = "F:O12 12 5";
    public static final String READ = "O12 12 5";
    public static final String KEY = "R3 7 21 17 2 M6.5 10.5 H7.5 M10 10.5 H11 M13.5 10.5 H14.5 M17 10.5 H18 M7.5 14 H16.5";
    public static final String LOCK = "R5.5 10.5 18.5 20 2 M8.5 10.5 V8 C8.5 6 10 4.5 12 4.5 C14 4.5 15.5 6 15.5 8 V10.5";
    public static final String EYE_OFF =
            "M3 12 C6 7.5 9 6 12 6 C15 6 18 7.5 21 12 C18 16.5 15 18 12 18 C9 18 6 16.5 3 12 Z O12 12 2.6 M5 4.5 L19 19.5";
    public static final String DOWN = "M5 9.5 L12 16.5 L19 9.5";
    public static final String TIDY = "M4 7 H14 M4 12 H11 M4 17 H9 M14 15.5 L16.8 18.3 L21 12";
    public static final String HOME = "F:M3.5 11.6 L12 4 L20.5 11.6 V20.5 H14.4 V14.6 H9.6 V20.5 H3.5 Z";
    public static final String MAIL_SOLID =
            "F:M3 6.2 H21 L12 12.6 Z M3 8.2 L12 14.6 L21 8.2 V18.2 H3 Z";
    public static final String CALENDAR = "R4 5.5 20 20 1.5 M4 10 H20 M8.5 3.5 V7 M15.5 3.5 V7";
    public static final String CALCULATOR = "R5 3.5 19 20.5 1.5 M8 7.5 H16 M8.5 12 H9 M12 12 H12.5 M15.5 12 H16 "
            + "M8.5 16 H9 M12 16 H12.5 M15.5 16 H16";

    private static final HashMap<String, Path> CACHE = new HashMap<>();

    private final String spec;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scaled = new Path();
    private float strokeUnits = 1.9f;
    private int size = -1;

    public Glyph(String spec, int color) {
        this.spec = spec;
        paint.setColor(color);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public Glyph size(int px) {
        size = px;
        return this;
    }

    public Glyph stroke(float units24) {
        strokeUnits = units24;
        return this;
    }

    public void setColor(int color) {
        paint.setColor(color);
        invalidateSelf();
    }

    @Override
    public int getIntrinsicWidth() {
        return size;
    }

    @Override
    public int getIntrinsicHeight() {
        return size;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height());
        draw(canvas, spec, b.left + (b.width() - s) / 2f, b.top + (b.height() - s) / 2f, s, paint, strokeUnits, scaled);
    }

    /** Draws a glyph into the square at (left, top) with the given side, using the paint's colour. */
    public static void draw(Canvas canvas, String spec, float left, float top, float side, Paint paint,
            float strokeUnits, Path scratch) {
        Path p = path(spec);
        boolean fill = spec.startsWith("F:");
        float k = side / 24f;
        canvas.save();
        canvas.translate(left, top);
        canvas.scale(k, k);
        Paint.Style oldStyle = paint.getStyle();
        float oldWidth = paint.getStrokeWidth();
        paint.setStyle(fill ? Paint.Style.FILL : Paint.Style.STROKE);
        paint.setStrokeWidth(strokeUnits);
        canvas.drawPath(p, paint);
        paint.setStyle(oldStyle);
        paint.setStrokeWidth(oldWidth);
        canvas.restore();
    }

    private static synchronized Path path(String spec) {
        Path p = CACHE.get(spec);
        if (p == null) {
            p = parse(spec.startsWith("F:") ? spec.substring(2) : spec);
            CACHE.put(spec, p);
        }
        return p;
    }

    private static Path parse(String s) {
        Path p = new Path();
        int n = s.length();
        int i = 0;
        float x = 0;
        float y = 0;
        float[] a = new float[6];
        while (i < n) {
            char c = s.charAt(i);
            if (c == ' ') {
                i++;
                continue;
            }
            i++;
            int want;
            switch (c) {
                case 'M':
                case 'L':
                    want = 2;
                    break;
                case 'H':
                case 'V':
                    want = 1;
                    break;
                case 'C':
                    want = 6;
                    break;
                case 'O':
                    want = 3;
                    break;
                case 'E':
                    want = 4;
                    break;
                case 'R':
                    want = 5;
                    break;
                default:
                    want = 0;
            }
            for (int k = 0; k < want; k++) {
                while (i < n && s.charAt(i) == ' ') i++;
                int start = i;
                while (i < n && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.' || s.charAt(i) == '-')) i++;
                a[k] = Float.parseFloat(s.substring(start, i));
            }
            switch (c) {
                case 'M':
                    p.moveTo(a[0], a[1]);
                    x = a[0];
                    y = a[1];
                    break;
                case 'L':
                    p.lineTo(a[0], a[1]);
                    x = a[0];
                    y = a[1];
                    break;
                case 'H':
                    p.lineTo(a[0], y);
                    x = a[0];
                    break;
                case 'V':
                    p.lineTo(x, a[0]);
                    y = a[0];
                    break;
                case 'C':
                    p.cubicTo(a[0], a[1], a[2], a[3], a[4], a[5]);
                    x = a[4];
                    y = a[5];
                    break;
                case 'Z':
                    p.close();
                    break;
                case 'O':
                    p.addCircle(a[0], a[1], a[2], Path.Direction.CW);
                    break;
                case 'E':
                    p.addOval(new RectF(a[0] - a[2], a[1] - a[3], a[0] + a[2], a[1] + a[3]), Path.Direction.CW);
                    break;
                case 'R':
                    p.addRoundRect(new RectF(a[0], a[1], a[2], a[3]), a[4], a[4], Path.Direction.CW);
                    break;
                default:
                    break;
            }
        }
        return p;
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        paint.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
