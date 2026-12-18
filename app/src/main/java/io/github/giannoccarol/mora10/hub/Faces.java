/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.util.LruCache;

import io.github.giannoccarol.mora10.App;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * The pictures of the people who write: taken from what a notification carries (the conversation's
 * own icon, the sender's, the large icon) and kept as small files after the notification is gone.
 * They stay in the launcher's private storage, outside its backup, and go when their rows do.
 *
 * Asked for on the main thread; read and written on the worker thread.
 */
public final class Faces {
    private static final int SIZE = 144;

    private final Context context;
    private final File dir;
    private final LruCache<String, Bitmap> cache = new LruCache<>(120);
    private final HashSet<String> asked = new HashSet<>();
    private final HashSet<String> missing = new HashSet<>();
    /** Check sums of what was written in this run, so the same picture is not written again. */
    private final HashMap<String, Long> written = new HashMap<>();
    private final ArrayList<Runnable> listeners = new ArrayList<>();
    private boolean telling;

    Faces(Context c) {
        context = c;
        dir = new File(c.getNoBackupFilesDir(), "hub/faces");
    }

    /** Told when a picture that was asked for has been read, or a new one written. */
    public void addListener(Runnable r) {
        listeners.add(r);
    }

    public void removeListener(Runnable r) {
        listeners.remove(r);
    }

    /** The file a picture for this key is kept in. */
    static String name(String key) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder("f");
            for (int i = 0; i < 10; i++) b.append(String.format("%02x", d[i]));
            return b.append(".png").toString();
        } catch (NoSuchAlgorithmException e) {
            return "f" + Integer.toHexString(key.hashCode()) + ".png";
        }
    }

    /**
     * Keeps the picture for a key and says which file it goes to; null when there is no picture.
     * The conversation's own icon is tried first (it needs the launcher to be the home app), then
     * the icon given.
     */
    String keep(String key, final ShortcutInfo shortcut, final Icon icon) {
        if (key == null || (shortcut == null && icon == null)) return null;
        final String name = name(key);
        App.IO.execute(() -> {
            Drawable d = null;
            if (shortcut != null) {
                try {
                    LauncherApps la = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
                    if (la != null && la.hasShortcutHostPermission()) d = la.getShortcutIconDrawable(shortcut, 0);
                } catch (RuntimeException ignored) {
                    // Not the home app, or the shortcut went away.
                }
            }
            if (d == null && icon != null) {
                try {
                    d = icon.loadDrawable(context);
                } catch (RuntimeException ignored) {
                    // An icon of the other app that cannot be read from here.
                }
            }
            if (d == null) return;
            final Bitmap b = render(d);
            if (b == null) return;
            long sum = sum(b);
            Long before = written.get(name);
            File f = new File(dir, name);
            if (before != null && before == sum && f.exists()) return;
            if (!write(f, b)) return;
            written.put(name, sum);
            App.MAIN.post(() -> {
                missing.remove(name);
                cache.put(name, b);
                tell();
            });
        });
        return name;
    }

    /** The picture, or null while it is being read (listeners hear when it is there) or if there is none. */
    public Bitmap get(final String name) {
        if (name == null) return null;
        Bitmap b = cache.get(name);
        if (b != null || missing.contains(name) || !asked.add(name)) return b;
        App.IO.execute(() -> {
            Bitmap read = null;
            try {
                read = BitmapFactory.decodeFile(new File(dir, name).getPath());
            } catch (RuntimeException | OutOfMemoryError ignored) {
                // Treated as not there.
            }
            final Bitmap got = read;
            App.MAIN.post(() -> {
                asked.remove(name);
                if (got == null) {
                    // It may still be on its way: a picture being written says so itself.
                    missing.add(name);
                } else {
                    cache.put(name, got);
                    tell();
                }
            });
        });
        return null;
    }

    private void tell() {
        if (telling) return;
        telling = true;
        App.MAIN.post(() -> {
            telling = false;
            for (Runnable r : new ArrayList<>(listeners)) r.run();
        });
    }

    /** Removes the files no row or message points to any more. Worker thread. */
    void sweep(Set<String> used) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (!used.contains(f.getName())) f.delete();
        }
    }

    void clear() {
        App.IO.execute(() -> sweep(new HashSet<>()));
        cache.evictAll();
        missing.clear();
    }

    /** The middle square of the picture, at the size the Hub keeps. */
    private static Bitmap render(Drawable d) {
        try {
            int w = d.getIntrinsicWidth();
            int h = d.getIntrinsicHeight();
            if (w <= 0 || h <= 0) w = h = SIZE;
            float scale = SIZE / (float) Math.min(w, h);
            int dw = Math.round(w * scale);
            int dh = Math.round(h * scale);
            Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            d.setBounds((SIZE - dw) / 2, (SIZE - dh) / 2, (SIZE - dw) / 2 + dw, (SIZE - dh) / 2 + dh);
            d.draw(c);
            return b;
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    private static long sum(Bitmap b) {
        ByteBuffer buf = ByteBuffer.allocate(b.getByteCount());
        b.copyPixelsToBuffer(buf);
        CRC32 crc = new CRC32();
        crc.update(buf.array());
        return crc.getValue();
    }

    private boolean write(File f, Bitmap b) {
        if (!dir.isDirectory() && !dir.mkdirs()) return false;
        File tmp = new File(dir, f.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            tmp.delete();
            return false;
        }
        if (!tmp.renameTo(f)) {
            tmp.delete();
            return false;
        }
        return true;
    }
}
