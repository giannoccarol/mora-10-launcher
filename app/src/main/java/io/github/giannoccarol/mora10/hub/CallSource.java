/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.database.Cursor;
import android.provider.CallLog;
import android.text.TextUtils;

import io.github.giannoccarol.mora10.R;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * The phone's call log as rows of the Hub: one for each number, with its latest call, unread
 * while a missed call has not been seen. Opened, a row shows every call with that number.
 */
final class CallSource {
    private CallSource() {}

    private static final String[] COLS = {CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE,
            CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.NEW};

    static String digits(String number) {
        if (number == null) return "";
        String d = number.replaceAll("[^0-9+]", "");
        return d.isEmpty() ? number : d;
    }

    /** Worker thread. */
    static List<HubItem> read(Context c, long since, String dialer) {
        LinkedHashMap<String, HubItem> rows = new LinkedHashMap<>();
        try (Cursor cur = c.getContentResolver().query(CallLog.Calls.CONTENT_URI, COLS, CallLog.Calls.DATE + ">?",
                new String[] {String.valueOf(since)}, CallLog.Calls.DATE + " DESC")) {
            while (cur != null && cur.moveToNext()) {
                String number = cur.getString(0);
                String key = "call|" + digits(number);
                int type = cur.getInt(2);
                long date = cur.getLong(3);
                HubItem it = rows.get(key);
                if (it == null) {
                    it = new HubItem();
                    it.source = HubItem.SRC_CALL;
                    it.kind = HubItem.KIND_CALL;
                    it.pkg = dialer == null || dialer.isEmpty() ? "android" : dialer;
                    it.conv = key;
                    String name = cur.getString(1);
                    if (TextUtils.isEmpty(name)) name = Sources.nameOf(c, number);
                    it.title = !TextUtils.isEmpty(name) ? name
                            : TextUtils.isEmpty(number) ? c.getString(R.string.call_unknown) : number;
                    it.person = TextUtils.isEmpty(number) ? null : "tel:" + digits(number);
                    it.text = describe(c, type, cur.getLong(4));
                    it.time = date;
                    it.lastOut = type == CallLog.Calls.OUTGOING_TYPE;
                    it.seen = Sources.seen(c, key);
                    it.flagged = Sources.flagged(c, key);
                    it.unread = Sources.marked(c, key);
                    // Taken out of the Hub since its latest call: it stays out until the next one.
                    if (Sources.gone(c, key) >= date) it.later = -1;
                    rows.put(key, it);
                }
                if (it.later < 0) continue;
                // A missed call that came after the row was last looked at, and that the phone
                // app has not shown yet, makes it unread.
                if (type == CallLog.Calls.MISSED_TYPE && date > it.seen && cur.getInt(5) != 0) it.unread = true;
            }
        } catch (RuntimeException ignored) {
            // No telephony on this phone, or the permission went away meanwhile.
        }
        ArrayList<HubItem> out = new ArrayList<>();
        for (HubItem it : rows.values()) if (it.later >= 0) out.add(it);
        return out;
    }

    /** Every call with a number, as the lines of a conversation. Worker thread. */
    static List<HubItem.Msg> history(Context c, String conv, long since) {
        ArrayList<HubItem.Msg> out = new ArrayList<>();
        String want = conv.substring("call|".length());
        try (Cursor cur = c.getContentResolver().query(CallLog.Calls.CONTENT_URI, COLS, CallLog.Calls.DATE + ">?",
                new String[] {String.valueOf(since)}, CallLog.Calls.DATE + " ASC")) {
            while (cur != null && cur.moveToNext()) {
                if (!want.equals(digits(cur.getString(0)))) continue;
                HubItem.Msg m = new HubItem.Msg();
                int type = cur.getInt(2);
                m.outgoing = type == CallLog.Calls.OUTGOING_TYPE;
                m.sender = m.outgoing ? "" : " ";
                m.text = describe(c, type, cur.getLong(4));
                m.time = cur.getLong(3);
                out.add(m);
            }
        } catch (RuntimeException ignored) {
            // As above.
        }
        return out;
    }

    private static String describe(Context c, int type, long seconds) {
        int name;
        switch (type) {
            case CallLog.Calls.OUTGOING_TYPE:
                name = R.string.call_out;
                break;
            case CallLog.Calls.MISSED_TYPE:
                name = R.string.call_missed;
                break;
            case CallLog.Calls.REJECTED_TYPE:
            case CallLog.Calls.BLOCKED_TYPE:
                name = R.string.call_declined;
                break;
            case CallLog.Calls.VOICEMAIL_TYPE:
                name = R.string.call_voicemail;
                break;
            default:
                name = R.string.call_in;
                break;
        }
        String s = c.getString(name);
        if (seconds <= 0 || type == CallLog.Calls.MISSED_TYPE) return s;
        return s + ", " + (seconds < 60 ? c.getString(R.string.call_seconds, seconds)
                : c.getString(R.string.call_minutes, Math.round(seconds / 60.0)));
    }
}
