/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.Base64;

import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * The icons chosen by hand, one app at a time, whatever the style of all the others
 * ({@link IconStyle}): the app's own, two tones, any picture of a pack, or a picture of the user's.
 *
 * <p>Kept by the key an app has in the layout, so the copy of an app in a work profile has a
 * choice of its own, and an app that is installed again finds the one it had. A picture of the
 * user's is copied, small, among the launcher's own files: nothing is asked of the gallery later.
 */
public final class IconPicks {
    static final String OWN = "own";
    static final String TONES = "tones";
    private static final String PACK = "pack:";
    private static final String PICTURE = "picture:";

    /** Side of a picture of the user's as it is kept: larger than any icon on the home. */
    private static final int SIDE = 288;
    /** Pictures of the user's go in the file of the arrangement up to this many characters in all. */
    private static final int MOST_SAVED = 4 * 1024 * 1024;
    private static final Pattern PACK_FORM = Pattern.compile("pack:[A-Za-z0-9_.]+/[A-Za-z0-9_.$-]+");

    private IconPicks() {}

    private static SharedPreferences store(Context c) {
        return c.getApplicationContext().getSharedPreferences("icons", Context.MODE_PRIVATE);
    }

    /** What was chosen for this app, or null when it goes with all the others. */
    public static String get(Context c, String key) {
        return store(c).getString(key, null);
    }

    /** @param pick null to go with all the others again */
    public static void set(Context c, String key, String pick) {
        String before = get(c, key);
        if (pick == null) store(c).edit().remove(key).apply();
        else store(c).edit().putString(key, pick).apply();
        if (before != null && !before.equals(pick)) forget(c, before);
    }

    /** All go with the others again. */
    public static void clear(Context c) {
        store(c).edit().clear().apply();
        File[] all = folder(c).listFiles();
        if (all != null) for (File f : all) f.delete();
    }

    /** How many apps have an icon of their own choice, of the ones that are there. */
    public static int count(AppModel apps, Context c) {
        int n = 0;
        for (String key : store(c).getAll().keySet()) if (apps.get(key) != null) n++;
        return n;
    }

    /** Every app, the ones with an icon of their own choice first: a touch opens the choice of its icon. */
    public static void choose(final Context c, AppModel model, final Runnable changed) {
        final Map<String, ?> picks = store(c).getAll();
        Sheet s = new Sheet(c, c.getString(R.string.set_icon_single));
        for (int pass = 0; pass < 2; pass++) {
            for (final AppInfo a : model.all()) {
                if (picks.containsKey(a.key) != (pass == 0) || a.arriving) continue;
                s.choice(null, a.icon, a.label, null, pass == 0, () -> c.startActivity(IconActivity.of(c, a)));
            }
        }
        if (count(model, c) > 0) {
            s.key(c.getString(R.string.set_icon_single_reset), false, false,
                    () -> Sheet.confirm(c, c.getString(R.string.set_icon_single_reset),
                            c.getString(R.string.set_icon_single_reset_text),
                            c.getString(R.string.set_icon_single_reset), true, () -> {
                                clear(c);
                                model.reload();
                                changed.run();
                            }));
        }
        s.show();
    }

    static String pack(String pkg, String name) {
        return PACK + pkg + "/" + name;
    }

    /** The pack a choice is from, or null. */
    static String packOf(String pick) {
        return pick != null && pick.startsWith(PACK) ? pick.substring(PACK.length(), pick.indexOf('/')) : null;
    }

    /** Whether a choice has its picture from somewhere else than the app itself. */
    static boolean elsewhere(String pick) {
        return pick.startsWith(PACK) || isPicture(pick);
    }

    static boolean isPicture(String pick) {
        return pick != null && pick.startsWith(PICTURE);
    }

    // ---- pictures of the user's --------------------------------------------------------------

    private static File folder(Context c) {
        return new File(c.getFilesDir(), "icons");
    }

    private static File file(Context c, String pick) {
        return new File(folder(c), pick.substring(PICTURE.length()) + ".webp");
    }

    private static void forget(Context c, String pick) {
        if (isPicture(pick)) file(c, pick).delete();
    }

    /**
     * Copies a picture among the launcher's files, as small as an icon. Off the main thread: it may
     * be a large photograph, or come from a server.
     *
     * @return what to give to {@link #set}
     */
    static String keep(Context c, Uri from) throws IOException {
        Bitmap whole = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), from),
                (decoder, info, source) -> {
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    // Read no larger than needed: its short side as long as the icon's.
                    int w = Math.max(1, info.getSize().getWidth());
                    int h = Math.max(1, info.getSize().getHeight());
                    float by = SIDE / (float) Math.min(w, h);
                    if (by < 1f) {
                        decoder.setTargetSize(Math.max(SIDE, Math.round(w * by)), Math.max(SIDE, Math.round(h * by)));
                    }
                });
        return write(c, shaped(whole));
    }

    /**
     * A figure cut out of its ground is shown whole; a photograph is cut to its middle, with the
     * corners every icon has here.
     */
    private static Bitmap shaped(Bitmap from) {
        Bitmap out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float w = from.getWidth();
        float h = from.getHeight();
        if (clear(from)) {
            float by = SIDE / Math.max(w, h);
            float x = (SIDE - w * by) / 2f;
            float y = (SIDE - h * by) / 2f;
            c.drawBitmap(from, null, new RectF(x, y, x + w * by, y + h * by), p);
            return out;
        }
        float by = SIDE / Math.min(w, h);
        Matrix m = new Matrix();
        m.setScale(by, by);
        m.postTranslate((SIDE - w * by) / 2f, (SIDE - h * by) / 2f);
        BitmapShader shader = new BitmapShader(from, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(m);
        p.setShader(shader);
        c.drawRoundRect(new RectF(0, 0, SIDE, SIDE), SIDE * 0.17f, SIDE * 0.17f, p);
        return out;
    }

    /** Whether something of it is see-through: looked at in a few hundred places, corners included. */
    private static boolean clear(Bitmap b) {
        if (!b.hasAlpha()) return false;
        for (int i = 0; i <= 20; i++) {
            for (int j = 0; j <= 20; j++) {
                if (b.getPixel((b.getWidth() - 1) * i / 20, (b.getHeight() - 1) * j / 20) >>> 24 < 200) return true;
            }
        }
        return false;
    }

    private static String write(Context c, Bitmap b) throws IOException {
        File folder = folder(c);
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("no folder");
        // A new name each time: an icon is made again when its name changes.
        String pick = PICTURE + UUID.randomUUID();
        try (FileOutputStream out = new FileOutputStream(file(c, pick))) {
            if (!b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 92, out)) throw new IOException("not written");
        }
        return pick;
    }

    // ---- drawing them ------------------------------------------------------------------------

    /** What the choices themselves add to {@link IconStyle#signature}: the colours of the two tones, if any uses them. */
    static String signature(Context c) {
        return store(c).getAll().containsValue(TONES) ? "+" + IconStyle.signature(c, TONES, null) : "";
    }

    /** The choices as they stand now, for one reading of the apps. Off the main thread. */
    static final class Reading {
        private final Context context;
        private final Map<String, ?> all;
        private final HashMap<String, IconStyle> styles = new HashMap<>();

        Reading(Context c) {
            context = c;
            all = store(c).getAll();
        }

        private IconStyle style(String which) {
            IconStyle s = styles.get(which);
            if (s == null) styles.put(which, s = IconStyle.of(context, which));
            return s;
        }

        /**
         * What the icon of an app is to be drawn from: it changes whenever the icon does. Null
         * when the app goes with the others, also because the pack it was from has gone.
         */
        String source(String key) {
            Object v = all.get(key);
            if (!(v instanceof String)) return null;
            String pick = (String) v;
            String pack = packOf(pick);
            if (pack == null) return pick;
            String signature = style(pack).signature();
            return signature == null ? null : pick + "@" + signature;
        }

        /** @return null when it cannot be drawn any more: the app then goes with the others */
        Bitmap draw(String key, ComponentName cn, Drawable icon, Bitmap own, int size) {
            Object v = all.get(key);
            if (!(v instanceof String)) return null;
            String pick = (String) v;
            try {
                if (OWN.equals(pick)) return own;
                if (TONES.equals(pick)) return icon == null ? null : style(IconStyle.TONES).of(cn, icon, own, size);
                String pack = packOf(pick);
                if (pack != null) return style(pack).named(pick.substring(pick.indexOf('/') + 1), size);
                if (!isPicture(pick)) return null;
                return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file(context, pick)),
                        (decoder, info, source) -> {
                            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                            decoder.setTargetSize(size, size);
                        });
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                return null;
            }
        }
    }

    // ---- in the file of the arrangement ------------------------------------------------------

    public static JSONObject json(Context c) throws JSONException {
        JSONObject out = new JSONObject();
        int written = 0;
        for (Map.Entry<String, ?> e : store(c).getAll().entrySet()) {
            if (!(e.getValue() instanceof String)) continue;
            String pick = (String) e.getValue();
            if (isPicture(pick)) {
                String data = read(file(c, pick));
                if (data == null || (written += data.length()) > MOST_SAVED) continue;
                pick = PICTURE + data;
            }
            out.put(e.getKey(), pick);
        }
        return out;
    }

    private static String read(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[16384];
            int n;
            while ((n = in.read(part)) > 0) all.write(part, 0, n);
            return Base64.encodeToString(all.toByteArray(), Base64.NO_WRAP);
        } catch (IOException e) {
            return null;
        }
    }

    /** @param o what {@link #json} gave, or null from a file of an earlier launcher */
    public static void restore(Context c, JSONObject o) {
        clear(c);
        if (o == null) return;
        SharedPreferences.Editor e = store(c).edit();
        for (Iterator<String> keys = o.keys(); keys.hasNext(); ) {
            String key = keys.next();
            String pick = o.optString(key);
            if (isPicture(pick)) {
                // Only what can be read as a picture, drawn again and under a name of our own.
                try {
                    byte[] data = Base64.decode(pick.substring(PICTURE.length()), Base64.DEFAULT);
                    BitmapFactory.Options size = new BitmapFactory.Options();
                    size.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(data, 0, data.length, size);
                    if (size.outWidth != SIDE || size.outHeight != SIDE) continue;
                    Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length);
                    if (b != null) e.putString(key, write(c, b));
                } catch (IOException | RuntimeException x) {
                    // Without its picture the app goes with the others.
                }
            } else if (OWN.equals(pick) || TONES.equals(pick) || PACK_FORM.matcher(pick).matches()) {
                e.putString(key, pick);
            }
        }
        e.apply();
    }
}
