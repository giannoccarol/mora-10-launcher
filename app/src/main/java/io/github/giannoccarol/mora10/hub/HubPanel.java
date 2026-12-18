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
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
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
 *
 * Each day is one soft-cornered block of rows; the actions at the bottom are a row of keys.
 */
public final class HubPanel extends FrameLayout implements ConversationView.Host {
    private static final int ROW_H = 104;
    private static final int DAY_H = 58;
    private static final int ACTION_W = 82;
    private static final int SIDE = 14;

    private final HomeActivity home;
    private final HubStore store;
    private final Look look;
    private final TextView title;
    private final TextView counter;
    private final EditText search;
    private final ListView list;
    private final Rows adapter = new Rows();
    private final EmptyState emptyBox;
    /** Everything but the conversation and the accounts: it gives way when a conversation opens. */
    private final View main;
    private final View listBox;
    private int unreadShown = -1;
    /** Set when the next refresh shows another list (an account, a search), not the same one changed. */
    private boolean otherList;
    private final DrawerLayer drawerLayer;
    private final ColorDrawable drawerScrim;
    private final LinearLayout drawer;
    private final LinearLayout drawerRows;
    private final ConversationView conversation;
    private final KeyButton unreadButton;
    private final ArrayList<HubItem> visible = new ArrayList<>();
    private final ArrayList<String> headers = new ArrayList<>();
    private Accounts.Account account;
    private String filter = "";
    private boolean conversationOpen;
    private boolean drawerOpen;
    /** Tidying up: every row shows a mark that removes it at a touch. Off unless asked for. */
    private boolean tidy;
    private final KeyButton tidyKey;
    private float lastTouchX = -1;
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
        tidyKey.setOnClickListener(v -> setTidy(!tidy));
        LinearLayout.LayoutParams tk = new LinearLayout.LayoutParams(Ui.u(60), Ui.u(60));
        tk.leftMargin = Ui.u(12);
        header.addView(tidyKey, tk);
        header.setOnClickListener(v -> setDrawer(!drawerOpen));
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

        final FrameLayout body = new FrameLayout(c);
        listBox = body;
        list = new ListView(c);
        list.setDivider(null);
        // Rows draw their own highlight, so that it follows the rounded block.
        list.setSelector(new ColorDrawable(0));
        list.setVerticalScrollBarEnabled(false);
        list.setOverScrollMode(OVER_SCROLL_NEVER);
        list.setCacheColorHint(0);
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, Ui.u(10));
        list.setAdapter(adapter);
        list.setOnTouchListener((v, e) -> {
            lastTouchX = e.getX();
            return false;
        });
        list.setOnItemClickListener((parent, view, position, id) -> {
            final HubItem it = visible.get(position);
            // While tidying, the mark at the right end of a row removes it without opening it.
            // Deleting waits for the touch to finish, so the list is not rebuilt under the finger.
            if (tidy && list.isInTouchMode() && lastTouchX > list.getWidth() - Ui.u(SIDE + ACTION_W)) {
                list.post(() -> store.delete(it));
            } else {
                openItem(it, false);
            }
        });
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            showItemMenu(visible.get(position));
            return true;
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

        drawerScrim = new ColorDrawable(look.scrim);
        drawerLayer = new DrawerLayer(c);
        drawerLayer.setBackground(drawerScrim);
        drawerLayer.setOnClickListener(v -> setDrawer(false));
        drawerLayer.setVisibility(GONE);
        drawer = new LinearLayout(c);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackground(look.sheet());
        drawer.setElevation(Ui.uf(20));
        drawer.setClickable(true);
        Ui.pad(drawer, 0, 10, 0, 12);
        TextView drawerTitle = Ui.line(c, 30, look.text, Ui.light);
        drawerTitle.setText(R.string.hub_accounts);
        Ui.pad(drawerTitle, 28, 16, 24, 10);
        drawer.addView(drawerTitle);
        drawerRows = new LinearLayout(c);
        drawerRows.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(c);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(OVER_SCROLL_NEVER);
        sv.addView(drawerRows);
        drawer.addView(sv, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        LayoutParams dlp = new LayoutParams(drawerWidth(), LayoutParams.MATCH_PARENT, Gravity.START);
        dlp.setMargins(Ui.u(SIDE), Ui.u(SIDE), 0, Ui.u(SIDE));
        drawerLayer.addView(drawer, dlp);
        addView(drawerLayer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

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

    private static int drawerWidth() {
        return Math.min(Ui.u(440), Math.round(Ui.screenW * 0.82f));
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
        settleRows();
        adapter.notifyDataSetChanged();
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
        if (drawerOpen) buildDrawer();
    }

    /**
     * Called before the list is told its content changed: once it is laid out again, every row
     * that stays slides from where it was to where it is, and a row that is new comes in from
     * above. A removed row leaves the others to close over it. Another list altogether (an
     * account, a search) simply clears in.
     */
    private void settleRows() {
        if (!Motion.on() || getVisibility() != VISIBLE || list.getWidth() == 0) {
            otherList = false;
            return;
        }
        if (otherList) {
            otherList = false;
            list.setAlpha(0f);
            list.animate().alpha(1f).setDuration(Motion.MOVE).setInterpolator(Motion.OUT).start();
            return;
        }
        final java.util.HashMap<String, Integer> before = new java.util.HashMap<>();
        for (int i = 0; i < list.getChildCount(); i++) {
            View v = list.getChildAt(i);
            if (v instanceof ItemRow && ((ItemRow) v).item != null) {
                before.put(same(((ItemRow) v).item), ((ItemRow) v).entryTop() + Math.round(v.getTranslationY()));
            }
        }
        if (before.isEmpty()) return;
        Motion.beforeDraw(list, () -> {
            for (int i = 0; i < list.getChildCount(); i++) {
                View v = list.getChildAt(i);
                if (!(v instanceof ItemRow) || ((ItemRow) v).item == null) continue;
                Integer was = before.get(same(((ItemRow) v).item));
                v.animate().cancel();
                v.setAlpha(1f);
                v.setTranslationZ(0f);
                if (was != null) {
                    int dy = was - ((ItemRow) v).entryTop();
                    v.setTranslationY(dy);
                    if (dy != 0) {
                        // A conversation that comes back to the top passes over the rows it overtakes.
                        final View row = v;
                        if (dy > v.getHeight() / 2) v.setTranslationZ(Ui.uf(6));
                        v.animate().translationY(0f).setDuration(dy > v.getHeight() / 2 ? Motion.ENTER : Motion.MOVE)
                                .setInterpolator(Motion.OUT).withEndAction(() -> row.setTranslationZ(0f)).start();
                    }
                } else {
                    v.setAlpha(0f);
                    v.setTranslationY(-v.getHeight() * 0.4f);
                    v.animate().alpha(1f).translationY(0f).setDuration(Motion.ENTER).setInterpolator(Motion.OUT).start();
                }
            }
        });
    }

    /** What makes two entries the same row across a change: the conversation, or else the entry. */
    private static String same(HubItem it) {
        return it.conv != null ? "c" + it.pkg + it.conv : "i" + it.id;
    }

    private String dayLabel(long time) {
        if (DateUtils.isToday(time)) return getContext().getString(R.string.today);
        if (DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS)) return getContext().getString(R.string.yesterday);
        String s = DateUtils.formatDateTime(getContext(), time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY);
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.getDefault()) + s.substring(1);
    }

    /** Called when the Hub becomes fully visible. */
    public void onShown(boolean fromKeys) {
        refresh();
        if (fromKeys || !isInTouchMode()) focusList();
    }

    /** Called when the Hub slides away: back to the list of the whole Hub next time. */
    public void onHidden() {
        setTidy(false);
        setDrawer(false);
        if (conversationOpen) closeConversationNow();
        if (search.getVisibility() == VISIBLE) toggleSearch(false);
    }

    private void setTidy(boolean on) {
        if (tidy == on) return;
        tidy = on;
        tidyKey.setSelected(on);
        adapter.notifyDataSetChanged();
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
                setDrawer(!drawerOpen);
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
                () -> store.markAllRead(visible)));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.BELL), c.getString(R.string.hub_access), this::openAccessSettings));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.GEAR), c.getString(R.string.hub_settings),
                () -> c.startActivity(new Intent(c, SettingsActivity.class))));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.TRASH), c.getString(R.string.hub_delete_all),
                () -> store.deleteAll(visible)).danger());
        SideMenu.show(home.root(), account.label, a);
    }

    private void openAccessSettings() {
        home.startSafely(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), null);
    }

    private void setDrawer(boolean open) {
        if (drawerOpen == open) return;
        drawerOpen = open;
        int w = drawerWidth() + Ui.u(40);
        if (open) {
            buildDrawer();
            drawerScrim.setAlpha(255);
            drawerLayer.setVisibility(VISIBLE);
            drawerLayer.setAlpha(0f);
            drawerLayer.animate().alpha(1f).setDuration(Motion.QUICK).start();
            drawer.setTranslationX(-w);
            drawer.animate().translationX(0).setDuration(Motion.ENTER).setInterpolator(Motion.OUT).start();
            // The accounts follow the panel in, one after the other.
            if (Motion.on()) {
                for (int i = 0; i < drawerRows.getChildCount(); i++) {
                    View r = drawerRows.getChildAt(i);
                    r.setAlpha(0f);
                    r.setTranslationX(-Ui.uf(34));
                    r.animate().alpha(1f).translationX(0f).setStartDelay(40 + (long) Motion.STEP * Math.min(i, 8))
                            .setDuration(Motion.ENTER).setInterpolator(Motion.OUT).start();
                }
            }
            post(() -> {
                if (isInTouchMode()) return;
                for (int i = 0; i < drawerRows.getChildCount(); i++) {
                    AccountRow r = (AccountRow) drawerRows.getChildAt(i);
                    if (r.account.same(account)) {
                        r.requestFocus();
                        return;
                    }
                }
            });
        } else {
            drawer.animate().translationX(-w).setDuration(Motion.EXIT).setInterpolator(Motion.IN).start();
            drawerLayer.animate().alpha(0f).setDuration(Motion.EXIT).withEndAction(() -> drawerLayer.setVisibility(GONE))
                    .start();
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
            AccountRow r = new AccountRow(c, acc, acc.same(account), look);
            r.setOnClickListener(v -> {
                account = acc;
                setDrawer(false);
                refresh();
            });
            drawerRows.addView(r, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(76)));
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
        if (tidy) {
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
            swipe = new SwipeAway(c, SwipeAway.TO_LEFT, this).feel(this);
        }

        @Override
        public void onDrag(float distance) {
            drawer.animate().cancel();
            drawer.setTranslationX(-distance);
            drawerScrim.setAlpha(Math.round(255 * Math.max(0f, 1f - distance / extent())));
        }

        @Override
        public float extent() {
            return Math.max(1, drawer.getWidth());
        }

        @Override
        public void onRelease(boolean dismiss) {
            if (dismiss) {
                setDrawer(false);
            } else {
                drawerScrim.setAlpha(255);
                drawer.animate().translationX(0).setDuration(Motion.SETTLE).setInterpolator(Motion.SPRING).start();
            }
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
            // A row taken up again starts where it stands, whatever it was doing when it left.
            r.animate().cancel();
            r.setTranslationY(0f);
            r.setTranslationZ(0f);
            r.setAlpha(1f);
            boolean last = position == visible.size() - 1 || headers.get(position + 1) != null;
            r.bind(visible.get(position), headers.get(position), last);
            return r;
        }
    }

    /**
     * One Hub entry. Rows of the same day join into one soft-cornered block: the first row rounds
     * the top, the last one the bottom. People get a disc with their initial and the app's icon
     * as a small mark; plain notifications show the app's icon.
     */
    private final class ItemRow extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path shape = new Path();
        private final Path scratch = new Path();
        private final float[] radii = new float[8];
        private HubItem item;
        private Bitmap icon;
        private String when = "";
        private String header;
        private boolean last;

        ItemRow(Context c) {
            super(c);
            setLayoutParams(new ListView.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(ROW_H)));
        }

        /**
         * Where the entry itself begins in the list: under the name of the day, when this row
         * carries it. A row that gains or loses that name keeps its entry where it was.
         */
        int entryTop() {
            return getTop() + (header != null ? Ui.u(DAY_H) : 0);
        }

        void bind(HubItem it, String dayHeader, boolean lastOfDay) {
            item = it;
            header = dayHeader;
            last = lastOfDay;
            int height = Ui.u(ROW_H) + (header != null ? Ui.u(DAY_H) : 0);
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
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (item == null) return;
            int w = getWidth();
            int band = header != null ? Ui.u(DAY_H) : 0;
            if (header != null) {
                tp.setTypeface(Ui.regular);
                tp.setTextSize(Ui.uf(23));
                tp.setColor(look.textDim);
                c.drawText(header, Ui.uf(SIDE + 14), band - Ui.uf(16), tp);
            }
            c.save();
            c.translate(0, band);
            int h = getHeight() - band;
            float l = Ui.uf(SIDE);
            float r = w - Ui.uf(SIDE);

            // This row's part of the day's block.
            float corner = Ui.uf(24);
            float topR = header != null ? corner : 0;
            float botR = last ? corner : 0;
            radii[0] = radii[1] = radii[2] = radii[3] = topR;
            radii[4] = radii[5] = radii[6] = radii[7] = botR;
            rect.set(l, 0, r, last ? h - Ui.uf(2) : h);
            shape.rewind();
            shape.addRoundRect(rect, radii, Path.Direction.CW);
            paint.setStyle(Paint.Style.FILL);
            boolean active = isSelected() || isPressed();
            paint.setColor(active ? look.tonal : look.surface);
            c.drawPath(shape, paint);

            // Who or what it is from.
            float disc = Ui.uf(60);
            float ax = l + Ui.uf(18);
            float ay = (h - disc) / 2f;
            boolean person = item.kind != HubItem.KIND_NOTIFICATION;
            String name = TextUtils.isEmpty(item.title) ? Accounts.label(getContext(), item.pkg) : item.title;
            if (person) {
                paint.setColor(look.avatar(item.conv != null ? item.conv : name));
                c.drawCircle(ax + disc / 2f, ay + disc / 2f, disc / 2f, paint);
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(28));
                tp.setColor(0xFFFFFFFF);
                String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.getDefault());
                c.drawText(initial, ax + disc / 2f - tp.measureText(initial) / 2f, ay + disc / 2f + Ui.uf(10), tp);
                if (icon != null) {
                    float b = Ui.uf(27);
                    float bx = ax + disc - b + Ui.uf(4);
                    float by = ay + disc - b + Ui.uf(4);
                    paint.setColor(active ? look.tonal : look.surface);
                    c.drawCircle(bx + b / 2f, by + b / 2f, b / 2f + Ui.uf(3), paint);
                    rect.set(bx, by, bx + b, by + b);
                    paint.setColor(0xFFFFFFFF);
                    c.drawBitmap(icon, null, rect, paint);
                }
            } else if (icon != null) {
                float s = Ui.uf(52);
                rect.set(ax + (disc - s) / 2f, ay + (disc - s) / 2f, ax + (disc + s) / 2f, ay + (disc + s) / 2f);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(icon, null, rect, paint);
            } else {
                paint.setColor(look.textDim);
                Glyph.draw(c, Glyph.BELL_SOLID, ax + disc * 0.2f, ay + disc * 0.2f, disc * 0.6f, paint, 1.8f, scratch);
                paint.setStyle(Paint.Style.FILL);
            }

            // While tidying: a round mark that removes the entry.
            float right = r - Ui.uf(22);
            if (tidy) {
                float key = Ui.uf(46);
                float kx = r - Ui.uf(18) - key;
                paint.setColor(look.dangerTonal);
                c.drawCircle(kx + key / 2f, h / 2f, key / 2f, paint);
                paint.setColor(look.danger);
                float g = Ui.uf(20);
                Glyph.draw(c, Glyph.CLOSE, kx + (key - g) / 2f, (h - g) / 2f, g, paint, 2.4f, scratch);
                paint.setStyle(Paint.Style.FILL);
                right = kx - Ui.uf(16);
            }

            float left = ax + disc + Ui.uf(18);
            tp.setTextSize(Ui.uf(20));
            tp.setTypeface(item.unread ? Ui.semibold : Ui.regular);
            tp.setColor(item.unread ? look.accent : look.textFaint);
            float tw = tp.measureText(when);
            c.drawText(when, right - tw, Ui.uf(43), tp);

            tp.setTextSize(Ui.uf(28));
            tp.setTypeface(item.unread ? Ui.semibold : Ui.regular);
            tp.setColor(look.text);
            c.drawText(TextUtils.ellipsize(name, tp, right - tw - Ui.uf(14) - left, TextUtils.TruncateAt.END).toString(),
                    left, Ui.uf(46), tp);

            float bodyLeft = left;
            if (item.unread) {
                paint.setColor(look.accent);
                c.drawCircle(left + Ui.uf(6), Ui.uf(71), Ui.uf(6), paint);
                bodyLeft += Ui.uf(22);
            }
            tp.setTextSize(Ui.uf(24));
            tp.setTypeface(Ui.regular);
            tp.setColor(look.textDim);
            String body = item.text == null ? "" : item.text.replace('\n', ' ');
            c.drawText(TextUtils.ellipsize(body, tp, right - bodyLeft, TextUtils.TruncateAt.END).toString(), bodyLeft,
                    Ui.uf(79), tp);

            if (!last) {
                paint.setColor(look.line);
                c.drawRect(left, h - Math.max(1, Ui.u(1.5f)), r - Ui.uf(22), h, paint);
            }
            c.restore();
        }
    }

    /** One account in the list: icon on a key, name, and what is new as a small pill. */
    private static final class AccountRow extends View {
        final Accounts.Account account;
        private final boolean current;
        private final Look look;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path scratch = new Path();
        private final RectF rect = new RectF();

        AccountRow(Context c, Accounts.Account a, boolean current, Look look) {
            super(c);
            account = a;
            this.current = current;
            this.look = look;
            setFocusable(true);
            // It shows the focus itself: none of Android's own grey rectangle over it.
            setDefaultFocusHighlightEnabled(false);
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
            if (active || current) {
                rect.set(Ui.uf(10), Ui.uf(4), w - Ui.uf(10), h - Ui.uf(4));
                paint.setColor(active ? look.accentFill : look.tonal);
                c.drawRoundRect(rect, Ui.uf(20), Ui.uf(20), paint);
            }
            int ink = active ? look.onAccent : current ? look.tonalText : look.text;
            float chip = Ui.uf(50);
            float left = Ui.uf(22);
            float top = (h - chip) / 2f;
            if (account.icon != null) {
                rect.set(left + Ui.uf(3), top + Ui.uf(3), left + chip - Ui.uf(3), top + chip - Ui.uf(3));
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(account.icon, null, rect, paint);
            } else {
                rect.set(left, top, left + chip, top + chip);
                paint.setColor(active ? Ui.blend(look.accentFill, 0xFF000000, 0.16f)
                        : current ? look.surface : look.key);
                c.drawRoundRect(rect, Ui.uf(16), Ui.uf(16), paint);
                if (account.glyph != null) {
                    float g = Ui.uf(28);
                    paint.setColor(ink);
                    Glyph.draw(c, account.glyph, left + (chip - g) / 2f, top + (chip - g) / 2f, g, paint, 1.9f, scratch);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
            String count = account.unread > 0 ? String.valueOf(account.unread) : "";
            float pillW = 0;
            if (!count.isEmpty()) {
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(21));
                float cw = tp.measureText(count);
                pillW = cw + Ui.uf(26);
                float px = w - Ui.uf(26) - pillW;
                rect.set(px, h / 2f - Ui.uf(17), px + pillW, h / 2f + Ui.uf(17));
                paint.setColor(active ? Ui.blend(look.accentFill, 0xFF000000, 0.16f) : current ? look.surface : look.tonal);
                c.drawRoundRect(rect, Ui.uf(17), Ui.uf(17), paint);
                tp.setColor(active ? look.onAccent : look.tonalText);
                c.drawText(count, px + Ui.uf(13), h / 2f + Ui.uf(7), tp);
            }
            tp.setTypeface(current ? Ui.semibold : Ui.regular);
            tp.setTextSize(Ui.uf(27));
            tp.setColor(ink);
            float x = left + chip + Ui.uf(18);
            c.drawText(TextUtils.ellipsize(account.label, tp, w - x - Ui.uf(40) - pillW, TextUtils.TruncateAt.END)
                    .toString(), x, h / 2f + Ui.uf(9), tp);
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
