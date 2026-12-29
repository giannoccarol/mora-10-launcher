/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;

/** The widgets on the widget page, in order, saved as JSON in the app's files. */
public final class WidgetModel {
    /** The page is four columns wide: a widget takes half of it or all of it. */
    public static final int COLS = 4;

    public static final class Item {
        /** One of the launcher's own ("mora:clock"), or "android" for a widget of another app. */
        public String kind;
        /** For a widget of another app, the id the system knows it by; for one of ours, a number of its own. */
        public int id;
        /** For a widget of another app, its provider, as "package/class". */
        public String provider = "";
        public int w = COLS;
        public int h = 2;
        /** What the widget was set to: for a clock, its style and second city. */
        public String conf = "";

        public boolean own() {
            return !"android".equals(kind);
        }
    }

    public final ArrayList<Item> items = new ArrayList<>();
    private int nextId = 1;

    private static File file(Context c) {
        return new File(c.getFilesDir(), "widgets.json");
    }

    public static WidgetModel load(Context c) {
        File f = file(c);
        if (!f.exists()) return new WidgetModel();
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) break;
                off += n;
            }
            return read(new JSONObject(new String(buf, 0, off, StandardCharsets.UTF_8)));
        } catch (IOException | JSONException e) {
            return new WidgetModel();
        }
    }

    private static WidgetModel read(JSONObject root) throws JSONException {
        WidgetModel m = new WidgetModel();
        m.nextId = root.optInt("nextId", 1);
        JSONArray arr = root.getJSONArray("widgets");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Item it = new Item();
            it.kind = o.getString("kind");
            it.id = o.optInt("id", 0);
            it.provider = o.optString("provider", "");
            it.w = o.optInt("w", COLS) >= COLS ? COLS : COLS / 2;
            it.h = Math.max(1, Math.min(8, o.optInt("h", 2)));
            it.conf = o.optString("conf", "");
            // One of the launcher's own that is no longer made (the Hub's, until 0.8.1) leaves its place.
            if (it.own() && !Arrays.asList(MoraWidget.KINDS).contains(it.kind)) continue;
            m.items.add(it);
        }
        return m;
    }

    /**
     * Puts the widgets of a file in the place of the present ones. A widget of another app is
     * tied to this phone by the system: one that is on the page now is kept, where the file has
     * it or after the others; one that is only in the file cannot be brought back.
     */
    public static void restore(Context c, JSONObject saved) {
        if (saved == null) return;
        try {
            WidgetModel now = load(c);
            WidgetModel next = read(saved);
            for (int i = next.items.size() - 1; i >= 0; i--) {
                Item it = next.items.get(i);
                if (it.own()) continue;
                Item here = null;
                for (Item n : now.items) if (!n.own() && n.id == it.id && n.provider.equals(it.provider)) here = n;
                if (here == null) next.items.remove(i);
                else now.items.remove(here);
            }
            for (Item n : now.items) if (!n.own()) next.items.add(n);
            next.nextId = Math.max(next.nextId, now.nextId);
            next.save(c);
        } catch (JSONException e) {
            // The page stays as it is.
        }
    }

    /** The page as it is saved. */
    public JSONObject json() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("nextId", nextId);
        JSONArray arr = new JSONArray();
        for (Item it : items) {
            JSONObject o = new JSONObject();
            o.put("kind", it.kind);
            o.put("id", it.id);
            o.put("provider", it.provider);
            o.put("w", it.w);
            o.put("h", it.h);
            o.put("conf", it.conf);
            arr.put(o);
        }
        root.put("widgets", arr);
        return root;
    }

    public void save(Context c) {
        try {
            JSONObject root = json();
            File tmp = new File(c.getFilesDir(), "widgets.json.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(file(c))) tmp.delete();
        } catch (IOException | JSONException e) {
            // The page stays as it is in memory; the next change tries again.
        }
    }

    /** A number for one of the launcher's own widgets, to tell two of a kind apart. */
    public int newId() {
        return nextId++;
    }
}
