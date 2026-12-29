/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Person;
import android.app.RemoteInput;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;
import android.os.UserManager;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads a notification the way the Hub understands it: what kind of thing it is, which
 * conversation it belongs to, its messages, and what it carries besides the text (who wrote, with
 * a picture; a picture sent; the replies the app or Android suggest).
 */
final class Notes {
    private Notes() {}

    /** What the reader needs to know from the Hub. */
    interface Env {
        boolean hidden(String pkg);

        String smsPackage();

        String dialerPackage();

        /** Notifications the user set to "silent" are listed too. */
        boolean showSilent();

        /** How the user wants an app's entries shown: HubItem.KIND_MESSAGE, KIND_NOTIFICATION, or -1 as read. */
        int kindFor(String pkg);

        /** For how long the Hub keeps an entry, in milliseconds. */
        long keep();
    }

    /** One message as the notification gives it. */
    static final class Line {
        final HubItem.Msg msg = new HubItem.Msg();
        /** The sender's picture, when the app attached one. */
        Icon face;
        /** A picture sent with the message: where it is and what it is. */
        Uri data;
        String dataType;
    }

    static final class Parsed {
        String title;
        String text;
        String conv;
        int kind;
        long time;
        /** The app gave a time that cannot be when this came: {@link #time} is when it was posted. */
        boolean mistimed;
        boolean group;
        boolean messagingStyle;
        long user;
        boolean important;
        String shortcut;
        ShortcutInfo shortcutInfo;
        String person;
        String sub;
        /** The picture at the side of the notification: for people, usually who wrote. */
        Icon largeIcon;
        /** A picture shown large in the notification. */
        Bitmap picture;
        ArrayList<Line> lines;
        /** Answers the app offers, and those Android works out. */
        CharSequence[] choices;
        List<CharSequence> smartReplies;
        ApplicationInfo app;

        ArrayList<HubItem.Msg> msgs() {
            ArrayList<HubItem.Msg> out = new ArrayList<>();
            if (lines != null) for (Line l : lines) out.add(l.msg);
            return out;
        }
    }

    /** Null for what does not belong in the Hub: progress, media, ongoing things, summaries. */
    static Parsed parse(Context context, StatusBarNotification sbn, NotificationListenerService.RankingMap ranking,
            Env env) {
        Notification n = sbn.getNotification();
        String pkg = sbn.getPackageName();
        if (n == null || pkg.equals(context.getPackageName()) || env.hidden(pkg)) return null;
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
        Parsed p = new Parsed();
        if (ranking != null) {
            NotificationListenerService.Ranking r = new NotificationListenerService.Ranking();
            if (ranking.getRanking(sbn.getKey(), r)) {
                int imp = r.getImportance();
                if (imp < NotificationManager.IMPORTANCE_LOW) return null;
                if (imp < NotificationManager.IMPORTANCE_DEFAULT && !env.showSilent()) return null;
                try {
                    NotificationChannel channel = r.getChannel();
                    p.important = channel != null && channel.isImportantConversation();
                    p.shortcutInfo = shortcutOf(r);
                    p.smartReplies = r.getSmartReplies();
                } catch (RuntimeException ignored) {
                    // A ranking half filled in by the system: go on without it.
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

        p.title = title == null ? "" : title.toString();
        p.text = text == null ? "" : text.toString();
        final long posted = sbn.getPostTime();
        p.time = Times.came(n.when, posted, env.keep());
        p.mistimed = n.when > 0 && p.time == posted && n.when != posted;
        CharSequence sub = x.getCharSequence(Notification.EXTRA_SUB_TEXT);
        p.sub = TextUtils.isEmpty(sub) ? null : sub.toString();
        p.largeIcon = n.getLargeIcon();
        p.shortcut = n.getShortcutId();
        try {
            UserManager um = (UserManager) context.getSystemService(Context.USER_SERVICE);
            p.user = um == null ? 0 : um.getSerialNumberForUser(sbn.getUser());
            Parcelable picture = x.getParcelable(Notification.EXTRA_PICTURE);
            if (picture instanceof Bitmap) p.picture = (Bitmap) picture;
            Parcelable app = x.getParcelable("android.appInfo");
            if (app instanceof ApplicationInfo) p.app = (ApplicationInfo) app;
        } catch (RuntimeException ignored) {
            // Extras from another app that do not unpack: the text is enough.
        }
        Notification.Action reply = Replies.findReply(n);
        if (reply != null && reply.getRemoteInputs() != null) {
            for (RemoteInput ri : reply.getRemoteInputs()) {
                if (ri.getChoices() != null && ri.getChoices().length > 0) p.choices = ri.getChoices();
            }
        }

        p.messagingStyle = "android.app.Notification$MessagingStyle".equals(x.getString(Notification.EXTRA_TEMPLATE));
        if (Notification.CATEGORY_CALL.equals(cat) || "missed_call".equals(cat) || pkg.equals(env.dialerPackage())
                || pkg.equals("com.android.server.telecom")) {
            p.kind = HubItem.KIND_CALL;
        } else if (Notification.CATEGORY_EMAIL.equals(cat)) {
            p.kind = HubItem.KIND_EMAIL;
        } else if (p.messagingStyle || Notification.CATEGORY_MESSAGE.equals(cat) || pkg.equals(env.smsPackage())) {
            p.kind = HubItem.KIND_MESSAGE;
        } else if (Notification.CATEGORY_SOCIAL.equals(cat)) {
            p.kind = HubItem.KIND_SOCIAL;
        } else {
            p.kind = HubItem.KIND_NOTIFICATION;
        }
        p.person = personOf(x);
        int forced = env.kindFor(pkg);
        if (forced == HubItem.KIND_NOTIFICATION) p.kind = HubItem.KIND_NOTIFICATION;
        else if (forced == HubItem.KIND_MESSAGE && p.kind == HubItem.KIND_NOTIFICATION) p.kind = HubItem.KIND_MESSAGE;

        if (p.kind == HubItem.KIND_MESSAGE) {
            CharSequence convTitle = x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
            p.group = x.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false) || !TextUtils.isEmpty(convTitle);
            String name = !TextUtils.isEmpty(convTitle) ? convTitle.toString() : p.title;
            p.conv = pkg + "|" + (p.shortcut != null ? "s:" + p.shortcut : name);
            p.lines = readMessages(context, x.getParcelableArray(Notification.EXTRA_MESSAGES), posted);
            if (!p.lines.isEmpty()) {
                Line lastLine = p.lines.get(p.lines.size() - 1);
                HubItem.Msg last = lastLine.msg;
                p.text = (p.group && !last.outgoing && !TextUtils.isEmpty(last.sender) ? last.sender + ": " : "")
                        + last.text;
                if (last.time > 0) p.time = Times.came(last.time, posted, env.keep());
            } else {
                Line l = new Line();
                l.msg.sender = p.title;
                l.msg.text = p.text;
                l.msg.time = p.time;
                p.lines.add(l);
            }
            p.title = name;
        }
        return p;
    }

    /**
     * The conversation's shortcut, which carries its icon. Public from Android 12; on Android 11 it
     * is there under another name for apps of the system, so it is asked for by name.
     */
    private static ShortcutInfo shortcutOf(NotificationListenerService.Ranking r) {
        for (String name : new String[] {"getConversationShortcutInfo", "getShortcutInfo"}) {
            try {
                Object o = NotificationListenerService.Ranking.class.getMethod(name).invoke(r);
                if (o instanceof ShortcutInfo) return (ShortcutInfo) o;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Not on this version, or not for this app.
            }
        }
        return null;
    }

    /** Who the notification is about, as the app declared it: the first person it names. */
    private static String personOf(Bundle x) {
        try {
            ArrayList<Person> people = x.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST);
            if (people != null) {
                for (Person person : people) {
                    if (person != null && !TextUtils.isEmpty(person.getUri())) return person.getUri();
                }
            }
            Parcelable[] messages = x.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (messages != null) {
                for (int i = messages.length - 1; i >= 0; i--) {
                    if (!(messages[i] instanceof Bundle)) continue;
                    Parcelable person = ((Bundle) messages[i]).getParcelable("sender_person");
                    if (person instanceof Person && !TextUtils.isEmpty(((Person) person).getUri())) {
                        return ((Person) person).getUri();
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Unknown parcelables from the other app.
        }
        return null;
    }

    private static ArrayList<Line> readMessages(Context context, Parcelable[] bundles, long posted) {
        ArrayList<Line> out = new ArrayList<>();
        if (bundles == null) return out;
        for (Parcelable parcel : bundles) {
            if (!(parcel instanceof Bundle)) continue;
            Bundle b = (Bundle) parcel;
            CharSequence text = b.getCharSequence("text");
            Line l = new Line();
            try {
                Parcelable uri = b.getParcelable("uri");
                String type = b.getString("type");
                if (uri instanceof Uri && type != null && type.startsWith("image/")) {
                    l.data = (Uri) uri;
                    l.dataType = type;
                }
            } catch (RuntimeException ignored) {
                // No picture then.
            }
            if (TextUtils.isEmpty(text) && l.data == null) continue;
            HubItem.Msg m = l.msg;
            m.text = text == null ? "" : text.toString();
            m.time = Times.said(b.getLong("time", 0), posted);
            CharSequence sender = null;
            try {
                Parcelable person = b.getParcelable("sender_person");
                if (person instanceof Person) {
                    sender = ((Person) person).getName();
                    l.face = ((Person) person).getIcon();
                }
            } catch (RuntimeException ignored) {
                // Unknown parcelable from the other app.
            }
            if (sender == null) sender = b.getCharSequence("sender");
            // Messaging apps leave the sender empty for the device owner's own messages; so does
            // Android for those it hides.
            m.hidden = l.data == null && Hidden.is(context, text);
            m.outgoing = TextUtils.isEmpty(sender) && !m.hidden;
            m.sender = sender == null ? "" : sender.toString();
            out.add(l);
        }
        return out;
    }
}
