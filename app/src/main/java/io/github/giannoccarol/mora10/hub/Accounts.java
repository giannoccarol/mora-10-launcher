/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.apps.AppModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/**
 * The Hub's accounts: the whole Hub, plain notifications, text messages, calls, and one account
 * for every messaging, mail or social app that has written to the Hub.
 */
public final class Accounts {
    private Accounts() {}

    public static final int ALL = 0;
    public static final int UNREAD = 1;
    public static final int NOTIFICATIONS = 2;
    public static final int SMS = 3;
    public static final int CALLS = 4;
    public static final int APP = 5;
    public static final int PRIORITY = 6;
    public static final int FLAGGED = 7;
    /** What was put off: it shows here, and nowhere else, until it comes back. */
    public static final int LATER = 8;

    public static final class Account {
        public int type;
        public String pkg;
        public String label;
        public String glyph;
        public Bitmap icon;
        public int unread;
        /** For a mail app with several mailboxes, the address of this one; null otherwise. */
        public String sub;

        public boolean same(Account o) {
            return o != null && type == o.type && (pkg == null ? o.pkg == null : pkg.equals(o.pkg))
                    && (sub == null ? o.sub == null : sub.equals(o.sub));
        }
    }

    private static final HashMap<String, Bitmap> ICONS = new HashMap<>();
    private static final HashMap<String, String> LABELS = new HashMap<>();

    public static boolean matches(Account a, HubItem it, HubStore store) {
        if (a.type == LATER) return it.later > 0;
        if (it.later > 0) return false;
        switch (a.type) {
            case ALL:
                return true;
            case UNREAD:
                return it.unread;
            case PRIORITY:
                return store.isPriority(it);
            case FLAGGED:
                return it.flagged;
            case NOTIFICATIONS:
                return it.kind == HubItem.KIND_NOTIFICATION;
            case SMS:
                return it.kind == HubItem.KIND_MESSAGE && it.pkg.equals(store.smsPackage());
            case CALLS:
                return it.kind == HubItem.KIND_CALL;
            default:
                return it.pkg.equals(a.pkg) && it.kind != HubItem.KIND_NOTIFICATION && it.kind != HubItem.KIND_CALL
                        && (a.sub == null || a.sub.equals(it.sub));
        }
    }

    /** Whether the line under a notification's title is a mail address: the mailbox it arrived in. */
    static boolean isAddress(String sub) {
        return sub != null && android.util.Patterns.EMAIL_ADDRESS.matcher(sub.trim()).matches();
    }

    /** One of the fixed accounts, by its type. */
    public static Account fixed(Context c, int type) {
        switch (type) {
            case UNREAD:
                return fixed(UNREAD, c.getString(R.string.hub_unread), Glyph.UNREAD);
            case PRIORITY:
                return fixed(PRIORITY, c.getString(R.string.hub_priority), Glyph.solid(Glyph.STAR));
            case FLAGGED:
                return fixed(FLAGGED, c.getString(R.string.hub_flagged), Glyph.solid(Glyph.FLAG));
            case LATER:
                return fixed(LATER, c.getString(R.string.hub_later), Glyph.solid(Glyph.CLOCK));
            default:
                return all(c);
        }
    }

    public static Account all(Context c) {
        return fixed(ALL, c.getString(R.string.hub_title), Glyph.solid(Glyph.HUB));
    }

    private static Account fixed(int type, String label, String glyph) {
        Account a = new Account();
        a.type = type;
        a.label = label;
        a.glyph = glyph;
        return a;
    }

    public static List<Account> build(Context c, HubStore store) {
        return build(c, store, false);
    }

    /**
     * @param every true for the settings: the fixed accounts the user took off the list are there too
     */
    public static List<Account> build(Context c, HubStore store, boolean every) {
        ArrayList<Account> out = new ArrayList<>();
        Account all = all(c);
        Account unread = fixed(c, UNREAD);
        Account priority = fixed(c, PRIORITY);
        Account flagged = fixed(c, FLAGGED);
        Account later = fixed(c, LATER);
        boolean anyFlagged = false;
        Account notes = fixed(NOTIFICATIONS, c.getString(R.string.hub_notifications), Glyph.solid(Glyph.BELL));
        Account sms = fixed(SMS, c.getString(R.string.hub_text_messages), Glyph.solid(Glyph.SMS));
        Account calls = fixed(CALLS, c.getString(R.string.hub_calls), Glyph.solid(Glyph.PHONE));
        HashMap<String, Account> apps = new HashMap<>();
        String smsPkg = store.smsPackage();
        // A mail app that says which mailbox each letter arrived in gets an account for each, once
        // it has shown more than one.
        HashMap<String, java.util.HashSet<String>> boxes = new HashMap<>();
        for (HubItem it : store.items()) {
            if (it.kind == HubItem.KIND_EMAIL && isAddress(it.sub)) {
                java.util.HashSet<String> set = boxes.get(it.pkg);
                if (set == null) boxes.put(it.pkg, set = new java.util.HashSet<>());
                set.add(it.sub);
            }
        }
        for (HubItem it : store.items()) {
            if (it.later > 0) {
                // Its count says how many wait, read or not.
                later.unread++;
                continue;
            }
            int u = it.unread ? 1 : 0;
            all.unread += u;
            unread.unread += u;
            if (store.isPriority(it)) priority.unread += u;
            if (it.flagged) {
                flagged.unread += u;
                anyFlagged = true;
            }
            if (it.kind == HubItem.KIND_NOTIFICATION) {
                notes.unread += u;
            } else if (it.kind == HubItem.KIND_CALL) {
                calls.unread += u;
            } else if (it.kind == HubItem.KIND_MESSAGE && it.pkg.equals(smsPkg)) {
                sms.unread += u;
            } else {
                java.util.HashSet<String> set = boxes.get(it.pkg);
                String box = set != null && set.size() > 1 && isAddress(it.sub) ? it.sub : null;
                String key = box == null ? it.pkg : it.pkg + "|" + box;
                Account a = apps.get(key);
                if (a == null) {
                    a = new Account();
                    a.type = APP;
                    a.pkg = it.pkg;
                    a.sub = box;
                    a.label = box == null ? label(c, it.pkg) : box;
                    a.icon = icon(c, it.pkg);
                    apps.put(key, a);
                }
                a.unread += u;
            }
        }
        out.add(all);
        if (every || store.accountShown(PRIORITY)) out.add(priority);
        if (every || store.accountShown(UNREAD)) out.add(unread);
        if (anyFlagged) out.add(flagged);
        if (later.unread > 0) out.add(later);
        if (every || store.accountShown(NOTIFICATIONS)) out.add(notes);
        if (smsPkg.length() > 0 && (every || store.accountShown(SMS))) out.add(sms);
        if (every || store.accountShown(CALLS)) out.add(calls);
        ArrayList<Account> sorted = new ArrayList<>(apps.values());
        // As the user ordered them; those never moved follow, by name.
        Collections.sort(sorted, (x, y) -> {
            int px = store.accountPos(x.pkg);
            int py = store.accountPos(y.pkg);
            if (px != py) {
                if (px < 0) return 1;
                if (py < 0) return -1;
                return Integer.compare(px, py);
            }
            return x.label.compareToIgnoreCase(y.label);
        });
        out.addAll(sorted);
        return out;
    }

    /**
     * Name and icon of an app taken from its notification. A launcher installed from a store does
     * not see every package: an app without an icon of its own would show as its package name.
     */
    static void learn(final Context c, final String pkg, final ApplicationInfo info) {
        if (LABELS.containsKey(pkg) || App.get().apps().forPackage(pkg) != null) return;
        try {
            LABELS.put(pkg, String.valueOf(c.getPackageManager().getApplicationLabel(info)));
        } catch (RuntimeException e) {
            return;
        }
        App.IO.execute(() -> {
            try {
                final Bitmap b = AppModel.render(info.loadIcon(c.getPackageManager()), AppModel.iconSize());
                App.MAIN.post(() -> ICONS.put(pkg, b));
            } catch (RuntimeException ignored) {
                // The bell stands in for it.
            }
        });
    }

    public static String label(Context c, String pkg) {
        AppInfo app = App.get().apps().forPackage(pkg);
        if (app != null) return app.label;
        String cached = LABELS.get(pkg);
        if (cached != null) return cached;
        String label = pkg;
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            label = String.valueOf(pm.getApplicationLabel(ai));
        } catch (PackageManager.NameNotFoundException ignored) {
            // Uninstalled app: show the package name.
        }
        LABELS.put(pkg, label);
        return label;
    }

    public static Bitmap icon(Context c, String pkg) {
        AppInfo app = App.get().apps().forPackage(pkg);
        if (app != null && app.icon != null) return app.icon;
        Bitmap cached = ICONS.get(pkg);
        if (cached != null) return cached;
        try {
            Bitmap b = AppModel.render(c.getPackageManager().getApplicationIcon(pkg), AppModel.iconSize());
            ICONS.put(pkg, b);
            return b;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;
        }
    }

    public static String glyphFor(int kind) {
        switch (kind) {
            case HubItem.KIND_MESSAGE:
                return Glyph.solid(Glyph.SMS);
            case HubItem.KIND_EMAIL:
                return Glyph.solid(Glyph.MAIL);
            case HubItem.KIND_CALL:
                return Glyph.solid(Glyph.PHONE);
            case HubItem.KIND_SOCIAL:
                return Glyph.solid(Glyph.PERSON);
            default:
                return Glyph.solid(Glyph.BELL);
        }
    }
}
