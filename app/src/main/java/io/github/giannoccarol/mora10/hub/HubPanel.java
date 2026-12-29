/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.text.format.DateUtils;
import android.content.Intent;
import android.graphics.Canvas;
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
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Haptics;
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
import io.github.giannoccarol.mora10.search.History;
import io.github.giannoccarol.mora10.settings.SettingsActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Calendar;
import java.util.List;
import java.util.Set;

/**
 * The Hub: every message and notification in one list, newest first, grouped by day. An account
 * list on the left narrows it to one source; opening a row shows the conversation with a reply
 * field. It sits to the left of the home and slides in with the content.
 *
 * Each day is one soft-cornered block of rows. The actions at the bottom are a row of keys that
 * lies over the list, with no band behind it: the rows pass under them. Writing, the main
 * action, is a disc among the keys that stands above them.
 */
public final class HubPanel extends FrameLayout implements ConversationView.Host {
    private static final int SIDE = HubList.SIDE;
    /** How far the list is pulled down, in units, before letting go leaves the agenda open. */
    private static final int AGENDA_LATCH = 84;

    private final HomeActivity home;
    private final HubStore store;
    private final Look look;
    private final TextView title;
    private final TextView counter;
    /** The mark beside the title that says it opens the accounts. */
    private final View arrow;
    private final View berry;
    private final EditText search;
    /** What narrows the search, and the last searches, under the field. */
    private SearchKeys searchKeys;
    /** The conversations in which a picture was sent, when only those are looked for. */
    private Set<String> withPictures;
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
    /** The disc that writes: where the trackpad lands when it comes down from the list. */
    private final KeyButton composeKey;
    /** The disc that takes its place while rows are being picked: done with picking. */
    private final KeyButton doneKey;
    /** Height of the keys of the bottom row, and of the room they take with what is around them. */
    private static final int KEY = 72;
    private static final int BAR = 92;
    /** The disc: its size, and how far its foot stands above the foot of the keys. */
    private static final int DISC = 92;
    private static final int DISC_LIFT = 8;
    /** The keys of the bottom row, and those that take their place while rows are being picked. */
    private final LinearLayout bar;
    private final LinearLayout pickBar;
    /** "Deleted", with a key to have it back, for a few seconds after a delete. */
    private final LinearLayout undoBar;
    private final TextView undoText;
    /** The account that was shown before a pinch narrowed the list. */
    private Accounts.Account beforePinch;
    /** The agenda that comes down over the top of the list, and the veil it casts on the rows below. */
    private final AgendaView agenda;
    private final View agendaVeil;
    private boolean agendaOpen;
    private boolean agendaArmed;
    /** Where the words searched for were found, entry by entry; null until the search has answered. */
    private HashMap<HubItem, HubStore.Found> found;
    private Accounts.Account account;
    private String filter = "";
    private boolean conversationOpen;
    private final Motion.Slide talk = new Motion.Slide(this::placeConversation);
    /** How much of its light the Hub has lost under a conversation. */
    private float dim;
    private final KeyButton tidyKey;
    private final Runnable onStoreChanged = this::refresh;

    public HubPanel(Context c) {
        super(c);
        home = (HomeActivity) c;
        store = App.get().hub();
        look = Look.get(c);
        account = startAccount();
        setBackgroundColor(look.base);
        setClickable(true);
        // It takes the touches that fall on nothing, but never the focus: that is for what it holds.
        setFocusable(false);

        final LinearLayout column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        main = column;

        // Header: the current account, large; touching it shows the accounts.
        LinearLayout header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(header, 28, 6, 24, 0);
        // The launcher's berry stands beside the word while the Hub shows everything: the same
        // drawing as the icon's single-colour layer, in the colour of the title. The drawing
        // keeps an empty margin around the berry, so it is set a little into the header's own.
        berry = new View(c);
        android.graphics.drawable.Drawable mark = c.getDrawable(R.drawable.ic_launcher_monochrome).mutate();
        mark.setTint(look.text);
        berry.setBackground(mark);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.u(76), Ui.u(76));
        blp.leftMargin = -Ui.u(10);
        blp.rightMargin = -Ui.u(4);
        header.addView(berry, blp);
        title = Ui.line(c, 46, look.text, Ui.light);
        header.addView(title, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        arrow = new View(c);
        arrow.setBackground(new Glyph(Glyph.DOWN, look.textDim).stroke(2.0f));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.u(26), Ui.u(26));
        alp.setMargins(Ui.u(12), Ui.u(10), 0, 0);
        header.addView(arrow, alp);
        header.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
        counter = Ui.line(c, 23, look.tonalText, Ui.semibold);
        counter.setBackground(look.keycap(look.tonal, Look.R_SMALL));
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
        look.mark(search);
        search.setHint(R.string.hub_search_hint);
        search.setBackground(look.keycap(look.key, Look.R_KEY));
        Ui.pad(search, 26, 14, 26, 14);
        search.setVisibility(GONE);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                filter = AppInfo.fold(s.toString().trim());
                if (search.getVisibility() == VISIBLE) searchKeys.typed(s.length() == 0);
                lookUp();
            }
        });
        search.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                searchKeys.requestFocus();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_ENTER) {
                remember();
                focusList();
                return true;
            }
            return false;
        });
        // The key of an on-screen keyboard: what was found is there already, the keyboard steps aside.
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, id, event) -> {
            if (event != null) return false;
            remember();
            home.hideKeyboard(search);
            return true;
        });
        // Left for the keys under it or for the list, it lets the keyboard go: the back key would
        // otherwise close that first, with nothing to see on a phone that has keys of its own.
        search.setOnFocusChangeListener((v, has) -> {
            if (!has) home.hideKeyboard(search);
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.setMargins(Ui.u(SIDE), 0, Ui.u(SIDE), Ui.u(4));
        column.addView(search, slp);
        searchKeys = new SearchKeys(c, look, new SearchKeys.Host() {
            @Override
            public void narrowed() {
                lookUp();
            }

            @Override
            public void again(String words) {
                search.setText(words);
                search.setSelection(words.length());
                focusList();
            }

            @Override
            public void resizing() {
                slideList();
            }

            @Override
            public void leave(boolean down) {
                if (down) focusList();
                else search.requestFocus();
            }
        });
        searchKeys.setVisibility(GONE);
        LinearLayout.LayoutParams fkp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        fkp.setMargins(Ui.u(SIDE), Ui.u(4), Ui.u(SIDE), Ui.u(4));
        column.addView(searchKeys, fkp);

        notice = new LinearLayout(c);
        notice.setOrientation(LinearLayout.HORIZONTAL);
        notice.setGravity(Gravity.CENTER_VERTICAL);
        notice.setBackground(look.keycap(look.tonal, Look.R_KEY));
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
        list = new HubList(c, look, store, new HubList.Host() {
            @Override
            public void open(HubItem it) {
                HubStore.Found f = filter.length() > 0 && found != null ? found.get(it) : null;
                remember();
                openItem(it, false, f == null ? 0 : f.time);
            }

            @Override
            public void menu(HubItem it) {
                showItemMenu(it);
            }

            @Override
            public void act(int action, List<HubItem> items) {
                HubPanel.this.act(action, items);
            }

            @Override
            public void pinch(boolean in) {
                onPinch(in);
            }

            @Override
            public void day(HubItem first, String name) {
                showDayMenu(first, name);
            }

            @Override
            public void picked() {
                showPicking();
            }

            @Override
            public void agendaPull(float distance) {
                pullAgenda(distance);
            }

            @Override
            public void agendaRelease(float distance) {
                setAgenda(distance > Ui.uf(AGENDA_LATCH), true);
            }
        });
        body.addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        emptyBox = new EmptyState(c, look);
        body.addView(emptyBox, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        agendaVeil = new View(c);
        agendaVeil.setBackgroundColor(look.scrim);
        agendaVeil.setOnClickListener(v -> setAgenda(false, true));
        agendaVeil.setVisibility(GONE);
        body.addView(agendaVeil, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        agenda = new AgendaView(home, look, new AgendaView.Host() {
            @Override
            public void askCalendar() {
                home.requestPermissions(new String[] {android.Manifest.permission.READ_CALENDAR}, HomeActivity.REQ_CALENDAR);
            }

            @Override
            public void closeAgenda() {
                setAgenda(false, true);
            }
        });
        // Laid out from the start, out of sight above the list, so that a pull has its height to go by.
        agenda.setVisibility(INVISIBLE);
        LayoutParams aglp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP);
        aglp.setMargins(Ui.u(SIDE), 0, Ui.u(SIDE), Ui.u(70));
        body.addView(agenda, aglp);
        column.addView(body, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // The actions are a row of keys over the foot of the list: accounts, unread, search, more,
        // and between them writing, the main one, in a disc that stands above the row. The row
        // has no ground of its own and takes no room in the column: the list goes on under it.
        int rise = DISC + DISC_LIFT - KEY;
        bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setClipChildren(false);
        bar.setClipToPadding(false);
        Ui.pad(bar, 12, BAR - KEY - 12 + rise, 12, 12);
        KeyButton accounts = barKey(Glyph.LIST, R.string.hub_accounts, false, 0);
        unreadButton = barKey(Glyph.UNREAD, R.string.hub_unread, true, 1);
        composeKey = barKey(Glyph.COMPOSE, R.string.hub_compose, false, 2).primary().round().glyphSize(40);
        KeyButton find = barKey(Glyph.SEARCH, R.string.dock_search, true, 3);
        KeyButton more = barKey(Glyph.MORE, R.string.more, false, 4);
        KeyButton[] keys = {accounts, unreadButton, composeKey, find, more};
        float[] weights = {0.55f, 1.25f, 0f, 1.25f, 0.55f};
        for (int i = 0; i < keys.length; i++) {
            LinearLayout.LayoutParams klp;
            if (keys[i] == composeKey) {
                klp = new LinearLayout.LayoutParams(Ui.u(DISC), Ui.u(DISC));
                klp.gravity = Gravity.BOTTOM;
                klp.bottomMargin = Ui.u(DISC_LIFT);
            } else {
                klp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, weights[i]);
            }
            if (i > 0) klp.leftMargin = Ui.u(8);
            bar.addView(keys[i].raised(), klp);
        }
        column.addView(bar, over(BAR + rise));

        // While rows are picked the keys are what can be done with them all, and the disc
        // between them ends the picking.
        pickBar = new LinearLayout(c);
        pickBar.setOrientation(LinearLayout.HORIZONTAL);
        pickBar.setClipChildren(false);
        pickBar.setClipToPadding(false);
        Ui.pad(pickBar, 12, BAR - KEY - 12 + rise, 12, 12);
        doneKey = new KeyButton(c, look, Glyph.CHECK).primary().round().glyphSize(40);
        doneKey.setContentDescription(c.getString(R.string.hub_done));
        doneKey.setOnClickListener(v -> onPickBar(4));
        KeyButton[] pickKeys = {
                pickKey(Glyph.READ, R.string.hub_read, 0), pickKey(Glyph.solid(Glyph.FLAG), R.string.hub_flag, 1),
                doneKey, pickKey(Glyph.solid(Glyph.CLOCK), R.string.hub_later, 2),
                pickKey(Glyph.solid(Glyph.TRASH), R.string.delete, 3).tone(look.dangerTonal, look.danger)};
        for (int i = 0; i < pickKeys.length; i++) {
            LinearLayout.LayoutParams klp;
            if (pickKeys[i] == doneKey) {
                klp = new LinearLayout.LayoutParams(Ui.u(DISC), Ui.u(DISC));
                klp.gravity = Gravity.BOTTOM;
                klp.bottomMargin = Ui.u(DISC_LIFT);
            } else {
                klp = new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
            }
            if (i > 0) klp.leftMargin = Ui.u(8);
            pickBar.addView(pickKeys[i].raised(), klp);
        }
        pickBar.setVisibility(GONE);
        column.addView(pickBar, over(BAR + rise));
        // The last rows come up clear of the keys; the disc may stand over the foot of one.
        list.setPadding(0, 0, 0, Ui.u(BAR));
        // Clear of the round key too, which stands higher than the bar.
        emptyBox.setPadding(0, 0, 0, Ui.u(BAR + 30));

        undoBar = new LinearLayout(c);
        undoBar.setOrientation(LinearLayout.HORIZONTAL);
        undoBar.setGravity(Gravity.CENTER_VERTICAL);
        undoBar.setBackground(look.sheet());
        undoBar.setElevation(Ui.uf(12));
        undoBar.setClickable(true);
        Ui.pad(undoBar, 26, 8, 8, 8);
        undoText = Ui.line(c, 25, look.text, Ui.regular);
        undoBar.addView(undoText, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton undo = new KeyButton(c, look, Glyph.UNDO).label(c.getString(R.string.hub_undo));
        undo.setOnClickListener(v -> store.undoDelete());
        undoBar.addView(undo, new LinearLayout.LayoutParams(Ui.u(190), Ui.u(58)));
        undoBar.setVisibility(GONE);
        LayoutParams ulp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(74), Gravity.BOTTOM);
        // Clear of the keys and of the disc that stands above them.
        ulp.setMargins(Ui.u(SIDE), 0, Ui.u(SIDE), Ui.u(BAR + DISC + DISC_LIFT - KEY + 8));
        addView(undoBar, ulp);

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

            @Override
            public void drawerMoved(float in) {
                moveMain(SideMenu.ASIDE * in, 0f);
            }

            @Override
            public void rules(Accounts.Account a) {
                AccountRules.show(home, store, a, HubPanel.this::refresh);
            }
        });
        addView(drawer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        conversation = new ConversationView(c, this, look);
        conversation.setVisibility(GONE);
        addView(conversation, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        store.addListener(onStoreChanged);
        refresh();
    }

    /**
     * The place of a row of keys that lies over the foot of what is above it: it is pulled up
     * by its whole height, so that it takes no room of its own. Touches between its keys go on
     * to the list under it.
     */
    private static LinearLayout.LayoutParams over(int units) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(units));
        lp.topMargin = -Ui.u(units);
        return lp;
    }

    private KeyButton pickKey(String glyph, int name, final int which) {
        KeyButton b = new KeyButton(getContext(), look, glyph);
        String text = getContext().getString(name);
        b.setContentDescription(text);
        // On a narrow screen five words do not fit: the icons speak for themselves.
        if (Ui.widthUnits() >= 700) b.label(text);
        b.setOnClickListener(v -> onPickBar(which));
        return b;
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

    /** What is typed, or what narrows it, changed: the rows answer at once, every message kept a moment later. */
    private void lookUp() {
        found = null;
        final HubStore.Filter by = searchKeys.filter();
        final int asked = ++lookedUp;
        if (filter.length() >= 2) {
            store.search(filter, by.copy(), hits -> {
                if (asked != lookedUp) return;
                found = new HashMap<>();
                for (HubStore.Found f : hits) found.put(f.item, f);
                refresh();
            });
        }
        if (by.pictures) {
            store.withPictures(by.since, all -> {
                if (asked != lookedUp) return;
                withPictures = all;
                refresh();
            });
        }
        otherList = true;
        refresh();
    }

    private int lookedUp;

    /** Words that led to something are kept among the last searches. */
    private void remember() {
        if (filter.length() > 0 && list.count() > 0) History.searchedHub(getContext(), search.getText().toString());
    }

    /** Whether an entry is among what is searched for. */
    private boolean wanted(HubItem it, HubStore.Filter by) {
        if (by.pictures && it.pic == null && (withPictures == null || !withPictures.contains(it.conv))) return false;
        if (filter.length() == 0) return it.time >= by.since;
        return (it.time >= by.since && by.of(it.title, it.text).contains(filter))
                || (found != null && found.containsKey(it));
    }

    public void refresh() {
        Object selected = list.getSelectedItem();
        ArrayList<HubItem> match = new ArrayList<>();
        final HubStore.Filter by = searchKeys.filter();
        // Where to look says nothing until there is something to look for.
        boolean searching = filter.length() > 0 || by.pictures || by.since > 0;
        // From the whole Hub a search looks everywhere, in the accounts that are seen only by themselves too.
        boolean everywhere = searching && account.type == Accounts.ALL;
        for (HubItem it : store.items()) {
            if (everywhere ? it.later > 0 : !Accounts.matches(account, it, store)) continue;
            if (!searching || wanted(it, by)) match.add(it);
        }
        // An entry found by a message inside it shows that message's line.
        HashMap<HubItem, String> lines = new HashMap<>();
        if (filter.length() > 0 && found != null) {
            for (HubStore.Found f : found.values()) if (f.time > 0 && f.line != null) lines.put(f.item, f.line);
        }
        list.show(match, otherList, lines);
        otherList = false;
        final List<HubItem> visible = list.items();
        showUndo();
        int unread = 0;
        for (HubItem it : visible) if (it.unread) unread++;
        boolean picking = list.picking();
        // The name gives way to the arrow, the count and the key beside it, which a long one
        // ("Benachrichtigungen") would push off a narrow screen.
        android.text.TextPaint words = new android.text.TextPaint(title.getPaint());
        words.setTextSize(Ui.uf(46));
        String name = Ui.fit(picking ? getContext().getString(R.string.hub_selected, list.picks().size()) : account.label,
                words, (getWidth() > 0 ? getWidth() : Ui.screenW) - Ui.uf(234), 0.68f);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, words.getTextSize());
        title.setText(name);
        counter.setText(String.valueOf(unread));
        counter.setVisibility(unread > 0 && !picking ? VISIBLE : INVISIBLE);
        arrow.setVisibility(picking ? INVISIBLE : VISIBLE);
        berry.setVisibility(!picking && account.type == Accounts.ALL ? VISIBLE : GONE);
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
            } else if (searching) {
                emptyBox.set(Picture.SPOT_SEARCH, c.getString(R.string.hub_no_results), filter.length() == 0
                        ? c.getString(R.string.hub_no_such)
                        : c.getString(R.string.hub_no_results_text, search.getText().toString().trim()));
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
            int i = selected instanceof HubItem ? list.positionOf((HubItem) selected) : -1;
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
        setAgenda(false, false);
        setTidy(false);
        list.setPicking(false);
        list.gatherPiles();
        beforePinch = null;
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

    /**
     * The trackpad moved while nothing of the Hub had the focus, as after it was opened with a
     * finger: the list takes it, so the focus does not go to the home that lies behind.
     *
     * @return false when the Hub has the focus already, or shows something that looks after its own
     */
    public boolean takeFocus() {
        if (getFocusedChild() != null || conversationOpen || drawer.isOpen() || agendaOpen) return false;
        focusList();
        return true;
    }

    @Override
    protected boolean onRequestFocusInDescendants(int direction, android.graphics.Rect previouslyFocused) {
        // The focus comes into the Hub from outside (the first move of the trackpad after a touch): to the list.
        if (getVisibility() == VISIBLE && takeFocus()) return true;
        return super.onRequestFocusInDescendants(direction, previouslyFocused);
    }

    private void focusList() {
        if (emptyBox.getVisibility() == VISIBLE && emptyBox.hasAction()) {
            emptyBox.key().requestFocus();
            return;
        }
        list.requestFocus();
        if (list.getSelectedItemPosition() < 0 && list.count() > 0) list.setSelection(0);
    }

    // ---- opening rows --------------------------------------------------------------------

    private void openItem(HubItem it, boolean focusReply) {
        openItem(it, focusReply, 0);
    }

    /** Opens an entry; with a time, at the message of that time (one a search found). */
    private void openItem(HubItem it, boolean focusReply, long at) {
        boolean chat = it.conv != null || store.canReply(it);
        StatusBarNotification live = store.liveFor(it);
        boolean hasActions = live != null && live.getNotification().actions != null
                && live.getNotification().actions.length > 0;
        boolean longText = it.text != null && it.text.length() > 90;
        if (!chat && !hasActions && !longText) {
            // Nothing to read or answer here: go straight to the app, as tapping the notification would.
            home.noteExternalLaunch(it.pkg, it.user);
            if (store.open(home, it, null)) return;
            // Nothing to open either (a notification without a target): show it in full instead.
        }
        conversationOpen = true;
        conversation.show(it, focusReply, at);
        conversation.setVisibility(VISIBLE);
        if (talk.get() == 0f) talk.hold(0f);
        talk.open();
        store.setRead(it, true);
    }

    /** Opens a given entry, for instance from the search results. */
    public void show(HubItem it, long at) {
        account = Accounts.all(getContext());
        refresh();
        if (store.items().contains(it)) openItem(it, false, at);
    }

    @Override
    public void closeConversation() {
        closeConversation(0f);
    }

    private void closeConversation(float speed) {
        if (!conversationOpen) return;
        conversationOpen = false;
        conversation.leaving();
        home.hideKeyboard(conversation);
        talk.letGo(false, speed, getWidth(), () -> conversation.setVisibility(GONE));
        focusList();
    }

    @Override
    public void dragConversation(float distance) {
        talk.hold(1f - Math.min(1f, distance / Math.max(1, getWidth())));
    }

    @Override
    public void releaseConversation(boolean close, float speed) {
        if (close) closeConversation(speed);
        else talk.letGo(true, speed, getWidth(), null);
    }

    /** The conversation this far over the list, which steps aside to the left and dims under it. */
    private void placeConversation(float in) {
        conversation.setTranslationX(Motion.px(getWidth() * (1f - in)));
        moveMain(-0.3f * in, 0.35f * in);
    }

    /** The Hub itself, moved aside by a part of its width and dimmed by a part of its light. */
    private void moveMain(float aside, float dim) {
        main.setTranslationX(Motion.px(aside * getWidth()));
        undoBar.setTranslationX(Motion.px(aside * getWidth()));
        if (dim == this.dim) return;
        this.dim = dim;
        invalidate();
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        boolean more = super.drawChild(canvas, child, drawingTime);
        // The ground's own colour over it: the same as making it fainter, without a layer to draw it in.
        if (child == main && dim > 0f) canvas.drawColor(Ui.withAlpha(look.base, dim));
        return more;
    }

    private void closeConversationNow() {
        conversationOpen = false;
        conversation.leaving();
        talk.hold(0f);
        conversation.setVisibility(GONE);
        home.hideKeyboard(conversation);
    }

    /** What can be done with the entry that is open: the same as from its row, less what is at hand already. */
    @Override
    public void conversationMenu(final HubItem it) {
        if (it == null) return;
        final Context c = getContext();
        final ArrayList<HubItem> one = new ArrayList<>();
        one.add(it);
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.solid(Glyph.FLAG), c.getString(it.flagged ? R.string.hub_unflag : R.string.hub_flag),
                () -> store.setFlagged(one, !it.flagged)));
        if (it.source == HubItem.SRC_NOTIFICATION) {
            a.add(new SideMenu.Action(Glyph.solid(Glyph.CLOCK), c.getString(R.string.hub_later), () -> {
                closeConversation();
                askLater(one);
            }));
        }
        final boolean prio = store.prioritySender(it);
        a.add(new SideMenu.Action(Glyph.solid(Glyph.STAR), c.getString(prio ? R.string.hub_priority_off
                : R.string.hub_priority_on), () -> store.setPrioritySender(it, !prio)));
        final boolean muted = store.isMuted(it);
        a.add(new SideMenu.Action(Glyph.MUTE, c.getString(muted ? R.string.hub_unmute : R.string.hub_mute),
                () -> store.setMuted(it, !muted)));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.BELL), c.getString(R.string.hub_app_notifications),
                () -> home.startSafely(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, it.pkg), null)));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.TRASH), c.getString(R.string.delete), () -> store.deleteAll(one)).danger());
        SideMenu.show(home.root(), TextUtils.isEmpty(it.title) ? Accounts.label(c, it.pkg) : it.title, a);
    }

    /** A message held: go to it in its app, copy it, share it, and what its words point to (a code, links, numbers). */
    @Override
    public void bubbleMenu(HubItem it, final HubItem.Msg m) {
        if (m == null || TextUtils.isEmpty(m.text)) return;
        final Context c = getContext();
        Haptics.hold(this);
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.solid(Glyph.OPEN), c.getString(R.string.open_in_app), () -> openInApp(it, m)));
        if (m.hidden) {
            // Android's words, not the message's: nothing to copy.
            SideMenu.show(home.root(), TextUtils.isEmpty(it.title) ? "" : it.title, a);
            return;
        }
        final String code = Codes.find(m.text);
        if (code != null) {
            a.add(new SideMenu.Action(Glyph.KEY, c.getString(R.string.hub_copy_code, code),
                    () -> ReplyBar.copy(c, code, true)));
        }
        a.add(new SideMenu.Action(Glyph.NOTE, c.getString(R.string.hub_copy), () -> ReplyBar.copy(c, m.text, false)));
        a.add(new SideMenu.Action(Glyph.SEND, c.getString(R.string.hub_share),
                () -> home.startSafely(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, m.text), null), null)));
        int links = 0;
        java.util.regex.Matcher web = android.util.Patterns.WEB_URL.matcher(m.text);
        while (web.find() && links < 3) {
            final String url = web.group();
            // An address inside an e-mail address is not a page to open.
            if (web.start() > 0 && m.text.charAt(web.start() - 1) == '@') continue;
            links++;
            a.add(new SideMenu.Action(Glyph.GLOBE, c.getString(R.string.hub_open_link, url),
                    () -> home.startSafely(new Intent(Intent.ACTION_VIEW, Uri.parse(url.contains("://") ? url
                            : "https://" + url)), null)));
        }
        java.util.regex.Matcher phone = android.util.Patterns.PHONE.matcher(m.text);
        int numbers = 0;
        while (phone.find() && numbers < 2) {
            final String number = phone.group().trim();
            if (number.replaceAll("\\D", "").length() < 7) continue;
            numbers++;
            a.add(new SideMenu.Action(Glyph.PHONE, c.getString(R.string.hub_call_number, number),
                    () -> home.startSafely(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)), null)));
        }
        String who = m.outgoing || TextUtils.isEmpty(m.sender) ? (TextUtils.isEmpty(it.title) ? "" : it.title) : m.sender;
        SideMenu.show(home.root(), who, a);
    }

    @Override
    public void openInApp(HubItem it) {
        openInApp(it, null);
    }

    @Override
    public void openInApp(HubItem it, HubItem.Msg m) {
        if (it == null) return;
        home.noteExternalLaunch(it.pkg, it.user);
        if (!store.open(home, it, m)) Toast.makeText(getContext(), R.string.app_not_found, Toast.LENGTH_SHORT).show();
    }

    private void showItemMenu(final HubItem it) {
        Context c = getContext();
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        a.add(new SideMenu.Action(Glyph.solid(Glyph.OPEN), c.getString(R.string.open_in_app), () -> openInApp(it)));
        if (store.canReply(it)) {
            a.add(new SideMenu.Action(Glyph.solid(Glyph.REPLY), c.getString(R.string.hub_reply), () -> openItem(it, true)));
        }
        a.add(new SideMenu.Action(it.unread ? Glyph.READ : Glyph.UNREAD,
                c.getString(it.unread ? R.string.hub_mark_read : R.string.hub_mark_unread),
                () -> store.setRead(it, it.unread)));
        final ArrayList<HubItem> one = new ArrayList<>();
        one.add(it);
        if (it.kind != HubItem.KIND_NOTIFICATION) {
            a.add(new SideMenu.Action(Glyph.solid(Glyph.PERSON), c.getString(R.string.hub_card), () -> personCard(it)));
        }
        a.add(new SideMenu.Action(Glyph.solid(Glyph.FLAG), c.getString(it.flagged ? R.string.hub_unflag : R.string.hub_flag),
                () -> store.setFlagged(one, !it.flagged)));
        if (it.later > 0) {
            a.add(new SideMenu.Action(Glyph.solid(Glyph.CLOCK), c.getString(R.string.hub_later_now),
                    () -> store.later(one, 0)));
        } else if (it.source == HubItem.SRC_NOTIFICATION) {
            a.add(new SideMenu.Action(Glyph.solid(Glyph.CLOCK), c.getString(R.string.hub_later), () -> askLater(one)));
        }
        final boolean prio = store.prioritySender(it);
        a.add(new SideMenu.Action(Glyph.solid(Glyph.STAR), c.getString(prio ? R.string.hub_priority_off
                : R.string.hub_priority_on), () -> store.setPrioritySender(it, !prio)));
        final boolean muted = store.isMuted(it);
        a.add(new SideMenu.Action(Glyph.MUTE, c.getString(muted ? R.string.hub_unmute : R.string.hub_mute),
                () -> store.setMuted(it, !muted)));
        a.add(new SideMenu.Action(Glyph.SELECT, c.getString(R.string.hub_select), () -> {
            list.setPicking(true);
            list.togglePick(one);
        }));
        if (!isInTouchMode()) {
            // With the keys the name of the day cannot be held.
            a.add(new SideMenu.Action(Glyph.solid(Glyph.CALENDAR), c.getString(R.string.hub_day_menu),
                    () -> showDayMenu(it, list.dayLabel(it.time))));
        }
        a.add(new SideMenu.Action(Glyph.solid(Glyph.EYE_OFF), c.getString(R.string.hub_hide_app, Accounts.label(c, it.pkg)),
                () -> store.setHidden(it.pkg, true)));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.TRASH), c.getString(R.string.delete), () -> store.deleteAll(one)).danger());
        SideMenu.show(home.root(), TextUtils.isEmpty(it.title) ? Accounts.label(c, it.pkg) : it.title, a);
    }

    /** What can be done with a whole day, and with everything before it; each is asked about with its number. */
    private void showDayMenu(HubItem first, final String name) {
        final Context c = getContext();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(first.time);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        final long from = cal.getTimeInMillis();
        cal.add(Calendar.DAY_OF_YEAR, 1);
        final long to = cal.getTimeInMillis();
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        for (int part = 0; part < 2; part++) {
            boolean day = part == 0;
            final ArrayList<HubItem> unread = new ArrayList<>();
            final ArrayList<HubItem> all = new ArrayList<>();
            for (HubItem it : list.items()) {
                if (day ? it.time < from || it.time >= to : it.time >= from) continue;
                if (it.unread) unread.add(it);
                // Flagged to be kept: a sweep does not take them.
                if (!it.flagged) all.add(it);
            }
            final String title = day ? name : c.getString(R.string.hub_before);
            if (!unread.isEmpty()) {
                a.add(new SideMenu.Action(Glyph.READ, c.getString(day ? R.string.hub_day_read : R.string.hub_before_read,
                        unread.size()), () -> Sheet.confirm(home, title, c.getString(R.string.hub_ask_read, unread.size()),
                        c.getString(R.string.hub_mark_read), false, () -> store.markAllRead(unread))));
            }
            if (!all.isEmpty()) {
                a.add(new SideMenu.Action(Glyph.solid(Glyph.TRASH), c.getString(day ? R.string.hub_day_delete
                        : R.string.hub_before_delete, all.size()), () -> Sheet.confirm(home, title,
                        c.getString(R.string.hub_ask_delete, all.size()), c.getString(R.string.delete), true,
                        () -> store.deleteAll(all))).danger());
            }
        }
        if (a.isEmpty()) return;
        SideMenu.show(home.root(), name, a);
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

    /** What is above the list is about to change its height: the list slides to its new place instead of jumping. */
    private void slideList() {
        if (!Motion.on() || getVisibility() != VISIBLE) return;
        final float was = listBox.getTop() + listBox.getTranslationY();
        Motion.beforeDraw(listBox, () -> {
            listBox.animate().cancel();
            listBox.setTranslationY(was - listBox.getTop());
            listBox.animate().translationY(0f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
        });
    }

    private void toggleSearch(boolean on) {
        boolean was = search.getVisibility() == VISIBLE;
        if (was != on) slideList();
        search.setVisibility(on ? VISIBLE : GONE);
        searchKeys.setVisibility(on ? VISIBLE : GONE);
        if (on && !was) {
            searchKeys.typed(search.length() == 0);
            if (Motion.on() && getVisibility() == VISIBLE) {
                // The field and its keys clear in above the list.
                for (View v : new View[] {search, searchKeys}) {
                    v.setAlpha(0f);
                    v.animate().alpha(1f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE).start();
                }
            }
        }
        if (on) {
            search.requestFocus();
            home.showKeyboard(search);
        } else {
            searchKeys.reset();
            if (search.length() == 0) lookUp();
            search.setText("");
            home.hideKeyboard(search);
            focusList();
        }
    }

    /** Writing to someone, starting from who; see {@link Compose}. */
    private void showCompose() {
        Compose.show(home, new Compose.Host() {
            @Override
            public void openEntry(HubItem it, boolean reply) {
                if (!store.items().contains(it)) return;
                if (store.canReply(it)) {
                    openItem(it, reply);
                } else {
                    // It cannot be answered from here: straight to its chat in the app.
                    home.noteExternalLaunch(it.pkg, it.user);
                    if (!store.open(home, it, null)) Toast.makeText(getContext(), R.string.app_not_found, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void personCard(String name, People.Person p) {
                PersonCard.show(home, cardHost, name, p, null);
            }
        });
    }

    private final PersonCard.Host cardHost = new PersonCard.Host() {
        @Override
        public void openEntry(HubItem it) {
            if (store.items().contains(it)) openItem(it, false);
        }

        @Override
        public void everythingFrom(String name) {
            if (conversationOpen) closeConversation();
            account = Accounts.all(getContext());
            if (search.getVisibility() != VISIBLE) toggleSearch(true);
            search.setText(name);
            search.setSelection(name.length());
        }
    };

    /** The card of a contact found by the home's search. */
    public void showPerson(String name, People.Person p) {
        PersonCard.show(home, cardHost, name, p, null);
    }

    @Override
    public void reach(String number, boolean call) {
        home.startSafely(call ? io.github.giannoccarol.mora10.search.SearchEngine.dial(getContext(), number)
                : new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)), null);
    }

    @Override
    public void askToSend() {
        home.requestPermissions(new String[] {android.Manifest.permission.SEND_SMS}, HomeActivity.REQ_SMS);
    }

    @Override
    public void personCard(HubItem it) {
        if (it != null && it.kind != HubItem.KIND_NOTIFICATION) PersonCard.show(home, cardHost, it);
    }

    private void showMore() {
        final Context c = getContext();
        ArrayList<SideMenu.Action> a = new ArrayList<>();
        if (list.count() > 0) {
            a.add(new SideMenu.Action(Glyph.SELECT, c.getString(R.string.hub_select), () -> list.setPicking(true)));
        }
        a.add(new SideMenu.Action(Glyph.solid(Glyph.CHECK), c.getString(R.string.hub_mark_all_read),
                () -> store.markAllRead(list.items())));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.BELL), c.getString(R.string.hub_access), this::openAccessSettings));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.GEAR), c.getString(R.string.hub_settings),
                () -> c.startActivity(new Intent(c, SettingsActivity.class))));
        a.add(new SideMenu.Action(Glyph.solid(Glyph.TRASH), c.getString(R.string.hub_delete_all),
                () -> store.deleteAll(list.items())).danger());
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

    // ---- the agenda ----------------------------------------------------------------------

    /** The list is pulled down from its top by this much: the agenda follows the finger in. */
    private void pullAgenda(float distance) {
        if (agenda.getVisibility() != VISIBLE) {
            agenda.reload();
            agenda.setVisibility(VISIBLE);
            agendaVeil.setVisibility(VISIBLE);
        }
        float h = Math.max(1, agenda.getHeight());
        // It comes in as far as it is tall, with its veil, and stops there.
        fall.hold(Math.min(1f, distance / h));
        boolean armed = distance > Ui.uf(AGENDA_LATCH);
        if (armed != agendaArmed) {
            agendaArmed = armed;
            Haptics.threshold(list, armed);
        }
    }

    /** The agenda this far down over the list, 0 to 1, and its veil with it. */
    private final Motion.Slide fall = new Motion.Slide(this::placeAgenda);

    private void placeAgenda(float in) {
        // Out, it is far enough up for its shadow to be out too.
        agenda.setTranslationY(Motion.px(-(Math.max(1, agenda.getHeight()) + Ui.uf(30)) * (1f - in)));
        agendaVeil.setAlpha(in);
    }

    private void setAgenda(boolean open, boolean animate) {
        agendaArmed = false;
        if (!open && !agendaOpen && agenda.getVisibility() != VISIBLE) return;
        boolean was = agendaOpen;
        agendaOpen = open;
        if (open) {
            if (agenda.getVisibility() != VISIBLE) {
                agenda.reload();
                agenda.setVisibility(VISIBLE);
                agendaVeil.setVisibility(VISIBLE);
                fall.hold(0f);
            }
            if (animate && Motion.on()) fall.open();
            else fall.hold(1f);
        } else {
            Runnable gone = () -> {
                agenda.setVisibility(INVISIBLE);
                agendaVeil.setVisibility(GONE);
            };
            if (animate && Motion.on()) {
                fall.close(gone);
            } else {
                fall.hold(0f);
                gone.run();
            }
            if (was && !list.isInTouchMode()) focusList();
        }
    }

    /** The user answered the question about the calendar: the agenda reads it, if it may. */
    public void calendarAnswered() {
        if (agenda.getVisibility() == VISIBLE) agenda.reload();
    }

    // ---- sorting through rows ------------------------------------------------------------

    /** The list the Hub opens on: everything, or the priority entries if the user chose so. */
    private Accounts.Account startAccount() {
        Context c = getContext();
        return Prefs.get(c).getInt(Prefs.HUB_START, 0) == 1 ? Accounts.fixed(c, Accounts.PRIORITY) : Accounts.all(c);
    }

    /** One of the list's actions, on the entries of a row or on those picked. */
    private void act(int action, final List<HubItem> items) {
        if (items.isEmpty()) return;
        switch (action) {
            case HubList.ACT_DELETE:
                store.deleteAll(items);
                break;
            case HubList.ACT_FLAG: {
                boolean all = true;
                for (HubItem it : items) all &= it.flagged;
                store.setFlagged(items, !all);
                break;
            }
            case HubList.ACT_READ: {
                boolean anyUnread = false;
                for (HubItem it : items) anyUnread |= it.unread;
                for (HubItem it : items) store.setRead(it, anyUnread);
                break;
            }
            case HubList.ACT_LATER: {
                // Not the rows that are the phone's own records: those cannot be put off.
                ArrayList<HubItem> can = new ArrayList<>();
                for (HubItem it : items) if (it.source == HubItem.SRC_NOTIFICATION) can.add(it);
                if (!can.isEmpty()) askLater(can);
                break;
            }
            case HubList.ACT_APP: {
                // The app's own first action, the one the row offered.
                StatusBarNotification sbn = store.lastFor(items.get(0));
                if (sbn == null || sbn.getNotification().actions == null) break;
                for (android.app.Notification.Action a : sbn.getNotification().actions) {
                    if (a == null || a.actionIntent == null || TextUtils.isEmpty(a.title)) continue;
                    if (a.getRemoteInputs() != null && a.getRemoteInputs().length > 0) continue;
                    if (!Replies.fire(getContext(), a.actionIntent)) {
                        Toast.makeText(getContext(), R.string.hub_action_failed, Toast.LENGTH_SHORT).show();
                    }
                    break;
                }
                break;
            }
            default:
                break;
        }
    }

    /** Asks until when; whatever is answered, the rows are drawn afresh (one may have been pushed aside). */
    private void askLater(final List<HubItem> items) {
        final Context c = getContext();
        Sheet s = new Sheet(home, c.getString(R.string.hub_later));
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        ArrayList<long[]> times = new ArrayList<>();
        ArrayList<Integer> names = new ArrayList<>();
        names.add(R.string.hub_later_hour);
        times.add(new long[] {now + 60 * 60 * 1000L});
        if (cal.get(Calendar.HOUR_OF_DAY) < 17) {
            cal.set(Calendar.HOUR_OF_DAY, 18);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            names.add(R.string.hub_later_evening);
            times.add(new long[] {cal.getTimeInMillis()});
        }
        cal.setTimeInMillis(now);
        cal.add(Calendar.DAY_OF_YEAR, 1);
        cal.set(Calendar.HOUR_OF_DAY, 8);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        names.add(R.string.hub_later_tomorrow);
        times.add(new long[] {cal.getTimeInMillis()});
        cal.add(Calendar.DAY_OF_YEAR, 6);
        names.add(R.string.hub_later_week);
        times.add(new long[] {cal.getTimeInMillis()});
        for (int i = 0; i < names.size(); i++) {
            final long until = times.get(i)[0];
            String at = DateUtils.formatDateTime(c, until, DateUtils.FORMAT_SHOW_TIME
                    | (DateUtils.isToday(until) ? 0 : DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_SHOW_DATE
                            | DateUtils.FORMAT_ABBREV_ALL));
            s.choice(Glyph.CLOCK, null, c.getString(names.get(i)), at, false, () -> {
                store.later(items, until);
                if (list.picking()) list.setPicking(false);
            });
        }
        s.onClosed(this::refresh);
        s.show();
    }

    private void onPinch(boolean in) {
        Context c = getContext();
        int to;
        switch (Prefs.get(c).getInt(Prefs.HUB_PINCH, 0)) {
            case 1:
                to = Accounts.FLAGGED;
                break;
            case 2:
                to = Accounts.PRIORITY;
                break;
            default:
                to = Accounts.UNREAD;
                break;
        }
        if (in) {
            if (account.type == to) return;
            beforePinch = account;
            account = Accounts.fixed(c, to);
        } else {
            if (beforePinch == null && account.same(startAccount())) return;
            account = beforePinch != null ? beforePinch : startAccount();
            beforePinch = null;
        }
        otherList = true;
        refresh();
    }

    /** The keys and the title follow whether rows are being picked, and how many are. */
    private void showPicking() {
        boolean picking = list.picking();
        if (picking == (pickBar.getVisibility() == VISIBLE)) {
            refresh();
            return;
        }
        pickBar.setVisibility(picking ? VISIBLE : GONE);
        bar.setVisibility(picking ? GONE : VISIBLE);
        tidyKey.setVisibility(picking ? INVISIBLE : VISIBLE);
        if (Motion.on()) Motion.rise(picking ? pickBar : bar);
        refresh();
    }

    private void onPickBar(int which) {
        List<HubItem> picks = list.picks();
        if (which == 4 || picks.isEmpty()) {
            list.setPicking(false);
            return;
        }
        switch (which) {
            case 0: {
                boolean anyUnread = false;
                for (HubItem it : picks) anyUnread |= it.unread;
                for (HubItem it : picks) store.setRead(it, anyUnread);
                list.setPicking(false);
                break;
            }
            case 1:
                act(HubList.ACT_FLAG, picks);
                list.setPicking(false);
                break;
            case 2:
                askLater(picks);
                break;
            default:
                act(HubList.ACT_DELETE, picks);
                list.setPicking(false);
                break;
        }
    }

    /** Shows "deleted" with its key while what was deleted can still be had back. */
    private void showUndo() {
        int n = store.deletedJustNow();
        boolean show = n > 0;
        if (show) undoText.setText(getContext().getString(R.string.hub_deleted, n));
        if (show == (undoBar.getVisibility() == VISIBLE)) return;
        undoBar.animate().cancel();
        if (show) {
            undoBar.setVisibility(VISIBLE);
            undoBar.setAlpha(0f);
            undoBar.setTranslationY(Ui.uf(30));
            undoBar.animate().alpha(1f).translationY(0f).setDuration(Motion.OPEN).setInterpolator(Motion.CURVE)
                    .withEndAction(null).start();
        } else {
            undoBar.animate().alpha(0f).translationY(Ui.uf(30)).setDuration(Motion.CLOSE).setInterpolator(Motion.CURVE)
                    .withEndAction(() -> undoBar.setVisibility(GONE)).start();
        }
    }

    /**
     * Whether a drag to the left starting at this point of the home's root is for a row of the
     * list (which then shows its actions) and not for sending the Hub away.
     */
    public boolean rowSwipeAt(View root, float x, float y) {
        if (conversationOpen || drawer.isOpen() || emptyBox.getVisibility() == VISIBLE) return false;
        int[] mine = new int[2];
        int[] theirs = new int[2];
        list.getLocationInWindow(mine);
        root.getLocationInWindow(theirs);
        float lx = x - (mine[0] - theirs[0]);
        float ly = y - (mine[1] - theirs[1]);
        if (lx < 0 || ly < 0 || lx > list.getWidth() || ly > list.getHeight()) return false;
        return list.rowSwipeAt(lx, ly);
    }

    /** Back key inside the Hub. Returns false when the Hub itself should close. */
    public boolean onBack() {
        if (conversationOpen) {
            closeConversation();
            return true;
        }
        if (agendaOpen) {
            setAgenda(false, true);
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
        if (list.picking()) {
            list.setPicking(false);
            return true;
        }
        if (list.tidy()) {
            setTidy(false);
            return true;
        }
        if (!account.same(startAccount())) {
            account = startAccount();
            beforePinch = null;
            otherList = true;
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

    /** Whether a letter pressed now is a command for the list, and not a word typed or a key of what lies over it. */
    public boolean takesLetters() {
        return !typing() && !conversationOpen && !drawer.isOpen() && !agendaOpen && !list.picking();
    }

    /**
     * Hub keyboard shortcuts, active while no text field has the focus: T top, B bottom, N next,
     * P previous, U next unread, R reply, C compose, S search, A accounts, M mark read or unread,
     * W flag, L later, X pick (Shift with N, P or the trackpad picks while moving), Del delete.
     */
    public boolean onShortcut(int keyCode, KeyEvent event) {
        if (typing() || event.isCtrlPressed() || event.isAltPressed()) return false;
        if (conversationOpen) {
            if (keyCode == KeyEvent.KEYCODE_MENU) {
                conversationMenu(conversation.item());
                return true;
            }
            return false;
        }
        if (drawer.isOpen()) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                drawer.set(false);
                return true;
            }
            // Opened with a finger, it has no focus yet: the keys would go to the list behind it.
            return (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP
                    || keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) && drawer.takeFocus();
        }
        // The agenda has rows of its own to move among; the trackpad pushed up from the first row brings it.
        if (agendaOpen) return false;
        int pos = list.getSelectedItemPosition();
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && list.hasFocus() && pos <= 0 && search.getVisibility() == VISIBLE) {
            searchKeys.requestFocus();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && list.hasFocus() && pos <= 0 && !list.picking()) {
            setAgenda(true, true);
            post(agenda::focusFirst);
            return true;
        }
        // The keys lie over the foot of the list, not under it, so the search for what is next
        // in a direction does not join them: down from the last row goes to the disc (the one
        // that writes, or the one that ends the picking), up from a key back to the list.
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && !event.isShiftPressed() && list.hasFocus()
                && pos >= list.count() - 1) {
            (list.picking() ? doneKey : composeKey).requestFocus();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && (bar.hasFocus() || pickBar.hasFocus())
                && list.getVisibility() == VISIBLE && list.count() > 0) {
            list.requestFocus();
            return true;
        }
        // Nothing is under the keys: down from the disc, which stands higher, is not a step to the key beside it.
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && (bar.hasFocus() || pickBar.hasFocus())) return true;
        if (event.isShiftPressed() && (keyCode == KeyEvent.KEYCODE_N || keyCode == KeyEvent.KEYCODE_P
                || keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_UP)) {
            // Shift and a step: the row left behind and the one arrived at are picked.
            boolean down = keyCode == KeyEvent.KEYCODE_N || keyCode == KeyEvent.KEYCODE_DPAD_DOWN;
            if (!list.picking()) {
                list.setPicking(true);
                if (!list.selectedItems().isEmpty()) list.togglePick(list.selectedItems());
            }
            list.select(pos + (down ? 1 : -1));
            post(() -> {
                List<HubItem> now = list.selectedItems();
                if (!now.isEmpty() && !list.picks().containsAll(now)) list.togglePick(now);
            });
            return true;
        }
        if (list.picking()) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_X:
                case KeyEvent.KEYCODE_SPACE:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_DPAD_CENTER:
                    if (!list.selectedItems().isEmpty()) list.togglePick(list.selectedItems());
                    return true;
                case KeyEvent.KEYCODE_M:
                    onPickBar(0);
                    return true;
                case KeyEvent.KEYCODE_W:
                    onPickBar(1);
                    return true;
                case KeyEvent.KEYCODE_L:
                    onPickBar(2);
                    return true;
                case KeyEvent.KEYCODE_DEL:
                case KeyEvent.KEYCODE_FORWARD_DEL:
                    onPickBar(3);
                    return true;
                default:
                    break;
            }
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_W: {
                List<HubItem> sel = list.selectedItems();
                if (!sel.isEmpty()) act(HubList.ACT_FLAG, sel);
                return true;
            }
            case KeyEvent.KEYCODE_L: {
                List<HubItem> sel = list.selectedItems();
                if (!sel.isEmpty()) act(HubList.ACT_LATER, sel);
                return true;
            }
            case KeyEvent.KEYCODE_X: {
                List<HubItem> sel = list.selectedItems();
                if (!sel.isEmpty()) {
                    list.setPicking(true);
                    list.togglePick(sel);
                }
                return true;
            }
            case KeyEvent.KEYCODE_T:
                list.select(0);
                return true;
            case KeyEvent.KEYCODE_B:
                list.select(list.count() - 1);
                return true;
            case KeyEvent.KEYCODE_N:
                list.select(pos + 1);
                return true;
            case KeyEvent.KEYCODE_P:
                list.select(pos - 1);
                return true;
            case KeyEvent.KEYCODE_U:
                for (int i = pos + 1; i < list.count(); i++) {
                    if (list.unreadAt(i)) {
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
                if (it != null) {
                    boolean read = it.unread;
                    for (HubItem each : list.selectedItems()) store.setRead(each, read);
                }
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
                List<HubItem> sel = list.selectedItems();
                if (!sel.isEmpty()) act(HubList.ACT_DELETE, sel);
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
            if (a.type == Accounts.ALL || a.type == Accounts.UNREAD || a.type == Accounts.PRIORITY
                    || a.type == Accounts.FLAGGED || a.type == Accounts.LATER) {
                continue;
            }
            if (a.unread > 0) out.add(a);
        }
        return out;
    }
}
