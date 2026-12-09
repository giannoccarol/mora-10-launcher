/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The arrangement of icons and folders on the home pages, saved as JSON in the app's files. */
public final class Layout {
    public static final class Item {
        /** App key, or "folder:<id>" for a folder. */
        public String key;
        /** Folder name; unused for apps. */
        public String title;
        /** Folder contents as app keys; null for an app. */
        public ArrayList<String> apps;

        public boolean isFolder() {
            return apps != null;
        }

        static Item app(String key) {
            Item i = new Item();
            i.key = key;
            return i;
        }
    }

    public final ArrayList<ArrayList<Item>> pages = new ArrayList<>();
    private int nextFolderId = 1;

    private static File file(Context c) {
        return new File(c.getFilesDir(), "layout.json");
    }

    public static Layout load(Context c) {
        Layout l = new Layout();
        File f = file(c);
        if (!f.exists()) return l;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) break;
                off += n;
            }
            JSONObject root = new JSONObject(new String(buf, 0, off, StandardCharsets.UTF_8));
            l.nextFolderId = root.optInt("nextFolderId", 1);
            JSONArray pages = root.getJSONArray("pages");
            for (int p = 0; p < pages.length(); p++) {
                JSONArray arr = pages.getJSONArray(p);
                ArrayList<Item> page = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    Item it = new Item();
                    it.key = o.getString("key");
                    if (o.has("apps")) {
                        it.title = o.optString("title", "");
                        it.apps = new ArrayList<>();
                        JSONArray apps = o.getJSONArray("apps");
                        for (int a = 0; a < apps.length(); a++) it.apps.add(apps.getString(a));
                    }
                    page.add(it);
                }
                l.pages.add(page);
            }
        } catch (IOException | JSONException e) {
            l.pages.clear();
        }
        return l;
    }

    public void save(Context c) {
        try {
            JSONObject root = new JSONObject();
            root.put("nextFolderId", nextFolderId);
            JSONArray pagesJson = new JSONArray();
            for (ArrayList<Item> page : pages) {
                JSONArray arr = new JSONArray();
                for (Item it : page) {
                    JSONObject o = new JSONObject();
                    o.put("key", it.key);
                    if (it.isFolder()) {
                        o.put("title", it.title == null ? "" : it.title);
                        JSONArray apps = new JSONArray();
                        for (String a : it.apps) apps.put(a);
                        o.put("apps", apps);
                    }
                    arr.put(o);
                }
                pagesJson.put(arr);
            }
            root.put("pages", pagesJson);
            File tmp = new File(c.getFilesDir(), "layout.json.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(file(c))) tmp.delete();
        } catch (IOException | JSONException e) {
            // The layout stays in memory; the next change tries again.
        }
    }

    /**
     * Brings the saved layout in line with what is installed: drops apps that are gone or hidden,
     * appends new ones, removes empty folders and pages, and moves overflow to the next page.
     *
     * @return true when something changed
     */
    public boolean reconcile(List<AppInfo> installed, Set<String> hidden, int capacity) {
        boolean changed = false;
        HashSet<String> present = new HashSet<>();
        for (AppInfo a : installed) {
            if (!hidden.contains(a.key)) present.add(a.key);
        }
        HashSet<String> placed = new HashSet<>();
        for (ArrayList<Item> page : pages) {
            for (int i = page.size() - 1; i >= 0; i--) {
                Item it = page.get(i);
                if (it.isFolder()) {
                    for (int k = it.apps.size() - 1; k >= 0; k--) {
                        String key = it.apps.get(k);
                        if (!present.contains(key) || !placed.add(key)) {
                            it.apps.remove(k);
                            changed = true;
                        }
                    }
                    if (it.apps.isEmpty()) {
                        page.remove(i);
                        changed = true;
                    } else if (it.apps.size() == 1) {
                        page.set(i, Item.app(it.apps.get(0)));
                        changed = true;
                    }
                } else if (!present.contains(it.key) || !placed.add(it.key)) {
                    page.remove(i);
                    changed = true;
                }
            }
        }
        for (AppInfo a : installed) {
            if (present.contains(a.key) && !placed.contains(a.key)) {
                append(Item.app(a.key), capacity);
                placed.add(a.key);
                changed = true;
            }
        }
        return normalize(capacity) || changed;
    }

    /** Removes empty pages (keeping one) and spills pages that hold more than they can show. */
    public boolean normalize(int capacity) {
        boolean changed = false;
        for (int p = 0; p < pages.size(); p++) {
            ArrayList<Item> page = pages.get(p);
            while (page.size() > capacity) {
                if (p + 1 >= pages.size()) pages.add(new ArrayList<>());
                pages.get(p + 1).add(0, page.remove(page.size() - 1));
                changed = true;
            }
        }
        for (int p = pages.size() - 1; p >= 0; p--) {
            if (pages.get(p).isEmpty() && pages.size() > 1) {
                pages.remove(p);
                changed = true;
            }
        }
        if (pages.isEmpty()) {
            pages.add(new ArrayList<>());
            changed = true;
        }
        return changed;
    }

    private void append(Item it, int capacity) {
        if (pages.isEmpty() || pages.get(pages.size() - 1).size() >= capacity) pages.add(new ArrayList<>());
        pages.get(pages.size() - 1).add(it);
    }

    public int pageOf(Item it) {
        for (int p = 0; p < pages.size(); p++) {
            if (pages.get(p).contains(it)) return p;
        }
        return -1;
    }

    public void remove(Item it) {
        for (ArrayList<Item> page : pages) {
            if (page.remove(it)) return;
        }
    }

    /** Moves an item to a position on a page; the page is created when it does not exist yet. */
    public void move(Item it, int page, int index) {
        remove(it);
        while (page >= pages.size()) pages.add(new ArrayList<>());
        ArrayList<Item> target = pages.get(page);
        target.add(Math.max(0, Math.min(index, target.size())), it);
    }

    /** Drops an app onto another item: makes a folder from two apps, or adds to an existing folder. */
    public Item combine(Item dragged, Item target, String defaultTitle) {
        if (dragged.isFolder() || dragged == target) return null;
        remove(dragged);
        if (target.isFolder()) {
            target.apps.add(dragged.key);
            return target;
        }
        Item folder = new Item();
        folder.key = "folder:" + (nextFolderId++);
        folder.title = defaultTitle;
        folder.apps = new ArrayList<>();
        folder.apps.add(target.key);
        folder.apps.add(dragged.key);
        for (ArrayList<Item> page : pages) {
            int i = page.indexOf(target);
            if (i >= 0) {
                page.set(i, folder);
                return folder;
            }
        }
        return null;
    }

    /** Takes an app out of a folder and puts it on the given page. */
    public Item takeOut(Item folder, String appKey, int page, int index) {
        if (!folder.isFolder() || !folder.apps.remove(appKey)) return null;
        Item it = Item.app(appKey);
        while (page >= pages.size()) pages.add(new ArrayList<>());
        ArrayList<Item> target = pages.get(page);
        target.add(Math.max(0, Math.min(index, target.size())), it);
        if (folder.apps.size() == 1) {
            for (ArrayList<Item> pg : pages) {
                int i = pg.indexOf(folder);
                if (i >= 0) {
                    pg.set(i, Item.app(folder.apps.get(0)));
                    break;
                }
            }
        } else if (folder.apps.isEmpty()) {
            remove(folder);
        }
        return it;
    }
}
