/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.Notification;
import android.app.Person;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Telephony;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.telecom.TelecomManager;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Prefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Hub's memory: every message and notification received, kept after it leaves the status bar,
 * with read state and conversation history. All of it stays in a private database on the device.
 *
 * Methods are called on the main thread; database writes go to the worker thread.
 */
public final class HubStore {
    public interface MessagesCallback {
        void onMessages(List<HubItem.Msg> messages);
    }

    private static final int MAX_ITEMS = 500;
    private static final String KEY_HIDDEN = "hub_hidden";

    private final Context context;
    private final Db db;
    private final ArrayList<HubItem> items = new ArrayList<>();
    private final HashMap<String, StatusBarNotification> live = new HashMap<>();
    private final HashMap<String, Notification.Action> replies = new HashMap<>();
    private final ArrayList<Runnable> listeners = new ArrayList<>();
    private Set<String> hidden;
    private String smsPackage;
    private String dialerPackage;

    public HubStore(Context context) {
        this.context = context;
        db = new Db(context);
        hidden = new HashSet<>(Prefs.get(context).getStringSet(KEY_HIDDEN, new HashSet<>()));
        loadAll();
    }

    // ---- reading -------------------------------------------------------------------------

    public List<HubItem> items() {
        return items;
    }

    public void addListener(Runnable r) {
        listeners.add(r);
    }

    public void removeListener(Runnable r) {
        listeners.remove(r);
    }

    private void changed() {
        for (Runnable r : new ArrayList<>(listeners)) r.run();
    }

    public int unreadTotal() {
        int n = 0;
        for (HubItem it : items) if (it.unread) n++;
        return n;
    }

    public int unreadFor(String pkg) {
        int n = 0;
        for (HubItem it : items) if (it.unread && it.pkg.equals(pkg)) n++;
        return n;
    }

    /** The newest unread line of an app, shown on its Active Frame. */
    public String snippetFor(String pkg) {
        for (HubItem it : items) {
            if (it.unread && it.pkg.equals(pkg)) {
                if (TextUtils.isEmpty(it.title)) return it.text;
                if (TextUtils.isEmpty(it.text)) return it.title;
                return it.title + ": " + it.text;
            }
        }
        return null;
    }

    public String smsPackage() {
        if (smsPackage == null) {
            try {
                smsPackage = Telephony.Sms.getDefaultSmsPackage(context);
            } catch (RuntimeException ignored) {
                // No telephony on this device.
            }
            if (smsPackage == null) smsPackage = "";
        }
        return smsPackage;
    }

    public String dialerPackage() {
        if (dialerPackage == null) {
            try {
                TelecomManager tm = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
                dialerPackage = tm == null ? null : tm.getDefaultDialerPackage();
            } catch (RuntimeException ignored) {
                // No telecom service.
            }
            if (dialerPackage == null) dialerPackage = "";
        }
        return dialerPackage;
    }

    public Set<String> hiddenPackages() {
        return hidden;
    }

    public void setHidden(String pkg, boolean hide) {
        HashSet<String> next = new HashSet<>(hidden);
        if (hide) next.add(pkg);
        else next.remove(pkg);
        hidden = next;
        Prefs.get(context).edit().putStringSet(KEY_HIDDEN, next).apply();
        if (hide) {
            for (int i = items.size() - 1; i >= 0; i--) {
                if (items.get(i).pkg.equals(pkg)) removeAt(i);
            }
        } else {
            HubService.resync();
        }
        changed();
    }

    public StatusBarNotification liveFor(HubItem it) {
        return it.key == null ? null : live.get(it.key);
    }

    public Notification.Action replyFor(HubItem it) {
        Notification.Action a = replies.get(replyKey(it.conv, it.key));
        if (a == null) {
            StatusBarNotification sbn = liveFor(it);
            if (sbn != null) a = Replies.findReply(sbn.getNotification());
        }
        return a;
    }

    private static String replyKey(String conv, String key) {
        return conv != null ? conv : "k:" + key;
    }

    // ---- notifications coming in ---------------------------------------------------------

    private static final class Parsed {
        String title;
        String text;
        String conv;
        int kind;
        long time;
        ArrayList<HubItem.Msg> msgs;
    }

    public void onPosted(StatusBarNotification sbn, NotificationListenerService.RankingMap ranking) {
        if (apply(sbn, ranking, true)) changed();
    }

    public void onRemoved(StatusBarNotification sbn) {
        String key = sbn.getKey();
        live.remove(key);
        boolean any = false;
        for (HubItem it : items) {
            if (key.equals(it.key) && (it.active || it.unread)) {
                it.active = false;
                it.unread = false;
                save(it);
                any = true;
            }
        }
        if (any) changed();
    }

    /** Aligns the Hub with what is in the status bar now (after the listener connects). */
    public void syncActive(StatusBarNotification[] active, NotificationListenerService.RankingMap ranking) {
        HashSet<String> keys = new HashSet<>();
        if (active != null) {
            for (StatusBarNotification sbn : active) {
                keys.add(sbn.getKey());
                apply(sbn, ranking, false);
            }
        }
        for (HubItem it : items) {
            if (it.active && (it.key == null || !keys.contains(it.key))) {
                it.active = false;
                it.unread = false;
                save(it);
            }
        }
        live.keySet().retainAll(keys);
        changed();
    }

    private boolean apply(StatusBarNotification sbn, NotificationListenerService.RankingMap ranking, boolean fresh) {
        Parsed p = parse(sbn, ranking);
        if (p == null) return false;
        String key = sbn.getKey();
        live.put(key, sbn);
        Notification.Action reply = Replies.findReply(sbn.getNotification());
        if (reply != null) replies.put(replyKey(p.conv, key), reply);

        HubItem it = null;
        for (HubItem i : items) {
            if (p.conv != null) {
                if (!p.conv.equals(i.conv)) continue;
            } else {
                // A notification that went away stays in the Hub as history: a later one with the
                // same key is a new entry, unless it is the very same content seen again.
                if (i.conv != null || !key.equals(i.key)) continue;
                if (!i.active && !(TextUtils.equals(i.title, p.title) && TextUtils.equals(i.text, p.text))) continue;
            }
            it = i;
            break;
        }
        boolean isNew = it == null;
        if (isNew) {
            it = new HubItem();
            it.pkg = sbn.getPackageName();
            it.conv = p.conv;
            items.add(it);
        }
        boolean differs = !TextUtils.equals(it.text, p.text) || !TextUtils.equals(it.title, p.title);
        // The newest message of a conversation the user wrote himself is not "unread".
        boolean lastOutgoing = p.msgs != null && !p.msgs.isEmpty() && p.msgs.get(p.msgs.size() - 1).outgoing;
        it.key = key;
        it.kind = p.kind;
        it.title = p.title;
        it.text = p.text;
        it.active = true;
        if (isNew || differs) {
            it.time = p.time;
            it.unread = !lastOutgoing && (fresh || isNew);
        }
        if (isNew || differs) Collections.sort(items, (a, b) -> Long.compare(b.time, a.time));
        save(it);
        if (p.conv != null && p.msgs != null) saveMessages(p.conv, p.msgs);
        while (items.size() > MAX_ITEMS) removeAt(items.size() - 1);
        return true;
    }

    private Parsed parse(StatusBarNotification sbn, NotificationListenerService.RankingMap ranking) {
        Notification n = sbn.getNotification();
        String pkg = sbn.getPackageName();
        if (n == null || pkg.equals(context.getPackageName()) || hidden.contains(pkg)) return null;
        if (!sbn.isClearable()) return null;
        if ((n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_FOREGROUND_SERVICE)) != 0) return null;
        String cat = n.category;
        if (Notification.CATEGORY_TRANSPORT.equals(cat) || Notification.CATEGORY_PROGRESS.equals(cat)
                || Notification.CATEGORY_SERVICE.equals(cat) || Notification.CATEGORY_NAVIGATION.equals(cat)) {
            return null;
        }
        Bundle x = n.extras;
        if (x == null) return null;
        if (x.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0
                || x.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
                || x.containsKey(Notification.EXTRA_MEDIA_SESSION)) {
            return null;
        }
        if (ranking != null) {
            NotificationListenerService.Ranking r = new NotificationListenerService.Ranking();
            if (ranking.getRanking(sbn.getKey(), r)) {
                int imp = r.getImportance();
                if (imp < android.app.NotificationManager.IMPORTANCE_LOW) return null;
                if (imp < android.app.NotificationManager.IMPORTANCE_DEFAULT
                        && !Prefs.bool(context, Prefs.HUB_SILENT, false)) {
                    return null;
                }
            }
        }

        CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence big = x.getCharSequence(Notification.EXTRA_BIG_TEXT);
        CharSequence text = !TextUtils.isEmpty(big) ? big : x.getCharSequence(Notification.EXTRA_TEXT);
        if (TextUtils.isEmpty(text)) {
            CharSequence[] lines = x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null && lines.length > 0) text = TextUtils.join("\n", lines);
        }
        if (TextUtils.isEmpty(title) && TextUtils.isEmpty(text)) return null;

        Parsed p = new Parsed();
        p.title = title == null ? "" : title.toString();
        p.text = text == null ? "" : text.toString();
        p.time = n.when > 0 ? n.when : sbn.getPostTime();

        boolean messagingStyle = "android.app.Notification$MessagingStyle".equals(x.getString(Notification.EXTRA_TEMPLATE));
        if (Notification.CATEGORY_CALL.equals(cat) || "missed_call".equals(cat) || pkg.equals(dialerPackage())
                || pkg.equals("com.android.server.telecom")) {
            p.kind = HubItem.KIND_CALL;
        } else if (Notification.CATEGORY_EMAIL.equals(cat)) {
            p.kind = HubItem.KIND_EMAIL;
        } else if (messagingStyle || Notification.CATEGORY_MESSAGE.equals(cat) || pkg.equals(smsPackage())) {
            p.kind = HubItem.KIND_MESSAGE;
        } else if (Notification.CATEGORY_SOCIAL.equals(cat)) {
            p.kind = HubItem.KIND_SOCIAL;
        } else {
            p.kind = HubItem.KIND_NOTIFICATION;
        }

        if (p.kind == HubItem.KIND_MESSAGE) {
            CharSequence convTitle = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
            boolean group = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false) || !TextUtils.isEmpty(convTitle);
            String name = !TextUtils.isEmpty(convTitle) ? convTitle.toString() : p.title;
            String shortcut = n.getShortcutId();
            p.conv = pkg + "|" + (shortcut != null ? "s:" + shortcut : name);
            p.msgs = readMessages(x.getParcelableArray(Notification.EXTRA_MESSAGES));
            if (!p.msgs.isEmpty()) {
                HubItem.Msg last = p.msgs.get(p.msgs.size() - 1);
                p.text = (group && !last.outgoing && !TextUtils.isEmpty(last.sender) ? last.sender + ": " : "") + last.text;
                if (last.time > 0) p.time = last.time;
            } else {
                HubItem.Msg m = new HubItem.Msg();
                m.sender = p.title;
                m.text = p.text;
                m.time = p.time;
                p.msgs.add(m);
            }
            p.title = name;
        }
        return p;
    }

    private static ArrayList<HubItem.Msg> readMessages(Parcelable[] bundles) {
        ArrayList<HubItem.Msg> out = new ArrayList<>();
        if (bundles == null) return out;
        for (Parcelable parcel : bundles) {
            if (!(parcel instanceof Bundle)) continue;
            Bundle b = (Bundle) parcel;
            CharSequence text = b.getCharSequence("text");
            if (TextUtils.isEmpty(text)) continue;
            HubItem.Msg m = new HubItem.Msg();
            m.text = text.toString();
            m.time = b.getLong("time", 0);
            CharSequence sender = null;
            try {
                Parcelable person = b.getParcelable("sender_person");
                if (person instanceof Person) sender = ((Person) person).getName();
            } catch (RuntimeException ignored) {
                // Unknown parcelable from the other app.
            }
            if (sender == null) sender = b.getCharSequence("sender");
            // Messaging apps leave the sender empty for the device owner's own messages.
            m.outgoing = TextUtils.isEmpty(sender);
            m.sender = sender == null ? "" : sender.toString();
            out.add(m);
        }
        return out;
    }

    // ---- actions on rows -----------------------------------------------------------------

    public void setRead(HubItem it, boolean read) {
        if (it.unread == !read) return;
        it.unread = !read;
        save(it);
        if (read && it.active && Prefs.bool(context, Prefs.HUB_MARK_READ, true)) {
            StatusBarNotification sbn = liveFor(it);
            if (sbn != null) {
                Notification.Action mark = Replies.findMarkRead(sbn.getNotification());
                if (mark != null) Replies.fire(context, mark.actionIntent);
            }
            HubService.cancel(it.key);
        }
        changed();
    }

    public void markAllRead(List<HubItem> subset) {
        for (HubItem it : new ArrayList<>(subset)) {
            if (it.unread) {
                it.unread = false;
                save(it);
                if (it.active) HubService.cancel(it.key);
            }
        }
        changed();
    }

    public void delete(HubItem it) {
        int i = items.indexOf(it);
        if (i < 0) return;
        if (it.active) HubService.cancel(it.key);
        removeAt(i);
        changed();
    }

    public void deleteAll(List<HubItem> subset) {
        for (HubItem it : new ArrayList<>(subset)) {
            int i = items.indexOf(it);
            if (i < 0) continue;
            if (it.active) HubService.cancel(it.key);
            removeAt(i);
        }
        changed();
    }

    private void removeAt(int index) {
        final HubItem it = items.remove(index);
        replies.remove(replyKey(it.conv, it.key));
        final String conv = it.conv;
        App.IO.execute(() -> {
            try {
                // The id is read here: a pending insert of this row has finished by now.
                SQLiteDatabase w = db.getWritableDatabase();
                if (it.id > 0) w.delete("items", "id=?", new String[] {String.valueOf(it.id)});
                if (conv != null) w.delete("messages", "conv=?", new String[] {conv});
            } catch (RuntimeException ignored) {
                // Already gone.
            }
        });
    }

    /** Opens the app at the place the notification points to; falls back to the app itself. */
    public boolean open(Context from, HubItem it) {
        StatusBarNotification sbn = liveFor(it);
        boolean ok = false;
        if (sbn != null && sbn.getNotification().contentIntent != null) {
            ok = Replies.fire(context, sbn.getNotification().contentIntent);
            if (ok && (sbn.getNotification().flags & Notification.FLAG_AUTO_CANCEL) != 0) HubService.cancel(it.key);
        }
        if (!ok) {
            Intent launch = context.getPackageManager().getLaunchIntentForPackage(it.pkg);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    from.startActivity(launch);
                    ok = true;
                } catch (RuntimeException ignored) {
                    // App vanished.
                }
            }
        }
        if (ok && it.unread) {
            it.unread = false;
            save(it);
            changed();
        }
        return ok;
    }

    /** Answers a conversation through its reply action and records the sent text. */
    public boolean reply(HubItem it, String message) {
        Notification.Action a = replyFor(it);
        if (a == null || !Replies.send(context, a, message)) return false;
        if (it.conv != null) {
            HubItem.Msg m = new HubItem.Msg();
            m.text = message;
            m.time = System.currentTimeMillis();
            m.outgoing = true;
            m.sender = "";
            ArrayList<HubItem.Msg> one = new ArrayList<>();
            one.add(m);
            saveMessages(it.conv, one);
        }
        it.unread = false;
        save(it);
        changed();
        return true;
    }

    public void loadMessages(final String conv, final MessagesCallback cb) {
        App.IO.execute(() -> {
            final ArrayList<HubItem.Msg> out = new ArrayList<>();
            try (Cursor c = db.getReadableDatabase().query("messages",
                    new String[] {"sender", "body", "time", "outgoing"}, "conv=?", new String[] {conv},
                    null, null, "time ASC, id ASC")) {
                while (c.moveToNext()) {
                    HubItem.Msg m = new HubItem.Msg();
                    m.sender = c.getString(0);
                    m.text = c.getString(1);
                    m.time = c.getLong(2);
                    m.outgoing = c.getInt(3) != 0;
                    out.add(m);
                }
            } catch (RuntimeException ignored) {
                // Empty history.
            }
            App.MAIN.post(() -> cb.onMessages(out));
        });
    }

    // ---- storage -------------------------------------------------------------------------

    private void loadAll() {
        long keepDays = Prefs.get(context).getInt(Prefs.HUB_KEEP_DAYS, 30);
        long cutoff = System.currentTimeMillis() - keepDays * 24L * 60 * 60 * 1000;
        try {
            SQLiteDatabase w = db.getWritableDatabase();
            w.delete("items", "time<?", new String[] {String.valueOf(cutoff)});
            w.delete("messages", "time<? AND time>0", new String[] {String.valueOf(cutoff)});
            try (Cursor c = w.query("items",
                    new String[] {"id", "nkey", "pkg", "kind", "conv", "title", "body", "time", "unread"},
                    null, null, null, null, "time DESC", String.valueOf(MAX_ITEMS))) {
                while (c.moveToNext()) {
                    HubItem it = new HubItem();
                    it.id = c.getLong(0);
                    it.key = c.getString(1);
                    it.pkg = c.getString(2);
                    it.kind = c.getInt(3);
                    it.conv = c.getString(4);
                    it.title = c.getString(5);
                    it.text = c.getString(6);
                    it.time = c.getLong(7);
                    it.unread = c.getInt(8) != 0;
                    // Whether it is still posted is known only once the listener connects.
                    it.active = false;
                    if (!hidden.contains(it.pkg)) items.add(it);
                }
            }
        } catch (RuntimeException e) {
            items.clear();
        }
    }

    private void save(final HubItem it) {
        final ContentValues v = new ContentValues();
        v.put("nkey", it.key);
        v.put("pkg", it.pkg);
        v.put("kind", it.kind);
        v.put("conv", it.conv);
        v.put("title", it.title);
        v.put("body", it.text);
        v.put("time", it.time);
        v.put("unread", it.unread ? 1 : 0);
        App.IO.execute(() -> {
            try {
                SQLiteDatabase w = db.getWritableDatabase();
                if (it.id > 0) w.update("items", v, "id=?", new String[] {String.valueOf(it.id)});
                else it.id = w.insert("items", null, v);
            } catch (RuntimeException ignored) {
                // The row stays in memory for this session.
            }
        });
    }

    private void saveMessages(final String conv, final List<HubItem.Msg> msgs) {
        final ArrayList<HubItem.Msg> copy = new ArrayList<>(msgs);
        App.IO.execute(() -> {
            try {
                SQLiteDatabase w = db.getWritableDatabase();
                for (HubItem.Msg m : copy) {
                    boolean exists;
                    if (m.outgoing) {
                        // The app echoes the reply back with its own timestamp: match on text nearby.
                        try (Cursor c = w.rawQuery("SELECT 1 FROM messages WHERE conv=? AND outgoing=1 AND body=?"
                                + " AND ABS(time-?)<300000 LIMIT 1",
                                new String[] {conv, m.text, String.valueOf(m.time)})) {
                            exists = c.moveToFirst();
                        }
                    } else {
                        try (Cursor c = w.rawQuery("SELECT 1 FROM messages WHERE conv=? AND outgoing=0 AND body=?"
                                + " AND time=? LIMIT 1", new String[] {conv, m.text, String.valueOf(m.time)})) {
                            exists = c.moveToFirst();
                        }
                    }
                    if (exists) continue;
                    ContentValues v = new ContentValues();
                    v.put("conv", conv);
                    v.put("sender", m.sender);
                    v.put("body", m.text);
                    v.put("time", m.time);
                    v.put("outgoing", m.outgoing ? 1 : 0);
                    w.insert("messages", null, v);
                }
            } catch (RuntimeException ignored) {
                // History is best effort.
            }
        });
    }

    private static final class Db extends SQLiteOpenHelper {
        Db(Context c) {
            super(c, "hub.db", null, 1);
        }

        @Override
        public void onCreate(SQLiteDatabase d) {
            d.execSQL("CREATE TABLE items (id INTEGER PRIMARY KEY AUTOINCREMENT, nkey TEXT, pkg TEXT NOT NULL,"
                    + " kind INTEGER NOT NULL, conv TEXT, title TEXT, body TEXT, time INTEGER NOT NULL,"
                    + " unread INTEGER NOT NULL)");
            d.execSQL("CREATE INDEX items_time ON items(time)");
            d.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, conv TEXT NOT NULL, sender TEXT,"
                    + " body TEXT, time INTEGER NOT NULL, outgoing INTEGER NOT NULL)");
            d.execSQL("CREATE INDEX messages_conv ON messages(conv, time)");
        }

        @Override
        public void onUpgrade(SQLiteDatabase d, int oldVersion, int newVersion) {
            d.execSQL("DROP TABLE IF EXISTS items");
            d.execSQL("DROP TABLE IF EXISTS messages");
            onCreate(d);
        }
    }
}
