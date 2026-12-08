/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.ten.hub;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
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

import io.github.giannoccarol.ten.App;
import io.github.giannoccarol.ten.Dock;
import io.github.giannoccarol.ten.Glyph;
import io.github.giannoccarol.ten.HomeActivity;
import io.github.giannoccarol.ten.R;
import io.github.giannoccarol.ten.SideMenu;
import io.github.giannoccarol.ten.Ui;
import io.github.giannoccarol.ten.apps.AppInfo;
import io.github.giannoccarol.ten.settings.SettingsActivity;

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
    private final HomeActivity home;
    private final HubStore store;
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
    private final ArrayList<HubItem> visible = new ArrayList<>();
    private final ArrayList<String> headers = new ArrayList<>();
    private Accounts.Account account;
    private String filter = "";
    private boolean conversationOpen;
    private boolean drawerOpen;
    private final Runnable onStoreChanged = this::refresh;

    public HubPanel(Context c) {
        super(c);
        home = (HomeActivity) c;
        store = App.get().hub();
        account = Accounts.all(c);
        setBackgroundColor(Ui.BG);
        setClickable(true);

        LinearLayout column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(Ui.PANEL);
        Ui.pad(header, 22, 0, 22, 0);
        title = Ui.line(c, 32, Ui.TEXT, Ui.semibold);
        header.addView(title, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        counter = Ui.line(c, 24, Ui.ACCENT, Ui.semibold);
        header.addView(counter);
        column.addView(header, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(76)));

        search = new EditText(c);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(27));
        search.setTypeface(Ui.regular);
        search.setTextColor(Ui.TEXT);
        search.setHintTextColor(Ui.TEXT_FAINT);
        search.setHint(R.string.hub_search_hint);
        search.setBackgroundColor(0xFF000000);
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
        list.setDivider(new ColorDrawable(Ui.LINE));
        list.setDividerHeight(Math.max(1, Ui.u(1)));
        list.setSelector(new ColorDrawable(Ui.withAlpha(Ui.ACCENT, 0.45f)));
        list.setDrawSelectorOnTop(false);
        list.setVerticalScrollBarEnabled(false);
        list.setOverScrollMode(OVER_SCROLL_NEVER);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            openItem(visible.get(position), false);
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
        emptyText = Ui.label(c, 26, Ui.TEXT_DIM, Ui.light);
        emptyText.setGravity(Gravity.CENTER);
        emptyBox.addView(emptyText);
        emptyButton = Ui.line(c, 25, Ui.TEXT, Ui.semibold);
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

        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFF000000);
        String[] glyphs = {Glyph.LIST, Glyph.SEARCH, Glyph.COMPOSE, Glyph.MORE};
        int[] names = {R.string.hub_accounts, R.string.hub_search, R.string.hub_compose, R.string.more};
        for (int i = 0; i < glyphs.length; i++) {
            final int which = i;
            Dock.Button b = new Dock.Button(c, glyphs[i]);
            b.setContentDescription(c.getString(names[i]));
            b.setOnClickListener(v -> onBar(which));
            bar.addView(b, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f));
        }
        column.addView(bar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(88)));

        drawerLayer = new FrameLayout(c);
        drawerLayer.setBackgroundColor(0x99000000);
        drawerLayer.setOnClickListener(v -> setDrawer(false));
        drawerLayer.setVisibility(GONE);
        drawer = new LinearLayout(c);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackgroundColor(Ui.PANEL);
        drawer.setClickable(true);
        TextView drawerTitle = Ui.line(c, 23, Ui.TEXT_DIM, Ui.regular);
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

        conversation = new ConversationView(c, this);
        conversation.setVisibility(GONE);
        addView(conversation, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        store.addListener(onStoreChanged);
        refresh();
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

        boolean granted = HubService.granted(getContext());
        if (!granted) {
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
        if (DateUtils.isToday(time)) return getContext().getString(R.string.today);
        if (DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS)) return getContext().getString(R.string.yesterday);
        String s = DateUtils.formatDateTime(getContext(), time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_ABBREV_MONTH);
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.getDefault()) + s.substring(1);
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
            openInApp(it);
            return;
        }
        conversationOpen = true;
        conversation.show(it, focusReply);
        conversation.setVisibility(VISIBLE);
        conversation.setTranslationX(getWidth());
        conversation.animate().translationX(0).setDuration(220).setInterpolator(new DecelerateInterpolator(2f)).start();
        store.setRead(it, true);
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
                toggleSearch(search.getVisibility() != VISIBLE);
                break;
            case 2:
                showCompose();
                break;
            default:
                showMore();
                break;
        }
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
                () -> c.startActivity(new Intent(c, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, "hub"))));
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
            AccountRow r = new AccountRow(c, acc, acc.same(account));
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

    /** A Hub row drawn directly: icon, sender, first line of the message, time. */
    private final class ItemRow extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Rect src = new Rect();
        private final RectF dst = new RectF();
        private final Path scratch = new Path();
        private HubItem item;
        private Bitmap icon;
        private String when = "";
        private String header;

        ItemRow(Context c) {
            super(c);
            setLayoutParams(new ListView.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(104)));
        }

        void bind(HubItem it, String dayHeader) {
            item = it;
            header = dayHeader;
            int height = Ui.u(104) + (header != null ? Ui.u(42) : 0);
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
            int band = header != null ? Ui.u(42) : 0;
            if (header != null) {
                // The day sits on top of its first entry, so selecting the entry keeps it in view.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF000000);
                c.drawRect(0, 0, w, band, paint);
                tp.setTypeface(Ui.semibold);
                tp.setTextSize(Ui.uf(21));
                tp.setColor(Ui.TEXT_DIM);
                c.drawText(header, Ui.uf(22), Ui.uf(28), tp);
            }
            c.save();
            c.translate(0, band);
            int h = getHeight() - band;
            paint.setStyle(Paint.Style.FILL);
            if (item.unread) {
                paint.setColor(Ui.ACCENT);
                c.drawRect(0, 0, Ui.u(7), h, paint);
            }
            float is = Ui.uf(58);
            float il = Ui.uf(24);
            float it = (h - is) / 2f;
            if (icon != null) {
                src.set(0, 0, icon.getWidth(), icon.getHeight());
                dst.set(il, it, il + is, it + is);
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha(item.unread ? 255 : 170);
                c.drawBitmap(icon, src, dst, paint);
                paint.setAlpha(255);
            }
            // The kind of entry, as a small mark on the icon's corner.
            float ks = Ui.uf(26);
            float kx = il + is - ks * 0.62f;
            float ky = it + is - ks * 0.62f;
            paint.setColor(0xFF000000);
            c.drawCircle(kx + ks / 2, ky + ks / 2, ks / 2 + Ui.uf(2), paint);
            paint.setColor(item.unread ? Ui.ACCENT : Ui.TEXT_DIM);
            String glyph = Accounts.glyphFor(item.kind);
            float gin = ks * 0.2f;
            Glyph.draw(c, glyph, kx + gin, ky + gin, ks - 2 * gin, paint, 2.6f, scratch);

            float left = il + is + Ui.uf(22);
            float right = w - Ui.uf(20);
            tp.setTextSize(Ui.uf(21));
            tp.setTypeface(Ui.regular);
            tp.setColor(item.unread ? Ui.ACCENT : Ui.TEXT_FAINT);
            float tw = tp.measureText(when);
            c.drawText(when, right - tw, Ui.uf(42), tp);

            tp.setTextSize(Ui.uf(29));
            tp.setTypeface(item.unread ? Ui.semibold : Ui.regular);
            tp.setColor(item.unread ? Ui.TEXT : 0xFFCFCFCF);
            String t = TextUtils.isEmpty(item.title) ? Accounts.label(getContext(), item.pkg) : item.title;
            c.drawText(TextUtils.ellipsize(t, tp, right - tw - Ui.uf(16) - left, TextUtils.TruncateAt.END).toString(),
                    left, Ui.uf(44), tp);

            tp.setTextSize(Ui.uf(24));
            tp.setTypeface(Ui.regular);
            tp.setColor(item.unread ? 0xFFD8D8D8 : Ui.TEXT_DIM);
            String body = item.text == null ? "" : item.text.replace('\n', ' ');
            c.drawText(TextUtils.ellipsize(body, tp, right - left, TextUtils.TruncateAt.END).toString(), left,
                    Ui.uf(80), tp);
            c.restore();
        }
    }

    private static final class AccountRow extends View {
        final Accounts.Account account;
        private final boolean current;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path scratch = new Path();

        AccountRow(Context c, Accounts.Account a, boolean current) {
            super(c);
            account = a;
            this.current = current;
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
                paint.setColor(Ui.PANEL_HI);
                c.drawRect(0, 0, w, h, paint);
                paint.setColor(Ui.ACCENT);
                c.drawRect(0, 0, Ui.u(7), h, paint);
            }
            float s = Ui.uf(40);
            float left = Ui.uf(26);
            paint.setColor(active ? 0xFFFFFFFF : Ui.TEXT);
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
                paint.setColor(active ? 0xFFFFFFFF : Ui.ACCENT);
                c.drawText(count, w - Ui.uf(24) - cw, h / 2f + Ui.uf(9), paint);
            }
            paint.setColor(Ui.LINE);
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

    /** Opens a given entry, for instance from the search results. */
    public void show(HubItem it) {
        account = Accounts.all(getContext());
        refresh();
        if (store.items().contains(it)) openItem(it, false);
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
