/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.util.Xml;

import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Prefs;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * How the icons of the apps are drawn: as each app made them, in two tones of one colour, or
 * from a pack of icons that is installed as an app.
 *
 * <p>A pack is known by what it holds, not by its name or by who made it: a list, "appfilter",
 * that says which of its pictures goes with which app. That list is the one thing the packs
 * have in common; it may also give a plate, a mask and a gloss for the apps it does not know,
 * and a picture for each day of the month for the calendars.
 *
 * <p>One of these is made for each reading of the apps, off the main thread, and let go after
 * it: the list of a pack is long, and is only read when an icon has to be drawn.
 */
public final class IconStyle {
    /** The settings' values: the apps' own icons, two tones; anything else is the package of a pack. */
    public static final String OWN = "";
    public static final String TONES = "tones";

    /** No list is longer than this: what goes on after it is not read. */
    private static final int MOST = 30_000;

    private final Context context;
    private final String which;
    private final String signature;
    private final int plate;
    private final int ink;

    private boolean read;
    private Resources res;
    private final HashMap<String, String> pictures = new LinkedHashMap<>();
    /** Parts of the names of packages that say nothing of the app. */
    private static final List<String> COMMON = Arrays.asList("android", "google", "apps", "mobile", "main", "client");
    /** The pictures the pack shows to whoever wants to choose one, in its own order. */
    private final LinkedHashSet<String> shelf = new LinkedHashSet<>();
    private final HashMap<String, String> calendars = new HashMap<>();
    private final ArrayList<String> backs = new ArrayList<>();
    private String mask;
    private String upon;
    private float scale = 1f;

    /** A pack of icons that is installed. */
    public static final class Pack {
        public final String pkg;
        public final AppInfo app;

        Pack(AppInfo app) {
            this.app = app;
            this.pkg = app.pkg;
        }
    }

    private IconStyle(Context c, String which) {
        context = c;
        this.which = which;
        int[] tones = tones(c);
        plate = tones[0];
        ink = tones[1];
        signature = signature(c, which, tones);
    }

    static IconStyle now(Context c) {
        return new IconStyle(c, chosen(c));
    }

    /** @param which one of the settings' values, whatever is chosen there */
    static IconStyle of(Context c, String which) {
        return new IconStyle(c, which);
    }

    /** What is chosen, as far as it is there: a pack that was uninstalled leaves the apps' own icons. */
    public static String chosen(Context c) {
        String v = Prefs.get(c).getString(Prefs.ICON_STYLE, OWN);
        if (OWN.equals(v) || TONES.equals(v)) return v;
        return version(c, v) < 0 ? OWN : v;
    }

    /** Changes when icons drawn before are no longer what they should be. */
    static String signature(Context c) {
        return signature(c, chosen(c), null);
    }

    /** @return null for a pack that is not installed */
    static String signature(Context c, String which, int[] tones) {
        if (OWN.equals(which)) return OWN;
        if (TONES.equals(which)) {
            if (tones == null) tones = tones(c);
            return TONES + Integer.toHexString(tones[0]) + Integer.toHexString(tones[1]);
        }
        long version = version(c, which);
        // The day too: a pack may have a calendar for each.
        return version < 0 ? null : which + ":" + version + ":" + Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
    }

    String signature() {
        return signature;
    }

    private static long version(Context c, String pkg) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(pkg, 0);
            return p.lastUpdateTime;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return -1;
        }
    }

    // ---- two tones -----------------------------------------------------------------------

    /**
     * The plate and the ink: the colours Android takes from the wallpaper where it does (from
     * Android 12), else the launcher's own quiet blue.
     */
    private static int[] tones(Context c) {
        Look look = Look.get(c);
        int plate = system(c, look.dark ? "system_accent2_800" : "system_accent1_100");
        int ink = system(c, look.dark ? "system_accent1_200" : "system_accent1_700");
        if (plate == 0 || ink == 0) return new int[] {look.tonal, look.tonalText};
        return new int[] {plate, ink};
    }

    private static int system(Context c, String name) {
        try {
            int id = Resources.getSystem().getIdentifier(name, "color", "android");
            return id == 0 ? 0 : c.getColor(id);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** The one-colour layer an app gives for this (from Android 13), or null. */
    private static Drawable monochrome(AdaptiveIconDrawable d) {
        try {
            return (Drawable) AdaptiveIconDrawable.class.getMethod("getMonochrome").invoke(d);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /**
     * @param size side of the picture
     * @param icon the app's icon
     * @param own the same, drawn the ordinary way at this size
     */
    private Bitmap tones(Drawable icon, Bitmap own, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(plate);
        float r = size * 0.17f;
        c.drawRoundRect(new RectF(0, 0, size, size), r, r, p);
        Drawable mono = icon instanceof AdaptiveIconDrawable ? monochrome((AdaptiveIconDrawable) icon) : null;
        if (mono != null) {
            Path clip = new Path();
            clip.addRoundRect(new RectF(0, 0, size, size), r, r, Path.Direction.CW);
            c.clipPath(clip);
            int layer = Math.round(size * 1.5f);
            int off = (size - layer) / 2;
            mono = mono.mutate();
            mono.setColorFilter(new PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN));
            mono.setBounds(off, off, off + layer, off + layer);
            mono.draw(c);
            return out;
        }
        boolean[] whole = new boolean[1];
        Bitmap drawn = drawn(own, ink, whole);
        p.setColor(0xFFFFFFFF);
        // A figure without a ground of its own reaches the edges: it is given room.
        float side = whole[0] ? size * 0.62f : size;
        float at = (size - side) / 2f;
        c.drawBitmap(drawn, null, new RectF(at, at, at + side, at + side), p);
        return out;
    }

    /**
     * What an icon shows, in one colour: the more a point differs from the ground of the icon,
     * the more ink it has. The ground is the colour a little inside the icon's outline.
     *
     * @param whole set to true when the icon has no ground, and its outline is the figure
     */
    static Bitmap drawn(Bitmap icon, int ink, boolean[] whole) {
        int n = icon.getWidth();
        int h = icon.getHeight();
        int[] px = new int[n * h];
        icon.getPixels(px, 0, n, 0, 0, n, h);
        int ground = ground(px, n, h);
        int gr = Color.red(ground);
        int gg = Color.green(ground);
        int gb = Color.blue(ground);
        int[] far = new int[256];
        int[] differs = new int[px.length];
        int seen = 0;
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            if (p >>> 24 < 128) continue;
            int d = Math.max(Math.abs(Color.red(p) - gr), Math.max(Math.abs(Color.green(p) - gg), Math.abs(Color.blue(p) - gb)));
            differs[i] = d;
            far[d]++;
            seen++;
        }
        // What the clearest part of the figure differs by: the few points beyond it do not count.
        int most = 255;
        for (int left = Math.max(1, seen / 50); most > 0; most--) {
            left -= far[most];
            if (left <= 0) break;
        }
        boolean flat = most < 36;
        whole[0] = flat;
        int rgb = ink & 0xFFFFFF;
        float full = Math.max(1f, most * 0.8f);
        for (int i = 0; i < px.length; i++) {
            int alpha = px[i] >>> 24;
            float much = flat ? 1f : Math.min(1f, differs[i] / full);
            // The faint shades of a ground that is not quite even are left out.
            if (!flat) much = Math.max(0f, (much - 0.12f) / 0.88f);
            px[i] = Math.round(alpha * much) << 24 | rgb;
        }
        return Bitmap.createBitmap(px, n, h, Bitmap.Config.ARGB_8888);
    }

    /** The middle one of the colours a little inside the outline, from the four sides. */
    private static int ground(int[] px, int w, int h) {
        ArrayList<Integer> r = new ArrayList<>();
        ArrayList<Integer> g = new ArrayList<>();
        ArrayList<Integer> b = new ArrayList<>();
        int in = Math.max(1, Math.round(w * 0.06f));
        for (int side = 0; side < 4; side++) {
            boolean across = side < 2;
            int lines = across ? h : w;
            int length = across ? w : h;
            // The corners say little: the middle three fifths of each side.
            for (int line = lines / 5; line < lines * 4 / 5; line++) {
                for (int i = 0; i < length / 2; i++) {
                    int at = side % 2 == 0 ? i : length - 1 - i;
                    if (px[across ? line * w + at : at * w + line] >>> 24 < 200) continue;
                    int inside = side % 2 == 0 ? at + in : at - in;
                    int p = px[across ? line * w + inside : inside * w + line];
                    if (p >>> 24 >= 200) {
                        r.add(Color.red(p));
                        g.add(Color.green(p));
                        b.add(Color.blue(p));
                    }
                    break;
                }
            }
        }
        if (r.isEmpty()) return 0;
        java.util.Collections.sort(r);
        java.util.Collections.sort(g);
        java.util.Collections.sort(b);
        int m = r.size() / 2;
        return Color.rgb(r.get(m), g.get(m), b.get(m));
    }

    // ---- packs ---------------------------------------------------------------------------

    /**
     * The packs among the installed apps. It looks into every one of them, which takes a moment:
     * off the main thread.
     */
    public static List<Pack> packs(Context c, List<AppInfo> apps) {
        ArrayList<Pack> out = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (AppInfo a : apps) {
            if (a.shortcut != null || a.work || a.system || !seen.add(a.pkg)) continue;
            try {
                Resources r = c.getPackageManager().getResourcesForApplication(a.pkg);
                if (r.getIdentifier("appfilter", "xml", a.pkg) != 0 || inAssets(r)) out.add(new Pack(a));
            } catch (PackageManager.NameNotFoundException | RuntimeException e) {
                // Gone meanwhile, or not readable: not a pack.
            }
        }
        return out;
    }

    private static boolean inAssets(Resources r) {
        try (InputStream in = r.getAssets().open("appfilter.xml", AssetManager.ACCESS_STREAMING)) {
            return in != null;
        } catch (IOException e) {
            return false;
        }
    }

    private boolean open() {
        if (res == null) {
            try {
                res = context.getPackageManager().getResourcesForApplication(which);
            } catch (PackageManager.NameNotFoundException | RuntimeException e) {
                // Gone meanwhile.
            }
        }
        return res != null;
    }

    private void read() {
        if (read) return;
        read = true;
        read("appfilter");
    }

    /** Reads one of the pack's lists, as far as it can be read: what is not in it goes without. */
    private void read(String name) {
        if (!open()) return;
        try {
            int id = res.getIdentifier(name, "xml", which);
            if (id != 0) {
                list(res.getXml(id));
                return;
            }
            try (InputStream in = res.getAssets().open(name + ".xml")) {
                XmlPullParser x = Xml.newPullParser();
                x.setInput(in, null);
                list(x);
            }
        } catch (XmlPullParserException | IOException | RuntimeException e) {
            // The other apps keep their own icon.
        }
    }

    private void list(XmlPullParser x) throws XmlPullParserException, IOException {
        for (int n = 0; n < MOST; ) {
            int e = x.next();
            if (e == XmlPullParser.END_DOCUMENT) return;
            if (e != XmlPullParser.START_TAG) continue;
            String tag = x.getName();
            if ("item".equals(tag) || "calendar".equals(tag)) {
                n++;
                String key = component(x.getAttributeValue(null, "component"));
                String name = x.getAttributeValue(null, "item".equals(tag) ? "drawable" : "prefix");
                if (name == null || name.isEmpty()) continue;
                if ("item".equals(tag)) shelf.add(name);
                if (key == null) continue;
                if ("item".equals(tag)) pictures.put(key, name);
                else calendars.put(key, name);
            } else if ("iconback".equals(tag)) {
                // img, or img1, img2 and so on: one of them for each app, always the same.
                for (int i = 0; i < x.getAttributeCount(); i++) {
                    if (x.getAttributeName(i).startsWith("img")) backs.add(x.getAttributeValue(i));
                }
            } else if ("iconmask".equals(tag) || "iconupon".equals(tag)) {
                for (int i = 0; i < x.getAttributeCount(); i++) {
                    if (!x.getAttributeName(i).startsWith("img")) continue;
                    if ("iconmask".equals(tag)) mask = x.getAttributeValue(i);
                    else upon = x.getAttributeValue(i);
                    break;
                }
            } else if ("scale".equals(tag)) {
                try {
                    float f = Float.parseFloat(String.valueOf(x.getAttributeValue(null, "factor")));
                    if (f > 0.2f && f <= 1.5f) scale = f;
                } catch (NumberFormatException ignored) {
                    // As large as it comes.
                }
            }
        }
    }

    /** "ComponentInfo{package/class}" as the launcher writes a component; null for anything else. */
    static String component(String s) {
        if (s == null) return null;
        int from = s.indexOf('{');
        int to = s.lastIndexOf('}');
        if (from < 0 || to <= from) return null;
        ComponentName cn = ComponentName.unflattenFromString(s.substring(from + 1, to).trim());
        return cn == null ? null : cn.flattenToShortString();
    }

    private int id(String name) {
        int id = res.getIdentifier(name, "drawable", which);
        return id != 0 ? id : res.getIdentifier(name, "mipmap", which);
    }

    private Drawable picture(String name) {
        if (name == null || res == null) return null;
        try {
            int id = id(name);
            return id == 0 ? null : res.getDrawableForDensity(id, DisplayMetrics.DENSITY_XXHIGH, null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** One of the pack's pictures, or null when it has none of that name. */
    Bitmap named(String name, int size) {
        Drawable d = open() ? picture(name) : null;
        return d == null ? null : AppModel.render(d, size);
    }

    /** The picture the pack has for an app, by name; null when it does not know the app. */
    String nameFor(ComponentName cn) {
        read();
        String name = pictures.get(cn.flattenToShortString());
        return name == null || res == null || id(name) == 0 ? null : name;
    }

    /**
     * Every picture of the pack, by name. First what it has for the app itself and what is named
     * like it, then the others in the pack's order. The pack may keep a list for whoever wants to
     * choose ("drawable"), with pictures that go with no app; what goes with an app is there anyway.
     */
    List<String> names(AppInfo app) {
        read("drawable");
        read();
        if (res == null) return new ArrayList<>();
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (Map.Entry<String, String> e : pictures.entrySet()) {
            if (e.getKey().startsWith(app.pkg + "/")) out.add(e.getValue());
        }
        // By all of its name, then by a word of it or of its package: packs are written in English,
        // and "Contatti" is com.android.contacts.
        String[] words = app.folded.split("[^\\p{L}\\p{N}]+");
        ArrayList<String> some = new ArrayList<>();
        for (String name : shelf) {
            String folded = AppInfo.fold(name);
            boolean every = true;
            boolean any = false;
            for (String w : words) {
                if (w.length() < 3) continue;
                if (folded.contains(w)) any = true;
                else every = false;
            }
            if (any && every) {
                out.add(name);
                continue;
            }
            for (String w : app.pkg.split("\\.")) any |= w.length() > 3 && !COMMON.contains(w) && folded.contains(w);
            if (any) some.add(name);
        }
        out.addAll(some);
        out.addAll(shelf);
        // Lists are longer than the pack: a name with no picture behind it is no choice.
        out.removeIf(name -> id(name) == 0);
        return new ArrayList<>(out);
    }

    private Bitmap fromPack(ComponentName cn, Bitmap own, int size) {
        read();
        String key = cn.flattenToShortString();
        Drawable d = null;
        String prefix = calendars.get(key);
        if (prefix != null) d = picture(prefix + Calendar.getInstance().get(Calendar.DAY_OF_MONTH));
        if (d == null) d = picture(pictures.get(key));
        if (d != null) return AppModel.render(d, size);
        // Not in the pack: the app's own icon on the pack's plate, cut by its mask, under its gloss.
        Drawable back = backs.isEmpty() ? null : picture(backs.get((key.hashCode() & 0x7FFFFFFF) % backs.size()));
        Drawable cut = picture(mask);
        Drawable over = picture(upon);
        if (back == null && cut == null && over == null) return own;
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float side = size * scale;
        float at = (size - side) / 2f;
        c.drawBitmap(own, null, new RectF(at, at, at + side, at + side), p);
        if (cut != null) {
            // Where the mask is solid the icon is taken away.
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            c.drawBitmap(AppModel.render(cut, size), 0, 0, p);
        }
        if (back != null) {
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OVER));
            c.drawBitmap(AppModel.render(back, size), 0, 0, p);
        }
        p.setXfermode(null);
        if (over != null) c.drawBitmap(AppModel.render(over, size), 0, 0, p);
        return out;
    }

    /** The icon of an app in this style; the one it was given when the style has none for it. */
    Bitmap of(ComponentName cn, Drawable icon, Bitmap own, int size) {
        if (OWN.equals(which)) return own;
        try {
            return TONES.equals(which) ? tones(icon, own, size) : fromPack(cn, own, size);
        } catch (RuntimeException | OutOfMemoryError e) {
            return own;
        }
    }
}
