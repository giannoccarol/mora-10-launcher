/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.LruCache;

import io.github.giannoccarol.mora10.App;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * The pictures that messages and notifications carry, kept small after the notification is gone:
 * the one a notification shows large, and those sent in a conversation when the app hands them to
 * the notification. They stay in the launcher's private storage, outside its backup, take no more
 * than a fixed room, and go when their rows do.
 *
 * Asked for on the main thread; read and written on the worker thread.
 */
public final class Pictures {
    private static final int SIDE = 720;
    /** The most these files may take together; past it the oldest go. */
    private static final long ROOM = 60L * 1024 * 1024;

    private final Context context;
    private final File dir;
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap b) {
            return b.getByteCount();
        }
    };
    private final HashSet<String> asked = new HashSet<>();
    private final HashSet<String> missing = new HashSet<>();
    private final ArrayList<Runnable> listeners = new ArrayList<>();
    private boolean telling;

    Pictures(Context c) {
        context = c;
        dir = new File(c.getNoBackupFilesDir(), "hub/pictures");
    }

    public void addListener(Runnable r) {
        listeners.add(r);
    }

    public void removeListener(Runnable r) {
        listeners.remove(r);
    }

    static String name(String key) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder("p");
            for (int i = 0; i < 10; i++) b.append(String.format("%02x", d[i]));
            return b.append(".jpg").toString();
        } catch (NoSuchAlgorithmException e) {
            return "p" + Integer.toHexString(key.hashCode()) + ".jpg";
        }
    }

    /** Keeps a picture the notification holds in memory; says which file it goes to. */
    String keep(String key, final Bitmap picture) {
        if (key == null || picture == null) return null;
        final String name = name(key);
        App.IO.execute(() -> {
            File f = new File(dir, name);
            if (f.exists()) return;
            Bitmap small = fit(picture);
            if (small != null && write(f, small)) arrived(name, small);
        });
        return name;
    }

    /**
     * Keeps a picture the app points to. The system lets a notification listener read it while
     * the notification is posted, so it is read at once.
     */
    String keep(String key, final Uri data) {
        if (key == null || data == null) return null;
        final String name = name(key);
        App.IO.execute(() -> {
            File f = new File(dir, name);
            if (f.exists()) return;
            Bitmap small = null;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                try (InputStream in = context.getContentResolver().openInputStream(data)) {
                    BitmapFactory.decodeStream(in, null, o);
                }
                int sample = 1;
                while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= SIDE) sample *= 2;
                o = new BitmapFactory.Options();
                o.inSampleSize = sample;
                try (InputStream in = context.getContentResolver().openInputStream(data)) {
                    Bitmap read = BitmapFactory.decodeStream(in, null, o);
                    small = read == null ? null : fit(read);
                }
            } catch (IOException | RuntimeException | OutOfMemoryError ignored) {
                // Not readable from here: the message keeps its words.
            }
            if (small != null && write(f, small)) arrived(name, small);
        });
        return name;
    }

    private void arrived(final String name, final Bitmap b) {
        App.MAIN.post(() -> {
            missing.remove(name);
            cache.put(name, b);
            tell();
        });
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

    /** Removes the files nothing points to any more, then the oldest while they take too much room. Worker thread. */
    void sweep(Set<String> used) {
        File[] files = dir.listFiles();
        if (files == null) return;
        ArrayList<File> kept = new ArrayList<>();
        long total = 0;
        for (File f : files) {
            if (!used.contains(f.getName())) {
                f.delete();
            } else {
                kept.add(f);
                total += f.length();
            }
        }
        if (total <= ROOM) return;
        File[] byAge = kept.toArray(new File[0]);
        Arrays.sort(byAge, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File f : byAge) {
            if (total <= ROOM) break;
            total -= f.length();
            f.delete();
        }
    }

    void clear() {
        App.IO.execute(() -> sweep(new HashSet<>()));
        cache.evictAll();
        missing.clear();
    }

    private static Bitmap fit(Bitmap b) {
        try {
            int w = b.getWidth();
            int h = b.getHeight();
            if (w <= 0 || h <= 0) return null;
            float scale = Math.min(1f, SIDE / (float) Math.max(w, h));
            if (scale >= 1f) return b.getConfig() == Bitmap.Config.HARDWARE ? b.copy(Bitmap.Config.ARGB_8888, false) : b;
            Bitmap soft = b.getConfig() == Bitmap.Config.HARDWARE ? b.copy(Bitmap.Config.ARGB_8888, false) : b;
            return Bitmap.createScaledBitmap(soft, Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)),
                    true);
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    private boolean write(File f, Bitmap b) {
        if (!dir.isDirectory() && !dir.mkdirs()) return false;
        File tmp = new File(dir, f.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            b.compress(Bitmap.CompressFormat.JPEG, 86, out);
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
