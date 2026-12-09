/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.Editable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Dock;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.SideMenu;
import io.github.giannoccarol.mora10.SwipeAway;
import io.github.giannoccarol.mora10.Ui;
import io.github.giannoccarol.mora10.apps.AppInfo;
import io.github.giannoccarol.mora10.settings.SettingsActivity;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * The Hub: every message and notification in one list, newest first, grouped by day. An account
 * list on the left narrows it to one source; opening a row shows the conversation with a reply
 * field. It sits to the left of the home and slides in with the content.
 */
public final class HubPanel extends FrameLayout implements ConversationView.Host {
    private static final int ROW_H = 96;
    private static final int BAND_H = 40;
    private static final int ACTION_W = 86;

    private final HomeActivity home;
    private final HubStore store;
    private final HubTheme theme;
    private final TextView title;
    private final TextView counter;
    private final EditText search;
    private final ListView list;
    private final Rows adapter = new Rows();
    private final LinearLayout emptyBox;
    private final TextView emptyText;
    private final TextView emptyButton;
    private final FrameLayout drawerLayer;
    private final LinearLayout drawer;
    private final LinearLayout drawerRows;
    private final ConversationView conversation;
    private final Dock.Button unreadButton;
    private final ArrayList<HubItem> visible = new ArrayList<>();
    private final ArrayList<String> headers = new ArrayList<>();
    private Accounts.Account account;
    private String filter = "";
    private boolean conversationOpen;
    private boolean drawerOpen;
    private float lastTouchX = -1;
    private final Runnable onStoreChanged = this::refresh;

    public HubPanel(Context c) {
        super(c);
        home = (HomeActivity) c;
        store = App.get().hub();
        theme = HubTheme.get(c);
        account = Accounts.all(c);
        setBackgroundColor(theme.bg);
        setClickable(true);

        LinearLayout column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // Header: the current account with a small arrow; touching it shows the accounts.
        LinearLayout header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(theme.header);
        Ui.pad(header, 22, 0, 22, 0);
        title = Ui.line(c, 32, theme.headerText, Ui.semibold);
        header.addView(title, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        View arrow = new View(c);
        arrow.setBackground(new Glyph(Glyph.DOWN, theme.headerText).stroke(2.2f));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.u(26), Ui.u(26));
        alp.setMargins(Ui.u(12), Ui.u(4), 0, 0);
        header.addView(arrow, alp);
        header.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        counter = Ui.line(c, 24, theme.dark ? Ui.ACCENT : Ui.ACCENT_DARK, Ui.semibold);
        header.addView(counter);
        header.setOnClickListener(v -> setDrawer(!drawerOpen));
        column.addView(header, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(74)));
        View accent = new View(c);
        accent.setBackgroundColor(Ui.ACCENT);
        column.addView(accent, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(3)));

        search = new EditText(c);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(27));
        search.setTypeface(Ui.regular);
        search.setTextColor(theme.text);
        search.setHintTextColor(theme.textFaint);
        search.setHint(R.string.hub_search_hint);
        search.setBackgroundColor(theme.bar);
        Ui.pad(search, 22, 14, 22, 14);
        search.setVisibility(GONE);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                filter = AppInfo.fold(s.toString());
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
        column.addView(search, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        FrameLayout body = new FrameLayout(c);
        list = new ListView(c);
        list.setDivider(null);
        list.setSelector(new ColorDrawable(theme.selection));
        list.setDrawSelectorOnTop(true);
        list.setVerticalScrollBarEnabled(false);
        list.setOverScrollMode(OVER_SCROLL_NEVER);
        list.setCacheColorHint(0);
        list.setAdapter(adapter);
        list.setOnTouchListener((v, e) -> {
            lastTouchX = e.getX();
            return false;
        });
        list.setOnItemClickListener((parent, view, position, id) -> {
            HubItem it = visible.get(position);
            // The mark at the right end of a row is its instant action: delete without opening.
            // Deleting waits for the touch to finish, or the list keeps its highlight on the empty row.
            if (list.isInTouchMode() && lastTouchX > list.getWidth() - Ui.u(ACTION_W)) list.post(() -> store.delete(it));
            else openItem(it, false);
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            showItemMenu(visible.get(position));
            return true;
        });
        body.addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        emptyBox = new LinearLayout(c);
        emptyBox.setOrientation(LinearLayout.VERTICAL);
        emptyBox.setGravity(Gravity.CENTER);
        Ui.pad(emptyBox, 60, 0, 60, 0);
        emptyText = Ui.label(c, 26, theme.textDim, Ui.light);
        emptyText.setGravity(Gravity.CENTER);
        emptyBox.addView(emptyText);
        emptyButton = Ui.line(c, 25, 0xFFFFFFFF, Ui.semibold);
        emptyButton.setText(R.string.hub_allow_access);
        emptyButton.setFocusable(true);
        emptyButton.setClickable(true);
        emptyButton.setBackground(Ui.selector(Ui.ACCENT_DARK, Ui.ACCENT));
        Ui.pad(emptyButton, 28, 16, 28, 16);
        emptyButton.setOnClickListener(v -> openAccessSettings());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.u(24);
        emptyBox.addView(emptyButton, blp);
        body.addView(emptyBox, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        column.addView(body, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // Action bar: accounts on the left, the main action (compose) in the middle, more on the right.
        View barLine = new View(c);
        barLine.setBackgroundColor(theme.line);
        column.addView(barLine, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, Ui.u(1.5f))));
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(theme.bar);
        Dock.Button accounts = barButton(Glyph.LIST, R.string.hub_accounts, false, 0);
        unreadButton = barButton(Glyph.UNREAD, R.string.hub_unread, true, 1);
        Dock.Button compose = barButton(Glyph.COMPOSE, R.string.hub_compose, true, 2).disc();
        Dock.Button find = barButton(Glyph.SEARCH, R.string.dock_search, true, 3);
        Dock.Button more = barButton(Glyph.MORE, R.string.more, false, 4);
        bar.addView(accounts, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        bar.addView(unreadButton, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1.25f));
        bar.addView(compose, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1.35f));
        bar.addView(find, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1.25f));
        bar.addView(more, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        column.addView(bar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(96)));

        drawerLayer = new DrawerLayer(c);
        drawerLayer.setBackgroundColor(0x99000000);
        drawerLayer.setOnClickListener(v -> setDrawer(false));
        drawerLayer.setVisibility(GONE);
        drawer = new LinearLayout(c);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackgroundColor(theme.drawer);
        drawer.setClickable(true);
        TextView drawerTitle = Ui.line(c, 23, theme.textDim, Ui.regular);
        drawerTitle.setText(R.string.hub_accounts);
        Ui.pad(drawerTitle, 22, 20, 22, 14);
        drawer.addView(drawerTitle);
        drawerRows = new LinearLayout(c);
        drawerRows.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(c);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(drawerRows);
        drawer.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        drawerLayer.addView(drawer, new LayoutParams(Ui.u(470), LayoutParams.MATCH_PARENT, Gravity.START));
        addView(drawerLayer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        conversation = new ConversationView(c, this, theme);
        conversation.setVisibility(GONE);
        addView(conversation, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        store.addListener(onStoreChanged);
        refresh();
    }

    private Dock.Button barButton(String glyph, int name, boolean labelled, final int which) {
        Dock.Button b = new Dock.Button(getContext(), glyph).colors(theme.barIcon, Ui.ACCENT).size(labelled ? 36 : 40);
        String text = getContext().getString(name);
        b.setContentDescription(text);
        if (labelled) b.label(text);
        b.setOnClickListener(v -> onBar(which));
        return b;
    }

    public boolean dark() {
        return theme.dark;
    }

    /** Detaches from the store; call before throwing the panel away. */
    public void destroy() {
        store.removeListener(onStoreChanged);
    }

    // ---- content -------------------------------------------------------------------------

    public void refresh() {
        Object selected = list.getSelectedItem();
        visible.clear();
        headers.clear();
        long lastDay = -1;
        Calendar cal = Calendar.getInstance();
        for (HubItem it : store.items()) {
            if (!Accounts.matches(account, it, store)) continue;
            if (filter.length() > 0) {
                String hay = AppInfo.fold((it.title == null ? "" : it.title) + " " + (it.text == null ? "" : it.text));
                if (!hay.contains(filter)) continue;
            }
            cal.setTimeInMillis(it.time);
            long day = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR);
            headers.add(day != lastDay ? dayLabel(it.time) : null);
            lastDay = day;
            visible.add(it);
        }
        adapter.notifyDataSetChanged();
        int unread = 0;
        for (HubItem it : visible) if (it.unread) unread++;
        title.setText(account.label);
        counter.setText(unread > 0 ? String.valueOf(unread) : "");
        unreadButton.setSelected(account.type == Accounts.UNREAD);

        boolean granted = HubService.granted(getContext());
        if (!HubService.declared(getContext())) {
            emptyText.setText(R.string.hub_not_in_build);
            emptyButton.setVisibility(GONE);
            emptyBox.setVisibility(visible.isEmpty() ? VISIBLE : GONE);
        } else if (!granted) {
            emptyText.setText(R.string.hub_need_access);
            emptyButton.setVisibility(VISIBLE);
            emptyBox.setVisibility(VISIBLE);
        } else if (visible.isEmpty()) {
            emptyText.setText(filter.length() > 0 ? R.string.hub_no_results : R.string.hub_empty);
            emptyButton.setVisibility(GONE);
            emptyBox.setVisibility(VISIBLE);
        } else {
            emptyBox.setVisibility(GONE);
        }
        if (selected != null) {
            int i = visible.indexOf(selected);
            if (i >= 0 && list.hasFocus()) list.setSelection(i);
        }
        if (conversationOpen) {
            if (store.items().contains(conversation.item())) conversation.reload();
            else closeConversation();
        }
        if (drawerOpen) buildDrawer();
    }

    private String dayLabel(long time) {
        String s = DateUtils.formatDateTime(getContext(), time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_SHOW_YEAR);
        if (!s.isEmpty()) s = s.substring(0, 1).toUpperCase(Locale.getDefault()) + s.substring(1);
        return s;
    }

    /** Called when the Hub becomes fully visible. */
    public void onShown(boolean fromKeys) {
        refresh();
        if (fromKeys || !isInTouchMode()) focusList();
    }

    /** Called when the Hub slides away: back to the list of the whole Hub next time. */
    public void onHidden() {
        setDrawer(false);
        if (conversationOpen) closeConversationNow();
        if (search.getVisibility() == VISIBLE) toggleSearch(false);
    }

    public boolean typing() {
        return search.hasFocus() || (conversationOpen && conversation.typing());
    }

    private void focusList() {
        if (emptyBox.getVisibility() == VISIBLE && emptyButton.getVisibility() == VISIBLE) {
            emptyButton.requestFocus();
            return;
        }
        list.requestFocus();
        if (list.getSelectedItemPosition() < 0 && !visible.isEmpty()) list.setSelection(0);
    }

    private void select(int position) {
        if (visible.isEmpty()) return;
        list.requestFocus();
        list.setSelection(Math.max(0, Math.min(visible.size() - 1, position)));
    }

    private HubItem selectedItem() {
        Object o = list.getSelectedItem();
        return o instanceof HubItem ? (HubItem) o : null;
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
        conversation.animate().translationX(0).setDuration(220).setInterpolator(new DecelerateInterpolator(2f)).start();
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
        conversation.animate().translationX(getWidth()).setDuration(180)
                .withEndAction(() -> conversation.setVisibility(GONE)).start();
        focusList();
    }

    private void closeConversationNow() {
        conversationOpen = false;
        conversation.animate().cancel();
        conversation.setVisibility(GONE);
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
        a.add(new SideMenu.Action(Glyph.OPEN, c.getString(R.string.open_in_app), () -> openInApp(it)));
        if (store.replyFor(it) != null) {
            a.add(new SideMenu.Action(Glyph.REPLY, c.getString(R.string.hub_reply), () -> openItem(it, true)));
        }
        a.add(new SideMenu.Action(it.unread ? Glyph.READ : Glyph.UNREAD,
                c.getString(it.unread ? R.string.hub_mark_read : R.string.hub_mark_unread),
                () -> store.setRead(it, it.unread)));
        a.add(new SideMenu.Action(Glyph.EYE_OFF, c.getString(R.string.hub_hide_app, Accounts.label(c, it.pkg)),
                () -> store.setHidden(it.pkg, true)));
        a.add(new SideMenu.Action(Glyph.TRASH, c.getString(R.string.delete), () -> store.delete(it)).danger());
        SideMenu.show(home.root(), TextUtils.isEmpty(it.title) ? Accounts.label(c, it.pkg) : it.title, a);
    }

    // ---- bar, drawer, search -------------------------------------------------------------

    private void onBar(int which) {
        switch (which) {
            case 0:
                setDrawer(!drawerOpen);
                break;
            case 1:
                account = account.type == Accounts.UNREAD ? Accounts.all(getContext()) : unreadAccount();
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
        search.setVisibility(on ? VISIBLE : GONE);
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
        a.add(new SideMenu.Action(Glyph.SMS, c.getString(R.string.hub_text_message),
                () -> home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")), null)));
        a.add(new SideMenu.Action(Glyph.MAIL, c.getString(R.string.hub_email),
                () -> home.startSafely(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), null)));
        for (final Accounts.Account acc : Accounts.build(c, store)) {
            if (acc.type != Accounts.APP) continue;
            a.add(new SideMenu.Action(Glyph.COMPOSE, acc.label, () -> {
                Intent i = c.getPackageManager().getLaunchIntentForPackage(acc.pkg);
                if (i != null) home.startSafely(i, null);
            }));
        }
        SideMenu.show(home.root(), c.getString(R.string.hub_compose), a);
    }

    private void showMore() {
        final Context c = getContext();
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.CHECK, c.getString(R.string.hub_mark_all_read),
                () -> store.markAllRead(visible)));
        a.add(new SideMenu.Action(Glyph.TRASH, c.getString(R.string.hub_delete_all),
                () -> store.deleteAll(visible)).danger());
        a.add(new SideMenu.Action(Glyph.BELL, c.getString(R.string.hub_access), this::openAccessSettings));
        a.add(new SideMenu.Action(Glyph.GEAR, c.getString(R.string.hub_settings),
                () -> c.startActivity(new Intent(c, SettingsActivity.class))));
        SideMenu.show(home.root(), account.label, a);
    }

    private void openAccessSettings() {
        home.startSafely(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), null);
    }

    private void setDrawer(boolean open) {
        if (drawerOpen == open) return;
        drawerOpen = open;
        int w = Ui.u(470);
        if (open) {
            buildDrawer();
            drawerLayer.setVisibility(VISIBLE);
            drawerLayer.setAlpha(0f);
            drawerLayer.animate().alpha(1f).setDuration(140).start();
            drawer.setTranslationX(-w);
            drawer.animate().translationX(0).setDuration(200).setInterpolator(new DecelerateInterpolator(2f)).start();
            post(() -> {
                for (int i = 0; i < drawerRows.getChildCount(); i++) {
                    AccountRow r = (AccountRow) drawerRows.getChildAt(i);
                    if (r.account.same(account)) {
                        r.requestFocus();
                        return;
                    }
                }
            });
        } else {
            drawer.animate().translationX(-w).setDuration(160).start();
            drawerLayer.animate().alpha(0f).setDuration(160).withEndAction(() -> drawerLayer.setVisibility(GONE)).start();
            focusList();
        }
    }

    private void buildDrawer() {
        Context c = getContext();
        int focused = -1;
        for (int i = 0; i < drawerRows.getChildCount(); i++) {
            if (drawerRows.getChildAt(i).isFocused()) focused = i;
        }
        drawerRows.removeAllViews();
        for (final Accounts.Account acc : Accounts.build(c, store)) {
            AccountRow r = new AccountRow(c, acc, acc.same(account), theme);
            r.setOnClickListener(v -> {
                account = acc;
                setDrawer(false);
                refresh();
            });
            drawerRows.addView(r, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(80)));
        }
        if (focused >= 0 && focused < drawerRows.getChildCount()) drawerRows.getChildAt(focused).requestFocus();
    }

    /** Back key inside the Hub. Returns false when the Hub itself should close. */
    public boolean onBack() {
        if (conversationOpen) {
            closeConversation();
            return true;
        }
        if (drawerOpen) {
            setDrawer(false);
            return true;
        }
        if (search.getVisibility() == VISIBLE) {
            toggleSearch(false);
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
        return drawerOpen;
    }

    public boolean conversationOpen() {
        return conversationOpen;
    }

    /** A swipe to the right inside the Hub shows the accounts, as on BB10. */
    public void onSwipeRight() {
        if (!conversationOpen) setDrawer(true);
    }

    /**
     * Hub keyboard shortcuts, active while no text field has the focus: T top, B bottom, N next,
     * P previous, U next unread, R reply, C compose, S search, A accounts, M mark read or unread,
     * Del delete.
     */
    public boolean onShortcut(int keyCode, KeyEvent event) {
        if (typing() || event.isCtrlPressed() || event.isAltPressed()) return false;
        if (conversationOpen) return false;
        if (drawerOpen) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                setDrawer(false);
                return true;
            }
            return false;
        }
        int pos = list.getSelectedItemPosition();
        switch (keyCode) {
            case KeyEvent.KEYCODE_T:
                select(0);
                return true;
            case KeyEvent.KEYCODE_B:
                select(visible.size() - 1);
                return true;
            case KeyEvent.KEYCODE_N:
                select(pos + 1);
                return true;
            case KeyEvent.KEYCODE_P:
                select(pos - 1);
                return true;
            case KeyEvent.KEYCODE_U:
                for (int i = pos + 1; i < visible.size(); i++) {
                    if (visible.get(i).unread) {
                        select(i);
                        break;
                    }
                }
                return true;
            case KeyEvent.KEYCODE_R: {
                HubItem it = selectedItem();
                if (it != null) openItem(it, true);
                return true;
            }
            case KeyEvent.KEYCODE_M: {
                HubItem it = selectedItem();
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
                setDrawer(true);
                return true;
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_FORWARD_DEL: {
                HubItem it = selectedItem();
                if (it != null) store.delete(it);
                return true;
            }
            case KeyEvent.KEYCODE_MENU: {
                HubItem it = selectedItem();
                if (it != null) showItemMenu(it);
                else showMore();
                return true;
            }
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (list.hasFocus()) {
                    setDrawer(true);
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

    /** The scrim and the account list on it; a drag to the left sends the list back. */
    private final class DrawerLayer extends FrameLayout implements SwipeAway.Panel {
        private final SwipeAway swipe;

        DrawerLayer(Context c) {
            super(c);
            swipe = new SwipeAway(c, SwipeAway.TO_LEFT, this);
        }

        @Override
        public void onDrag(float distance) {
            drawer.animate().cancel();
            drawer.setTranslationX(-distance);
            getBackground().setAlpha(Math.round(255 * Math.max(0f, 1f - distance / extent())));
        }

        @Override
        public float extent() {
            return Math.max(1, drawer.getWidth());
        }

        @Override
        public void onRelease(boolean dismiss) {
            getBackground().setAlpha(255);
            if (dismiss) setDrawer(false);
            else drawer.animate().translationX(0).setDuration(140).start();
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            return swipe.intercept(e);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            boolean was = swipe.dragging();
            if (swipe.touch(e)) {
                if (!was) {
                    MotionEvent cancel = MotionEvent.obtain(e);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.onTouchEvent(cancel);
                    cancel.recycle();
                }
                return true;
            }
            return super.onTouchEvent(e);
        }
    }

    // ---- rows ----------------------------------------------------------------------------

    private final class Rows extends BaseAdapter {
        @Override
        public int getCount() {
            return visible.size();
        }

        @Override
        public Object getItem(int position) {
            return visible.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ItemRow r = convertView instanceof ItemRow ? (ItemRow) convertView : new ItemRow(parent.getContext());
            r.bind(visible.get(position), headers.get(position));
            return r;
        }
    }

    /**
     * A Hub row drawn directly: source icon, sender, first line of the message and the time; at
     * the right end, behind a thin rule, the row's instant action.
     */
    private final class ItemRow extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF dst = new RectF();
        private final Path scratch = new Path();
        private HubItem item;
        private Bitmap icon;
        private String when = "";
        private String header;

        ItemRow(Context c) {
            super(c);
            setLayoutParams(new ListView.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(ROW_H)));
        }

        void bind(HubItem it, String dayHeader) {
            item = it;
            header = dayHeader;
            int height = Ui.u(ROW_H) + (header != null ? Ui.u(BAND_H) : 0);
            if (getLayoutParams().height != height) {
                getLayoutParams().height = height;
                requestLayout();
            }
            icon = Accounts.icon(getContext(), it.pkg);
            when = DateUtils.isToday(it.time) ? DateFormat.getTimeFormat(getContext()).format(it.time)
                    : DateUtils.formatDateTime(getContext(), it.time, DateUtils.FORMAT_SHOW_DATE
                            | DateUtils.FORMAT_NUMERIC_DATE | DateUtils.FORMAT_NO_YEAR);
            setContentDescription(it.title + ". " + it.text);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (item == null) return;
            int w = getWidth();
            int band = header != null ? Ui.u(BAND_H) : 0;
            paint.setStyle(Paint.Style.FILL);
            if (header != null) {
                // The day sits on top of its first entry, so selecting the entry keeps it in view.
                paint.setColor(theme.band);
                c.drawRect(0, 0, w, band, paint);
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(20));
                tp.setColor(theme.bandText);
                c.drawText(header, Ui.uf(20), Ui.uf(27), tp);
                paint.setColor(theme.line);
                c.drawRect(0, band - Math.max(1, Ui.u(1)), w, band, paint);
            }
            c.save();
            c.translate(0, band);
            int h = getHeight() - band;
            float actionW = Ui.uf(ACTION_W);

            float is = Ui.uf(52);
            float il = Ui.uf(18);
            float it = (h - is) / 2f;
            if (icon != null) {
                dst.set(il, it, il + is, it + is);
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha(item.unread ? 255 : 185);
                c.drawBitmap(icon, null, dst, paint);
                paint.setAlpha(255);
            } else {
                paint.setColor(theme.textDim);
                Glyph.draw(c, Accounts.glyphFor(item.kind), il + is * 0.1f, it + is * 0.1f, is * 0.8f, paint, 1.8f, scratch);
                paint.setStyle(Paint.Style.FILL);
            }

            float left = il + is + Ui.uf(18);
            float right = w - actionW - Ui.uf(14);
            tp.setTextSize(Ui.uf(19));
            tp.setTypeface(item.unread ? Ui.semibold : Ui.regular);
            tp.setColor(!item.unread ? theme.textFaint : theme.dark ? Ui.ACCENT : Ui.ACCENT_DARK);
            float tw = tp.measureText(when);
            c.drawText(when, right - tw, Ui.uf(36), tp);

            tp.setTextSize(Ui.uf(28));
            tp.setTypeface(item.unread ? Ui.semibold : Ui.regular);
            tp.setColor(item.unread ? theme.text : theme.textRead);
            String t = TextUtils.isEmpty(item.title) ? Accounts.label(getContext(), item.pkg) : item.title;
            c.drawText(TextUtils.ellipsize(t, tp, right - tw - Ui.uf(14) - left, TextUtils.TruncateAt.END).toString(),
                    left, Ui.uf(40), tp);

            float bodyLeft = left;
            if (item.unread) {
                // A small dot marks what has not been read yet.
                paint.setColor(Ui.ACCENT);
                c.drawCircle(left + Ui.uf(7), Ui.uf(66), Ui.uf(6), paint);
                bodyLeft += Ui.uf(22);
            }
            tp.setTextSize(Ui.uf(23));
            tp.setTypeface(Ui.regular);
            tp.setColor(theme.textDim);
            String body = item.text == null ? "" : item.text.replace('\n', ' ');
            c.drawText(TextUtils.ellipsize(body, tp, right - bodyLeft, TextUtils.TruncateAt.END).toString(), bodyLeft,
                    Ui.uf(74), tp);

            // Instant action.
            paint.setColor(theme.line);
            c.drawRect(w - actionW, Ui.uf(12), w - actionW + Math.max(1, Ui.u(1.5f)), h - Ui.uf(12), paint);
            float g = Ui.uf(36);
            paint.setColor(theme.barIcon);
            Glyph.draw(c, Glyph.TRASH, w - actionW / 2f - g / 2, (h - g) / 2f, g, paint, 1.7f, scratch);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(theme.line);
            c.drawRect(0, h - Math.max(1, Ui.u(1)), w, h, paint);
            c.restore();
        }
    }

    private static final class AccountRow extends View {
        final Accounts.Account account;
        private final boolean current;
        private final HubTheme theme;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path scratch = new Path();

        AccountRow(Context c, Accounts.Account a, boolean current, HubTheme theme) {
            super(c);
            account = a;
            this.current = current;
            this.theme = theme;
            setFocusable(true);
            setClickable(true);
            setContentDescription(a.label);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            boolean active = isFocused() || isPressed();
            paint.setStyle(Paint.Style.FILL);
            if (active) {
                paint.setColor(Ui.ACCENT);
                c.drawRect(0, 0, w, h, paint);
            } else if (current) {
                paint.setColor(theme.drawerCurrent);
                c.drawRect(0, 0, w, h, paint);
                paint.setColor(Ui.ACCENT);
                c.drawRect(0, 0, Ui.u(7), h, paint);
            }
            float s = Ui.uf(40);
            float left = Ui.uf(26);
            paint.setColor(active ? 0xFFFFFFFF : theme.text);
            if (account.icon != null) {
                c.drawBitmap(account.icon, null, new RectF(left, (h - s) / 2f, left + s, (h + s) / 2f), paint);
            } else if (account.glyph != null) {
                float g = Ui.uf(34);
                Glyph.draw(c, account.glyph, left + (s - g) / 2, (h - g) / 2f, g, paint, 1.9f, scratch);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(Ui.regular);
            paint.setTextSize(Ui.uf(27));
            TextPaint tp = new TextPaint(paint);
            String count = account.unread > 0 ? String.valueOf(account.unread) : "";
            float cw = paint.measureText(count);
            c.drawText(TextUtils.ellipsize(account.label, tp, w - left - s - Ui.uf(50) - cw, TextUtils.TruncateAt.END)
                    .toString(), left + s + Ui.uf(20), h / 2f + Ui.uf(9), paint);
            if (cw > 0) {
                paint.setTypeface(Ui.semibold);
                paint.setColor(active ? 0xFFFFFFFF : theme.dark ? Ui.ACCENT : Ui.ACCENT_DARK);
                c.drawText(count, w - Ui.uf(24) - cw, h / 2f + Ui.uf(9), paint);
            }
            paint.setColor(theme.line);
            c.drawRect(0, h - 1, w, h, paint);
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                performClick();
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }
    }
}
