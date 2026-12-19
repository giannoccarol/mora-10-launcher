/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.telephony.SmsManager;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * The phone's text messages as conversations of the Hub: one row for each thread, with its
 * history read from the phone when the row is opened, and replies sent as text messages. Picture
 * messages are left to the messaging app.
 */
final class SmsSource {
    private SmsSource() {}

    private static final Uri SMS = Uri.parse("content://sms");
    private static final String[] COLS = {"thread_id", "address", "body", "date", "type", "read"};

    /** Worker thread. */
    static List<HubItem> read(Context c, long since, String smsApp) {
        LinkedHashMap<String, HubItem> rows = new LinkedHashMap<>();
        try (Cursor cur = c.getContentResolver().query(SMS, COLS, "date>?", new String[] {String.valueOf(since)},
                "date DESC")) {
            while (cur != null && cur.moveToNext()) {
                String key = "sms|" + cur.getLong(0);
                String address = cur.getString(1);
                long date = cur.getLong(3);
                boolean incoming = cur.getInt(4) == 1;
                HubItem it = rows.get(key);
                if (it == null) {
                    if (Sources.gone(c, key) >= date) {
                        // Removed from the Hub since: it stays out until something newer arrives.
                        HubItem gone = new HubItem();
                        gone.later = -1;
                        rows.put(key, gone);
                        continue;
                    }
                    it = new HubItem();
                    it.source = HubItem.SRC_SMS;
                    it.kind = HubItem.KIND_MESSAGE;
                    it.pkg = TextUtils.isEmpty(smsApp) ? "android" : smsApp;
                    it.conv = key;
                    String name = Sources.nameOf(c, address);
                    it.title = !TextUtils.isEmpty(name) ? name : TextUtils.isEmpty(address) ? "?" : address;
                    it.person = TextUtils.isEmpty(address) ? null : "tel:" + CallSource.digits(address);
                    it.text = cur.getString(2);
                    it.time = date;
                    it.lastOut = !incoming;
                    it.seen = Sources.seen(c, key);
                    it.flagged = Sources.flagged(c, key);
                    rows.put(key, it);
                }
                if (it.later < 0) continue;
                // Unread for the phone and newer than the last look at the row in the Hub.
                if (incoming && cur.getInt(5) == 0 && date > it.seen) it.unread = true;
            }
        } catch (RuntimeException ignored) {
            // No messages on this phone, or the permission went away meanwhile.
        }
        ArrayList<HubItem> out = new ArrayList<>();
        for (HubItem it : rows.values()) if (it.later >= 0) out.add(it);
        return out;
    }

    /** The messages of a thread, oldest first. Worker thread. */
    static List<HubItem.Msg> history(Context c, String conv, long since, String title) {
        ArrayList<HubItem.Msg> out = new ArrayList<>();
        String thread = conv.substring("sms|".length());
        try (Cursor cur = c.getContentResolver().query(SMS, COLS, "thread_id=? AND date>?",
                new String[] {thread, String.valueOf(since)}, "date ASC")) {
            while (cur != null && cur.moveToNext()) {
                HubItem.Msg m = new HubItem.Msg();
                m.outgoing = cur.getInt(4) != 1;
                m.sender = m.outgoing ? "" : title;
                m.text = cur.getString(2);
                m.time = cur.getLong(3);
                // Still in the outbox, or it failed: the phone has not sent it.
                m.pending = cur.getInt(4) == 4 || cur.getInt(4) == 6;
                if (!TextUtils.isEmpty(m.text)) out.add(m);
            }
        } catch (RuntimeException ignored) {
            // As above.
        }
        return out;
    }

    /** Whether a message with these words arrived in the last minutes: the messaging app's notification says the same. */
    static boolean has(Context c, String body) {
        if (TextUtils.isEmpty(body)) return false;
        try (Cursor cur = c.getContentResolver().query(SMS, new String[] {"_id"}, "type=1 AND date>? AND body=?",
                new String[] {String.valueOf(System.currentTimeMillis() - 5 * 60 * 1000), body}, null)) {
            return cur != null && cur.moveToFirst();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Sends a text message. The phone records it among the sent ones itself, as it does for any
     * app that is not the messaging app.
     */
    static boolean send(Context c, String address, String text) {
        if (TextUtils.isEmpty(address) || TextUtils.isEmpty(text)) return false;
        try {
            SmsManager sm = SmsManager.getDefault();
            ArrayList<String> parts = sm.divideMessage(text);
            if (parts.size() > 1) sm.sendMultipartTextMessage(address, null, parts, null, null);
            else sm.sendTextMessage(address, null, text, null, null);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
