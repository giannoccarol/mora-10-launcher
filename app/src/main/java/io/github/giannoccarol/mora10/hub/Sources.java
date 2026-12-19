/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;

import io.github.giannoccarol.mora10.Prefs;

/**
 * What the Hub reads besides notifications: the call log and the text messages. Only builds that
 * declare those permissions can (the Google Play build does not: its rules keep them from a
 * launcher), and only once the user allowed them and left the source on.
 *
 * Rows that come from there are not copied into the Hub's database: they are read again whenever
 * the phone's own records change. What the Hub itself knows about them (read up to when, removed
 * when, flagged) is kept here, by row.
 */
public final class Sources {
    private Sources() {}

    /** Whether this build asks for a permission at all. */
    public static boolean declared(Context c, String permission) {
        try {
            PackageInfo info = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_PERMISSIONS);
            if (info.requestedPermissions != null) {
                for (String p : info.requestedPermissions) if (permission.equals(p)) return true;
            }
        } catch (PackageManager.NameNotFoundException ignored) {
            // Its own package is always there.
        }
        return false;
    }

    private static boolean granted(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean callsDeclared(Context c) {
        return declared(c, Manifest.permission.READ_CALL_LOG);
    }

    public static boolean smsDeclared(Context c) {
        return declared(c, Manifest.permission.READ_SMS);
    }

    public static boolean callsAllowed(Context c) {
        return callsDeclared(c) && granted(c, Manifest.permission.READ_CALL_LOG);
    }

    public static boolean smsAllowed(Context c) {
        return smsDeclared(c) && granted(c, Manifest.permission.READ_SMS);
    }

    public static boolean callsOn(Context c) {
        return callsAllowed(c) && Prefs.bool(c, Prefs.HUB_CALLS, true);
    }

    public static boolean smsOn(Context c) {
        return smsAllowed(c) && Prefs.bool(c, Prefs.HUB_SMS, true);
    }

    public static boolean canSend(Context c) {
        return declared(c, Manifest.permission.SEND_SMS) && granted(c, Manifest.permission.SEND_SMS);
    }

    /** The name the contacts give a number, or null; read only when contacts are allowed. Worker thread. */
    static String nameOf(Context c, String number) {
        if (number == null || number.isEmpty() || !People.allowed(c)) return null;
        Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor cur = c.getContentResolver().query(uri, new String[] {ContactsContract.PhoneLookup.DISPLAY_NAME},
                null, null, null)) {
            return cur != null && cur.moveToFirst() ? cur.getString(0) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ---- what the Hub knows of rows it does not store ------------------------------------

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("hub_sources", Context.MODE_PRIVATE);
    }

    static long seen(Context c, String row) {
        return sp(c).getLong("s:" + row, 0);
    }

    static void setSeen(Context c, String row, long time) {
        sp(c).edit().putLong("s:" + row, time).apply();
    }

    /** When a row was taken out of the Hub, or when the whole Hub was emptied, whichever is later. */
    static long gone(Context c, String row) {
        SharedPreferences sp = sp(c);
        return Math.max(sp.getLong("g:" + row, 0), sp.getLong("emptied", 0));
    }

    static void setGone(Context c, String row, long time) {
        sp(c).edit().putLong("g:" + row, time).apply();
    }

    static boolean flagged(Context c, String row) {
        return sp(c).getBoolean("f:" + row, false);
    }

    static void setFlagged(Context c, String row, boolean on) {
        if (on) sp(c).edit().putBoolean("f:" + row, true).apply();
        else sp(c).edit().remove("f:" + row).apply();
    }

    /** A row the user marked as unread: it stays so until it is read again, whatever the phone says. */
    static boolean marked(Context c, String row) {
        return sp(c).getBoolean("u:" + row, false);
    }

    static void setMarked(Context c, String row, boolean on) {
        if (on) sp(c).edit().putBoolean("u:" + row, true).apply();
        else sp(c).edit().remove("u:" + row).apply();
    }

    /** The Hub was emptied: nothing older than now comes back from the phone's records. */
    static void emptied(Context c) {
        sp(c).edit().clear().putLong("emptied", System.currentTimeMillis()).apply();
    }
}
