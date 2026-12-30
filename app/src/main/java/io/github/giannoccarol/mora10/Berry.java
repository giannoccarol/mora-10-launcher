/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.res.XmlResourceParser;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.RectF;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.util.ArrayList;

/**
 * The berry of the launcher's icon as the box of colours the accent is chosen from
 * ({@link AccentActivity}): each of its {@link #DROPS} drupelets is a colour, and the whole berry
 * ripens, from white (unripe) through the full colours to black (ripe). The colours are the
 * launcher's own, or made out of the wallpaper's.
 */
public final class Berry {
    /** Drupelets, in the order the icon draws them: rows of five, five, four, three, and the foot. */
    public static final int DROPS = 18;
    /** The drupelet with the "10" on it: the launcher's own blue. */
    static final int TEN = 15;
    /** How ripe the berry may be: white at one end, black at the other, 0 for the colour itself. */
    static final int WHITE = -100;
    static final int BLACK = 100;

    static final int[] COLOURS = {
            0xFFD6407F, 0xFFD23B2E, 0xFFE06C00, 0xFFE0A100, 0xFF7A8B1C,
            0xFFB14BB8, 0xFF8E3B5E, 0xFFC4623F, 0xFFA8894F, 0xFF3E8E41,
            0xFF8A5BD1, 0xFF667085, 0xFF8B6B52, 0xFF1F9D6B,
            0xFF4A63D3, Accent.BLUE, 0xFF00897B,
            0xFF007C91};
    private static final int[] NAMES = {
            R.string.colour_pink, R.string.colour_red, R.string.colour_orange, R.string.colour_amber, R.string.colour_olive,
            R.string.colour_magenta, R.string.colour_plum, R.string.colour_terracotta, R.string.colour_sand, R.string.colour_green,
            R.string.colour_violet, R.string.colour_slate, R.string.colour_brown, R.string.colour_emerald,
            R.string.colour_indigo, R.string.colour_mora_blue, R.string.colour_teal,
            R.string.colour_petrol};
    /** From here on a colour is called light or dark. */
    private static final int SHADE = 12;

    private Berry() {}

    /** A colour as it is on a berry that ripe. */
    static int ripe(int colour, int ripe) {
        return ripe < 0 ? Ui.blend(colour, 0xFFFFFFFF, -ripe / 100f) : Ui.blend(colour, 0xFF000000, ripe / 100f);
    }

    /**
     * Where on the berry a colour is: the drupelet and how ripe, or null when it is not one of
     * these. White and black, which all of them become, are on the launcher's own.
     */
    static int[] find(int colour, int[] colours) {
        if (colour == 0xFFFFFFFF) return new int[] {TEN, WHITE};
        if (colour == 0xFF000000) return new int[] {TEN, BLACK};
        for (int r = 0; r < BLACK; r++) {
            for (int i = 0; i < DROPS; i++) {
                if (ripe(colours[i], r) == colour) return new int[] {i, r};
                if (ripe(colours[i], -r) == colour) return new int[] {i, -r};
            }
        }
        return null;
    }

    /** What the present accent is called, for the row that opens the page. */
    public static String name(Context c) {
        int now = Prefs.accent(c);
        int[] at = find(now, COLOURS);
        return at == null ? name(c, -1, 0) : name(c, at[0], at[1]);
    }

    /** @param drop -1 for a colour of the wallpaper */
    static String name(Context c, int drop, int ripe) {
        if (ripe == WHITE) return c.getString(R.string.colour_white);
        if (ripe == BLACK) return c.getString(R.string.colour_black);
        String name = c.getString(drop < 0 ? R.string.accent_from_wallpaper : NAMES[drop]);
        if (ripe < -SHADE) return c.getString(R.string.colour_lighter, name);
        return ripe > SHADE ? c.getString(R.string.colour_darker, name) : name;
    }

    /** The drupelets the counts of the home can be coloured as: eight that are told apart at that size. */
    private static final int[] COUNTS = {1, 2, 3, 9, 16, 15, 10, 0};

    /** The colours to choose from for the counts. */
    public static int[] counts() {
        int[] out = new int[COUNTS.length];
        for (int i = 0; i < out.length; i++) out[i] = COLOURS[COUNTS[i]];
        return out;
    }

    /** What the colour of that place in {@link #counts} is called. */
    public static String countName(Context c, int i) {
        return c.getString(NAMES[COUNTS[i]]);
    }

    // ---- the wallpaper's colours ---------------------------------------------------------------

    /** The colours Android tells of the wallpaper, three at most; empty when it tells none. */
    static int[] wallpaper(Context c) {
        WallpaperColors w = null;
        try {
            w = WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
        } catch (RuntimeException e) {
            // None, then.
        }
        if (w == null) return new int[0];
        ArrayList<Integer> found = new ArrayList<>();
        for (Color x : new Color[] {w.getPrimaryColor(), w.getSecondaryColor(), w.getTertiaryColor()}) {
            if (x == null) continue;
            int colour = x.toArgb() | 0xFF000000;
            // A grey has no colour to give: another of the three may.
            if (chroma(colour) >= 0.05f && !found.contains(colour)) found.add(colour);
        }
        int[] all = new int[found.size()];
        for (int i = 0; i < all.length; i++) all[i] = found.get(i);
        return all;
    }

    private static float chroma(int c) {
        int most = Math.max(Color.red(c), Math.max(Color.green(c), Color.blue(c)));
        int least = Math.min(Color.red(c), Math.min(Color.green(c), Color.blue(c)));
        return (most - least) / 255f;
    }

    /**
     * A berry of the wallpaper's colours: the first on the left, the last on the right, each a
     * little further on its way round the colours, lighter above and darker below.
     */
    static int[] fromWallpaper(int[] three, Shape shape) {
        int[] out = new int[DROPS];
        for (int i = 0; i < DROPS; i++) {
            float x = shape.x(i);
            int from = three[Math.max(0, Math.min(three.length - 1, Math.round((x - 0.07f) / 0.82f * (three.length - 1))))];
            int row = i < 5 ? 0 : i < 10 ? 1 : i < 14 ? 2 : i < 17 ? 3 : 4;
            out[i] = turned(from, (x - 0.5f) * 0.1f, (2 - row) * 0.07f);
        }
        return out;
    }

    /** The wallpaper's colours as the berry has them: a wallpaper may be nearly black, or pale. */
    static int[] awake(int[] three) {
        int[] out = new int[three.length];
        for (int i = 0; i < out.length; i++) out[i] = turned(three[i], 0f, 0f);
        return out;
    }

    /** The colour moved round the colours and up or down in lightness, never too pale, dark or grey. */
    private static int turned(int colour, float hue, float light) {
        float[] hsv = new float[3];
        Color.colorToHSV(colour, hsv);
        float l = hsv[2] * (1f - hsv[1] / 2f);
        float s = l <= 0f || l >= 1f ? 0f : (hsv[2] - l) / Math.min(l, 1f - l);
        l = Math.max(0.24f, Math.min(0.72f, l + light));
        s = Math.max(0.4f, s);
        float v = l + s * Math.min(l, 1f - l);
        return Color.HSVToColor(new float[] {(hsv[0] + hue * 360f + 360f) % 360f, 2f * (1f - l / v), v});
    }

    // ---- the drawing ---------------------------------------------------------------------------

    /** The leaves and the drupelets of the icon's one-colour layer, where they are in it. */
    public static final class Shape {
        public final Path leaves;
        public final Path[] drops = new Path[DROPS];
        public final RectF bounds = new RectF();
        private final RectF[] boxes = new RectF[DROPS];

        private Shape(ArrayList<Path> paths) {
            leaves = paths.get(0);
            leaves.computeBounds(bounds, true);
            for (int i = 0; i < DROPS; i++) {
                drops[i] = paths.get(i + 1);
                boxes[i] = new RectF();
                drops[i].computeBounds(boxes[i], true);
                bounds.union(boxes[i]);
            }
        }

        /** The middle of a drupelet, 0 to 1 across the berry. */
        float x(int drop) {
            return (boxes[drop].centerX() - bounds.left) / bounds.width();
        }

        /** The same down it, leaves included. */
        float y(int drop) {
            return (boxes[drop].centerY() - bounds.top) / bounds.height();
        }
    }

    /**
     * Reads the drawing out of the icon (res/drawable/ic_launcher_monochrome.xml): there is one
     * berry, and tools/icon.py writes it.
     */
    public static Shape shape(Context c) {
        ArrayList<Path> paths = new ArrayList<>();
        try (XmlResourceParser x = c.getResources().getXml(R.drawable.ic_launcher_monochrome)) {
            for (int t = x.next(); t != XmlPullParser.END_DOCUMENT; t = x.next()) {
                if (t != XmlPullParser.START_TAG || !"path".equals(x.getName())) continue;
                paths.add(path(x.getAttributeValue("http://schemas.android.com/apk/res/android", "pathData")));
            }
        } catch (XmlPullParserException | IOException e) {
            throw new IllegalStateException(e);
        }
        return new Shape(paths);
    }

    /** What icon.py writes: M, L, C and Z with absolute numbers, a letter once for all that follow it. */
    private static Path path(String d) {
        Path p = new Path();
        p.setFillType(Path.FillType.EVEN_ODD);
        float[] n = new float[6];
        int have = 0;
        char what = 'M';
        for (int i = 0; i < d.length();) {
            char ch = d.charAt(i);
            if (ch == ' ' || ch == ',') {
                i++;
            } else if (Character.isLetter(ch)) {
                what = ch;
                have = 0;
                if (ch == 'Z') p.close();
                i++;
            } else {
                int end = i + 1;
                while (end < d.length() && (Character.isDigit(d.charAt(end)) || d.charAt(end) == '.')) end++;
                n[have++] = Float.parseFloat(d.substring(i, end));
                i = end;
                if (what == 'C' && have == 6) {
                    p.cubicTo(n[0], n[1], n[2], n[3], n[4], n[5]);
                    have = 0;
                } else if (what != 'C' && have == 2) {
                    if (what == 'M') p.moveTo(n[0], n[1]);
                    else p.lineTo(n[0], n[1]);
                    what = what == 'M' ? 'L' : what;
                    have = 0;
                }
            }
        }
        return p;
    }
}
