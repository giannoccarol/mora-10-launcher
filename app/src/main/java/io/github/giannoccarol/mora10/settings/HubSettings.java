/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.settings;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.widget.EditText;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.EdgePeek;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.hub.AccountRules;
import io.github.giannoccarol.mora10.hub.Agenda;
import io.github.giannoccarol.mora10.hub.Accounts;
import io.github.giannoccarol.mora10.hub.Diag;
import io.github.giannoccarol.mora10.hub.HubApps;
import io.github.giannoccarol.mora10.hub.HubItem;
import io.github.giannoccarol.mora10.hub.HubStore;
import io.github.giannoccarol.mora10.hub.People;
import io.github.giannoccarol.mora10.hub.PriorityRules;
import io.github.giannoccarol.mora10.hub.Sources;

import java.util.ArrayList;
import java.util.List;

/**
 * The Hub's page of the settings: its accounts and the rules for each, how the list behaves, the
 * gestures, the quick replies, what else the Hub may read, and what it keeps.
 */
final class HubSettings {
    private HubSettings() {}

    static void build(final SettingsActivity a) {
        final HubStore store = App.get().hub();
        a.header(0);
        a.hubAccessRow();
        a.accentRow();

        a.header(R.string.set_grp_hub_accounts);
        int off = store.hiddenPackages().size();
        a.row(a.getString(R.string.hub_apps), a.getString(R.string.set_hub_apps_sum), off == 0
                ? a.getString(R.string.set_hub_apps_all) : a.getString(R.string.set_hub_apps_off, off),
                () -> HubApps.show(a, store, a::build));
        int accounts = Accounts.build(a, store, true).size() - 1;
        a.row(a.getString(R.string.hub_accounts), a.getString(R.string.set_hub_accounts_sum), String.valueOf(accounts),
                () -> showAccounts(a));
        a.row(a.getString(R.string.set_hub_words), a.getString(R.string.set_hub_words_sum),
                String.valueOf(store.wordRules().size()), () -> PriorityRules.show(a, store, a::build));
        int senders = store.senderRules().size();
        a.row(a.getString(R.string.set_hub_senders), a.getString(R.string.set_hub_senders_sum), String.valueOf(senders),
                () -> showSenders(a));

        a.header(R.string.set_grp_hub_list);
        a.pickOne(R.string.set_hub_start, Prefs.HUB_START, Glyph.LIST,
                new int[] {R.string.set_hub_start_all, R.string.hub_priority});
        a.pickOne(R.string.set_hub_rows, Prefs.HUB_ROWS, Glyph.LIST,
                new int[] {R.string.set_auto_short, R.string.set_hub_rows_1, R.string.set_hub_rows_2, R.string.set_hub_rows_3},
                new int[] {R.string.set_hub_rows_0_sum, R.string.set_hub_rows_1_sum, R.string.set_hub_rows_2_sum,
                        R.string.set_hub_rows_3_sum});
        a.toggle(R.string.set_hub_silent, R.string.set_hub_silent_sum, Prefs.HUB_SILENT, false);
        a.toggle(R.string.set_hub_mark, R.string.set_hub_mark_sum, Prefs.HUB_MARK_READ, true);
        a.toggle(R.string.set_hub_stacks, R.string.set_hub_stacks_sum, Prefs.HUB_STACKS, true);

        final int app = R.string.set_hub_tidy_app;
        a.pickOne(R.string.set_hub_tidy_1, Prefs.HUB_TIDY_1, Glyph.TIDY, new int[] {R.string.hub_flag,
                R.string.hub_mark_read, R.string.hub_later, app, R.string.delete, R.string.set_hub_tidy_none});
        a.pickOne(R.string.set_hub_tidy_2, Prefs.HUB_TIDY_2, Glyph.TIDY, new int[] {R.string.delete,
                R.string.hub_mark_read, R.string.hub_later, app, R.string.hub_flag, R.string.set_hub_tidy_none});

        a.header(R.string.set_grp_hub_gestures);
        a.toggle(R.string.set_hub_row_swipe, R.string.set_hub_row_swipe_sum, Prefs.HUB_ROW_SWIPE,
                Prefs.HUB_ROW_SWIPE_DEFAULT);
        final boolean edge = EdgePeek.on(a);
        a.row(a.getString(R.string.set_edge_peek), a.getString(R.string.set_edge_peek_sum), a.yesNo(edge), () -> {
            if (edge || EdgePeek.allowed(a)) {
                Prefs.put(a, Prefs.EDGE_PEEK, !edge);
                EdgePeek.follow();
                a.build();
                return;
            }
            Sheet.confirm(a, a.getString(R.string.set_edge_peek), a.getString(R.string.set_edge_peek_text),
                    a.getString(R.string.lock_explain_open), false, () -> {
                        Prefs.put(a, Prefs.EDGE_PEEK, true);
                        a.open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.fromParts("package", a.getPackageName(), null)));
                    });
        });
        a.pickOne(R.string.set_hub_full_swipe, Prefs.HUB_SWIPE_ACTION, Glyph.FORWARD,
                new int[] {R.string.set_hub_full_delete, R.string.set_hub_full_later, R.string.set_hub_full_flag,
                        R.string.set_hub_full_none});
        a.pickOne(R.string.set_hub_pinch, Prefs.HUB_PINCH, Glyph.UNREAD,
                new int[] {R.string.hub_unread, R.string.hub_flagged, R.string.hub_priority});

        a.header(R.string.set_grp_hub_replies);
        a.row(a.getString(R.string.set_hub_quick), a.getString(R.string.set_hub_quick_sum),
                String.valueOf(store.quickReplies().size()), () -> showQuickReplies(a));

        a.header(R.string.set_grp_hub_sources);
        final boolean contacts = People.allowed(a);
        a.row(a.getString(R.string.sec_contacts), a.getString(R.string.set_hub_contacts_sum), a.yesNo(contacts), () -> {
            if (contacts) {
                a.open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.getPackageName(), null)));
            } else {
                a.requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, 1);
            }
        });

        final boolean calendar = Agenda.allowed(a);
        a.row(a.getString(R.string.sec_calendar), a.getString(R.string.set_hub_calendar_sum), a.yesNo(calendar), () -> {
            if (calendar) {
                a.open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.getPackageName(), null)));
            } else {
                a.requestPermissions(new String[] {Manifest.permission.READ_CALENDAR}, 4);
            }
        });
        // Only in builds that may ask for them: the Google Play build has neither.
        if (Sources.callsDeclared(a)) {
            phoneSource(a, R.string.set_hub_calls, R.string.set_hub_calls_sum, Manifest.permission.READ_CALL_LOG,
                    Prefs.HUB_CALLS, Sources.callsAllowed(a));
        }
        if (Sources.smsDeclared(a)) {
            phoneSource(a, R.string.set_hub_sms, R.string.set_hub_sms_sum, Manifest.permission.READ_SMS, Prefs.HUB_SMS,
                    Sources.smsAllowed(a));
        }
        a.pickOne(R.string.set_hub_agenda, Prefs.HUB_AGENDA_DAYS, Glyph.CALENDAR,
                new int[] {R.string.agenda_days_0, R.string.agenda_days_1, R.string.agenda_days_2});

        a.header(R.string.set_grp_hub_history);
        a.toggle(R.string.set_hub_pictures, R.string.set_hub_pictures_sum, Prefs.HUB_PICTURES, true);
        final int days = Prefs.get(a).getInt(Prefs.HUB_KEEP_DAYS, 30);
        a.row(a.getString(R.string.set_hub_keep), null, a.getString(R.string.set_hub_days, days), () -> {
            Sheet s = new Sheet(a, a.getString(R.string.set_hub_keep));
            for (final int d : new int[] {7, 30, 90}) {
                s.choice(Glyph.CLOCK, null, a.getString(R.string.set_hub_days, d), null, d == days, () -> {
                    Prefs.put(a, Prefs.HUB_KEEP_DAYS, d);
                    a.build();
                });
            }
            s.show();
        });
        a.row(a.getString(R.string.set_hub_clear), a.getString(R.string.set_hub_clear_sum), null,
                () -> Sheet.confirm(a, a.getString(R.string.set_hub_clear), a.getString(R.string.set_hub_clear_confirm),
                        a.getString(R.string.delete), true, store::clear));
        a.row(a.getString(R.string.set_hub_diag), a.getString(R.string.set_hub_diag_sum), null, () -> showDiagnostics(a));
    }

    /** A row for the call log or the text messages: it asks for the permission, then turns the source on and off. */
    private static void phoneSource(final SettingsActivity a, int title, int summary, final String permission,
            final String key, final boolean allowed) {
        final boolean on = allowed && Prefs.bool(a, key, true);
        a.row(a.getString(title), a.getString(summary), a.yesNo(on), () -> {
            if (!allowed) {
                a.requestPermissions(new String[] {permission}, 6);
                return;
            }
            Prefs.put(a, key, !on);
            App.get().hub().sourcesChanged();
            a.build();
        });
    }

    /** Every account; one touched shows its rules. */
    private static void showAccounts(final SettingsActivity a) {
        final HubStore store = App.get().hub();
        Sheet s = new Sheet(a, a.getString(R.string.hub_accounts));
        s.note(a.getString(R.string.set_hub_accounts_note));
        for (final Accounts.Account acc : Accounts.build(a, store, true)) {
            if (acc.type == Accounts.ALL) continue;
            ArrayList<String> said = new ArrayList<>();
            if (acc.type == Accounts.APP) {
                int kind = store.appKind(acc.pkg);
                if (kind == HubItem.KIND_MESSAGE) said.add(a.getString(R.string.diag_kind_1));
                else if (kind == HubItem.KIND_NOTIFICATION) said.add(a.getString(R.string.diag_kind_0));
                if (store.appMuted(acc.pkg)) said.add(a.getString(R.string.hub_rule_muted));
                if (store.appPriority(acc.pkg)) said.add(a.getString(R.string.hub_rule_priority));
                if (acc.sub != null) said.add(Accounts.label(a, acc.pkg));
            }
            int place = store.accountPlace(acc);
            if (acc.type != Accounts.FLAGGED && acc.type != Accounts.LATER && place != Accounts.BOTH) {
                said.add(a.getString(place == Accounts.ALONE ? R.string.hub_rule_place_alone
                        : acc.type == Accounts.PRIORITY || acc.type == Accounts.UNREAD ? R.string.hub_rule_not_listed
                        : R.string.hub_rule_place_hub));
            }
            s.choice(acc.glyph, acc.icon, acc.label, said.isEmpty() ? null : TextUtils.join(" · ", said), false,
                    () -> AccountRules.show(a, store, acc, a::build));
        }
        s.show();
    }

    /** The senders muted or made a priority, to set them back. */
    private static void showSenders(final SettingsActivity a) {
        final HubStore store = App.get().hub();
        List<HubStore.SenderRule> rules = store.senderRules();
        if (rules.isEmpty()) {
            Sheet.tell(a, a.getString(R.string.set_hub_senders), a.getString(R.string.set_hub_senders_none));
            return;
        }
        Sheet s = new Sheet(a, a.getString(R.string.set_hub_senders));
        s.note(a.getString(R.string.set_hub_senders_note));
        for (final HubStore.SenderRule r : rules) {
            ArrayList<String> said = new ArrayList<>();
            if (r.muted) said.add(a.getString(R.string.hub_rule_muted));
            if (r.priority) said.add(a.getString(R.string.hub_rule_priority));
            said.add(Accounts.label(a, r.pkg));
            s.choice(null, Accounts.icon(a, r.pkg), r.name, TextUtils.join(" · ", said), false, () -> {
                store.clearSenderRule(r.key);
                a.build();
            });
        }
        s.show();
    }

    /** The ready answers shown above the reply field: one touched is changed or removed, and one can be added. */
    private static void showQuickReplies(final SettingsActivity a) {
        final HubStore store = App.get().hub();
        final List<String> replies = store.quickReplies();
        Sheet s = new Sheet(a, a.getString(R.string.set_hub_quick));
        for (int i = 0; i < replies.size(); i++) {
            final int at = i;
            s.choice(Glyph.NOTE, null, replies.get(i), null, false, () -> editQuickReply(a, replies, at));
        }
        if (replies.size() < 12) {
            s.choice(Glyph.PLUS, null, a.getString(R.string.set_hub_quick_add), null, false,
                    () -> editQuickReply(a, replies, -1));
        }
        s.show();
    }

    private static void editQuickReply(final SettingsActivity a, final List<String> replies, final int at) {
        final HubStore store = App.get().hub();
        Sheet s = new Sheet(a, a.getString(at < 0 ? R.string.set_hub_quick_add : R.string.set_hub_quick_edit));
        final Sheet.Typed done = text -> {
            if (!text.isEmpty()) {
                if (at < 0) replies.add(text);
                else replies.set(at, text);
                store.setQuickReplies(replies);
            }
            a.build();
            showQuickReplies(a);
        };
        final EditText field = s.field(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
                a.getString(R.string.hub_reply_hint), done);
        if (at >= 0) {
            field.setText(replies.get(at));
            field.setSelection(field.getText().length());
            s.key(a.getString(R.string.delete), false, true, () -> {
                replies.remove(at);
                store.setQuickReplies(replies);
                a.build();
                showQuickReplies(a);
            });
        }
        s.key(a.getString(R.string.set_hub_quick_save), true, false, () -> done.onTyped(field.getText().toString().trim()));
        s.show();
    }

    /** What the Hub made of each app's notifications; see {@link Diag}. */
    private static void showDiagnostics(final SettingsActivity a) {
        Sheet s = new Sheet(a, a.getString(R.string.set_hub_diag));
        s.note(a.getString(R.string.diag_note));
        List<Diag.Entry> all = Diag.all(a);
        if (all.isEmpty()) s.note(a.getString(R.string.diag_empty));
        int[] kinds = {R.string.diag_kind_0, R.string.diag_kind_1, R.string.diag_kind_2, R.string.diag_kind_3,
                R.string.diag_kind_4};
        for (final Diag.Entry e : all) {
            String kind = a.getString(kinds[Math.max(0, Math.min(kinds.length - 1, e.kind))]);
            ArrayList<String> said = new ArrayList<>();
            if ("shortcut".equals(e.conv)) said.add(a.getString(R.string.diag_conv_shortcut));
            else if ("name".equals(e.conv)) said.add(a.getString(R.string.diag_conv_name));
            if (e.group) said.add(a.getString(R.string.diag_group));
            said.add(a.getString(e.reply ? R.string.diag_reply_yes : R.string.diag_reply_no));
            if (e.markRead) said.add(a.getString(R.string.diag_read_yes));
            if (e.kind != 0) {
                said.add(a.getString("shortcut".equals(e.face) ? R.string.diag_face_shortcut
                        : "person".equals(e.face) ? R.string.diag_face_person
                        : "contact".equals(e.face) ? R.string.diag_face_contact
                        : "large".equals(e.face) ? R.string.diag_face_large : R.string.diag_face_none));
            }
            if (e.picture) said.add(a.getString(R.string.diag_pictures));
            if (e.suggestions > 0) said.add(a.getString(R.string.diag_suggests));
            s.choice(null, Accounts.icon(a, e.pkg), Accounts.label(a, e.pkg),
                    kind + " · " + a.getString(R.string.diag_count, e.count), false,
                    () -> a.open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, e.pkg)));
            // The particulars run over more than one line: they go under the row, as a note.
            String words = TextUtils.join(", ", said);
            s.note(words.substring(0, 1).toUpperCase(java.util.Locale.getDefault()) + words.substring(1) + ".");
        }
        s.show();
    }
}
