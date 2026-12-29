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

    /** Where an app that is not here was in an arrangement brought back from a file. */
    private static final class Awaited {
        String key;
        int page;
        int index;
        /** The folder it was in: its key and name, and the apps it was with. */
        String folder;
        String title;
        ArrayList<String> mates;
    }

    /**
     * The apps that a restored arrangement has a place for and this phone does not have yet: each
     * goes there when it is installed, whenever that is. Only a restored arrangement has any: an
     * app that is uninstalled gives its place up.
     */
    private final ArrayList<Awaited> awaited = new ArrayList<>();
    /** The file was written by a restore and not looked at yet: what is missing now is waited for. */
    private boolean restored;

    private static File file(Context c) {
        return new File(c.getFilesDir(), "layout.json");
    }

    public static Layout load(Context c) {
        File f = file(c);
        if (!f.exists()) return new Layout();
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
            return new Layout();
        }
    }

    private static Layout read(JSONObject root) throws JSONException {
        Layout l = new Layout();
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
            if (l.wide != null) read(l.wide);
        }
        l.restored = root.optBoolean("restored", false);
        JSONArray later = root.optJSONArray("awaited");
        for (int i = 0; later != null && i < later.length(); i++) l.awaited.add(awaited(later.getJSONObject(i)));
        return l;
    }

    /** Stops with an exception at an arrangement that cannot be read. */
    public static void check(JSONObject saved) throws JSONException {
        read(saved);
    }

    /**
     * Puts an arrangement from a file in the place of the present one. The home reads it when it
     * is made again, and keeps the places of the apps that are not here.
     */
    public static void restore(Context c, JSONObject saved) {
        try {
            Layout l = read(saved);
            l.restored = true;
            if (l.wide != null) {
                // Saved on a screen that had the pages cut: brought back as they are when whole.
                l.pages.clear();
                l.pages.addAll(read(l.wide));
                l.fitted = l.wideFitted;
                l.heads = null;
                l.wide = null;
            }
            l.save(c);
        } catch (JSONException e) {
            // Looked at before (check): the present one stays.
        }
    }

    private static Awaited awaited(JSONObject o) throws JSONException {
        Awaited w = new Awaited();
        w.key = o.getString("key");
        w.page = o.optInt("page", 0);
        w.index = o.optInt("index", 0);
        if (o.has("folder")) {
            w.folder = o.getString("folder");
            w.title = o.optString("title", "");
            w.mates = new ArrayList<>();
            JSONArray mates = o.getJSONArray("mates");
            for (int i = 0; i < mates.length(); i++) w.mates.add(mates.getString(i));
        }
        return w;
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

    /** All there is to know about the arrangement, as it is saved. */
    public JSONObject json() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("nextFolderId", nextFolderId);
        root.put("pages", write());
        root.put("fitted", fitted);
        if (heads != null) {
            JSONObject before = new JSONObject().put("fitted", wideFitted).put("heads", new JSONArray(heads));
            if (wide != null) before.put("pages", wide);
            root.put("wide", before);
        }
        if (restored) root.put("restored", true);
        if (!awaited.isEmpty()) {
            JSONArray later = new JSONArray();
            for (Awaited w : awaited) {
                JSONObject o = new JSONObject().put("key", w.key).put("page", w.page).put("index", w.index);
                if (w.folder != null) {
                    o.put("folder", w.folder).put("title", w.title).put("mates", new JSONArray(w.mates));
                }
                later.put(o);
            }
            root.put("awaited", later);
        }
        return root;
    }

    public void save(Context c) {
        try {
            JSONObject root = json();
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
     * appends new ones, removes empty folders and pages, and moves overflow to the next page. An
     * app that was being installed takes the place its entry had, and one that a restored
     * arrangement has a place for goes there.
     *
     * @return true when something changed
     */
    public boolean reconcile(List<AppInfo> installed, Set<String> hidden, int capacity) {
        HashSet<String> present = new HashSet<>();
        for (AppInfo a : installed) {
            if (!hidden.contains(a.key)) present.add(a.key);
        }
        boolean changed = settle(installed);
        if (restored) {
            restored = false;
            changed = true;
            missing(present);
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
        for (int i = 0; i < awaited.size(); i++) {
            Awaited w = awaited.get(i);
            for (AppInfo a : installed) {
                if (!present.contains(a.key) || !(a.key.equals(w.key)
                        || a.arriving && a.owner.equals(ownerOf(w.key)))) {
                    continue;
                }
                // It is here, or on its way. Placed already means that it came by another road.
                if (placed.add(a.key)) put(w, a.key);
                awaited.remove(i--);
                changed = true;
                break;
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

    /** An app that was being installed is there now: it takes the place of the entry that stood for it. */
    private boolean settle(List<AppInfo> installed) {
        boolean changed = false;
        for (ArrayList<Item> page : pages) {
            for (Item it : page) {
                if (it.isFolder()) {
                    for (int k = 0; k < it.apps.size(); k++) {
                        String now = arrived(it.apps.get(k), installed);
                        if (now == null) continue;
                        it.apps.set(k, now);
                        changed = true;
                    }
                } else {
                    String now = arrived(it.key, installed);
                    if (now == null) continue;
                    if (heads != null && heads.remove(it.key)) heads.add(now);
                    it.key = now;
                    changed = true;
                }
            }
        }
        return changed;
    }

    /** The key of the app that an entry stood for while it was being installed, once it is there. */
    private static String arrived(String key, List<AppInfo> installed) {
        if (!key.startsWith(AppInfo.ARRIVING)) return null;
        String owner = key.substring(AppInfo.ARRIVING.length());
        for (AppInfo a : installed) if (!a.arriving && a.shortcut == null && a.owner.equals(owner)) return a.key;
        return null;
    }

    /** The package, in its profile, of the app a key belongs to. */
    private static String ownerOf(String key) {
        int slash = key.indexOf('/');
        int serial = key.lastIndexOf('#');
        return (slash < 0 ? key : key.substring(0, slash)) + (serial > slash ? key.substring(serial) : "");
    }

    /** Writes down the place of everything in a restored arrangement that is not here. */
    private void missing(Set<String> present) {
        for (int p = 0; p < pages.size(); p++) {
            for (int i = 0; i < pages.get(p).size(); i++) {
                Item it = pages.get(p).get(i);
                if (!it.isFolder()) {
                    // A shortcut is not installed: its app has to ask for it again.
                    if (!present.contains(it.key) && !it.key.contains(":")) awaited.add(place(it.key, p, i));
                    continue;
                }
                for (String key : it.apps) {
                    if (present.contains(key) || key.contains(":")) continue;
                    Awaited w = place(key, p, i);
                    w.folder = it.key;
                    w.title = it.title == null ? "" : it.title;
                    w.mates = new ArrayList<>(it.apps);
                    awaited.add(w);
                }
            }
        }
    }

    /** Whether an entry of the home was in the folder that an awaited app was in, or is on its way there. */
    private static boolean with(Awaited w, String key) {
        if (w.mates.contains(key)) return true;
        if (!key.startsWith(AppInfo.ARRIVING)) return false;
        String owner = key.substring(AppInfo.ARRIVING.length());
        for (String m : w.mates) if (ownerOf(m).equals(owner)) return true;
        return false;
    }

    /** Where it goes among the apps of its folder: after the ones that were before it. */
    private static int after(Awaited w, List<String> apps) {
        int mine = w.mates.indexOf(w.key);
        int at = mine < 0 ? apps.size() : 0;
        for (int i = 0; i < apps.size() && mine >= 0; i++) {
            int his = w.mates.indexOf(apps.get(i));
            if (his >= 0 && his < mine) at = i + 1;
        }
        return at;
    }

    private static Awaited place(String key, int page, int index) {
        Awaited w = new Awaited();
        w.key = key;
        w.page = page;
        w.index = index;
        return w;
    }

    /** Puts an app where a restored arrangement had it: in its folder, which is made again if need be. */
    private void put(Awaited w, String key) {
        if (w.folder != null) {
            for (ArrayList<Item> page : pages) {
                for (Item it : page) {
                    if (it.isFolder() && it.key.equals(w.folder)) {
                        it.apps.add(after(w, it.apps), key);
                        return;
                    }
                }
            }
            // With one app left it was no folder any more: it is one again with the second.
            for (ArrayList<Item> page : pages) {
                for (int i = 0; i < page.size(); i++) {
                    Item it = page.get(i);
                    if (it.isFolder() || !with(w, it.key)) continue;
                    Item folder = new Item();
                    folder.key = w.folder;
                    folder.title = w.title;
                    folder.apps = new ArrayList<>();
                    folder.apps.add(it.key);
                    folder.apps.add(after(w, folder.apps), key);
                    page.set(i, folder);
                    return;
                }
            }
        }
        if (w.page >= pages.size()) pages.add(new ArrayList<>());
        ArrayList<Item> page = pages.get(Math.min(w.page, pages.size() - 1));
        page.add(Math.min(w.index, page.size()), Item.app(key));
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

    /** Moves an app to the place another one has in the same folder; those in between make room. */
    public boolean moveInside(Item folder, String appKey, String placeOf) {
        if (!folder.isFolder()) return false;
        int from = folder.apps.indexOf(appKey);
        int to = folder.apps.indexOf(placeOf);
        if (from < 0 || to < 0 || from == to) return false;
        edited();
        folder.apps.remove(from);
        folder.apps.add(to, appKey);
        return true;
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
