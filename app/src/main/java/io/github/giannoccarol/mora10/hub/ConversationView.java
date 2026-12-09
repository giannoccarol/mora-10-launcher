/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.Notification;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.service.notification.StatusBarNotification;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Dock;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.SwipeAway;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * One Hub entry opened: the conversation so far (or the full notification), the notification's
 * own actions, and a field to answer without leaving the Hub.
 */
public final class ConversationView extends LinearLayout {
    public interface Host {
        void closeConversation();

        void openInApp(HubItem item);
    }

    private final HubStore store;
    private final Host host;
    private final HubTheme theme;
    private final TextView title;
    private final TextView subtitle;
    private final ListView list;
    private final LinearLayout actions;
    private final HorizontalScrollView actionScroll;
    private final LinearLayout replyBar;
    private final EditText input;
    private final TextView noReply;
    private final Bubbles adapter = new Bubbles();
    private final SwipeAway swipe;
    private boolean overActions;
    private HubItem item;

    public ConversationView(Context c, Host host, HubTheme theme) {
        super(c);
        this.host = host;
        this.theme = theme;
        store = App.get().hub();
        setOrientation(VERTICAL);
        setBackgroundColor(theme.bg);
        setClickable(true);
        swipe = new SwipeAway(c, SwipeAway.TO_RIGHT, new SwipeAway.Panel() {
            @Override
            public void onDrag(float distance) {
                animate().cancel();
                setTranslationX(distance);
            }

            @Override
            public float extent() {
                return Math.max(1, getWidth());
            }

            @Override
            public void onRelease(boolean dismiss) {
                if (dismiss) host.closeConversation();
                else animate().translationX(0).setDuration(140).start();
            }
        });

        LinearLayout header = new LinearLayout(c);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(theme.header);
        Dock.Button back = new Dock.Button(c, Glyph.BACK).colors(theme.headerText, Ui.ACCENT).size(40);
        back.setContentDescription(c.getString(R.string.back));
        back.setOnClickListener(v -> host.closeConversation());
        header.addView(back, new LayoutParams(Ui.u(80), LayoutParams.MATCH_PARENT));
        LinearLayout names = new LinearLayout(c);
        names.setOrientation(VERTICAL);
        title = Ui.line(c, 29, theme.headerText, Ui.semibold);
        subtitle = Ui.line(c, 20, theme.textDim, Ui.regular);
        names.addView(title);
        names.addView(subtitle);
        header.addView(names, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        Dock.Button open = new Dock.Button(c, Glyph.OPEN).colors(theme.headerText, Ui.ACCENT).size(38);
        open.setContentDescription(c.getString(R.string.open_in_app));
        open.setOnClickListener(v -> host.openInApp(item));
        header.addView(open, new LayoutParams(Ui.u(84), LayoutParams.MATCH_PARENT));
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(80)));
        View accent = new View(c);
        accent.setBackgroundColor(Ui.ACCENT);
        addView(accent, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(3)));

        list = new ListView(c);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setStackFromBottom(true);
        list.setTranscriptMode(ListView.TRANSCRIPT_MODE_ALWAYS_SCROLL);
        list.setCacheColorHint(0);
        list.setAdapter(adapter);
        list.setFocusable(false);
        list.setPadding(0, Ui.u(10), 0, Ui.u(10));
        list.setClipToPadding(false);
        addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        actions = new LinearLayout(c);
        actions.setOrientation(HORIZONTAL);
        Ui.pad(actions, 12, 8, 12, 8);
        actionScroll = new HorizontalScrollView(c);
        actionScroll.setHorizontalScrollBarEnabled(false);
        actionScroll.setBackgroundColor(theme.bar);
        actionScroll.addView(actions);
        addView(actionScroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        View barLine = new View(c);
        barLine.setBackgroundColor(theme.line);
        addView(barLine, new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, Ui.u(1.5f))));
        replyBar = new LinearLayout(c);
        replyBar.setOrientation(HORIZONTAL);
        replyBar.setGravity(Gravity.CENTER_VERTICAL);
        replyBar.setBackgroundColor(theme.bar);
        input = new EditText(c);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(27));
        input.setTypeface(Ui.regular);
        input.setTextColor(theme.text);
        input.setHintTextColor(theme.textFaint);
        input.setHint(R.string.hub_reply_hint);
        GradientDrawable field = Ui.rect(theme.input, 4);
        field.setStroke(Math.max(1, Ui.u(1.5f)), theme.line);
        input.setBackground(field);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        input.setMaxLines(3);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        Ui.pad(input, 16, 12, 16, 12);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                send();
                return true;
            }
            return false;
        });
        input.setOnKeyListener((v, keyCode, event) -> {
            // Enter sends, as in BB10 chats; Shift+Enter or Alt+Enter makes a new line.
            if ((keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
                    && !event.isShiftPressed() && !event.isAltPressed()) {
                if (event.getAction() == KeyEvent.ACTION_UP) send();
                return true;
            }
            return false;
        });
        LayoutParams ilp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        ilp.setMargins(Ui.u(12), Ui.u(10), 0, Ui.u(10));
        replyBar.addView(input, ilp);
        Dock.Button send = new Dock.Button(c, Glyph.SEND).colors(theme.barIcon, Ui.ACCENT).disc().size(34);
        send.setContentDescription(c.getString(R.string.send));
        send.setOnClickListener(v -> send());
        replyBar.addView(send, new LayoutParams(Ui.u(92), Ui.u(76)));
        addView(replyBar, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        noReply = Ui.label(c, 22, theme.textDim, Ui.regular);
        noReply.setText(R.string.hub_no_reply);
        noReply.setBackgroundColor(theme.bar);
        Ui.pad(noReply, 20, 16, 20, 16);
        addView(noReply, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public HubItem item() {
        return item;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            // The row of action buttons scrolls sideways itself.
            overActions = actionScroll.getVisibility() == VISIBLE && e.getY() >= actionScroll.getTop()
                    && e.getY() <= actionScroll.getBottom();
        }
        return !overActions && swipe.intercept(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!overActions && swipe.touch(e)) return true;
        return super.onTouchEvent(e);
    }

    public boolean typing() {
        return input.hasFocus();
    }

    public void show(HubItem it, boolean focusReply) {
        item = it;
        title.setText(TextUtils.isEmpty(it.title) ? Accounts.label(getContext(), it.pkg) : it.title);
        subtitle.setText(Accounts.label(getContext(), it.pkg));
        input.setText("");
        reload();
        if (replyBar.getVisibility() == VISIBLE) input.requestFocus();
        else if (actions.getChildCount() > 0) actions.getChildAt(0).requestFocus();
    }

    /** Re-reads the conversation after the Hub changed. */
    public void reload() {
        if (item == null) return;
        final HubItem it = item;
        if (it.conv != null) {
            store.loadMessages(it.conv, messages -> {
                if (item != it) return;
                adapter.set(messages.isEmpty() ? single(it) : messages);
            });
        } else {
            adapter.set(single(it));
        }
        bindActions();
    }

    private static List<HubItem.Msg> single(HubItem it) {
        ArrayList<HubItem.Msg> one = new ArrayList<>();
        HubItem.Msg m = new HubItem.Msg();
        m.sender = it.title;
        m.text = it.text;
        m.time = it.time;
        one.add(m);
        return one;
    }

    private void bindActions() {
        boolean focusedAction = actions.hasFocus();
        actions.removeAllViews();
        final Context c = getContext();
        StatusBarNotification sbn = store.liveFor(item);
        Notification.Action reply = store.replyFor(item);
        if (sbn != null && sbn.getNotification().actions != null) {
            for (final Notification.Action a : sbn.getNotification().actions) {
                if (a == null || a.actionIntent == null || a.title == null) continue;
                if (a.getRemoteInputs() != null && a.getRemoteInputs().length > 0) continue;
                TextView b = Ui.line(c, 23, 0xFFFFFFFF, Ui.semibold);
                b.setText(a.title.toString());
                b.setFocusable(true);
                b.setClickable(true);
                b.setBackground(Ui.selector(0xFF4A4A4A, Ui.ACCENT));
                Ui.pad(b, 20, 14, 20, 14);
                b.setOnClickListener(v -> {
                    if (!Replies.fire(c, a.actionIntent)) {
                        Toast.makeText(c, R.string.hub_action_failed, Toast.LENGTH_SHORT).show();
                    }
                });
                LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, Ui.u(10), 0);
                actions.addView(b, lp);
            }
        }
        actionScroll.setVisibility(actions.getChildCount() > 0 ? VISIBLE : GONE);
        replyBar.setVisibility(reply != null ? VISIBLE : GONE);
        boolean chat = item.kind == HubItem.KIND_MESSAGE || item.kind == HubItem.KIND_EMAIL
                || item.kind == HubItem.KIND_SOCIAL;
        noReply.setVisibility(reply == null && chat ? VISIBLE : GONE);
        if (focusedAction && actions.getChildCount() > 0) actions.getChildAt(0).requestFocus();
    }

    private void send() {
        String text = input.getText().toString().trim();
        if (text.isEmpty() || item == null) return;
        if (store.reply(item, text)) {
            input.setText("");
            reload();
        } else {
            Toast.makeText(getContext(), R.string.hub_reply_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private final class Bubbles extends BaseAdapter {
        private List<HubItem.Msg> msgs = new ArrayList<>();

        void set(List<HubItem.Msg> list) {
            msgs = list;
            notifyDataSetChanged();
            ConversationView.this.list.post(() -> ConversationView.this.list.setSelection(Math.max(0, msgs.size() - 1)));
        }

        @Override
        public int getCount() {
            return msgs.size();
        }

        @Override
        public Object getItem(int position) {
            return msgs.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean isEnabled(int position) {
            return false;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Context c = parent.getContext();
            LinearLayout row = (LinearLayout) convertView;
            TextView body;
            TextView meta;
            if (row == null) {
                row = new LinearLayout(c);
                row.setOrientation(VERTICAL);
                Ui.pad(row, 16, 6, 16, 6);
                body = Ui.label(c, 26, theme.bubbleInText, Ui.regular);
                body.setLineSpacing(Ui.uf(3), 1f);
                Ui.pad(body, 18, 12, 18, 12);
                body.setMaxWidth(Math.round(Ui.screenW * 0.78f));
                meta = Ui.line(c, 19, theme.textFaint, Ui.regular);
                Ui.pad(meta, 4, 4, 4, 0);
                row.addView(body, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
                row.addView(meta, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            } else {
                body = (TextView) row.getChildAt(0);
                meta = (TextView) row.getChildAt(1);
            }
            HubItem.Msg m = msgs.get(position);
            row.setGravity(m.outgoing ? Gravity.END : Gravity.START);
            body.setText(m.text);
            body.setTextColor(m.outgoing ? 0xFFFFFFFF : theme.bubbleInText);
            body.setBackground(Ui.rect(m.outgoing ? theme.bubbleOut : theme.bubbleIn, 6));
            String when = m.time > 0 ? DateUtils.formatDateTime(c, m.time,
                    DateUtils.FORMAT_SHOW_TIME | (DateUtils.isToday(m.time) ? 0 : DateUtils.FORMAT_SHOW_DATE
                            | DateUtils.FORMAT_ABBREV_MONTH)) : "";
            String who = m.outgoing ? c.getString(R.string.hub_you) : m.sender;
            meta.setText(TextUtils.isEmpty(who) ? when : TextUtils.isEmpty(when) ? who : who + " · " + when);
            return row;
        }
    }
}
