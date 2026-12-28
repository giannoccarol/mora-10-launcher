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

/**
 * The arrangement of icons and folders on the home pages, saved as JSON in the app's files.
 *
 * <p>A page holds as many entries as the grid has places, and that number changes: the phone is
 * turned on its side, another grid is chosen. A page that holds more than fits gives the rest
 * to the next one; that alone would leave the pages cut short for good once the screen is tall
 * again. So the layout remembers what a page held when it was last fitted, and keeps the pages
 * as they were before they were cut: back on the tall screen they are those pages again. When
 * something was rearranged meanwhile they are made anew from what is there, each entry that
 * began a page before the cut beginning one again ({@link #fit}).
 */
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
    /** What a page held when the pages were last fitted to the screen; 0 when the file does not say. */
    private int fitted;
    /**
     * While a smaller grid has the pages cut: the entries that began a page before the cut
     * (null when not cut), what a page held then, and the pages as they were, for as long as
     * nothing is rearranged (null after that).
     */
    private HashSet<String> heads;
    private int wideFitted;
    private JSONArray wide;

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
            l.pages.addAll(read(root.getJSONArray("pages")));
            l.fitted = root.optInt("fitted", 0);
            JSONObject before = root.optJSONObject("wide");
            if (before != null) {
                l.wideFitted = before.getInt("fitted");
                l.heads = new HashSet<>();
                JSONArray heads = before.getJSONArray("heads");
                for (int i = 0; i < heads.length(); i++) l.heads.add(heads.getString(i));
                l.wide = before.optJSONArray("pages");
            }
        } catch (IOException | JSONException e) {
            l.pages.clear();
            l.heads = null;
            l.wide = null;
        }
        return l;
    }

    private static ArrayList<ArrayList<Item>> read(JSONArray pages) throws JSONException {
        ArrayList<ArrayList<Item>> out = new ArrayList<>();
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
            out.add(page);
        }
        return out;
    }

    private JSONArray write() throws JSONException {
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
        return pagesJson;
    }

    public void save(Context c) {
        try {
            JSONObject root = new JSONObject();
            root.put("nextFolderId", nextFolderId);
            root.put("pages", write());
            root.put("fitted", fitted);
            if (heads != null) {
                JSONObject before = new JSONObject().put("fitted", wideFitted).put("heads", new JSONArray(heads));
                if (wide != null) before.put("pages", wide);
                root.put("wide", before);
            }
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
     * The user arranged something (an icon moved, a folder made, taken apart or named): what
     * the pages were before a smaller grid cut them is no longer what they would want back.
     * Where a page began is still remembered.
     */
    public void edited() {
        wide = null;
    }

    /**
     * Fits the pages to what a page holds now. With less room a page gives what does not fit to
     * the next; with more, the pages that had been cut for less are whole again: exactly as
     * they were when nothing was arranged meanwhile; else made anew from the entries as they
     * stand, a page beginning where one began before the cut. Pages cut before this was kept
     * track of (or by a smaller grid chosen in the settings long ago) are joined where one was
     * full and the next went on from it.
     *
     * @param cols the columns of the grid, to tell a page cut at a row's end in a file that
     *     does not say what it was fitted to
     * @return true when something changed
     */
    public boolean fit(int capacity, int cols) {
        boolean changed = false;
        if (fitted <= 0) {
            // Said once and written down: a later arrangement must not be taken for a cut.
            fitted = guess(capacity, cols);
            changed = true;
        }
        if (capacity < fitted && heads == null) {
            // The first cut: what began a page, and the pages themselves, are kept.
            heads = new HashSet<>();
            for (int p = 1; p < pages.size(); p++) if (!pages.get(p).isEmpty()) heads.add(pages.get(p).get(0).key);
            wideFitted = fitted;
            try {
                wide = write();
            } catch (JSONException e) {
                wide = null;
            }
            changed = true;
        } else if (capacity > fitted) {
            boolean whole = false;
            if (wide != null && capacity >= wideFitted) {
                try {
                    ArrayList<ArrayList<Item>> were = read(wide);
                    pages.clear();
                    pages.addAll(were);
                    whole = true;
                } catch (JSONException e) {
                    // Made anew below.
                }
            }
            if (whole) {
                if (capacity > wideFitted) join(wideFitted, capacity);
            } else if (heads != null) {
                flow(capacity);
            } else {
                join(fitted, capacity);
            }
            changed = true;
        }
        if (heads != null && capacity >= wideFitted) {
            heads = null;
            wide = null;
            wideFitted = 0;
            changed = true;
        }
        if (fitted != capacity) {
            fitted = capacity;
            changed = true;
        }
        return normalize(capacity) || changed;
    }

    /**
     * What a page held when a file that does not say so was written: less than now when the
     * pages look cut, that is when they hold the same number of whole rows, short of a page.
     */
    private int guess(int capacity, int cols) {
        int most = 0;
        int with = 0;
        for (int p = 0; p < pages.size() - 1; p++) {
            int n = pages.get(p).size();
            if (n > most) {
                most = n;
                with = 1;
            } else if (n == most) {
                with++;
            }
        }
        boolean cut = most > 0 && most < capacity && most % Math.max(1, cols) == 0
                && (with == pages.size() - 1 || with >= 2) && pages.get(pages.size() - 1).size() <= most;
        return cut ? most : capacity;
    }

    /** Makes the pages anew from the entries in their order: a page ends when it is full, or where one began before the cut. */
    private void flow(int capacity) {
        ArrayList<ArrayList<Item>> out = new ArrayList<>();
        ArrayList<Item> now = new ArrayList<>();
        for (ArrayList<Item> page : pages) {
            for (Item it : page) {
                if (!now.isEmpty() && (now.size() >= capacity || heads.contains(it.key))) {
                    out.add(now);
                    now = new ArrayList<>();
                }
                now.add(it);
            }
        }
        if (!now.isEmpty()) out.add(now);
        pages.clear();
        pages.addAll(out);
    }

    /** Joins each page that was full with the one after it, and fills the pages anew. */
    private void join(int was, int capacity) {
        ArrayList<ArrayList<Item>> out = new ArrayList<>();
        ArrayList<Item> run = new ArrayList<>();
        for (int p = 0; p <= pages.size(); p++) {
            ArrayList<Item> page = p < pages.size() ? pages.get(p) : null;
            if (page != null) run.addAll(page);
            // A page that was not full ends there: what follows it was put on a page of its own.
            if (page == null || page.size() < was) {
                for (int i = 0; i < run.size(); i += capacity) {
                    out.add(new ArrayList<>(run.subList(i, Math.min(run.size(), i + capacity))));
                }
                run = new ArrayList<>();
            }
        }
        pages.clear();
        pages.addAll(out);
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
        edited();
        // Put somewhere by hand, it no longer says where a page began.
        if (heads != null) heads.remove(it.key);
        remove(it);
        while (page >= pages.size()) pages.add(new ArrayList<>());
        ArrayList<Item> target = pages.get(page);
        target.add(Math.max(0, Math.min(index, target.size())), it);
    }

    /** Drops an app onto another item: makes a folder from two apps, or adds to an existing folder. */
    public Item combine(Item dragged, Item target, String defaultTitle) {
        if (dragged.isFolder() || dragged == target) return null;
        edited();
        if (heads != null) heads.remove(dragged.key);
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
        // The folder stands where its first app stood: at the head of a page, if that was one.
        if (heads != null && heads.remove(target.key)) heads.add(folder.key);
        for (ArrayList<Item> page : pages) {
            int i = page.indexOf(target);
            if (i >= 0) {
                page.set(i, folder);
                return folder;
            }
        }
        return null;
    }

    /**
     * Empties a folder into another, after what that one holds, and takes the empty one away. The
     * folder that stays keeps its place and its name.
     */
    public void merge(Item dragged, Item target) {
        if (!dragged.isFolder() || !target.isFolder() || dragged == target) return;
        edited();
        if (heads != null) heads.remove(dragged.key);
        remove(dragged);
        for (String key : dragged.apps) if (!target.apps.contains(key)) target.apps.add(key);
    }

    /** Takes an app out of a folder and puts it on the given page. */
    public Item takeOut(Item folder, String appKey, int page, int index) {
        if (!folder.isFolder() || !folder.apps.remove(appKey)) return null;
        edited();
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
