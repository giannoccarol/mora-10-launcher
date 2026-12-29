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
 * The launcher's own icons, drawn from short path descriptions on a 24x24 grid: line icons for
 * the keys of menus and panels, and filled ones (the {@code _SOLID} names) for the bottom row of
 * the home and for the Hub, where BB10 had solid white pictograms. {@code tools/glyph_preview.py}
 * draws them all on one sheet.
 *
 * All shapes here are original artwork made for this project: drawn in that manner, not copied.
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
    public static final String MOON = "M19.5 14.2 C18.4 14.7 17.2 15 16 15 C11.6 15 8.5 11.9 8.5 7.8 C8.5 6.5 8.8 5.3 9.3 4.2 "
            + "C6.2 5.4 4.2 8.3 4.2 11.7 C4.2 16.2 7.8 19.8 12.3 19.8 C15.6 19.8 18.3 17.5 19.5 14.2 Z";
    public static final String CLOCK = "O12 12 8.5 M12 7 V12 L15.5 14";
    public static final String OPEN = "M13 5 H19 V11 M19 5 L11 13 M17 14 V19 H5 V7 H10";
    public static final String MUTE = BELL + " M4.5 4 L19.5 20";
    public static final String IMAGE = "R3.5 5 20.5 19 1.5 M4 16 L9 11 L13 15 L16 12.5 L20 16.5 O15.5 9 1.2";
    public static final String FOLDER = "M3.5 7 H10 L12 9.5 H20.5 V19 H3.5 Z";
    public static final String PLUS = "M12 5 V19 M5 12 H19";
    public static final String MINUS = "M5 12 H19";
    public static final String PLAY = "F:M8 5 L19.5 12 L8 19 Z";
    public static final String PAUSE = "F:R6.5 5 10.5 19 1 R13.5 5 17.5 19 1";
    public static final String NEXT = "F:M5.5 6 L14.5 12 L5.5 18 Z R16 6 18.5 18 0.8";
    public static final String PREVIOUS = "F:M18.5 6 L9.5 12 L18.5 18 Z R5.5 6 8 18 0.8";
    /** A hand torch, its light at the top. */
    public static final String TORCH = "M9 9.5 L8 5 H16 L15 9.5 M9 9.5 H15 V19.5 H9 Z M12 12.5 V15";
    /** Filled: a wide tile over two small ones, as widgets stand on their page. */
    public static final String WIDGETS = "F:R4 4 20 11 2 R4 13.5 11 20 2 R13 13.5 20 20 2";
    public static final String FLAG = "M6 20 V4.5 M6 5 H18 L15.5 9 L18 13 H6";
    public static final String FLAG_SOLID = "F:M5.1 4 H6.9 V20.5 H5.1 Z M6.9 5 H18.4 L15.7 9 L18.4 13 H6.9 Z";
    private static final String STAR_SHAPE =
            "M12 3.6 L14.6 9 L20.5 9.8 L16.2 13.9 L17.3 19.8 L12 17 L6.7 19.8 L7.8 13.9 L3.5 9.8 L9.4 9 Z";
    public static final String STAR = STAR_SHAPE;
    public static final String STAR_SOLID = "F:" + STAR_SHAPE;
    public static final String SELECT = "O12 12 8.5 M8 12.4 L11 15.4 L16.3 9";
    public static final String ARCHIVE = "R4 5 20 9.5 1 M5.5 9.5 V19 H18.5 V9.5 M10 13.5 H14";
    public static final String UNDO = "M9 5.5 L4.5 10 L9 14.5 M4.5 10 H14.5 C17.5 10 19.5 12 19.5 14.8 C19.5 17.5 17.5 19.5 14.5 19.5 H11";
    public static final String NOTE = "R5 3.5 19 20.5 1.5 M8 8 H16 M8 12 H16 M8 16 H13";
    public static final String PIN =
            "M12 21 C12 21 5.5 14.5 5.5 10 C5.5 6.4 8.4 3.5 12 3.5 C15.6 3.5 18.5 6.4 18.5 10 C18.5 14.5 12 21 12 21 Z "
                    + "O12 10 2.5";
    /** A pushpin: something kept in its place. */
    public static final String TACK = "M8.5 4.5 H15.5 M9.5 4.5 V10 L7 14 H17 L14.5 10 V4.5 M12 14 V20.5";
    /** A case: an app of the work profile. */
    public static final String WORK =
            "R4 8 20 19 2 M9 8 V6.3 C9 5.3 9.7 4.6 10.7 4.6 H13.3 C14.3 4.6 15 5.3 15 6.3 V8 M4 13 H20";
    public static final String UNREAD = "F:O12 12 5";
    public static final String READ = "O12 12 5";
    public static final String KEY = "R3 7 21 17 2 M6.5 10.5 H7.5 M10 10.5 H11 M13.5 10.5 H14.5 M17 10.5 H18 M7.5 14 H16.5";
    public static final String LOCK = "R5.5 10.5 18.5 20 2 M8.5 10.5 V8 C8.5 6 10 4.5 12 4.5 C14 4.5 15.5 6 15.5 8 V10.5";
    public static final String EYE_OFF =
            "M3 12 C6 7.5 9 6 12 6 C15 6 18 7.5 21 12 C18 16.5 15 18 12 18 C9 18 6 16.5 3 12 Z O12 12 2.6 M5 4.5 L19 19.5";
    public static final String DOWN = "M5 9.5 L12 16.5 L19 9.5";
    public static final String UP = "M5 14.5 L12 7.5 L19 14.5";
    /** The Enter key: what it runs is marked with it. */
    public static final String ENTER = "M19 6 V12 C19 13.1 18.1 14 17 14 H6 M9.5 10.5 L6 14 L9.5 17.5";
    public static final String TIDY = "M4 7 H14 M4 12 H11 M4 17 H9 M14 15.5 L16.8 18.3 L21 12";
    public static final String HOME = "F:M3.5 11.6 L12 4 L20.5 11.6 V20.5 H14.4 V14.6 H9.6 V20.5 H3.5 Z";
    public static final String MAIL_SOLID =
            "F:M3 6.2 H21 L12 12.6 Z M3 8.2 L12 14.6 L21 8.2 V18.2 H3 Z";
    public static final String ALARM = "O12 13 7 M12 9 V13 L14.5 15 M4 6 L7 3.5 M20 6 L17 3.5";
    public static final String HEART = "M12 19.5 C12 19.5 4 14.8 4 9.3 C4 5 9.8 3.4 12 7.5 C14.2 3.4 20 5 20 9.3 C20 14.8 12 19.5 12 19.5 Z";
    public static final String HEART_SOLID = "F:M12 20.5 C12 20.5 3 15.3 3 9.2 C3 4 9.5 2.3 12 6.2 C14.5 2.3 21 4 21 9.2 C21 15.3 12 20.5 12 20.5 Z";
    public static final String HEADPHONES = "M4.5 15 V12.5 C4.5 8.4 7.9 5 12 5 C16.1 5 19.5 8.4 19.5 12.5 V15 R3.5 14 7.5 20 1.5 R16.5 14 20.5 20 1.5";
    public static final String SPEAKER = "M4 9.5 H7.5 L12 5.5 V18.5 L7.5 14.5 H4 Z M15 9 C16.8 10.6 16.8 13.4 15 15 M17.5 6.5 C20.8 9.5 20.8 14.5 17.5 17.5";
    public static final String SWAP = "M4 8.5 H18 L14.5 5 M20 15.5 H6 L9.5 19";
    public static final String QUEUE = "M4 7 H20 M4 12 H20 M4 17 H14";
    public static final String THERMOMETER = "M10 14.5 V5.5 C10 2.8 14 2.8 14 5.5 V14.5 C17.5 17 15.7 21.5 12 21.5 C8.3 21.5 6.5 17 10 14.5 Z";
    public static final String BOLT = "M13 3 L6 13.5 H11 L10.5 21 L18 10.5 H13 Z";
    public static final String STORAGE = "R4 5 20 19 2.5 M8 5 V10 M12 5 V10 M16 5 V10";
    public static final String CHIP = "R6 6 18 18 2 M9.5 3 V6 M14.5 3 V6 M9.5 18 V21 M14.5 18 V21 M3 9.5 H6 M3 14.5 H6 M18 9.5 H21 M18 14.5 H21";
    public static final String MUSIC = "O7.5 17.5 2.7 O16.8 15.5 2.7 M10.2 17.5 V6.2 L19.5 4.2 V15.5 M10.2 9.8 L19.5 7.8";
    public static final String BERRY = "O6.4 11 2.4 O12 11 2.4 O17.6 11 2.4 O9.2 15.9 2.4 O14.8 15.9 2.4 O12 20.6 2 M12 7.2 C12 4.6 14 3 17 3 C17 5.8 15 7.2 12 7.2";
    public static final String CALENDAR = "R4 5.5 20 20 1.5 M4 10 H20 M8.5 3.5 V7 M15.5 3.5 V7";
    public static final String CALCULATOR = "R5 3.5 19 20.5 1.5 M8 7.5 H16 M8.5 12 H9 M12 12 H12.5 M15.5 12 H16 "
            + "M8.5 16 H9 M12 16 H12.5 M15.5 16 H16";

    // Filled icons, in the manner of the BB10 home and Hub: solid white shapes for the two corners
    // of the bottom row and for the Hub. Drawn for this project, like the line icons. A shape
    // inside another cuts a hole in it (the lens of the camera, the face of the clock).
    // The handset of the bottom-left corner: a thin curved neck between two rounded ends, the
    // earpiece up on the left. The camera of the bottom-right one: a compact camera, with its
    // button on the top left, a lens that is a thin ring round a dark centre, and the window of
    // the flash on the top right.
    public static final String PHONE_SOLID =
            "F:M21.3 15.3 C22.33 16.33 22.26 17.88 21.23 18.76 C18.14 21.55 13.73 20.23 8.87 15.38 C4.02 "
            + "10.52 2.7 6.11 5.49 3.02 C6.37 1.99 7.92 1.92 8.95 2.95 L10.71 4.71 C11.67 5.67 11.67 6.99 "
            + "10.71 7.8 C9.17 9.2 9.02 10.96 11.15 13.1 C13.29 15.23 15.05 15.08 16.45 13.54 C17.26 12.58 "
            + "18.58 12.58 19.54 13.54 Z";
    public static final String CAMERA_SOLID =
            "F:R3 7.3 21 19.7 1.7 R4.8 5.3 8.2 7.3 0.6 O12 13.5 4.4 O12 13.5 3.7 O12 13.5 2.2 R16.6 8.9 "
            + "19.2 10.1 0.5";
    public static final String SEARCH_SOLID =
            "F:O10.3 10.3 7.3 O10.3 10.3 4.7 M14.7 16.5 L16.5 14.7 L21.5 19.7 C22 20.2 22 21 21.5 21.5 "
            + "C21 22 20.2 22 19.7 21.5 Z";
    public static final String FRAMES_SOLID =
            "F:R3.5 3.5 10.8 10.8 1.6 R13.2 3.5 20.5 10.8 1.6 R3.5 13.2 10.8 20.5 1.6 R13.2 13.2 20.5 "
            + "20.5 1.6";
    public static final String COMPOSE_SOLID =
            "F:M4 20 L5.3 15 L14.4 5.9 L18.1 9.6 L9 18.7 Z M15.7 4.6 L16.9 3.4 C17.5 2.8 18.4 2.8 19 3.4 "
            + "L20.6 5 C21.2 5.6 21.2 6.5 20.6 7.1 L19.4 8.3 Z";
    public static final String SMS_SOLID =
            "F:M4.5 4.5 H19.5 C20.6 4.5 21.5 5.4 21.5 6.5 V14.5 C21.5 15.6 20.6 16.5 19.5 16.5 H11.5 L6.5 "
            + "20.5 V16.5 H4.5 C3.4 16.5 2.5 15.6 2.5 14.5 V6.5 C2.5 5.4 3.4 4.5 4.5 4.5 Z";
    public static final String BELL_SOLID =
            "F:M12 2.8 C12.9 2.8 13.6 3.5 13.6 4.3 C16.2 5 18 7.4 18 10.2 V15 L20 17.4 V18.6 H4 V17.4 L6 "
            + "15 V10.2 C6 7.4 7.8 5 10.4 4.3 C10.4 3.5 11.1 2.8 12 2.8 Z M9.7 19.9 H14.3 C14.3 21.1 13.3 "
            + "22 12 22 C10.7 22 9.7 21.1 9.7 19.9 Z";
    public static final String PERSON_SOLID =
            "F:O12 8 4.3 M3.8 21 C3.8 16.7 7.4 14.3 12 14.3 C16.6 14.3 20.2 16.7 20.2 21 Z";
    public static final String LIST_SOLID =
            "F:R3.5 4.9 20.5 7.7 1.4 R3.5 10.6 20.5 13.4 1.4 R3.5 16.3 20.5 19.1 1.4";
    public static final String HUB_SOLID =
            "F:O4.9 6.3 1.8 R8.4 4.9 20.5 7.7 1.4 O4.9 12 1.8 R8.4 10.6 20.5 13.4 1.4 O4.9 17.7 1.8 R8.4 "
            + "16.3 20.5 19.1 1.4";
    public static final String GLOBE_SOLID =
            "F:O12 12 9.4 E12 12 4.9 8.3 E12 12 3.5 6.9 R2.6 11.3 7.1 12.7 0 R8.5 11.3 15.5 12.7 0 "
            + "R16.9 11.3 21.4 12.7 0";
    public static final String CALENDAR_SOLID =
            "F:M3.5 10.2 H20.5 V18.4 C20.5 19.6 19.6 20.5 18.4 20.5 H5.6 C4.4 20.5 3.5 19.6 3.5 18.4 Z "
            + "M5.6 5 H18.4 C19.6 5 20.5 5.9 20.5 7.1 V8.6 H3.5 V7.1 C3.5 5.9 4.4 5 5.6 5 Z R7.1 2.6 9.1 "
            + "6.6 1 R14.9 2.6 16.9 6.6 1";
    public static final String CALCULATOR_SOLID =
            "F:R5 3 19 21 2.2 R7.3 5.4 16.7 9.3 0.9 O8.7 12.7 1.15 O12 12.7 1.15 O15.3 12.7 1.15 O8.7 "
            + "16.8 1.15 O12 16.8 1.15 O15.3 16.8 1.15";
    public static final String CLOCK_SOLID =
            "F:O12 12 9.4 M11 6.2 H13 V11.4 L16.6 13.5 L15.6 15.2 L11 12.6 Z";
    public static final String GEAR_SOLID =
            "F:M10.50 2.52 L13.50 2.52 L13.82 4.93 L15.72 5.72 L17.64 4.23 L19.77 6.36 L18.28 8.28 L19.07 "
            + "10.18 L21.48 10.50 L21.48 13.50 L19.07 13.82 L18.28 15.72 L19.77 17.64 L17.64 19.77 L15.72 "
            + "18.28 L13.82 19.07 L13.50 21.48 L10.50 21.48 L10.18 19.07 L8.28 18.28 L6.36 19.77 L4.23 "
            + "17.64 L5.72 15.72 L4.93 13.82 L2.52 13.50 L2.52 10.50 L4.93 10.18 L5.72 8.28 L4.23 6.36 "
            + "L6.36 4.23 L8.28 5.72 L10.18 4.93 Z O12 12 3.3";
    public static final String SEND_SOLID =
            "F:M2.8 11 L21.2 3.4 L14.9 21 L11.5 13.7 L17.6 7.2 L9.9 12.5 Z";
    public static final String TRASH_SOLID =
            "F:M9 3.5 H15 V5.5 H20 V7.5 H4 V5.5 H9 Z M5.6 9 H18.4 L17.4 20.5 H6.6 Z R9.3 11 10.7 18.2 0.7 "
            + "R13.3 11 14.7 18.2 0.7";

    private static final HashMap<String, String> SOLID = new HashMap<>();

    static {
        SOLID.put(PHONE, PHONE_SOLID);
        SOLID.put(CAMERA, CAMERA_SOLID);
        SOLID.put(SEARCH, SEARCH_SOLID);
        SOLID.put(FRAMES, FRAMES_SOLID);
        SOLID.put(COMPOSE, COMPOSE_SOLID);
        SOLID.put(SMS, SMS_SOLID);
        SOLID.put(MAIL, MAIL_SOLID);
        SOLID.put(BELL, BELL_SOLID);
        SOLID.put(PERSON, PERSON_SOLID);
        SOLID.put(LIST, LIST_SOLID);
        SOLID.put(HUB, HUB_SOLID);
        SOLID.put(GLOBE, GLOBE_SOLID);
        SOLID.put(CALENDAR, CALENDAR_SOLID);
        SOLID.put(CALCULATOR, CALCULATOR_SOLID);
        SOLID.put(CLOCK, CLOCK_SOLID);
        SOLID.put(GEAR, GEAR_SOLID);
        SOLID.put(SEND, SEND_SOLID);
        SOLID.put(TRASH, TRASH_SOLID);
        SOLID.put(FLAG, FLAG_SOLID);
        SOLID.put(STAR, STAR_SOLID);
    }

    /** The filled form of a line icon, for the bottom row and the Hub; the icon itself where it has none. */
    public static String solid(String glyph) {
        String s = glyph == null ? null : SOLID.get(glyph);
        return s != null ? s : glyph;
    }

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
            // In a filled icon a shape inside another is a hole in it.
            if (spec.startsWith("F:")) p.setFillType(Path.FillType.EVEN_ODD);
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
