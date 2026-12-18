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
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.SwipeAway;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One Hub entry opened: the conversation so far (or the full notification), the notification's
 * own actions, and a field to answer without leaving the Hub.
 */
public final class ConversationView extends LinearLayout {
    public interface Host {
        void closeConversation();

        /** How far the conversation is from covering the list: 1 away to the right, 0 over it. */
        void onConversationMoved(float away);

        void openInApp(HubItem item);
    }

    private final HubStore store;
    private final Host host;
    private final Look look;
    private final TextView avatar;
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

    public ConversationView(Context c, Host host, Look look) {
        super(c);
        this.host = host;
        this.look = look;
        store = App.get().hub();
        setOrientation(VERTICAL);
        setBackgroundColor(look.base);
        // It lies over the list: a shadow along its edge says so while it slides.
        setElevation(Ui.uf(18));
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
                else animate().translationX(0).setDuration(Motion.SETTLE).setInterpolator(Motion.SPRING).start();
            }
        }).feel(this);

        // Header: back, who it is, open in the app.
        LinearLayout header = new LinearLayout(c);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(header, 14, 0, 14, 0);
        KeyButton back = new KeyButton(c, look, Glyph.BACK).round();
        back.setContentDescription(c.getString(R.string.back));
        back.setOnClickListener(v -> host.closeConversation());
        header.addView(back, new LayoutParams(Ui.u(60), Ui.u(60)));
        avatar = Ui.line(c, 26, 0xFFFFFFFF, Ui.semibold);
        avatar.setGravity(Gravity.CENTER);
        LayoutParams avlp = new LayoutParams(Ui.u(56), Ui.u(56));
        avlp.setMargins(Ui.u(14), 0, Ui.u(14), 0);
        header.addView(avatar, avlp);
        LinearLayout names = new LinearLayout(c);
        names.setOrientation(VERTICAL);
        title = Ui.line(c, 29, look.text, Ui.semibold);
        subtitle = Ui.line(c, 21, look.textDim, Ui.regular);
        names.addView(title);
        names.addView(subtitle);
        header.addView(names, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton open = new KeyButton(c, look, Glyph.OPEN).round().glyphSize(28);
        open.setContentDescription(c.getString(R.string.open_in_app));
        open.setOnClickListener(v -> host.openInApp(item));
        header.addView(open, new LayoutParams(Ui.u(60), Ui.u(60)));
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(92)));

        list = new ListView(c);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setStackFromBottom(true);
        list.setTranscriptMode(ListView.TRANSCRIPT_MODE_ALWAYS_SCROLL);
        list.setCacheColorHint(0);
        list.setVerticalScrollBarEnabled(false);
        list.setOverScrollMode(OVER_SCROLL_NEVER);
        list.setAdapter(adapter);
        list.setFocusable(false);
        list.setPadding(0, Ui.u(8), 0, Ui.u(8));
        list.setClipToPadding(false);
        addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        actions = new LinearLayout(c);
        actions.setOrientation(HORIZONTAL);
        Ui.pad(actions, 14, 6, 14, 6);
        actionScroll = new HorizontalScrollView(c);
        actionScroll.setHorizontalScrollBarEnabled(false);
        actionScroll.setOverScrollMode(OVER_SCROLL_NEVER);
        actionScroll.addView(actions);
        addView(actionScroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Reply: a long soft field and a round key to send.
        replyBar = new LinearLayout(c);
        replyBar.setOrientation(HORIZONTAL);
        replyBar.setGravity(Gravity.BOTTOM);
        Ui.pad(replyBar, 14, 6, 14, 14);
        input = new EditText(c);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(27));
        input.setTypeface(Ui.regular);
        input.setTextColor(look.text);
        input.setHintTextColor(look.textFaint);
        input.setHint(R.string.hub_reply_hint);
        GradientDrawable field = look.keycap(look.key, 32);
        input.setBackground(field);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        input.setMaxLines(3);
        input.setMinHeight(Ui.u(64));
        input.setGravity(Gravity.CENTER_VERTICAL);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        Ui.pad(input, 26, 12, 26, 12);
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
        replyBar.addView(input, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton send = new KeyButton(c, look, Glyph.SEND_SOLID).round().primary().glyphSize(28);
        send.setContentDescription(c.getString(R.string.send));
        send.setOnClickListener(v -> send());
        LayoutParams sendLp = new LayoutParams(Ui.u(64), Ui.u(64));
        sendLp.leftMargin = Ui.u(10);
        replyBar.addView(send, sendLp);
        addView(replyBar, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        noReply = Ui.label(c, 22, look.textDim, Ui.regular);
        noReply.setText(R.string.hub_no_reply);
        noReply.setGravity(Gravity.CENTER);
        Ui.pad(noReply, 30, 10, 30, 22);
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
        String name = TextUtils.isEmpty(it.title) ? Accounts.label(getContext(), it.pkg) : it.title;
        title.setText(name);
        subtitle.setText(Accounts.label(getContext(), it.pkg));
        avatar.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.getDefault()));
        avatar.setBackground(look.keycap(look.avatar(it.conv != null ? it.conv : name), 28));
        input.setText("");
        reload();
        if (replyBar.getVisibility() == VISIBLE) {
            if (focusReply || !isInTouchMode()) input.requestFocus();
        } else if (actions.getChildCount() > 0 && !isInTouchMode()) {
            actions.getChildAt(0).requestFocus();
        }
    }

    @Override
    public void setTranslationX(float x) {
        super.setTranslationX(x);
        host.onConversationMoved(getWidth() > 0 ? x / getWidth() : (x > 0 ? 1f : 0f));
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (visibility != VISIBLE) host.onConversationMoved(1f);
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
                KeyButton b = new KeyButton(c, look, null).label(a.title.toString());
                b.setOnClickListener(v -> {
                    if (!Replies.fire(c, a.actionIntent)) {
                        Toast.makeText(c, R.string.hub_action_failed, Toast.LENGTH_SHORT).show();
                    }
                });
                int width = Math.round(Ui.uf(23) * 0.56f * a.title.length()) + Ui.u(56);
                LayoutParams lp = new LayoutParams(width, Ui.u(58));
                lp.setMargins(0, 0, Ui.u(8), 0);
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
            Haptics.done(input);
            input.setText("");
            reload();
        } else {
            Haptics.refuse(input);
            Toast.makeText(getContext(), R.string.hub_reply_failed, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Messages as bubbles. A run of messages from the same side sits close together; the name is
     * shown once above a run when it is not the same person as the chat's title, the time once
     * below it.
     */
    private final class Bubbles extends BaseAdapter {
        private List<HubItem.Msg> msgs = new ArrayList<>();
        private HubItem shownFor;

        void set(List<HubItem.Msg> list) {
            // One more message in the conversation that is open: its bubble swells into place.
            final boolean grew = item == shownFor && list.size() == msgs.size() + 1 && !msgs.isEmpty();
            shownFor = item;
            msgs = list;
            notifyDataSetChanged();
            final ListView lv = ConversationView.this.list;
            lv.post(() -> {
                lv.setSelection(Math.max(0, msgs.size() - 1));
                if (!grew || !Motion.on()) return;
                Motion.beforeDraw(lv, () -> {
                    View row = lv.getChildAt(lv.getChildCount() - 1);
                    if (row == null || msgs.isEmpty()) return;
                    boolean out = msgs.get(msgs.size() - 1).outgoing;
                    row.setPivotX(out ? row.getWidth() : 0);
                    row.setPivotY(row.getHeight());
                    row.setScaleX(0.6f);
                    row.setScaleY(0.6f);
                    row.setAlpha(0f);
                    row.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(Motion.SETTLE)
                            .setInterpolator(Motion.SPRING).start();
                });
            });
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

        private boolean sameSide(HubItem.Msg a, HubItem.Msg b) {
            return a.outgoing == b.outgoing && TextUtils.equals(a.sender, b.sender);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Context c = parent.getContext();
            LinearLayout row = (LinearLayout) convertView;
            TextView who;
            TextView body;
            TextView meta;
            if (row == null) {
                row = new LinearLayout(c);
                row.setOrientation(VERTICAL);
                who = Ui.line(c, 20, look.textDim, Ui.semibold);
                Ui.pad(who, 14, 0, 14, 5);
                body = Ui.label(c, 26, look.text, Ui.regular);
                body.setLineSpacing(Ui.uf(3), 1f);
                Ui.pad(body, 22, 13, 22, 14);
                body.setMaxWidth(Math.round(Ui.screenW * 0.76f));
                meta = Ui.line(c, 19, look.textFaint, Ui.regular);
                Ui.pad(meta, 14, 5, 14, 0);
                row.addView(who, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
                row.addView(body, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
                row.addView(meta, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            } else {
                who = (TextView) row.getChildAt(0);
                body = (TextView) row.getChildAt(1);
                meta = (TextView) row.getChildAt(2);
            }
            // A row taken up again starts as it stands, whatever it was doing when it left.
            row.animate().cancel();
            row.setScaleX(1f);
            row.setScaleY(1f);
            row.setAlpha(1f);
            HubItem.Msg m = msgs.get(position);
            boolean first = position == 0 || !sameSide(msgs.get(position - 1), m);
            boolean lastOfRun = position == msgs.size() - 1 || !sameSide(msgs.get(position + 1), m);
            row.setGravity(m.outgoing ? Gravity.END : Gravity.START);
            row.setPadding(Ui.u(16), Ui.u(first ? 12 : 3), Ui.u(16), 0);

            boolean named = first && !m.outgoing && !TextUtils.isEmpty(m.sender)
                    && item != null && !TextUtils.equals(m.sender, item.title);
            who.setVisibility(named ? VISIBLE : GONE);
            who.setText(m.sender);

            body.setText(m.text);
            body.setTextColor(m.outgoing ? look.onAccent : look.text);
            // Wide corners, with the one nearest the speaker tightened on the last bubble of a run.
            float big = Ui.uf(26);
            float small = Ui.uf(8);
            GradientDrawable bubble = new GradientDrawable();
            bubble.setColor(m.outgoing ? look.accentFill : look.surface);
            float bl = !m.outgoing && lastOfRun ? small : big;
            float br = m.outgoing && lastOfRun ? small : big;
            bubble.setCornerRadii(new float[] {big, big, big, big, br, br, bl, bl});
            if (!m.outgoing && !look.dark) bubble.setStroke(Math.max(1, Ui.u(1.5f)), look.line);
            body.setBackground(bubble);

            String when = m.time > 0 ? DateUtils.formatDateTime(c, m.time,
                    DateUtils.FORMAT_SHOW_TIME | (DateUtils.isToday(m.time) ? 0 : DateUtils.FORMAT_SHOW_DATE
                            | DateUtils.FORMAT_ABBREV_MONTH)) : "";
            meta.setVisibility(lastOfRun && !when.isEmpty() ? VISIBLE : GONE);
            meta.setText(when);
            return row;
        }
    }
}
