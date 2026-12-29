/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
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
 * with read state and conversation history. All of it stays in a private database on the device
 * ({@link HubDb}); {@link Notes} reads the notifications, {@link Faces} keeps the pictures.
 *
 * Methods are called on the main thread; database writes go to the worker thread.
 */
public final class HubStore {
    public interface MessagesCallback {
        void onMessages(List<HubItem.Msg> messages);
    }

    private static final int MAX_ITEMS = 500;
    /** How long a deleted entry can be had back. */
    public static final int UNDO_MILLIS = 6000;
    private static final java.util.Comparator<HubItem> BY_TIME = (a, b) -> Long.compare(b.time, a.time);
    /** Where the hidden apps were kept before the rules table; read once and moved there. */
    private static final String KEY_HIDDEN_OLD = "hub_hidden";

    private final Context context;
    private final HubDb db;
    private final Faces faces;
    private final Pictures pictures;
    private final People people;
    /** Answers offered for a conversation: the app's own choices, then those Android works out. */
    private final HashMap<String, List<CharSequence>> suggestions = new HashMap<>();
    /** What was typed in answer to an entry and not sent, by conversation or entry. */
    private HashMap<String, String> drafts = new HashMap<>();
    private final ArrayList<HubItem> items = new ArrayList<>();
    private final HashMap<String, StatusBarNotification> live = new HashMap<>();
    private final HashMap<String, Notification.Action> replies = new HashMap<>();
    /**
     * The notifications seen last, kept a while after they leave the status bar: reading an entry
     * takes its notification away, and its actions (Archive, Call back) must still be at hand.
     */
    private final java.util.LinkedHashMap<String, StatusBarNotification> recent =
            new java.util.LinkedHashMap<String, StatusBarNotification>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, StatusBarNotification> eldest) {
                    return size() > 80;
                }
            };
    /** Where the notification of each message led, while the launcher runs: a link cannot be written down. */
    private final java.util.LinkedHashMap<String, PendingIntent> places =
            new java.util.LinkedHashMap<String, PendingIntent>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, PendingIntent> eldest) {
                    return size() > 400;
                }
            };
    private final ArrayList<Runnable> listeners = new ArrayList<>();
    /** Deleted a moment ago: gone from the list, not yet from the database. */
    private final ArrayList<HubItem> bin = new ArrayList<>();
    private final Runnable emptyBin = this::commitDeletes;
    private final Runnable laterDue = this::bringBackDue;
    /** Reads the call log and the text messages again, a moment after they changed. */
    private final Runnable readPhone = this::reloadPhone;
    private android.database.ContentObserver phoneObserver;
    private HashMap<String, HubDb.Rule> rules = new HashMap<>();
    private Set<String> hidden = new HashSet<>();
    /** What makes a message a priority by its words; the number goes up when they change. */
    private List<WordRule> wordRules = new ArrayList<>();
    private int wordsVersion = 1;
    private String smsPackage;
    private String dialerPackage;

    private final Notes.Env env = new Notes.Env() {
        @Override
        public boolean hidden(String pkg) {
            return hidden.contains(pkg);
        }

        @Override
        public String smsPackage() {
            return HubStore.this.smsPackage();
        }

        @Override
        public String dialerPackage() {
            return HubStore.this.dialerPackage();
        }

        @Override
        public boolean showSilent() {
            return Prefs.bool(context, Prefs.HUB_SILENT, false);
        }

        @Override
        public int kindFor(String pkg) {
            HubDb.Rule r = rules.get("p:" + pkg);
            return r == null ? -1 : r.kind;
        }

        @Override
        public long keep() {
            return keepMillis();
        }
    };

    public HubStore(Context context) {
        this.context = context;
        db = new HubDb(context);
        faces = new Faces(context);
        pictures = new Pictures(context);
        people = new People(context);
        loadAll();
        lookUpPeople();
        sourcesChanged();
    }

    public Faces faces() {
        return faces;
    }

    public Pictures pictures() {
        return pictures;
    }

    // ---- contacts ------------------------------------------------------------------------

    public People people() {
        return people;
    }

    /** The contact an entry is from, as far as it has been looked up; null when none is known. */
    public People.Person personOf(HubItem it) {
        return people.cached(senderKey(it));
    }

    /** Looks the entry's sender up among the contacts, if that is allowed; answers on the main thread. */
    public void findPerson(final HubItem it, final People.Callback cb) {
        if (it.kind == HubItem.KIND_NOTIFICATION) {
            if (cb != null) cb.onPerson(null);
            return;
        }
        final boolean had = people.lookedUp(senderKey(it));
        people.find(senderKey(it), it.person, it.conv != null && it.title != null ? it.title : it.title, p -> {
            if (p != null && !had) usePerson(it, p);
            if (cb != null) cb.onPerson(p);
        });
    }

    /** A contact was found for an entry: its picture is the one to show, and a favourite is a priority sender. */
    private void usePerson(HubItem it, People.Person p) {
        if (p.photo != null) {
            String key = it.conv != null ? it.conv : it.pkg + "|" + it.title;
            String name = faces.keep(key, null, Icon.createWithContentUri(p.photo));
            if (name != null && !name.equals(it.face)) {
                it.face = name;
                save(it);
            }
        }
        changed();
    }

    /** Contacts were allowed, or changed: every sender is looked up afresh. */
    public void peopleChanged() {
        people.forget();
        lookUpPeople();
    }

    private void lookUpPeople() {
        if (!People.allowed(context)) return;
        for (HubItem it : new ArrayList<>(items)) {
            if (it.kind != HubItem.KIND_NOTIFICATION) findPerson(it, null);
        }
    }

    /** The answers offered for an entry, as the app and Android gave them; empty when there are none. */
    public List<CharSequence> suggestionsFor(HubItem it) {
        List<CharSequence> l = suggestions.get(replyKey(it.conv, it.key));
        return l == null ? new ArrayList<>() : l;
    }

    // ---- drafts and quick replies --------------------------------------------------------

    private static String draftKey(HubItem it) {
        return it.conv != null ? it.conv : "i:" + it.pkg + "|" + it.title;
    }

    public String draftFor(HubItem it) {
        String d = drafts.get(draftKey(it));
        return d == null ? "" : d;
    }

    /** Remembers what is being written; an empty text forgets it. */
    public void setDraft(HubItem it, String text) {
        final String key = draftKey(it);
        final String body = text == null ? "" : text;
        String before = drafts.get(key);
        if (body.equals(before == null ? "" : before)) return;
        if (body.isEmpty()) drafts.remove(key);
        else drafts.put(key, body);
        App.IO.execute(() -> {
            try {
                db.saveDraft(key, body);
            } catch (RuntimeException ignored) {
                // The draft holds for this session.
            }
        });
        // The list shows that there is a draft, not what it says: it changes only when one starts or ends.
        if (body.isEmpty() != (before == null || before.isEmpty())) changed();
    }

    /** The user's ready answers, one a line in the settings; a few to begin with. */
    public List<String> quickReplies() {
        ArrayList<String> out = new ArrayList<>();
        String saved = Prefs.get(context).getString(Prefs.HUB_QUICK_REPLIES, null);
        if (saved == null) {
            for (int id : new int[] {io.github.giannoccarol.mora10.R.string.hub_quick_1,
                    io.github.giannoccarol.mora10.R.string.hub_quick_2, io.github.giannoccarol.mora10.R.string.hub_quick_3,
                    io.github.giannoccarol.mora10.R.string.hub_quick_4}) {
                out.add(context.getString(id));
            }
        } else {
            for (String line : saved.split("\n")) if (!line.trim().isEmpty()) out.add(line.trim());
        }
        return out;
    }

    public void setQuickReplies(List<String> replies) {
        Prefs.put(context, Prefs.HUB_QUICK_REPLIES, TextUtils.join("\n", replies));
    }

    // ---- search --------------------------------------------------------------------------

    /** An entry in which the words were found, with the line that holds them. */
    public static final class Found {
        public HubItem item;
        public String line;
        /** The time of the message found, to open the conversation at it; 0 for the entry itself. */
        public long time;
    }

    public interface FoundCallback {
        void onFound(List<Found> found);
    }

    /** What narrows a search of the Hub beside its words. */
    public static final class Filter {
        public static final int ANYWHERE = 0;
        /** Only the name of who wrote. */
        public static final int SENDER = 1;
        /** Only what was written. */
        public static final int WORDS = 2;

        public int where = ANYWHERE;
        /** Only entries in which a picture was sent. */
        public boolean pictures;
        /** Nothing older than this; 0 for any time. */
        public long since;

        /** As it is now, for a search that goes on while the user changes it. */
        Filter copy() {
            Filter f = new Filter();
            f.where = where;
            f.pictures = pictures;
            f.since = since;
            return f;
        }

        /** The words of an entry, or of a message, that are looked through, folded. */
        String of(String sender, String text) {
            return HubDb.fold(where == WORDS ? null : sender, where == SENDER ? null : text);
        }
    }

    public interface PicturesCallback {
        void onPictures(Set<String> conversations);
    }

    /** The conversations in which a picture was sent since a time; answers on the main thread. */
    public void withPictures(final long since, final PicturesCallback cb) {
        App.IO.execute(() -> {
            Set<String> found;
            try {
                found = db.withPictures(since);
            } catch (RuntimeException e) {
                found = new HashSet<>();
            }
            final Set<String> all = found;
            App.MAIN.post(() -> cb.onPictures(all));
        });
    }

    /** Looks through rows and through every message kept; answers on the main thread. */
    public void search(final String folded, final Filter filter, final FoundCallback cb) {
        App.IO.execute(() -> {
            final List<Found> found = searchNow(folded, filter, new ArrayList<>(items));
            App.MAIN.post(() -> cb.onFound(found));
        });
    }

    /** The same, at once: for the home's search, which runs on the worker thread already. */
    public List<Found> searchNow(String folded, List<HubItem> among) {
        return searchNow(folded, new Filter(), among);
    }

    private List<Found> searchNow(String folded, Filter filter, List<HubItem> among) {
        ArrayList<Found> out = new ArrayList<>();
        List<HubDb.Hit> hits;
        try {
            hits = db.search(folded, filter.where == Filter.ANYWHERE ? 200 : 600, filter.since);
        } catch (RuntimeException e) {
            return out;
        }
        HashSet<HubItem> seen = new HashSet<>();
        // Rows that come from the phone's records are not in the database: their own words here,
        // and the text messages asked of the phone.
        for (HubItem it : among) {
            if (it.source == HubItem.SRC_NOTIFICATION || it.time < filter.since
                    || !filter.of(it.title, it.text).contains(folded)) {
                continue;
            }
            Found f = new Found();
            f.item = it;
            f.line = it.text;
            if (seen.add(it)) out.add(f);
        }
        // A text message has no name of its own to look in: who wrote it is the row's title.
        if (Sources.smsOn(context) && filter.where != Filter.SENDER) {
            for (SmsSource.Hit h : SmsSource.search(context, folded,
                    Math.max(filter.since, System.currentTimeMillis() - keepMillis()))) {
                for (HubItem it : among) {
                    if (!h.conv.equals(it.conv) || !seen.add(it)) continue;
                    Found f = new Found();
                    f.item = it;
                    f.line = h.line;
                    f.time = h.time;
                    out.add(f);
                }
            }
        }
        for (HubDb.Hit h : hits) {
            if (filter.where != Filter.ANYWHERE && !filter.of(h.sender, h.line).contains(folded)) continue;
            HubItem item = null;
            for (HubItem it : among) {
                if (h.conv != null ? h.conv.equals(it.conv) : it.id == h.item) {
                    item = it;
                    break;
                }
            }
            // One line an entry: the entry's own words first, else its newest message that matches.
            if (item == null || !seen.add(item)) continue;
            Found f = new Found();
            f.item = item;
            f.line = h.line;
            f.time = h.conv != null ? h.time : 0;
            out.add(f);
        }
        return out;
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

    /** What is unread in the Hub's own list: an account that is seen only by itself is not counted. */
    public int unreadTotal() {
        int n = 0;
        for (HubItem it : items) if (it.unread && it.later == 0 && inHub(it)) n++;
        return n;
    }

    public int unreadFor(String pkg) {
        int n = 0;
        for (HubItem it : items) if (it.unread && it.later == 0 && it.pkg.equals(pkg)) n++;
        return n;
    }

    /**
     * What is unread of an app in one profile: the copy of an app in a work profile counts its
     * own notifications, and the user's own copy all the others.
     *
     * @param serial the profile's serial number, as a notification's row records it
     * @param work the profile is one beside the launcher's own
     */
    public int unreadFor(String pkg, long serial, boolean work) {
        int n = 0;
        for (HubItem it : items) {
            if (it.unread && it.later == 0 && it.pkg.equals(pkg) && ofProfile(it, serial, work)) n++;
        }
        return n;
    }

    private static boolean ofProfile(HubItem it, long serial, boolean work) {
        return work ? it.user == serial : !App.get().apps().workSerials().contains(it.user);
    }

    /**
     * The newest unread entry of an app in one profile, shown on its Active Frame: who wrote on the
     * first line and what they wrote on the second, or the one of the two there is.
     */
    public String snippetFor(String pkg, long serial, boolean work) {
        for (HubItem it : items) {
            if (it.unread && it.later == 0 && it.pkg.equals(pkg) && ofProfile(it, serial, work)) {
                if (TextUtils.isEmpty(it.title)) return it.text;
                if (TextUtils.isEmpty(it.text)) return it.title;
                return it.title + "\n" + it.text;
            }
        }
        return null;
    }

    /** The newest unread line of an app, shown on its Active Frame. */
    public String snippetFor(String pkg) {
        for (HubItem it : items) {
            if (it.unread && it.later == 0 && it.pkg.equals(pkg)) {
                if (TextUtils.isEmpty(it.title)) return it.text;
                if (TextUtils.isEmpty(it.text)) return it.title;
                return it.title + "\n" + it.text;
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
        rule("p:" + pkg).hidden = hide;
        saveRule("p:" + pkg);
        if (hide) {
            for (int i = items.size() - 1; i >= 0; i--) {
                if (items.get(i).pkg.equals(pkg)) removeAt(i);
            }
        } else {
            HubService.resync();
        }
        changed();
    }

    // ---- rules ---------------------------------------------------------------------------

    /** The rule for an app ("p:" and its package) or a conversation ("c:" and its id), made if new. */
    private HubDb.Rule rule(String key) {
        HubDb.Rule r = rules.get(key);
        if (r == null) {
            r = new HubDb.Rule();
            rules.put(key, r);
        }
        return r;
    }

    private void saveRule(final String key) {
        final HubDb.Rule r = rule(key);
        if (r.plain()) rules.remove(key);
        final HubDb.Rule now = r.copy();
        HashSet<String> next = new HashSet<>();
        for (java.util.Map.Entry<String, HubDb.Rule> e : rules.entrySet()) {
            if (e.getKey().startsWith("p:") && e.getValue().hidden) next.add(e.getKey().substring(2));
        }
        hidden = next;
        App.IO.execute(() -> {
            try {
                db.saveRule(key, now);
            } catch (RuntimeException ignored) {
                // The rule holds for this session.
            }
        });
    }

    /**
     * How the accounts are set, for a file the user keeps. What is decided for a person is not in
     * it, nor the words that make a priority, nor what is set for one mailbox, whose key holds its
     * address.
     */
    public org.json.JSONArray accountRules() throws org.json.JSONException {
        org.json.JSONArray out = new org.json.JSONArray();
        for (java.util.Map.Entry<String, HubDb.Rule> e : rules.entrySet()) {
            if (!ofAccount(e.getKey())) continue;
            HubDb.Rule r = e.getValue();
            out.put(new org.json.JSONObject().put("key", e.getKey()).put("hidden", r.hidden).put("muted", r.muted)
                    .put("priority", r.priority).put("kind", r.kind).put("pos", r.pos).put("colour", r.colour)
                    .put("place", r.place));
        }
        return out;
    }

    private static boolean ofAccount(String key) {
        return (key.startsWith("p:") || key.startsWith("a:")) && key.indexOf('|') < 0;
    }

    /** The same, back from the file, in the place of how they are set now. */
    public void setAccountRules(org.json.JSONArray saved) {
        if (saved == null) return;
        ArrayList<String> keys = new ArrayList<>();
        for (String k : rules.keySet()) if (ofAccount(k)) keys.add(k);
        for (String k : keys) {
            rules.put(k, new HubDb.Rule());
            saveRule(k);
        }
        for (int i = 0; i < saved.length(); i++) {
            org.json.JSONObject o = saved.optJSONObject(i);
            String key = o == null ? "" : o.optString("key");
            if (!ofAccount(key)) continue;
            HubDb.Rule r = rule(key);
            r.hidden = o.optBoolean("hidden");
            r.muted = o.optBoolean("muted");
            r.priority = o.optBoolean("priority");
            r.kind = o.optInt("kind", -1);
            r.pos = o.optInt("pos", -1);
            r.colour = Math.max(0, Math.min(io.github.giannoccarol.mora10.Look.MARKS.length, o.optInt("colour")));
            r.place = Math.max(Accounts.BOTH, Math.min(Accounts.ALONE, o.optInt("place")));
            saveRule(key);
        }
        for (int i = items.size() - 1; i >= 0; i--) if (hidden.contains(items.get(i).pkg)) removeAt(i);
        HubService.resync();
        changed();
    }

    public StatusBarNotification liveFor(HubItem it) {
        return it.key == null ? null : live.get(it.key);
    }

    /** The entry's notification as it was last seen, posted still or not: for the actions it offers. */
    public StatusBarNotification lastFor(HubItem it) {
        if (it.key == null) return null;
        StatusBarNotification sbn = live.get(it.key);
        return sbn != null ? sbn : recent.get(it.key);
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

    public void onPosted(StatusBarNotification sbn, NotificationListenerService.RankingMap ranking) {
        if (apply(sbn, ranking, true)) changed();
    }

    /**
     * A notification left the status bar. The row is read when the user or the app took it away
     * (touched, cleared, read in the app); one that timed out, was put off or lost its channel
     * stays as it was.
     */
    public void onRemoved(StatusBarNotification sbn, int reason) {
        String key = sbn.getKey();
        live.remove(key);
        boolean dealtWith = reason == NotificationListenerService.REASON_CLICK
                || reason == NotificationListenerService.REASON_CANCEL
                || reason == NotificationListenerService.REASON_CANCEL_ALL
                || reason == NotificationListenerService.REASON_APP_CANCEL
                || reason == NotificationListenerService.REASON_APP_CANCEL_ALL
                || reason == NotificationListenerService.REASON_LISTENER_CANCEL
                || reason == NotificationListenerService.REASON_LISTENER_CANCEL_ALL
                || reason == NotificationListenerService.REASON_GROUP_SUMMARY_CANCELED;
        boolean any = false;
        for (HubItem it : items) {
            if (!key.equals(it.key)) continue;
            if (it.active || (it.unread && dealtWith)) {
                it.active = false;
                if (dealtWith) {
                    it.unread = false;
                    it.seen = System.currentTimeMillis();
                }
                save(it);
                any = true;
            }
            if (it.conv != null && reason == NotificationListenerService.REASON_APP_CANCEL) confirmSent(it.conv);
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
        Notes.Parsed p = Notes.parse(context, sbn, ranking, env);
        if (p == null) return false;
        String key = sbn.getKey();
        String pkg = sbn.getPackageName();
        live.put(key, sbn);
        recent.put(key, sbn);
        Notification.Action reply = Replies.findReply(sbn.getNotification());
        if (reply != null) replies.put(replyKey(p.conv, key), reply);
        if (p.app != null) Accounts.learn(context, pkg, p.app);
        // With the call log or the text messages read from the phone, their notifications say
        // nothing new: the row comes from the phone's own record, a moment later.
        if (p.kind == HubItem.KIND_CALL && fromPhoneApp(pkg) && Sources.callsOn(context)) {
            scheduleReadPhone();
            return false;
        }
        if (p.kind == HubItem.KIND_MESSAGE && pkg.equals(smsPackage()) && Sources.smsOn(context)) {
            ArrayList<String> said = new ArrayList<>();
            said.add(p.text);
            if (p.lines != null) for (Notes.Line l : p.lines) said.add(l.msg.text);
            if (SmsSource.covers(context, p.title, said, sbn.getPostTime() - 10 * 60 * 1000)) {
                scheduleReadPhone();
                return false;
            }
        }

        HubItem it = null;
        for (HubItem i : items) {
            if (p.conv != null) {
                if (!p.conv.equals(i.conv)) continue;
            } else {
                // A notification that went away stays in the Hub as history: a later one with the
                // same key is a new entry, unless it is the very same content seen again.
                if (i.conv != null) continue;
                boolean same = TextUtils.equals(i.title, p.title) && TextUtils.equals(i.text, p.text);
                if (key.equals(i.key)) {
                    if (!i.active && !same) continue;
                } else if (i.active || !same || i.user != p.user || !i.pkg.equals(pkg)
                        || (p.mistimed ? p.time - i.time > 24 * 60 * 60 * 1000L : i.time != p.time)) {
                    // Under another key it is the same entry only when its app posts again what
                    // went away, word for word and with the time it had: read, it stays read. With
                    // a time that says nothing (an appointment's, still to come), within a day.
                    continue;
                }
            }
            it = i;
            break;
        }
        boolean isNew = it == null;
        if (isNew) {
            it = new HubItem();
            it.pkg = pkg;
            it.conv = p.conv;
            items.add(it);
        }
        ArrayList<HubItem.Msg> msgs = p.msgs();
        boolean hidden = !msgs.isEmpty() && msgs.get(msgs.size() - 1).hidden;
        // Android hides the name too, and puts the app's in its place: the row keeps the one it had.
        if (hidden && !isNew && !TextUtils.isEmpty(it.title)) p.title = it.title;
        boolean differs = !TextUtils.equals(it.text, p.text) || !TextUtils.equals(it.title, p.title)
                // Hidden messages all read the same: posted again, it is most likely another.
                || (hidden && fresh);
        boolean held = !isNew && (it.unread || !differs) && byWords(it);
        // The newest message of a conversation the user wrote himself is not "unread".
        boolean lastOutgoing = !msgs.isEmpty() && msgs.get(msgs.size() - 1).outgoing;
        it.key = key;
        it.kind = p.kind;
        it.title = p.title;
        it.text = p.text;
        it.active = true;
        it.user = p.user;
        it.important = p.important;
        it.shortcut = p.shortcut;
        it.person = p.person;
        it.sub = p.sub;
        String faceFrom = keepFaces(it, p);
        keepPictures(it, p, key);
        ArrayList<CharSequence> offered = new ArrayList<>();
        if (p.choices != null) Collections.addAll(offered, p.choices);
        if (p.smartReplies != null) offered.addAll(p.smartReplies);
        if (offered.isEmpty()) suggestions.remove(replyKey(p.conv, key));
        else suggestions.put(replyKey(p.conv, key), offered);
        it.lastOut = lastOutgoing;
        if (isNew || differs) {
            it.time = p.time;
            it.unread = !lastOutgoing && (fresh || isNew);
        }
        if (!wordRules.isEmpty()) {
            // The words that made it a priority may be in a line before the last.
            if (it.unread) for (HubItem.Msg m : msgs) held |= !m.outgoing && m.time > it.seen && said(it, m.text);
            it.held = held && (it.unread || !differs);
        }
        if (it.later > 0 && (differs || it.later <= System.currentTimeMillis() + 60000)) {
            // Put off, and here again: its time has come, or something new was said meanwhile.
            it.later = 0;
            if (!differs) {
                it.unread = true;
                it.time = System.currentTimeMillis();
            }
            scheduleLater();
        }
        if (isMuted(it)) it.unread = false;
        Collections.sort(items, BY_TIME);
        save(it);
        if (p.conv != null && !msgs.isEmpty()) saveMessages(p.conv, msgs);
        PendingIntent place = sbn.getNotification().contentIntent;
        if (p.conv != null && place != null) {
            for (HubItem.Msg m : msgs) {
                if (!places.containsKey(placeKey(p.conv, m))) places.put(placeKey(p.conv, m), place);
            }
        }
        // The app posted again after a reply from the Hub: it has taken the reply up.
        if (p.conv != null) confirmSent(p.conv);
        while (items.size() > MAX_ITEMS && trimOldest()) {
            // One row less.
        }

        Diag.Entry d = new Diag.Entry();
        d.pkg = pkg;
        d.kind = p.kind;
        d.messagingStyle = p.messagingStyle;
        d.conv = p.conv == null ? "" : p.shortcut != null ? "shortcut" : "name";
        d.group = p.group;
        d.reply = reply != null;
        d.markRead = Replies.findMarkRead(sbn.getNotification()) != null;
        d.face = faceFrom;
        d.picture = p.picture != null || hasPicture(p);
        d.suggestions = (p.choices == null ? 0 : p.choices.length) + (p.smartReplies == null ? 0 : p.smartReplies.size());
        d.time = System.currentTimeMillis();
        Diag.note(context, d);
        if (isNew) findPerson(it, null);
        return true;
    }

    private static boolean hasPicture(Notes.Parsed p) {
        if (p.lines != null) for (Notes.Line l : p.lines) if (l.data != null) return true;
        return false;
    }

    /**
     * Keeps the pictures of who wrote: one for the row (people only: a plain notification shows
     * its app), and one for each sender of a group. Says where the row's picture came from.
     */
    private String keepFaces(HubItem it, Notes.Parsed p) {
        if (p.kind == HubItem.KIND_NOTIFICATION) return "";
        String from = "";
        Icon icon = p.largeIcon;
        if (icon != null) from = "large";
        if (p.lines != null && !p.group) {
            for (int i = p.lines.size() - 1; i >= 0; i--) {
                Notes.Line l = p.lines.get(i);
                if (!l.msg.outgoing && l.face != null) {
                    icon = l.face;
                    from = "person";
                    break;
                }
            }
        }
        if (p.shortcutInfo != null) from = "shortcut";
        String key = p.conv != null ? p.conv : it.pkg + "|" + p.title;
        People.Person contact = people.cached(senderKey(it));
        String name;
        if (contact != null && contact.photo != null && !p.group) {
            // The picture in the user's own contacts comes before the one the app sends.
            name = faces.keep(key, null, Icon.createWithContentUri(contact.photo));
            from = "contact";
        } else {
            name = faces.keep(key, p.shortcutInfo, icon);
        }
        if (name != null) it.face = name;
        if (p.group && p.lines != null) {
            for (Notes.Line l : p.lines) {
                if (!l.msg.outgoing && l.face != null) {
                    l.msg.face = faces.keep(p.conv + "|" + l.msg.sender, null, l.face);
                }
            }
        }
        return name == null ? "" : from;
    }

    /** Keeps the pictures a notification carries, unless the user would rather the Hub kept none. */
    private void keepPictures(HubItem it, Notes.Parsed p, String key) {
        if (!Prefs.bool(context, Prefs.HUB_PICTURES, true)) return;
        if (p.picture != null) {
            it.pic = pictures.keep(it.pkg + "|" + key + "|" + p.title + "|" + p.text, p.picture);
        }
        if (p.lines == null) return;
        String last = null;
        for (Notes.Line l : p.lines) {
            if (l.data == null) continue;
            l.msg.pic = pictures.keep(p.conv + "|" + l.msg.time + "|" + l.msg.sender, l.data);
            last = l.msg.pic;
        }
        // The row is marked when the newest message is a picture.
        Notes.Line newest = p.lines.isEmpty() ? null : p.lines.get(p.lines.size() - 1);
        it.pic = newest != null && newest.data != null ? last : p.picture != null ? it.pic : null;
    }

    private void confirmSent(final String conv) {
        App.IO.execute(() -> {
            try {
                db.confirmSent(conv);
            } catch (RuntimeException ignored) {
                // The mark stays: nothing else depends on it.
            }
        });
    }

    /** Drops the oldest row that is not flagged; false when there is none to drop. */
    private boolean trimOldest() {
        for (int i = items.size() - 1; i >= 0; i--) {
            if (!items.get(i).flagged) {
                removeAt(i);
                return true;
            }
        }
        return false;
    }

    // ---- actions on rows -----------------------------------------------------------------

    public void setRead(HubItem it, boolean read) {
        if (it.unread == !read) return;
        it.unread = !read;
        if (read) it.seen = System.currentTimeMillis();
        save(it);
        if (read && it.source != HubItem.SRC_NOTIFICATION && it.title != null
                && Prefs.bool(context, Prefs.HUB_MARK_READ, true)) {
            // The notification its app keeps for it, which made no row here, goes with it.
            for (StatusBarNotification sbn : new ArrayList<>(live.values())) {
                String from = sbn.getPackageName();
                if (it.source == HubItem.SRC_SMS ? !from.equals(smsPackage()) : !fromPhoneApp(from)) continue;
                android.os.Bundle x = sbn.getNotification().extras;
                if (x == null) continue;
                String words = x.getCharSequence(Notification.EXTRA_TITLE) + " " + x.getCharSequence(Notification.EXTRA_TEXT);
                if (words.contains(it.title)) HubService.cancel(sbn.getKey());
            }
        }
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
        ArrayList<HubItem> one = new ArrayList<>();
        one.add(it);
        deleteAll(one);
    }

    /**
     * Takes entries out of the Hub. For a few seconds they can be had back with
     * {@link #undoDelete()}; then they go from the database, and their notifications from the
     * status bar.
     */
    public void deleteAll(List<HubItem> subset) {
        commitDeletes();
        for (HubItem it : new ArrayList<>(subset)) {
            if (!items.remove(it)) continue;
            bin.add(it);
            // Out at once, or the next look at the phone's records would bring it back meanwhile.
            if (it.source != HubItem.SRC_NOTIFICATION) Sources.setGone(context, it.conv, System.currentTimeMillis());
        }
        if (bin.isEmpty()) return;
        App.MAIN.postDelayed(emptyBin, UNDO_MILLIS);
        changed();
    }

    /** How many entries the last delete took, while they can still be had back. */
    public int deletedJustNow() {
        return bin.size();
    }

    public void undoDelete() {
        if (bin.isEmpty()) return;
        App.MAIN.removeCallbacks(emptyBin);
        for (HubItem it : bin) {
            if (it.source != HubItem.SRC_NOTIFICATION) {
                Sources.setGone(context, it.conv, 0);
                if (findConv(it.conv) == null) items.add(it);
            } else if (it.conv != null && findConv(it.conv) != null) {
                // The conversation went on while it was in the bin: the new row carries it.
                forget(it, false);
            } else {
                items.add(it);
            }
        }
        bin.clear();
        Collections.sort(items, BY_TIME);
        changed();
    }

    private void commitDeletes() {
        App.MAIN.removeCallbacks(emptyBin);
        if (bin.isEmpty()) return;
        for (HubItem it : bin) {
            if (it.active) HubService.cancel(it.key);
            forget(it, it.conv == null || findConv(it.conv) == null);
        }
        bin.clear();
        changed();
    }

    private HubItem findConv(String conv) {
        for (HubItem i : items) if (conv.equals(i.conv)) return i;
        return null;
    }

    private void forget(final HubItem it, final boolean withMessages) {
        // A row of the phone's own records was marked as gone when it was deleted.
        if (it.source != HubItem.SRC_NOTIFICATION) return;
        replies.remove(replyKey(it.conv, it.key));
        App.IO.execute(() -> {
            try {
                db.delete(it, withMessages);
            } catch (RuntimeException ignored) {
                // Already gone.
            }
        });
    }

    /** Empties the Hub for good: rows, messages, pictures and what the diagnostics page remembers. */
    public void clear() {
        App.MAIN.removeCallbacks(emptyBin);
        bin.clear();
        for (HubItem it : items) if (it.active) HubService.cancel(it.key);
        items.clear();
        replies.clear();
        faces.clear();
        pictures.clear();
        suggestions.clear();
        drafts.clear();
        Diag.clear(context);
        io.github.giannoccarol.mora10.search.History.clearHub(context);
        Sources.emptied(context);
        App.IO.execute(() -> {
            try {
                db.clear();
            } catch (RuntimeException ignored) {
                // The rows are gone from memory; the next start drops what is too old.
            }
        });
        changed();
    }

    // ---- flag, later, priority, mute -----------------------------------------------------

    public void setFlagged(List<HubItem> subset, boolean on) {
        for (HubItem it : new ArrayList<>(subset)) {
            if (it.flagged == on) continue;
            it.flagged = on;
            save(it);
        }
        changed();
    }

    /**
     * Puts entries off until a time, when they come back to the top as unread; with 0 they come
     * back now. A notification still posted is put off in the status bar too.
     */
    public void later(List<HubItem> subset, long until) {
        long now = System.currentTimeMillis();
        for (HubItem it : new ArrayList<>(subset)) {
            // A call or a text message is the phone's own record: it cannot be put off.
            if (it.source != HubItem.SRC_NOTIFICATION) continue;
            if (until > now) {
                it.later = until;
                it.unread = false;
                if (it.active) HubService.snooze(it.key, until - now);
            } else if (it.later > 0) {
                it.later = 0;
                it.unread = true;
                it.time = now;
            }
            save(it);
        }
        Collections.sort(items, BY_TIME);
        scheduleLater();
        changed();
    }

    private void scheduleLater() {
        App.MAIN.removeCallbacks(laterDue);
        long next = Long.MAX_VALUE;
        for (HubItem it : items) if (it.later > 0) next = Math.min(next, it.later);
        if (next != Long.MAX_VALUE) {
            App.MAIN.postDelayed(laterDue, Math.max(0, next - System.currentTimeMillis()) + 500);
        }
    }

    private void bringBackDue() {
        long now = System.currentTimeMillis();
        boolean any = false;
        for (HubItem it : items) {
            if (it.later > 0 && it.later <= now) {
                it.later = 0;
                it.unread = !isMuted(it);
                it.time = now;
                save(it);
                any = true;
            }
        }
        if (any) {
            Collections.sort(items, BY_TIME);
            changed();
        }
        scheduleLater();
    }

    // ---- rules for whole apps and for the accounts ----------------------------------------

    /** How an app's entries are shown: -1 as the Hub reads them, HubItem.KIND_MESSAGE or KIND_NOTIFICATION. */
    public int appKind(String pkg) {
        HubDb.Rule r = rules.get("p:" + pkg);
        return r == null ? -1 : r.kind;
    }

    /** Takes effect on what the app posts from now on. */
    public void setAppKind(String pkg, int kind) {
        rule("p:" + pkg).kind = kind;
        saveRule("p:" + pkg);
        HubService.resync();
        changed();
    }

    public boolean appMuted(String pkg) {
        HubDb.Rule r = rules.get("p:" + pkg);
        return r != null && r.muted;
    }

    public void setAppMuted(String pkg, boolean on) {
        rule("p:" + pkg).muted = on;
        saveRule("p:" + pkg);
        if (on) {
            for (HubItem i : items) {
                if (i.unread && i.pkg.equals(pkg)) {
                    i.unread = false;
                    save(i);
                }
            }
        }
        changed();
    }

    public boolean appPriority(String pkg) {
        HubDb.Rule r = rules.get("p:" + pkg);
        return r != null && r.priority;
    }

    public void setAppPriority(String pkg, boolean on) {
        rule("p:" + pkg).priority = on;
        saveRule("p:" + pkg);
        changed();
    }

    /** The rule's key for an account; see {@link HubDb.Rule}. */
    private static String keyOf(Accounts.Account a) {
        if (a.type != Accounts.APP) return "a:" + a.type;
        return a.sub == null ? "p:" + a.pkg : "p:" + a.pkg + "|" + a.sub;
    }

    /** Where an account stands among the others, as the user moved it; -1 where it usually is. */
    public int accountPos(Accounts.Account a) {
        HubDb.Rule r = rules.get(keyOf(a));
        if ((r == null || r.pos < 0) && a.sub != null) r = rules.get("p:" + a.pkg);
        return r == null ? -1 : r.pos;
    }

    /** Fixes the order of the accounts as given. */
    public void setAccountOrder(List<Accounts.Account> order) {
        HashMap<Integer, Integer> fixed = new HashMap<>();
        for (int i = 0; i < order.size(); i++) {
            Accounts.Account a = order.get(i);
            if (a.type != Accounts.APP) fixed.put(a.type, i);
            setPos(keyOf(a), i);
        }
        // A fixed account that is not in the list now (nothing is flagged, nothing put off) keeps
        // its place after the one it usually follows.
        int last = 0;
        for (int type : Accounts.USUAL) {
            Integer at = fixed.get(type);
            if (at != null) last = at;
            else setPos("a:" + type, last);
        }
        changed();
    }

    private void setPos(String key, int pos) {
        if (rule(key).pos == pos) return;
        rule(key).pos = pos;
        saveRule(key);
    }

    /** An account's colour, 1 and up in Look.MARKS; 0 for none. */
    public int accountColour(Accounts.Account a) {
        HubDb.Rule r = rules.get(keyOf(a));
        if ((r == null || r.colour == 0) && a.sub != null) r = rules.get("p:" + a.pkg);
        return r == null ? 0 : r.colour;
    }

    public void setAccountColour(Accounts.Account a, int colour) {
        rule(keyOf(a)).colour = colour;
        saveRule(keyOf(a));
        changed();
    }

    /** The colour of the account an entry belongs to; a plain notification has its app's, if that has one. */
    public int colourOf(HubItem it) {
        if (rules.isEmpty()) return 0;
        HubDb.Rule r = it.kind == HubItem.KIND_EMAIL && it.sub != null ? rules.get("p:" + it.pkg + "|" + it.sub) : null;
        if (r == null || r.colour == 0) r = rules.get("p:" + it.pkg);
        if (r == null || r.colour == 0) r = rules.get(accountKey(it));
        return r == null ? 0 : r.colour;
    }

    /** The rule's key of the account an entry shows under. */
    private String accountKey(HubItem it) {
        if (it.kind == HubItem.KIND_NOTIFICATION) return "a:" + Accounts.NOTIFICATIONS;
        if (it.kind == HubItem.KIND_CALL) return "a:" + Accounts.CALLS;
        if (it.kind == HubItem.KIND_MESSAGE && it.pkg.equals(smsPackage())) return "a:" + Accounts.SMS;
        return "p:" + it.pkg;
    }

    /** Where an account is seen: Accounts.BOTH, IN_HUB (it is not listed) or ALONE (not in the Hub's own list). */
    public int accountPlace(Accounts.Account a) {
        HubDb.Rule r = rules.get(keyOf(a));
        if (r == null && a.sub != null) r = rules.get("p:" + a.pkg);
        if (r == null) return Accounts.BOTH;
        return a.type != Accounts.APP && r.hidden ? Accounts.IN_HUB : r.place;
    }

    public void setAccountPlace(Accounts.Account a, int place) {
        HubDb.Rule r = rule(keyOf(a));
        // A fixed account off the list was "hidden" before there were three places to choose from.
        if (a.type != Accounts.APP) r.hidden = place == Accounts.IN_HUB;
        r.place = a.type != Accounts.APP && place == Accounts.IN_HUB ? Accounts.BOTH : place;
        saveRule(keyOf(a));
        changed();
    }

    /** Whether an entry is in the Hub's own list: not when its account is seen only by itself. */
    public boolean inHub(HubItem it) {
        if (rules.isEmpty()) return true;
        String key = accountKey(it);
        HubDb.Rule r = it.kind == HubItem.KIND_EMAIL && it.sub != null ? rules.get(key + "|" + it.sub) : null;
        if (r == null) r = rules.get(key);
        return r == null || r.place != Accounts.ALONE;
    }

    /** One sender the user muted or made a priority: who, and which of the two. */
    public static final class SenderRule {
        public String key;
        public String name;
        public String pkg;
        public boolean muted;
        public boolean priority;
    }

    public List<SenderRule> senderRules() {
        ArrayList<SenderRule> out = new ArrayList<>();
        for (java.util.Map.Entry<String, HubDb.Rule> e : rules.entrySet()) {
            String key = e.getKey();
            HubDb.Rule r = e.getValue();
            if (!(key.startsWith("c:") || key.startsWith("s:")) || (!r.muted && !r.priority)) continue;
            SenderRule sr = new SenderRule();
            sr.key = key;
            sr.muted = r.muted;
            sr.priority = r.priority;
            String rest = key.substring(2);
            int bar = rest.indexOf('|');
            sr.pkg = bar > 0 ? rest.substring(0, bar) : rest;
            sr.name = bar > 0 ? rest.substring(bar + 1) : rest;
            // A conversation told apart by the app's own id has no name in its key: the row says it.
            for (HubItem it : items) {
                if (senderKey(it).equals(key) && !TextUtils.isEmpty(it.title)) {
                    sr.name = it.title;
                    break;
                }
            }
            out.add(sr);
        }
        return out;
    }

    public void clearSenderRule(String key) {
        HubDb.Rule r = rule(key);
        r.muted = false;
        r.priority = false;
        saveRule(key);
        changed();
    }

    /** The rule that speaks for one sender: the conversation, or the name an app's entry carries. */
    private static String senderKey(HubItem it) {
        return it.conv != null ? "c:" + it.conv : "s:" + it.pkg + "|" + it.title;
    }

    /** Marked by the user, a priority conversation for Android, or flagged. */
    public boolean isPriority(HubItem it) {
        if (it.flagged || it.important) return true;
        People.Person contact = people.cached(senderKey(it));
        if (contact != null && contact.starred) return true;
        HubDb.Rule r = rules.get(senderKey(it));
        if (r != null && r.priority) return true;
        r = rules.get("p:" + it.pkg);
        return (r != null && r.priority) || byWords(it);
    }

    /** What makes a message a priority by its words, as the user wrote it. */
    public List<WordRule> wordRules() {
        return new ArrayList<>(wordRules);
    }

    public void setWordRules(List<WordRule> rules) {
        final ArrayList<WordRule> next = new ArrayList<>();
        for (WordRule r : rules) if (!r.empty()) next.add(r);
        wordRules = next;
        wordsVersion++;
        for (HubItem it : items) {
            if (!it.held) continue;
            it.held = false;
            save(it);
        }
        App.IO.execute(() -> {
            try {
                db.saveWordRules(next);
            } catch (RuntimeException ignored) {
                // They hold for this session.
            }
        });
        changed();
    }

    /** Whether an entry is a priority for what it says. The answer is kept with it until either changes. */
    public boolean byWords(HubItem it) {
        if (wordRules.isEmpty()) return false;
        if (it.judged != wordsVersion || !TextUtils.equals(it.judgedText, it.text)
                || !TextUtils.equals(it.judgedTitle, it.title)) {
            it.judged = wordsVersion;
            it.judgedText = it.text;
            it.judgedTitle = it.title;
            it.byWords = said(it, it.text);
        }
        return it.byWords || it.held;
    }

    private boolean said(HubItem it, String text) {
        for (WordRule r : wordRules) if (r.matches(it.pkg, it.title, text)) return true;
        return false;
    }

    /** Whether the user marked this sender as a priority one (not what makes it show there otherwise). */
    public boolean prioritySender(HubItem it) {
        HubDb.Rule r = rules.get(senderKey(it));
        return r != null && r.priority;
    }

    public void setPrioritySender(HubItem it, boolean on) {
        rule(senderKey(it)).priority = on;
        saveRule(senderKey(it));
        changed();
    }

    /** A muted sender still writes to the Hub, but never counts as unread. */
    public boolean isMuted(HubItem it) {
        HubDb.Rule r = rules.get(senderKey(it));
        if (r != null && r.muted) return true;
        r = rules.get("p:" + it.pkg);
        return r != null && r.muted;
    }

    public void setMuted(HubItem it, boolean on) {
        rule(senderKey(it)).muted = on;
        saveRule(senderKey(it));
        if (on) {
            for (HubItem i : items) {
                if (i.unread && senderKey(i).equals(senderKey(it))) {
                    i.unread = false;
                    save(i);
                }
            }
        }
        changed();
    }

    /** Removes a row for good, without the chance to have it back. */
    private void removeAt(int index) {
        HubItem it = items.remove(index);
        forget(it, it.conv == null || findConv(it.conv) == null);
    }

    private static String placeKey(String conv, HubItem.Msg m) {
        return conv + "\n" + m.time + "\n" + m.text;
    }

    /**
     * Opens the app at the place the notification points to; falls back to the app itself.
     *
     * @param m the message asked about, whose own notification comes first; null for the entry
     */
    public boolean open(Context from, HubItem it, HubItem.Msg m) {
        StatusBarNotification sbn = liveFor(it);
        PendingIntent own = m == null || it.conv == null ? null : places.get(placeKey(it.conv, m));
        boolean ok = false;
        if (sbn != null) {
            ok = (own != null && Replies.fire(context, own))
                    || (sbn.getNotification().contentIntent != null
                            && Replies.fire(context, sbn.getNotification().contentIntent));
            if (ok && (sbn.getNotification().flags & Notification.FLAG_AUTO_CANCEL) != 0) HubService.cancel(it.key);
        }
        // The notification is gone. The app's own shortcut is sure to be this conversation's; the
        // link the notification had may have been given to another since.
        if (!ok && it.shortcut != null) ok = openShortcut(it);
        if (!ok && own != null) ok = Replies.fire(context, own);
        if (!ok && sbn == null) {
            StatusBarNotification last = lastFor(it);
            ok = last != null && last.getNotification().contentIntent != null
                    && Replies.fire(context, last.getNotification().contentIntent);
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

    /**
     * Opens the conversation through the shortcut its app published for it, so that the right chat
     * comes up when the notification is gone. Only the home app may start another app's shortcuts.
     */
    private boolean openShortcut(HubItem it) {
        try {
            android.content.pm.LauncherApps la =
                    (android.content.pm.LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
            android.os.UserManager um = (android.os.UserManager) context.getSystemService(Context.USER_SERVICE);
            if (la == null || um == null || !la.hasShortcutHostPermission()) return false;
            android.os.UserHandle user = um.getUserForSerialNumber(it.user);
            if (user == null) user = android.os.Process.myUserHandle();
            la.startShortcut(it.pkg, it.shortcut, null, null, user);
            return true;
        } catch (RuntimeException e) {
            // The shortcut is gone, or is not for a launcher to start.
            return false;
        }
    }

    /** Whether an entry can be answered from the Hub: by its app's reply action, or as a text message. */
    public boolean canReply(HubItem it) {
        if (it.source == HubItem.SRC_SMS) {
            return Sources.declared(context, android.Manifest.permission.SEND_SMS) && it.person != null;
        }
        return it.source == HubItem.SRC_NOTIFICATION && replyFor(it) != null;
    }

    /** True for a text message when sending has not been allowed yet: the user is asked first. */
    public boolean replyNeedsPermission(HubItem it) {
        return it.source == HubItem.SRC_SMS && !Sources.canSend(context);
    }

    /** Answers a conversation through its reply action and records the sent text. */
    public boolean reply(HubItem it, String message) {
        if (it.source == HubItem.SRC_SMS) {
            String number = it.person != null && it.person.startsWith("tel:") ? it.person.substring(4) : null;
            if (!Sources.canSend(context) || !SmsSource.send(context, number, message)) return false;
            it.text = message;
            it.lastOut = true;
            it.unread = false;
            it.time = System.currentTimeMillis();
            it.seen = it.time;
            save(it);
            Collections.sort(items, BY_TIME);
            changed();
            // The phone writes the sent message down itself: the row is read again once it has.
            App.MAIN.postDelayed(readPhone, 1500);
            return true;
        }
        Notification.Action a = replyFor(it);
        if (a == null || !Replies.send(context, a, message)) return false;
        if (it.conv != null) {
            HubItem.Msg m = new HubItem.Msg();
            m.text = message;
            m.time = System.currentTimeMillis();
            m.outgoing = true;
            m.sender = "";
            m.pending = true;
            ArrayList<HubItem.Msg> one = new ArrayList<>();
            one.add(m);
            saveMessages(it.conv, one);
            it.text = message;
            it.lastOut = true;
            it.seen = m.time;
            it.time = m.time;
            Collections.sort(items, BY_TIME);
        }
        it.unread = false;
        save(it);
        changed();
        return true;
    }

    public void loadMessages(final String conv, final MessagesCallback cb) {
        final long since = System.currentTimeMillis() - keepMillis();
        String name = "";
        for (HubItem it : items) if (conv.equals(it.conv)) name = it.title;
        final String title = name;
        App.IO.execute(() -> {
            List<HubItem.Msg> read;
            try {
                if (conv.startsWith("sms|")) read = SmsSource.history(context, conv, since, title);
                else if (conv.startsWith("call|")) read = CallSource.history(context, conv, since);
                else read = db.messages(conv);
                Hidden.gather(context, read);
            } catch (RuntimeException e) {
                read = new ArrayList<>();
            }
            final List<HubItem.Msg> out = read;
            App.MAIN.post(() -> cb.onMessages(out));
        });
    }

    // ---- the phone's own records: calls and text messages ---------------------------------

    private long keepMillis() {
        return Prefs.get(context).getInt(Prefs.HUB_KEEP_DAYS, 30) * 24L * 60 * 60 * 1000;
    }

    /** The sources were allowed, refused or switched: the Hub follows them, or lets them go. */
    public void sourcesChanged() {
        // From nothing each time: one source may be turned on while the other is watched already.
        if (phoneObserver != null) {
            context.getContentResolver().unregisterContentObserver(phoneObserver);
            phoneObserver = null;
        }
        if (Sources.callsOn(context) || Sources.smsOn(context)) {
            phoneObserver = new android.database.ContentObserver(App.MAIN) {
                @Override
                public void onChange(boolean self) {
                    scheduleReadPhone();
                }
            };
            try {
                if (Sources.callsOn(context)) {
                    context.getContentResolver().registerContentObserver(android.provider.CallLog.Calls.CONTENT_URI, true,
                            phoneObserver);
                }
                if (Sources.smsOn(context)) {
                    context.getContentResolver().registerContentObserver(android.net.Uri.parse("content://sms"), true,
                            phoneObserver);
                }
            } catch (RuntimeException ignored) {
                // No such record on this phone: the rows are read when the Hub is asked to.
            }
        }
        reloadPhone();
    }

    /** The phone app or the system's own call service: their calls are in the call log; an internet call is not. */
    private boolean fromPhoneApp(String pkg) {
        return pkg.equals(dialerPackage()) || pkg.equals("com.android.server.telecom")
                || pkg.equals("com.android.phone");
    }

    private void scheduleReadPhone() {
        App.MAIN.removeCallbacks(readPhone);
        App.MAIN.postDelayed(readPhone, 600);
    }

    /** Reads the call log and the text messages and puts their rows among the Hub's own. */
    private void reloadPhone() {
        App.MAIN.removeCallbacks(readPhone);
        final boolean calls = Sources.callsOn(context);
        final boolean sms = Sources.smsOn(context);
        final long since = System.currentTimeMillis() - keepMillis();
        final String dialer = dialerPackage();
        final String smsApp = smsPackage();
        App.IO.execute(() -> {
            final ArrayList<HubItem> read = new ArrayList<>();
            if (calls) read.addAll(CallSource.read(context, since, dialer));
            if (sms) read.addAll(SmsSource.read(context, since, smsApp));
            App.MAIN.post(() -> {
                boolean had = false;
                // A row that is still there stays the same object, so that an entry open on it stays open.
                HashMap<String, HubItem> before = new HashMap<>();
                for (int i = items.size() - 1; i >= 0; i--) {
                    HubItem old = items.get(i);
                    if (old.source != HubItem.SRC_NOTIFICATION) {
                        before.put(old.conv, old);
                        items.remove(i);
                        had = true;
                    }
                }
                for (int i = 0; i < read.size(); i++) {
                    HubItem now = read.get(i);
                    HubItem old = before.get(now.conv);
                    if (old == null) continue;
                    old.title = now.title;
                    old.text = now.text;
                    old.time = now.time;
                    old.unread = now.unread;
                    old.lastOut = now.lastOut;
                    old.flagged = now.flagged;
                    old.seen = now.seen;
                    old.person = now.person;
                    read.set(i, old);
                }
                if (read.isEmpty() && !had) return;
                // With the phone's own record of calls and messages, the rows their notifications left are doubles.
                for (int i = items.size() - 1; i >= 0; i--) {
                    HubItem it = items.get(i);
                    if ((calls && it.kind == HubItem.KIND_CALL && fromPhoneApp(it.pkg))
                            || (sms && it.kind == HubItem.KIND_MESSAGE && it.pkg.equals(smsApp) && !it.active)) {
                        removeAt(i);
                    }
                }
                for (HubItem it : read) if (!hidden.contains(it.pkg)) items.add(it);
                Collections.sort(items, BY_TIME);
                for (HubItem it : read) findPerson(it, null);
                changed();
            });
        });
    }

    // ---- storage -------------------------------------------------------------------------

    private void loadAll() {
        long keepDays = Prefs.get(context).getInt(Prefs.HUB_KEEP_DAYS, 30);
        long cutoff = System.currentTimeMillis() - keepDays * 24L * 60 * 60 * 1000;
        try {
            rules = db.rules();
            wordRules = db.wordRules();
            drafts = db.drafts();
            Set<String> old = Prefs.get(context).getStringSet(KEY_HIDDEN_OLD, null);
            if (old != null) {
                for (String pkg : old) {
                    rule("p:" + pkg).hidden = true;
                    db.saveRule("p:" + pkg, rule("p:" + pkg));
                }
                Prefs.get(context).edit().remove(KEY_HIDDEN_OLD).apply();
            }
            HashSet<String> next = new HashSet<>();
            for (java.util.Map.Entry<String, HubDb.Rule> e : rules.entrySet()) {
                if (e.getKey().startsWith("p:") && e.getValue().hidden) next.add(e.getKey().substring(2));
            }
            hidden = next;
            for (HubItem it : db.load(cutoff, MAX_ITEMS)) {
                // Whether it is still posted is known only once the listener connects.
                it.active = false;
                if (!hidden.contains(it.pkg)) items.add(it);
            }
        } catch (RuntimeException e) {
            items.clear();
        }
        // What was put off and came due while the launcher was not running comes back now.
        bringBackDue();
        App.IO.execute(() -> {
            try {
                java.util.HashSet<String> used = db.filesInUse();
                faces.sweep(used);
                pictures.sweep(used);
            } catch (RuntimeException ignored) {
                // The files stay until the next start.
            }
        });
    }

    private void save(final HubItem it) {
        if (it.source != HubItem.SRC_NOTIFICATION) {
            // Not a row of the Hub's database: only what the Hub knows of it is written down.
            if (!it.unread) Sources.setSeen(context, it.conv, Math.max(it.seen, it.time));
            Sources.setMarked(context, it.conv, it.unread);
            Sources.setFlagged(context, it.conv, it.flagged);
            return;
        }
        final ContentValues v = HubDb.values(it);
        App.IO.execute(() -> {
            try {
                db.save(it, v);
            } catch (RuntimeException ignored) {
                // The row stays in memory for this session.
            }
        });
    }

    private void saveMessages(final String conv, final List<HubItem.Msg> msgs) {
        final ArrayList<HubItem.Msg> copy = new ArrayList<>(msgs);
        App.IO.execute(() -> {
            try {
                db.saveMessages(conv, copy);
            } catch (RuntimeException ignored) {
                // History is best effort.
            }
        });
    }

    // ---- looking inside ------------------------------------------------------------------

    /**
     * The Hub as lines of text, for "dumpsys activity service" (tools/hub-check.sh reads it). Called
     * on the main thread. Titles and texts are written only when asked for: a build that is not a
     * debug build leaves them out, so that a bug report never carries messages.
     */
    public List<String[]> describe(boolean texts) {
        ArrayList<String[]> out = new ArrayList<>();
        for (HubItem it : items) {
            StringBuilder b = new StringBuilder();
            b.append("kind=").append(it.kind).append(" pkg=").append(it.pkg);
            if (texts) {
                b.append(" conv=").append(it.conv == null ? "-" : it.conv.substring(it.conv.indexOf('|') + 1));
                b.append(" title=[").append(it.title).append("] text=[")
                        .append(it.text == null ? "" : it.text.replace('\n', ' ')).append(']');
                if (it.sub != null) b.append(" sub=[").append(it.sub).append(']');
            } else {
                b.append(" conv=").append(it.conv == null ? "-" : "yes");
            }
            b.append(" unread=").append(it.unread ? 1 : 0).append(" active=").append(it.active ? 1 : 0)
                    .append(" reply=").append(replyFor(it) != null ? 1 : 0)
                    .append(" face=").append(it.face != null ? 1 : 0)
                    .append(" pic=").append(it.pic != null ? 1 : 0)
                    .append(" flagged=").append(it.flagged ? 1 : 0);
            if (it.later > 0) b.append(" later=1");
            if (it.source != HubItem.SRC_NOTIFICATION) b.append(" src=").append(it.source);
            // The line, and the conversation whose messages the caller counts off the main thread.
            out.add(new String[] {b.toString(), it.conv});
        }
        return out;
    }

    /** Messages kept for a conversation. Blocks; not for the main thread. */
    public int messageCount(String conv) {
        try {
            return db.messageCount(conv);
        } catch (RuntimeException e) {
            return -1;
        }
    }
}
