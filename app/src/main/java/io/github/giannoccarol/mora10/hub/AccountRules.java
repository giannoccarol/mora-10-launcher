/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;

import java.util.ArrayList;
import java.util.List;

/**
 * What the user decides for one account of the Hub. For an app: whether its entries show as
 * conversations or as plain notifications, whether it is muted or a priority, where it stands
 * among the accounts, where it is seen, its colour, and whether it writes to the Hub at all. For
 * one of the fixed accounts: whether it is listed, or where it is seen. Reached from the Hub's settings and by holding an account in the list.
 */
public final class AccountRules {
    private AccountRules() {}

    public static void show(final Context c, final HubStore store, final Accounts.Account acc, final Runnable changed) {
        Sheet s = new Sheet(c, acc.label);
        if (acc.type != Accounts.APP) {
            if (acc.type == Accounts.FLAGGED || acc.type == Accounts.LATER) {
                s.note(c.getString(R.string.hub_rule_when_any));
            } else if (acc.type == Accounts.PRIORITY || acc.type == Accounts.UNREAD) {
                // What they gather is the other accounts': there is only whether they are listed.
                s.toggle(null, c.getString(R.string.hub_rule_listed), store.accountPlace(acc) != Accounts.IN_HUB, on -> {
                    store.setAccountPlace(acc, on ? Accounts.BOTH : Accounts.IN_HUB);
                    if (changed != null) changed.run();
                });
                if (acc.type == Accounts.PRIORITY) {
                    s.choice(Glyph.STAR, null, c.getString(R.string.set_hub_words), c.getString(R.string.set_hub_words_sum),
                            false, () -> PriorityRules.show(c, store, changed));
                }
            } else {
                place(c, s, store, acc, changed);
                colour(c, s, store, acc, changed);
            }
            moves(c, s, store, acc, changed);
            s.key(c.getString(R.string.hub_done), true, false, null);
            s.show();
            return;
        }
        final String pkg = acc.pkg;
        int kind = store.appKind(pkg);
        s.keys(c.getString(R.string.hub_rule_shows_as), new String[] {c.getString(R.string.hub_rule_as_read),
                c.getString(R.string.diag_kind_1), c.getString(R.string.diag_kind_0)},
                kind == HubItem.KIND_MESSAGE ? 1 : kind == HubItem.KIND_NOTIFICATION ? 2 : 0, which -> {
                    store.setAppKind(pkg, which == 1 ? HubItem.KIND_MESSAGE : which == 2 ? HubItem.KIND_NOTIFICATION : -1);
                    if (changed != null) changed.run();
                });
        s.toggle(null, c.getString(R.string.hub_rule_muted), store.appMuted(pkg), on -> {
            store.setAppMuted(pkg, on);
            if (changed != null) changed.run();
        });
        s.toggle(null, c.getString(R.string.hub_rule_priority), store.appPriority(pkg), on -> {
            store.setAppPriority(pkg, on);
            if (changed != null) changed.run();
        });
        place(c, s, store, acc, changed);
        colour(c, s, store, acc, changed);
        moves(c, s, store, acc, changed);
        s.choice(Glyph.BELL, null, c.getString(R.string.hub_app_notifications), null, false, () -> {
            try {
                c.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException ignored) {
                // No such page on this system.
            }
        });
        s.choice(Glyph.EYE_OFF, null, c.getString(R.string.hub_hide_app, Accounts.label(c, pkg)), null, false, () -> {
            store.setHidden(pkg, true);
            if (changed != null) changed.run();
        });
        s.key(c.getString(R.string.hub_done), true, false, null);
        s.show();
    }

    /** Where it is seen: in the Hub's own list and by itself, only in the first, only in the second. */
    private static void place(Context c, Sheet s, HubStore store, Accounts.Account acc, Runnable changed) {
        s.keys(c.getString(R.string.hub_rule_place), new String[] {c.getString(R.string.hub_rule_place_both),
                c.getString(R.string.hub_rule_place_hub), c.getString(R.string.hub_rule_place_alone)},
                store.accountPlace(acc), which -> {
                    store.setAccountPlace(acc, which);
                    if (changed != null) changed.run();
                });
    }

    private static void colour(Context c, Sheet s, HubStore store, Accounts.Account acc, Runnable changed) {
        s.colours(c.getString(R.string.hub_rule_colour), Look.MARKS, new String[] {c.getString(R.string.colour_none),
                c.getString(R.string.colour_blue), c.getString(R.string.colour_green), c.getString(R.string.colour_orange),
                c.getString(R.string.colour_pink), c.getString(R.string.colour_violet)}, store.accountColour(acc),
                which -> {
                    store.setAccountColour(acc, which);
                    if (changed != null) changed.run();
                });
    }

    /** Its place among the accounts, a step at a time: for the keys, which cannot drag it. */
    private static void moves(Context c, Sheet s, HubStore store, Accounts.Account acc, Runnable changed) {
        final ArrayList<Accounts.Account> order = new ArrayList<>();
        int found = -1;
        for (Accounts.Account a : Accounts.build(c, store)) {
            if (a.type == Accounts.ALL) continue;
            if (a.same(acc)) found = order.size();
            order.add(a);
        }
        final int at = found;
        if (at > 0) {
            s.choice(Glyph.UP, null, c.getString(R.string.hub_rule_up), null, false,
                    () -> move(c, store, acc, order, at, -1, changed));
        }
        if (at >= 0 && at < order.size() - 1) {
            s.choice(Glyph.DOWN, null, c.getString(R.string.hub_rule_down), null, false,
                    () -> move(c, store, acc, order, at, 1, changed));
        }
    }

    private static void move(Context c, HubStore store, Accounts.Account acc, List<Accounts.Account> order, int at,
            int by, Runnable changed) {
        order.add(at + by, order.remove(at));
        store.setAccountOrder(order);
        if (changed != null) changed.run();
        // The panel comes back, to move it again or leave it there.
        show(c, store, acc, changed);
    }
}
