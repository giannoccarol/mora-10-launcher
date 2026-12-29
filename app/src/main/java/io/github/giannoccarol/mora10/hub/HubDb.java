/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import io.github.giannoccarol.mora10.apps.AppInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * The Hub's database: rows, the messages of conversations, the rules the user set for apps and
 * conversations, and drafts. Every method here blocks, and is called on the worker thread except
 * where it says otherwise.
 *
 * A new version adds to the schema in {@link #onUpgrade}, one step per version: what the Hub has
 * kept is never dropped because the launcher was updated.
 */
final class HubDb extends SQLiteOpenHelper {
    private static final int VERSION = 4;

    private static final String[] ITEM_COLS = {"id", "nkey", "pkg", "kind", "conv", "title", "body", "time", "unread",
            "flagged", "later", "source", "user", "important", "shortcut", "person", "sub", "face", "pic", "lastout", "seen",
            "held"};
    private static final String[] MSG_COLS = {"sender", "body", "time", "outgoing", "face", "pic", "state"};

    /**
     * What the user decided for one app ("p:" and its package, with "|" and the address for one of
     * its mailboxes), one of the fixed accounts ("a:" and its type), one conversation ("c:" and its
     * id) or one sender ("s:").
     */
    static final class Rule {
        boolean hidden;
        boolean muted;
        boolean priority;
        /** How an app's entries are shown: -1 as the Hub reads them, or one of HubItem.KIND_*. */
        int kind = -1;
        /** Place among the accounts, -1 for the usual order. */
        int pos = -1;
        /** An account's colour, 1 and up in Look.MARKS; 0 for none. */
        int colour;
        /** Where an account is seen: one of Accounts.BOTH, IN_HUB, ALONE. */
        int place;

        boolean plain() {
            return !hidden && !muted && !priority && kind == -1 && pos == -1 && colour == 0 && place == 0;
        }

        /** As it is now, to be written while this one goes on changing. */
        Rule copy() {
            Rule r = new Rule();
            r.hidden = hidden;
            r.muted = muted;
            r.priority = priority;
            r.kind = kind;
            r.pos = pos;
            r.colour = colour;
            r.place = place;
            return r;
        }
    }

    HubDb(Context c) {
        super(c, "hub.db", null, VERSION);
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
        toVersion2(d);
        toVersion3(d);
    }

    @Override
    public void onUpgrade(SQLiteDatabase d, int oldVersion, int newVersion) {
        if (oldVersion < 2) toVersion2(d);
        if (oldVersion < 3) toVersion3(d);
        if (oldVersion < 4) toVersion4(d);
    }

    /** An older launcher installed over a newer one cannot read its database: it starts afresh. */
    @Override
    public void onDowngrade(SQLiteDatabase d, int oldVersion, int newVersion) {
        for (String table : new String[] {"items", "messages", "rules", "drafts", "words"}) {
            d.execSQL("DROP TABLE IF EXISTS " + table);
        }
        onCreate(d);
    }

    private static void toVersion2(SQLiteDatabase d) {
        for (String col : new String[] {"flagged INTEGER NOT NULL DEFAULT 0", "later INTEGER NOT NULL DEFAULT 0",
                "source INTEGER NOT NULL DEFAULT 0", "user INTEGER NOT NULL DEFAULT 0",
                "important INTEGER NOT NULL DEFAULT 0", "shortcut TEXT", "person TEXT", "sub TEXT", "face TEXT",
                "pic TEXT", "fold TEXT", "lastout INTEGER NOT NULL DEFAULT 0",
                "seen INTEGER NOT NULL DEFAULT 0"}) {
            d.execSQL("ALTER TABLE items ADD COLUMN " + col);
        }
        for (String col : new String[] {"face TEXT", "pic TEXT", "fold TEXT", "state INTEGER NOT NULL DEFAULT 0"}) {
            d.execSQL("ALTER TABLE messages ADD COLUMN " + col);
        }
        d.execSQL("CREATE TABLE rules (rkey TEXT PRIMARY KEY, hidden INTEGER NOT NULL DEFAULT 0,"
                + " muted INTEGER NOT NULL DEFAULT 0, priority INTEGER NOT NULL DEFAULT 0,"
                + " kind INTEGER NOT NULL DEFAULT -1, pos INTEGER NOT NULL DEFAULT -1)");
        d.execSQL("CREATE TABLE drafts (conv TEXT PRIMARY KEY, body TEXT, time INTEGER NOT NULL)");
        // What was kept before is made searchable too.
        try (Cursor c = d.query("items", new String[] {"id", "title", "body"}, null, null, null, null, null)) {
            while (c.moveToNext()) {
                ContentValues v = new ContentValues();
                v.put("fold", fold(c.getString(1), c.getString(2)));
                d.update("items", v, "id=?", new String[] {c.getString(0)});
            }
        }
        try (Cursor c = d.query("messages", new String[] {"id", "sender", "body"}, null, null, null, null, null)) {
            while (c.moveToNext()) {
                ContentValues v = new ContentValues();
                v.put("fold", fold(c.getString(1), c.getString(2)));
                d.update("messages", v, "id=?", new String[] {c.getString(0)});
            }
        }
    }

    private static void toVersion3(SQLiteDatabase d) {
        d.execSQL("ALTER TABLE rules ADD COLUMN colour INTEGER NOT NULL DEFAULT 0");
        d.execSQL("ALTER TABLE rules ADD COLUMN place INTEGER NOT NULL DEFAULT 0");
        d.execSQL("ALTER TABLE items ADD COLUMN held INTEGER NOT NULL DEFAULT 0");
        d.execSQL("CREATE TABLE words (id INTEGER PRIMARY KEY, words TEXT, sender TEXT, pkg TEXT)");
    }

    /**
     * The tables are the same; what is mended is the entries that had been given a time still to
     * come (see {@link Times}), and stood at the top of the Hub under next year's date. Each goes to
     * the time of the newest one written before it, about when it came.
     */
    private static void toVersion4(SQLiteDatabase d) {
        long now = System.currentTimeMillis();
        if (!Times.clockSet(now)) return;
        long late = Times.tooLate(now);
        d.execSQL("UPDATE items SET time=COALESCE((SELECT MAX(b.time) FROM items b WHERE b.id<items.id AND b.time<=?), ?)"
                + " WHERE time>?", new Object[] {now, now, late});
        d.execSQL("UPDATE items SET seen=time WHERE seen>?", new Object[] {late});
        d.execSQL("UPDATE messages SET time=0 WHERE time>?", new Object[] {late});
    }

    /** Text as the search compares it: lower case, without accents. */
    static String fold(String a, String b) {
        return AppInfo.fold((a == null ? "" : a) + " " + (b == null ? "" : b));
    }

    // ---- rows ----------------------------------------------------------------------------

    /** Drops what is older than the cutoff (flagged rows stay) and reads the newest rows. */
    List<HubItem> load(long cutoff, int max) {
        ArrayList<HubItem> out = new ArrayList<>();
        SQLiteDatabase w = getWritableDatabase();
        w.delete("items", "time<? AND flagged=0", new String[] {String.valueOf(cutoff)});
        w.delete("messages", "time<? AND time>0 AND conv NOT IN (SELECT conv FROM items WHERE flagged=1 AND conv IS NOT NULL)",
                new String[] {String.valueOf(cutoff)});
        try (Cursor c = w.query("items", ITEM_COLS, null, null, null, null, "time DESC", String.valueOf(max))) {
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
                it.flagged = c.getInt(9) != 0;
                it.later = c.getLong(10);
                it.source = c.getInt(11);
                it.user = c.getLong(12);
                it.important = c.getInt(13) != 0;
                it.shortcut = c.getString(14);
                it.person = c.getString(15);
                it.sub = c.getString(16);
                it.face = c.getString(17);
                it.pic = c.getString(18);
                it.lastOut = c.getInt(19) != 0;
                it.seen = c.getLong(20);
                it.held = c.getInt(21) != 0;
                out.add(it);
            }
        }
        return out;
    }

    /** What is written for a row; made on the main thread, so that the row can go on changing. */
    static ContentValues values(HubItem it) {
        ContentValues v = new ContentValues();
        v.put("nkey", it.key);
        v.put("pkg", it.pkg);
        v.put("kind", it.kind);
        v.put("conv", it.conv);
        v.put("title", it.title);
        v.put("body", it.text);
        v.put("time", it.time);
        v.put("unread", it.unread ? 1 : 0);
        v.put("flagged", it.flagged ? 1 : 0);
        v.put("later", it.later);
        v.put("source", it.source);
        v.put("user", it.user);
        v.put("important", it.important ? 1 : 0);
        v.put("shortcut", it.shortcut);
        v.put("person", it.person);
        v.put("sub", it.sub);
        v.put("face", it.face);
        v.put("pic", it.pic);
        v.put("lastout", it.lastOut ? 1 : 0);
        v.put("seen", it.seen);
        v.put("held", it.held ? 1 : 0);
        v.put("fold", fold(it.title, it.text));
        return v;
    }

    void save(HubItem it, ContentValues v) {
        SQLiteDatabase w = getWritableDatabase();
        if (it.id > 0) w.update("items", v, "id=?", new String[] {String.valueOf(it.id)});
        else it.id = w.insert("items", null, v);
    }

    /** Removes a row; its conversation's messages go with it unless another row carries it on. */
    void delete(HubItem it, boolean withMessages) {
        SQLiteDatabase w = getWritableDatabase();
        // The id is read here: a pending insert of this row has finished by now.
        if (it.id > 0) w.delete("items", "id=?", new String[] {String.valueOf(it.id)});
        if (it.conv != null && withMessages) {
            w.delete("messages", "conv=?", new String[] {it.conv});
            w.delete("drafts", "conv=?", new String[] {it.conv});
        }
    }

    void clear() {
        SQLiteDatabase w = getWritableDatabase();
        w.delete("items", null, null);
        w.delete("messages", null, null);
        w.delete("drafts", null, null);
    }

    // ---- messages ------------------------------------------------------------------------

    void saveMessages(String conv, List<HubItem.Msg> msgs) {
        SQLiteDatabase w = getWritableDatabase();
        for (HubItem.Msg m : msgs) {
            long found = -1;
            int state = 0;
            if (m.hidden) {
                // Posted again, a hidden message has the time of that moment: it is still the one before.
                try (Cursor c = w.rawQuery("SELECT id, body FROM messages WHERE conv=? ORDER BY time DESC, id DESC"
                        + " LIMIT 1", new String[] {conv})) {
                    if (c.moveToFirst() && m.text.equals(c.getString(1))) found = c.getLong(0);
                }
                if (found >= 0) {
                    ContentValues v = new ContentValues();
                    v.put("time", m.time);
                    v.put("outgoing", 0);
                    w.update("messages", v, "id=?", new String[] {String.valueOf(found)});
                    continue;
                }
            } else if (m.outgoing) {
                // The app shows a reply back with its own time: it is matched on the text nearby.
                try (Cursor c = w.rawQuery("SELECT id, state FROM messages WHERE conv=? AND outgoing=1 AND body=?"
                        + " AND ABS(time-?)<300000 LIMIT 1", new String[] {conv, m.text, String.valueOf(m.time)})) {
                    if (c.moveToFirst()) {
                        found = c.getLong(0);
                        state = c.getInt(1);
                    }
                }
            } else {
                try (Cursor c = w.rawQuery("SELECT id FROM messages WHERE conv=? AND outgoing=0 AND body=?"
                        + " AND time=? LIMIT 1", new String[] {conv, m.text, String.valueOf(m.time)})) {
                    if (c.moveToFirst()) found = c.getLong(0);
                }
            }
            if (found >= 0) {
                // Seen again in the app's notification: a reply sent from the Hub has arrived.
                ContentValues v = new ContentValues();
                if (state != 0 && !m.pending) v.put("state", 0);
                if (m.face != null) v.put("face", m.face);
                if (m.pic != null) v.put("pic", m.pic);
                if (v.size() > 0) w.update("messages", v, "id=?", new String[] {String.valueOf(found)});
                continue;
            }
            ContentValues v = new ContentValues();
            v.put("conv", conv);
            v.put("sender", m.sender);
            v.put("body", m.text);
            v.put("time", m.time);
            v.put("outgoing", m.outgoing ? 1 : 0);
            v.put("face", m.face);
            v.put("pic", m.pic);
            v.put("state", m.pending ? 1 : 0);
            v.put("fold", fold(m.sender, m.text));
            w.insert("messages", null, v);
        }
    }

    List<HubItem.Msg> messages(String conv) {
        ArrayList<HubItem.Msg> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("messages", MSG_COLS, "conv=?", new String[] {conv},
                null, null, "time ASC, id ASC")) {
            while (c.moveToNext()) {
                HubItem.Msg m = new HubItem.Msg();
                m.sender = c.getString(0);
                m.text = c.getString(1);
                m.time = c.getLong(2);
                m.outgoing = c.getInt(3) != 0;
                m.face = c.getString(4);
                m.pic = c.getString(5);
                m.pending = c.getInt(6) != 0;
                out.add(m);
            }
        }
        return out;
    }

    int messageCount(String conv) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM messages WHERE conv=?",
                new String[] {conv})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    /** A reply sent from the Hub has been taken up by its app: it is no longer "on its way". */
    void confirmSent(String conv) {
        ContentValues v = new ContentValues();
        v.put("state", 0);
        getWritableDatabase().update("messages", v, "conv=? AND state<>0", new String[] {conv});
    }

    /** One place where the words searched for were found. */
    static final class Hit {
        /** The row's id, for a row found by its own words; 0 for a message. */
        long item;
        /** The conversation, for a message found in it. */
        String conv;
        /** Who wrote the message, or the row's title. */
        String sender;
        String line;
        long time;
    }

    /** Rows and messages of that time or later that hold the folded words, the newest first. */
    List<Hit> search(String folded, int max, long since) {
        ArrayList<Hit> out = new ArrayList<>();
        String like = "%" + folded.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        SQLiteDatabase r = getReadableDatabase();
        String[] asked = {like, String.valueOf(since)};
        try (Cursor c = r.rawQuery("SELECT id, body, time, title FROM items WHERE fold LIKE ? ESCAPE '\\' AND time>=?"
                + " ORDER BY time DESC LIMIT " + max, asked)) {
            while (c.moveToNext()) {
                Hit h = new Hit();
                h.item = c.getLong(0);
                h.line = c.getString(1);
                h.time = c.getLong(2);
                h.sender = c.getString(3);
                out.add(h);
            }
        }
        try (Cursor c = r.rawQuery("SELECT conv, sender, body, time FROM messages WHERE fold LIKE ? ESCAPE '\\'"
                + " AND time>=? ORDER BY time DESC LIMIT " + max, asked)) {
            while (c.moveToNext()) {
                Hit h = new Hit();
                h.conv = c.getString(0);
                h.sender = c.getString(1);
                h.line = c.getString(2);
                h.time = c.getLong(3);
                out.add(h);
            }
        }
        return out;
    }

    /** The conversations in which a picture was sent since that time. */
    java.util.HashSet<String> withPictures(long since) {
        java.util.HashSet<String> out = new java.util.HashSet<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT DISTINCT conv FROM messages WHERE pic IS NOT NULL"
                + " AND time>=?", new String[] {String.valueOf(since)})) {
            while (c.moveToNext()) out.add(c.getString(0));
        }
        return out;
    }

    // ---- drafts --------------------------------------------------------------------------

    HashMap<String, String> drafts() {
        HashMap<String, String> out = new HashMap<>();
        try (Cursor c = getReadableDatabase().query("drafts", new String[] {"conv", "body"}, null, null, null, null,
                null)) {
            while (c.moveToNext()) out.put(c.getString(0), c.getString(1));
        }
        return out;
    }

    void saveDraft(String key, String body) {
        SQLiteDatabase w = getWritableDatabase();
        if (body == null || body.isEmpty()) {
            w.delete("drafts", "conv=?", new String[] {key});
            return;
        }
        ContentValues v = new ContentValues();
        v.put("conv", key);
        v.put("body", body);
        v.put("time", System.currentTimeMillis());
        w.insertWithOnConflict("drafts", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** The files of faces and pictures that rows and messages still point to. */
    java.util.HashSet<String> filesInUse() {
        java.util.HashSet<String> out = new java.util.HashSet<>();
        for (String sql : new String[] {"SELECT DISTINCT face FROM items WHERE face IS NOT NULL",
                "SELECT DISTINCT face FROM messages WHERE face IS NOT NULL",
                "SELECT DISTINCT pic FROM items WHERE pic IS NOT NULL",
                "SELECT DISTINCT pic FROM messages WHERE pic IS NOT NULL"}) {
            try (Cursor c = getReadableDatabase().rawQuery(sql, null)) {
                while (c.moveToNext()) out.add(c.getString(0));
            }
        }
        return out;
    }

    // ---- rules ---------------------------------------------------------------------------

    HashMap<String, Rule> rules() {
        HashMap<String, Rule> out = new HashMap<>();
        try (Cursor c = getReadableDatabase().query("rules",
                new String[] {"rkey", "hidden", "muted", "priority", "kind", "pos", "colour", "place"}, null, null, null, null, null)) {
            while (c.moveToNext()) {
                Rule r = new Rule();
                r.hidden = c.getInt(1) != 0;
                r.muted = c.getInt(2) != 0;
                r.priority = c.getInt(3) != 0;
                r.kind = c.getInt(4);
                r.pos = c.getInt(5);
                r.colour = c.getInt(6);
                r.place = c.getInt(7);
                out.put(c.getString(0), r);
            }
        }
        return out;
    }

    /** Writes a rule; one that says nothing any more is removed. */
    void saveRule(String key, Rule r) {
        SQLiteDatabase w = getWritableDatabase();
        if (r.plain()) {
            w.delete("rules", "rkey=?", new String[] {key});
            return;
        }
        ContentValues v = new ContentValues();
        v.put("rkey", key);
        v.put("hidden", r.hidden ? 1 : 0);
        v.put("muted", r.muted ? 1 : 0);
        v.put("priority", r.priority ? 1 : 0);
        v.put("kind", r.kind);
        v.put("pos", r.pos);
        v.put("colour", r.colour);
        v.put("place", r.place);
        w.insertWithOnConflict("rules", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    // ---- what makes a message a priority by its words ---------------------------------------

    ArrayList<WordRule> wordRules() {
        ArrayList<WordRule> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("words", new String[] {"words", "sender", "pkg"}, null, null, null,
                null, "id")) {
            while (c.moveToNext()) out.add(new WordRule(c.getString(0), c.getString(1), c.getString(2)));
        }
        return out;
    }

    /** Writes them all, in the place of those that were there. */
    void saveWordRules(List<WordRule> rules) {
        SQLiteDatabase w = getWritableDatabase();
        w.beginTransaction();
        try {
            w.delete("words", null, null);
            for (WordRule r : rules) {
                ContentValues v = new ContentValues();
                v.put("words", r.words);
                v.put("sender", r.sender);
                v.put("pkg", r.pkg);
                w.insert("words", null, v);
            }
            w.setTransactionSuccessful();
        } finally {
            w.endTransaction();
        }
    }
}
