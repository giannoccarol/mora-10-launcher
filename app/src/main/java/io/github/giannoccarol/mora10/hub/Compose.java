/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Process;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.apps.AppModel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Writing to someone, starting from who: a field for the name, and under it the people who wrote
 * to the Hub lately, the conversations that messaging apps publish, and the contacts. Choosing a
 * person opens their conversation (in the Hub when it can be answered there) or their card, to
 * pick how to reach them. With nothing typed, the ways to start afresh in each app are there too.
 */
final class Compose {
    private Compose() {}

    interface Host {
        void openEntry(HubItem it, boolean reply);

        void personCard(String name, People.Person p);
    }

    /** One conversation an app publishes as a shortcut. */
    private static final class Chat {
        ShortcutInfo info;
        Bitmap icon;
        String label;
        String app;
    }

    static void show(final HomeActivity home, final Host host) {
        final Context c = home;
        final HubStore store = App.get().hub();
        final Sheet s = new Sheet(home, c.getString(R.string.hub_compose));
        final Runnable[] first = {null};
        final EditText to = s.field(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS, c.getString(R.string.hub_to), typed -> {
                    if (first[0] != null) first[0].run();
                });
        final LinearLayout column = s.column();
        final int[] generation = {0};
        final Runnable build = new Runnable() {
            @Override
            public void run() {
                final int gen = ++generation[0];
                final String query = to.getText().toString().trim();
                final String folded = AppInfo.fold(query);
                column.removeAllViews();
                s.into(column);
                first[0] = null;

                // Who wrote to the Hub lately.
                HashSet<String> names = new HashSet<>();
                int shown = 0;
                boolean header = false;
                for (final HubItem it : store.items()) {
                    if (it.kind == HubItem.KIND_NOTIFICATION || it.kind == HubItem.KIND_CALL || it.later > 0) continue;
                    if (TextUtils.isEmpty(it.title)) continue;
                    String key = it.pkg + "|" + it.title.toLowerCase();
                    if (!AppInfo.fold(it.title).contains(folded) || !names.add(key)) continue;
                    if (!header) {
                        s.section(c.getString(R.string.hub_compose_recent));
                        header = true;
                    }
                    final Runnable open = () -> host.openEntry(it, true);
                    // Their picture when the Hub has it at hand, else the app they wrote from.
                    Bitmap face = store.faces().get(it.face);
                    s.choice(null, face != null ? face : Accounts.icon(c, it.pkg), it.title, Accounts.label(c, it.pkg),
                            false, open);
                    if (first[0] == null) first[0] = open;
                    if (++shown >= (query.isEmpty() ? 5 : 4)) break;
                }

                if (query.isEmpty()) {
                    // Starting afresh, app by app.
                    s.section(c.getString(R.string.hub_compose_new));
                    s.choice(Glyph.SMS, null, c.getString(R.string.hub_text_message), null, false,
                            () -> home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")), null));
                    s.choice(Glyph.MAIL, null, c.getString(R.string.hub_email), null, false,
                            () -> home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), null));
                    for (final Accounts.Account acc : Accounts.build(c, store)) {
                        if (acc.type != Accounts.APP) continue;
                        s.choice(null, acc.icon, acc.label, null, false, () -> {
                            Intent i = c.getPackageManager().getLaunchIntentForPackage(acc.pkg);
                            if (i != null) home.startSafely(i, null);
                        });
                    }
                    return;
                }

                // The apps' own conversations and the contacts take a moment: they come in under the rest.
                final ArrayList<String> packages = new ArrayList<>();
                for (Accounts.Account acc : Accounts.build(c, store)) if (acc.type == Accounts.APP) packages.add(acc.pkg);
                if (store.smsPackage().length() > 0 && !packages.contains(store.smsPackage())) {
                    packages.add(store.smsPackage());
                }
                final HashSet<String> have = new HashSet<>(names);
                App.IO.execute(() -> {
                    final ArrayList<Chat> chats = chats(c, packages, folded);
                    final List<People.Person> contacts = store.people().search(query, 5);
                    App.MAIN.post(() -> {
                        if (gen != generation[0] || !s.isShowing()) return;
                        s.into(column);
                        boolean any = false;
                        for (final Chat chat : chats) {
                            if (have.contains(chat.info.getPackage() + "|" + chat.label.toLowerCase())) continue;
                            if (!any) {
                                s.section(c.getString(R.string.hub_compose_chats));
                                any = true;
                            }
                            final Runnable open = () -> startChat(home, chat.info);
                            s.choice(null, chat.icon, chat.label, chat.app, false, open);
                            if (first[0] == null) first[0] = open;
                        }
                        if (!contacts.isEmpty()) s.section(c.getString(R.string.hub_compose_contacts));
                        for (final People.Person p : contacts) {
                            String how = !p.phones.isEmpty() ? p.phones.get(0) : !p.emails.isEmpty() ? p.emails.get(0) : null;
                            final Runnable open = () -> host.personCard(p.name, p);
                            s.choice(Glyph.PERSON, null, p.name, how, false, open);
                            if (first[0] == null) first[0] = open;
                        }
                        if (!People.allowed(c)) {
                            s.choice(Glyph.PERSON, null, c.getString(R.string.hub_card_lookup),
                                    c.getString(R.string.hub_card_lookup_sum), false,
                                    () -> home.requestPermissions(new String[] {android.Manifest.permission.READ_CONTACTS},
                                            HomeActivity.REQ_CONTACTS));
                        } else if (column.getChildCount() == 0) {
                            s.note(c.getString(R.string.hub_compose_none));
                        }
                    });
                });
            }
        };
        to.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence x, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence x, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable e) {
                build.run();
            }
        });
        build.run();
        s.show();
    }

    /** The conversations these apps publish whose name holds the letters typed. Worker thread. */
    private static ArrayList<Chat> chats(Context c, List<String> packages, String folded) {
        ArrayList<Chat> out = new ArrayList<>();
        try {
            LauncherApps la = (LauncherApps) c.getSystemService(Context.LAUNCHER_APPS_SERVICE);
            if (la == null || !la.hasShortcutHostPermission()) return out;
            for (String pkg : packages) {
                LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
                q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_CACHED);
                q.setPackage(pkg);
                List<ShortcutInfo> found = la.getShortcuts(q, Process.myUserHandle());
                if (found == null) continue;
                for (ShortcutInfo info : found) {
                    CharSequence label = !TextUtils.isEmpty(info.getLongLabel()) ? info.getLongLabel() : info.getShortLabel();
                    if (TextUtils.isEmpty(label) || !AppInfo.fold(label.toString()).contains(folded)) continue;
                    Chat chat = new Chat();
                    chat.info = info;
                    chat.label = label.toString();
                    chat.app = Accounts.label(c, pkg);
                    try {
                        chat.icon = AppModel.render(la.getShortcutIconDrawable(info, 0), AppModel.iconSize());
                    } catch (RuntimeException ignored) {
                        // The app's own icon stands in.
                    }
                    if (chat.icon == null) chat.icon = Accounts.icon(c, pkg);
                    out.add(chat);
                    if (out.size() >= 6) return out;
                }
            }
        } catch (RuntimeException ignored) {
            // Not the home app any more, or an app that went away.
        }
        return out;
    }

    private static void startChat(HomeActivity home, ShortcutInfo info) {
        try {
            LauncherApps la = (LauncherApps) home.getSystemService(Context.LAUNCHER_APPS_SERVICE);
            home.noteExternalLaunch(info.getPackage());
            la.startShortcut(info, null, null);
        } catch (RuntimeException e) {
            android.widget.Toast.makeText(home, R.string.app_not_found, android.widget.Toast.LENGTH_SHORT).show();
        }
    }
}
