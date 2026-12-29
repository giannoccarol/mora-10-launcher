/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;
import android.text.TextUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What Android keeps from the Hub. From version 15 it gives the launcher some words of its own in
 * place of a message that may carry a code, without who wrote it: and a message without a sender is
 * how apps mark the ones the user wrote. Such a message is told by those words, which are among
 * Android's texts, in the phone's language.
 */
final class Hidden {
    private Hidden() {}

    private static LocaleList askedFor;
    private static Set<String> words = new HashSet<>();

    static synchronized boolean is(Context c, CharSequence text) {
        if (TextUtils.isEmpty(text)) return false;
        LocaleList now = phoneLocales(c);
        if (!now.equals(askedFor)) {
            askedFor = now;
            words = new HashSet<>();
            int id = Resources.getSystem().getIdentifier("redacted_notification_message", "string", "android");
            if (id != 0) {
                words.add(in(c, now, id));
                // Kept from before the language was changed.
                words.add(in(c, new LocaleList(Locale.ENGLISH), id));
            }
        }
        return words.contains(text.toString());
    }

    /** In a conversation read back: as received, and those in a row as one, the last. */
    static void gather(Context c, List<HubItem.Msg> msgs) {
        for (int i = msgs.size() - 1; i >= 0; i--) {
            HubItem.Msg m = msgs.get(i);
            if (m.pic != null || !is(c, m.text)) continue;
            m.hidden = true;
            m.outgoing = false;
            m.sender = "";
            if (i + 1 < msgs.size() && msgs.get(i + 1).hidden) msgs.remove(i);
        }
    }

    private static String in(Context c, LocaleList locales, int id) {
        Configuration conf = new Configuration(c.getResources().getConfiguration());
        conf.setLocales(locales);
        return c.createConfigurationContext(conf).getString(id);
    }

    /** The phone's languages, whatever the launcher itself was set to speak (from Android 13). */
    private static LocaleList phoneLocales(Context c) {
        try {
            Object manager = c.getSystemService("locale");
            if (manager != null) return (LocaleList) manager.getClass().getMethod("getSystemLocales").invoke(manager);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Before Android 13 an app speaks the phone's language.
        }
        return Resources.getSystem().getConfiguration().getLocales();
    }
}
