/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.EmptyState;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Picture;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.SideMenu;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.settings.SettingsActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * The Hub: every message and notification in one list, newest first, grouped by day. An account
 * list on the left narrows it to one source; opening a row shows the conversation with a reply
 * field. It sits to the left of the home and slides in with the content.
 *
 * Each day is one soft-cornered block of rows; the actions at the bottom are a row of keys.
 */
public final class HubPanel extends FrameLayout implements ConversationView.Host {
    private static final int SIDE = HubList.SIDE;

    private final HomeActivity home;
    private final HubStore store;
    private final Look look;
    private final TextView title;
    private final TextView counter;
    private final EditText search;
    private final HubList list;
    private final EmptyState emptyBox;
    /** Shown when the Hub may read notifications but the system has let go of it. */
    private final LinearLayout notice;
    private long shownAt;
    /** Everything but the conversation and the accounts: it gives way when a conversation opens. */
    private final View main;
    private final View listBox;
    private int unreadShown = -1;
    /** Set when the next refresh shows another list (an account, a search), not the same one changed. */
    private boolean otherList;
    private final AccountsDrawer drawer;
    private final ConversationView conversation;
    private final KeyButton unreadButton;
    private Accounts.Account account;
    private String filter = "";
    private boolean conversationOpen;
    private final KeyButton tidyKey;
    private final Runnable onStoreChanged = this::refresh;

    public HubPanel(Context c) {
        super(c);
        home = (HomeActivity) c;
        store = App.get().hub();
        look = Look.get(c);
        account = Accounts.all(c);
        setBackgroundColor(look.base);
        setClickable(true);

        final LinearLayout column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        main = column;

        // Header: the current account, large; touching it shows the accounts.
        LinearLayout header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(header, 28, 6, 24, 0);
        title = Ui.line(c, 46, look.text, Ui.light);
        header.addView(title, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        View arrow = new View(c);
        arrow.setBackground(new Glyph(Glyph.DOWN, look.textDim).stroke(2.0f));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.u(26), Ui.u(26));
        alp.setMargins(Ui.u(12), Ui.u(10), 0, 0);
        header.addView(arrow, alp);
        header.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        counter = Ui.line(c, 23, look.tonalText, Ui.semibold);
        counter.setBackground(look.keycap(look.tonal, 30));
        Ui.pad(counter, 16, 5, 16, 6);
        header.addView(counter);
        tidyKey = new KeyButton(c, look, Glyph.TIDY).round().bare();
        tidyKey.setContentDescription(c.getString(R.string.hub_tidy));
        tidyKey.setOnClickListener(v -> toggleTidy());
        LinearLayout.LayoutParams tk = new LinearLayout.LayoutParams(Ui.u(60), Ui.u(60));
        tk.leftMargin = Ui.u(12);
        header.addView(tidyKey, tk);
        header.setOnClickListener(v -> toggleDrawer());
        column.addView(header, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(96)));

        search = new EditText(c);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(27));
        search.setTypeface(Ui.regular);
        search.setTextColor(look.text);
        search.setHintTextColor(look.textFaint);
        search.setHint(R.string.hub_search_hint);
        search.setBackground(look.keycap(look.key, 34));
        Ui.pad(search, 26, 14, 26, 14);
        search.setVisibility(GONE);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                filter = AppInfo.fold(s.toString());
                otherList = true;
                refresh();
            }
        });
        search.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_ENTER)) {
                focusList();
                return true;
            }
            return false;
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.setMargins(Ui.u(SIDE), 0, Ui.u(SIDE), Ui.u(4));
        column.addView(search, slp);

        notice = new LinearLayout(c);
        notice.setOrientation(LinearLayout.HORIZONTAL);
        notice.setGravity(Gravity.CENTER_VERTICAL);
        notice.setBackground(look.keycap(look.tonal, 24));
        Ui.pad(notice, 22, 8, 8, 8);
        TextView noticeText = Ui.label(c, 23, look.tonalText, Ui.regular);
        noticeText.setText(R.string.hub_asleep);
        notice.addView(noticeText, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton reconnect = new KeyButton(c, look, null).label(c.getString(R.string.hub_reconnect)).primary();
        reconnect.setOnClickListener(v -> reconnect());
        notice.addView(reconnect, new LinearLayout.LayoutParams(Ui.u(190), Ui.u(56)));
        notice.setVisibility(GONE);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        nlp.setMargins(Ui.u(SIDE), 0, Ui.u(SIDE), Ui.u(8));
        column.addView(notice, nlp);

        final FrameLayout body = new FrameLayout(c);
        listBox = body;
        list = new HubList(c, look, new HubList.Host() {
            @Override
            public void open(HubItem it) {
                openItem(it, false);
            }

            @Override
            public void menu(HubItem it) {
                showItemMenu(it);
            }

            @Override
            public void remove(HubItem it) {
                store.delete(it);
            }
        });
        body.addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        emptyBox = new EmptyState(c, look);
        body.addView(emptyBox, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        column.addView(body, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // The actions are a row of keys: accounts, unread, compose (the main one), search, more.
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        Ui.pad(bar, 12, 8, 12, 12);
        KeyButton accounts = barKey(Glyph.LIST, R.string.hub_accounts, false, 0);
        unreadButton = barKey(Glyph.UNREAD, R.string.hub_unread, true, 1);
        KeyButton compose = barKey(Glyph.COMPOSE, R.string.hub_compose, true, 2).primary();
        KeyButton find = barKey(Glyph.SEARCH, R.string.dock_search, true, 3);
        KeyButton more = barKey(Glyph.MORE, R.string.more, false, 4);
        KeyButton[] keys = {accounts, unreadButton, compose, find, more};
        float[] weights = {0.55f, 1.25f, 1.55f, 1.25f, 0.55f};
        for (int i = 0; i < keys.length; i++) {
            LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, weights[i]);
            if (i > 0) klp.leftMargin = Ui.u(8);
            bar.addView(keys[i], klp);
        }
        column.addView(bar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(92)));

        drawer = new AccountsDrawer(c, look, store, new AccountsDrawer.Host() {
            @Override
            public Accounts.Account account() {
                return account;
            }

            @Override
            public void pick(Accounts.Account a) {
                account = a;
                drawer.set(false);
                refresh();
            }

            @Override
            public void drawerClosed() {
                focusList();
            }
        });
        addView(drawer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        conversation = new ConversationView(c, this, look);
        conversation.setVisibility(GONE);
        addView(conversation, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        store.addListener(onStoreChanged);
        refresh();
    }

    private KeyButton barKey(String glyph, int name, boolean labelled, final int which) {
        // The Hub's icons are the filled ones, where an icon has that form.
        KeyButton b = new KeyButton(getContext(), look, Glyph.solid(glyph));
        String text = getContext().getString(name);
        b.setContentDescription(text);
        if (labelled) b.label(text);
        b.setOnClickListener(v -> onBar(which));
        return b;
    }

    public boolean dark() {
        return look.dark;
    }

    public boolean black() {
        return look.black;
    }

    /** Detaches from the store; call before throwing the panel away. */
    public void destroy() {
        store.removeListener(onStoreChanged);
    }

    // ---- content -------------------------------------------------------------------------

    public void refresh() {
        Object selected = list.getSelectedItem();
        ArrayList<HubItem> match = new ArrayList<>();
        for (HubItem it : store.items()) {
            if (!Accounts.matches(account, it, store)) continue;
            if (filter.length() > 0) {
                String hay = AppInfo.fold((it.title == null ? "" : it.title) + " " + (it.text == null ? "" : it.text));
                if (!hay.contains(filter)) continue;
            }
            match.add(it);
        }
        list.show(match, otherList);
        otherList = false;
        final List<HubItem> visible = list.visible();
        int unread = 0;
        for (HubItem it : visible) if (it.unread) unread++;
        title.setText(account.label);
        counter.setText(String.valueOf(unread));
        counter.setVisibility(unread > 0 ? VISIBLE : INVISIBLE);
        // A count that changes while the Hub is in sight shows it.
        if (unreadShown >= 0 && unread != unreadShown && unread > 0 && getVisibility() == VISIBLE) Motion.pop(counter);
        unreadShown = unread;
        unreadButton.setSelected(account.type == Accounts.UNREAD);

        final Context c = getContext();
        // Right after a start the system has not bound the listener yet: that is not worth a word.
        boolean asleep = HubService.declared(c) && HubService.granted(c) && !HubService.connected()
                && shownAt > 0 && android.os.SystemClock.uptimeMillis() - shownAt > 3500;
        notice.setVisibility(asleep ? VISIBLE : GONE);
        if (!visible.isEmpty()) {
            emptyBox.setVisibility(GONE);
        } else {
            if (!HubService.declared(c)) {
                emptyBox.set(Picture.SPOT_INBOX, c.getString(R.string.hub_not_in_build_title),
                        c.getString(R.string.hub_not_in_build));
                emptyBox.action(null, null);
            } else if (!HubService.granted(c)) {
                emptyBox.set(Picture.SPOT_HUB, c.getString(R.string.setup_hub_title), c.getString(R.string.hub_need_access));
                emptyBox.action(c.getString(R.string.hub_allow_access), this::openAccessSettings);
            } else if (filter.length() > 0) {
                emptyBox.set(Picture.SPOT_SEARCH, c.getString(R.string.hub_no_results),
                        c.getString(R.string.hub_no_results_text, search.getText().toString().trim()));
                emptyBox.action(null, null);
            } else {
                boolean all = account.type == Accounts.ALL;
                emptyBox.set(Picture.SPOT_INBOX, c.getString(all ? R.string.hub_empty : R.string.hub_empty_here),
                        c.getString(all ? R.string.hub_empty_text : R.string.hub_empty_here_text));
                emptyBox.action(null, null);
            }
            emptyBox.setVisibility(VISIBLE);
        }
        if (selected != null) {
            int i = visible.indexOf(selected);
            if (i >= 0 && list.hasFocus()) list.setSelection(i);
        }
        if (conversationOpen) {
            if (store.items().contains(conversation.item())) conversation.reload();
            else closeConversation();
        }
        if (drawer.isOpen()) drawer.rebuild();
    }

    /** Called when the Hub becomes fully visible. */
    public void onShown(boolean fromKeys) {
        shownAt = android.os.SystemClock.uptimeMillis();
        if (!HubService.connected()) postDelayed(this::refresh, 4000);
        refresh();
        if (fromKeys || !isInTouchMode()) focusList();
    }

    /** Called when the Hub slides away: back to the list of the whole Hub next time. */
    public void onHidden() {
        setTidy(false);
        drawer.set(false);
        if (conversationOpen) closeConversationNow();
        if (search.getVisibility() == VISIBLE) toggleSearch(false);
    }

    private void toggleTidy() {
        setTidy(!list.tidy());
    }

    private void toggleDrawer() {
        drawer.set(!drawer.isOpen());
    }

    private void setTidy(boolean on) {
        if (list.tidy() == on) return;
        list.setTidy(on);
        tidyKey.setSelected(on);
    }

    public boolean typing() {
        return search.hasFocus() || (conversationOpen && conversation.typing());
    }

    private void focusList() {
        if (emptyBox.getVisibility() == VISIBLE && emptyBox.hasAction()) {
            emptyBox.key().requestFocus();
            return;
        }
        list.requestFocus();
        if (list.getSelectedItemPosition() < 0 && !list.visible().isEmpty()) list.setSelection(0);
    }

    // ---- opening rows --------------------------------------------------------------------

    private void openItem(HubItem it, boolean focusReply) {
        boolean chat = it.conv != null || store.replyFor(it) != null;
        StatusBarNotification live = store.liveFor(it);
        boolean hasActions = live != null && live.getNotification().actions != null
                && live.getNotification().actions.length > 0;
        boolean longText = it.text != null && it.text.length() > 90;
        if (!chat && !hasActions && !longText) {
            // Nothing to read or answer here: go straight to the app, as tapping the notification would.
            home.noteExternalLaunch(it.pkg);
            if (store.open(home, it)) return;
            // Nothing to open either (a notification without a target): show it in full instead.
        }
        conversationOpen = true;
        conversation.show(it, focusReply);
        conversation.setVisibility(VISIBLE);
        conversation.setTranslationX(getWidth());
        conversation.animate().translationX(0).setDuration(Motion.ENTER).setInterpolator(Motion.OUT).start();
        store.setRead(it, true);
    }

    /** Opens a given entry, for instance from the search results. */
    public void show(HubItem it) {
        account = Accounts.all(getContext());
        refresh();
        if (store.items().contains(it)) openItem(it, false);
    }

    @Override
    public void closeConversation() {
        if (!conversationOpen) return;
        conversationOpen = false;
        home.hideKeyboard(conversation);
        conversation.animate().translationX(getWidth()).setDuration(Motion.EXIT).setInterpolator(Motion.IN)
                .withEndAction(() -> conversation.setVisibility(GONE)).start();
        focusList();
    }

    /**
     * The conversation moved: {@code away} is 1 when it is off to the right and 0 when it covers
     * the list, which shifts a little to the left and dims as it is covered.
     */
    @Override
    public void onConversationMoved(float away) {
        float in = 1f - Math.max(0f, Math.min(1f, away));
        main.setTranslationX(-0.2f * getWidth() * in);
        main.setAlpha(1f - 0.5f * in);
    }

    private void closeConversationNow() {
        conversationOpen = false;
        conversation.animate().cancel();
        conversation.setVisibility(GONE);
        onConversationMoved(1f);
        home.hideKeyboard(conversation);
    }

    @Override
    public void openInApp(HubItem it) {
        if (it == null) return;
        home.noteExternalLaunch(it.pkg);
        if (!store.open(home, it)) Toast.makeText(getContext(), R.string.app_not_found, Toast.LENGTH_SHORT).show();
    }

    private void showItemMenu(final HubItem it) {
        Context c = getContext();
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.solid(Glyph.OPEN), c.getString(R.string.open_in_app), () -> openInApp(it)));
        if (store.replyFor(it) != null) {
            a.add(new SideMenu.Action(Glyph.solid(Glyph.REPLY), c.getString(R.string.hub_reply), () -> openItem(it, true)));
        }
        a.add(new SideMenu.Action(it.unread ? Glyph.READ : Glyph.UNREAD,
                c.getString(it.unread ? R.string.hub_mark_read : R.string.hub_mark_unread),
                () -> store.setRead(it, it.unread)));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.EYE_OFF), c.getString(R.string.hub_hide_app, Accounts.label(c, it.pkg)),
                () -> store.setHidden(it.pkg, true)));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.TRASH), c.getString(R.string.delete), () -> store.delete(it)).danger());
        SideMenu.show(home.root(), TextUtils.isEmpty(it.title) ? Accounts.label(c, it.pkg) : it.title, a);
    }

    // ---- bar, drawer, search -------------------------------------------------------------

    private void onBar(int which) {
        switch (which) {
            case 0:
                drawer.set(!drawer.isOpen());
                break;
            case 1:
                account = account.type == Accounts.UNREAD ? Accounts.all(getContext()) : unreadAccount();
                otherList = true;
                refresh();
                break;
            case 2:
                showCompose();
                break;
            case 3:
                toggleSearch(search.getVisibility() != VISIBLE);
                break;
            default:
                showMore();
                break;
        }
    }

    private Accounts.Account unreadAccount() {
        for (Accounts.Account a : Accounts.build(getContext(), store)) {
            if (a.type == Accounts.UNREAD) return a;
        }
        return Accounts.all(getContext());
    }

    private void toggleSearch(boolean on) {
        final int was = listBox.getTop();
        search.setVisibility(on ? VISIBLE : GONE);
        if (Motion.on() && getVisibility() == VISIBLE) {
            // The list slides to its new place instead of jumping; the field clears in above it.
            Motion.beforeDraw(listBox, () -> {
                listBox.animate().cancel();
                listBox.setTranslationY(was - listBox.getTop());
                listBox.animate().translationY(0f).setDuration(Motion.MOVE).setInterpolator(Motion.OUT).start();
            });
            if (on) {
                search.setAlpha(0f);
                search.setTranslationY(-Ui.uf(20));
                search.animate().alpha(1f).translationY(0f).setDuration(Motion.MOVE).setInterpolator(Motion.OUT).start();
            }
        }
        if (on) {
            search.requestFocus();
            home.showKeyboard(search);
        } else {
            search.setText("");
            home.hideKeyboard(search);
            focusList();
        }
    }

    private void showCompose() {
        final Context c = getContext();
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.solid(Glyph.SMS), c.getString(R.string.hub_text_message),
                () -> home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")), null)));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.MAIL), c.getString(R.string.hub_email),
                () -> home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), null)));
        for (final Accounts.Account acc : Accounts.build(c, store)) {
            if (acc.type != Accounts.APP) continue;
            a.add(new SideMenu.Action(Glyph.solid(Glyph.COMPOSE), acc.label, () -> {
                Intent i = c.getPackageManager().getLaunchIntentForPackage(acc.pkg);
                if (i != null) home.startSafely(i, null);
            }));
        }
        SideMenu.show(home.root(), c.getString(R.string.hub_compose), a);
    }

    private void showMore() {
        final Context c = getContext();
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.solid(Glyph.CHECK), c.getString(R.string.hub_mark_all_read),
                () -> store.markAllRead(list.visible())));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.BELL), c.getString(R.string.hub_access), this::openAccessSettings));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.GEAR), c.getString(R.string.hub_settings),
                () -> c.startActivity(new Intent(c, SettingsActivity.class))));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.TRASH), c.getString(R.string.hub_delete_all),
                () -> store.deleteAll(list.visible())).danger());
        SideMenu.show(home.root(), account.label, a);
    }

    /** Asks the system to bind the listener again; if it does not, the access page is the way. */
    private void reconnect() {
        final Context c = getContext();
        try {
            android.service.notification.NotificationListenerService.requestRebind(
                    new android.content.ComponentName(c, HubService.class));
        } catch (RuntimeException ignored) {
            // Not allowed any more: the access page says so.
        }
        postDelayed(() -> {
            if (HubService.connected()) refresh();
            else openAccessSettings();
        }, 1500);
    }

    private void openAccessSettings() {
        home.startSafely(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), null);
    }

    /** Back key inside the Hub. Returns false when the Hub itself should close. */
    public boolean onBack() {
        if (conversationOpen) {
            closeConversation();
            return true;
        }
        if (drawer.isOpen()) {
            drawer.set(false);
            return true;
        }
        if (search.getVisibility() == VISIBLE) {
            toggleSearch(false);
            return true;
        }
        if (list.tidy()) {
            setTidy(false);
            return true;
        }
        if (account.type != Accounts.ALL) {
            account = Accounts.all(getContext());
            refresh();
            return true;
        }
        return false;
    }

    public boolean drawerOpen() {
        return drawer.isOpen();
    }

    public boolean conversationOpen() {
        return conversationOpen;
    }

    /** A swipe to the right inside the Hub shows the accounts, as on BB10. */
    public void onSwipeRight() {
        if (!conversationOpen) drawer.set(true);
    }

    /**
     * Hub keyboard shortcuts, active while no text field has the focus: T top, B bottom, N next,
     * P previous, U next unread, R reply, C compose, S search, A accounts, M mark read or unread,
     * Del delete.
     */
    public boolean onShortcut(int keyCode, KeyEvent event) {
        if (typing() || event.isCtrlPressed() || event.isAltPressed()) return false;
        if (conversationOpen) return false;
        if (drawer.isOpen()) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                drawer.set(false);
                return true;
            }
            return false;
        }
        int pos = list.getSelectedItemPosition();
        switch (keyCode) {
            case KeyEvent.KEYCODE_T:
                list.select(0);
                return true;
            case KeyEvent.KEYCODE_B:
                list.select(list.visible().size() - 1);
                return true;
            case KeyEvent.KEYCODE_N:
                list.select(pos + 1);
                return true;
            case KeyEvent.KEYCODE_P:
                list.select(pos - 1);
                return true;
            case KeyEvent.KEYCODE_U:
                for (int i = pos + 1; i < list.visible().size(); i++) {
                    if (list.visible().get(i).unread) {
                        list.select(i);
                        break;
                    }
                }
                return true;
            case KeyEvent.KEYCODE_R: {
                HubItem it = list.selectedItem();
                if (it != null) openItem(it, true);
                return true;
            }
            case KeyEvent.KEYCODE_M: {
                HubItem it = list.selectedItem();
                if (it != null) store.setRead(it, it.unread);
                return true;
            }
            case KeyEvent.KEYCODE_C:
                showCompose();
                return true;
            case KeyEvent.KEYCODE_S:
                toggleSearch(true);
                return true;
            case KeyEvent.KEYCODE_A:
                drawer.set(true);
                return true;
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_FORWARD_DEL: {
                HubItem it = list.selectedItem();
                if (it != null) store.delete(it);
                return true;
            }
            case KeyEvent.KEYCODE_MENU: {
                HubItem it = list.selectedItem();
                if (it != null) showItemMenu(it);
                else showMore();
                return true;
            }
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (list.hasFocus()) {
                    drawer.set(true);
                    return true;
                }
                return false;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (list.hasFocus()) {
                    home.closeHub(true);
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    /** Unread counts for the strip shown while the Hub is being peeked at. */
    public List<Accounts.Account> peekAccounts() {
        ArrayList<Accounts.Account> out = new ArrayList<>();
        for (Accounts.Account a : Accounts.build(getContext(), store)) {
            if (a.type == Accounts.ALL || a.type == Accounts.UNREAD) continue;
            if (a.unread > 0) out.add(a);
        }
        return out;
    }
}
