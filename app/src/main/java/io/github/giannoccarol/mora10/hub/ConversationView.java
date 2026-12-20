/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.SwipeAway;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * One Hub entry opened. A conversation shows as bubbles ({@link Bubbles}); a letter or a plain
 * notification as a page with its subject, its picture and all of its words. Under it are the
 * notification's own actions and, when the entry can be answered, the {@link ReplyBar}.
 */
public final class ConversationView extends LinearLayout implements Bubbles.Host, ReplyBar.Host {
    public interface Host {
        void closeConversation();

        /** How far the conversation is from covering the list: 1 away to the right, 0 over it. */
        void onConversationMoved(float away);

        void openInApp(HubItem item);

        /** The key with the three dots: what can be done with the entry. */
        void conversationMenu(HubItem item);

        /** A message held: what can be done with its words. */
        void bubbleMenu(HubItem item, HubItem.Msg m);

        /** The name or the picture at the top was touched: who this is, and how to reach them. */
        void personCard(HubItem item);

        /** Call a number, or write it a text message. */
        void reach(String number, boolean call);

        /** A text message is about to be sent and the phone has not been allowed to yet. */
        void askToSend();
    }

    private final HubStore store;
    private final Host host;
    private final Look look;
    private final FaceView face;
    private final TextView title;
    private final TextView subtitle;
    private final ListView list;
    private final Bubbles adapter;
    private final ScrollView letter;
    private final TextView letterSubject;
    private final TextView letterMeta;
    private final ImageView letterPicture;
    private final TextView letterBody;
    private final LinearLayout actions;
    private final HorizontalScrollView actionScroll;
    private final KeyButton readKey;
    private final ReplyBar replyBar;
    private final TextView noReply;
    private final SwipeAway swipe;
    private final Runnable pictureArrived = this::showLetterPicture;
    private boolean below;
    private HubItem item;
    /** Messages that came in after this are marked as new; fixed when the entry is opened. */
    private long newAfter;
    /** The time of a message to bring into view once, for an entry opened from a search. */
    private long at;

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

        // Header: back, who it is, what can be done, open in the app.
        LinearLayout header = new LinearLayout(c);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(header, 14, 0, 14, 0);
        KeyButton back = new KeyButton(c, look, Glyph.BACK).round();
        back.setContentDescription(c.getString(R.string.back));
        back.setOnClickListener(v -> host.closeConversation());
        header.addView(back, new LayoutParams(Ui.u(60), Ui.u(60)));
        face = new FaceView(c, look);
        LayoutParams avlp = new LayoutParams(Ui.u(56), Ui.u(56));
        avlp.setMargins(Ui.u(14), 0, Ui.u(14), 0);
        header.addView(face, avlp);
        LinearLayout names = new LinearLayout(c);
        names.setOrientation(VERTICAL);
        title = Ui.line(c, 29, look.text, Ui.semibold);
        subtitle = Ui.line(c, 21, look.textDim, Ui.regular);
        names.addView(title);
        names.addView(subtitle);
        header.addView(names, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        face.setOnClickListener(v -> host.personCard(item));
        names.setOnClickListener(v -> host.personCard(item));
        // What the app lets be done to mark the entry as read: a key here, among what can be done
        // with the conversation, and not a key of words over the answers, where it looked like one.
        readKey = new KeyButton(c, look, Glyph.TIDY).round().bare();
        readKey.setContentDescription(c.getString(R.string.hub_mark_read));
        readKey.setVisibility(GONE);
        header.addView(readKey, new LayoutParams(Ui.u(60), Ui.u(60)));
        KeyButton more = new KeyButton(c, look, Glyph.MORE).round().bare();
        more.setContentDescription(c.getString(R.string.more));
        more.setOnClickListener(v -> host.conversationMenu(item));
        header.addView(more, new LayoutParams(Ui.u(60), Ui.u(60)));
        KeyButton open = new KeyButton(c, look, Glyph.OPEN).round().glyphSize(28);
        open.setContentDescription(c.getString(R.string.open_in_app));
        open.setOnClickListener(v -> host.openInApp(item));
        LayoutParams olp = new LayoutParams(Ui.u(60), Ui.u(60));
        olp.leftMargin = Ui.u(4);
        header.addView(open, olp);
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(92)));

        list = new ListView(c);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setStackFromBottom(true);
        list.setTranscriptMode(ListView.TRANSCRIPT_MODE_NORMAL);
        list.setCacheColorHint(0);
        list.setVerticalScrollBarEnabled(false);
        list.setOverScrollMode(OVER_SCROLL_NEVER);
        adapter = new Bubbles(look, list, this);
        list.setAdapter(adapter);
        list.setFocusable(false);
        list.setPadding(0, Ui.u(8), 0, Ui.u(8));
        list.setClipToPadding(false);
        addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        // A letter or a notification: its subject, where and when it arrived, its picture, its words.
        letter = new ScrollView(c);
        letter.setVerticalScrollBarEnabled(false);
        letter.setOverScrollMode(OVER_SCROLL_NEVER);
        letter.setFillViewport(true);
        LinearLayout page = new LinearLayout(c);
        page.setOrientation(VERTICAL);
        Ui.pad(page, 30, 10, 30, 20);
        letterSubject = Ui.label(c, 32, look.text, Ui.semibold);
        letterSubject.setLineSpacing(Ui.uf(2), 1f);
        page.addView(letterSubject, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        letterMeta = Ui.label(c, 21, look.textFaint, Ui.regular);
        Ui.pad(letterMeta, 0, 6, 0, 16);
        page.addView(letterMeta, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        letterPicture = new ImageView(c);
        letterPicture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        letterPicture.setClipToOutline(true);
        letterPicture.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Ui.uf(Look.R_KEY));
            }
        });
        letterPicture.setOnClickListener(v -> host.openInApp(item));
        LayoutParams lplp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.u(300));
        lplp.bottomMargin = Ui.u(18);
        page.addView(letterPicture, lplp);
        letterBody = Ui.label(c, 27, look.text, Ui.regular);
        letterBody.setLineSpacing(Ui.uf(6), 1f);
        letterBody.setAutoLinkMask(Linkify.WEB_URLS | Linkify.EMAIL_ADDRESSES | Linkify.PHONE_NUMBERS);
        letterBody.setLinkTextColor(look.accent);
        letterBody.setTextIsSelectable(true);
        page.addView(letterBody, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        letter.addView(page, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        letter.setVisibility(GONE);
        addView(letter, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        actions = new LinearLayout(c);
        actions.setOrientation(HORIZONTAL);
        Ui.pad(actions, 14, 6, 14, 6);
        actionScroll = new HorizontalScrollView(c);
        actionScroll.setHorizontalScrollBarEnabled(false);
        actionScroll.setOverScrollMode(OVER_SCROLL_NEVER);
        actionScroll.addView(actions);
        addView(actionScroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        replyBar = new ReplyBar(c, look, store, this);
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
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        store.pictures().addListener(pictureArrived);
    }

    @Override
    protected void onDetachedFromWindow() {
        store.pictures().removeListener(pictureArrived);
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            // The rows of keys under the messages scroll sideways themselves.
            below = e.getY() >= (actionScroll.getVisibility() == VISIBLE ? actionScroll.getTop()
                    : replyBar.getVisibility() == VISIBLE ? replyBar.getTop() : getHeight());
        }
        return !below && swipe.intercept(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!below && swipe.touch(e)) return true;
        return super.onTouchEvent(e);
    }

    public boolean typing() {
        return replyBar.typing();
    }

    /** The conversation is being left: what was typed and not sent is kept. */
    public void leaving() {
        replyBar.keepDraft();
    }

    /**
     * Opens an entry.
     *
     * @param time the time of a message to bring into view (an entry found by a search), or 0
     */
    public void show(HubItem it, boolean focusReply, long time) {
        item = it;
        newAfter = it.unread ? it.seen : 0;
        at = time;
        String name = TextUtils.isEmpty(it.title) ? Accounts.label(getContext(), it.pkg) : it.title;
        title.setText(name);
        String app = Accounts.label(getContext(), it.pkg);
        subtitle.setText(it.sub != null && it.conv != null ? app + " · " + it.sub : app);
        face.set(it.kind == HubItem.KIND_NOTIFICATION ? null : it.face, it.conv != null ? it.conv : name, name);
        reload();
        if (replyBar.canReply()) {
            if (focusReply || !isInTouchMode()) replyBar.focus();
        } else if (!isInTouchMode()) {
            if (actions.getChildCount() > 0) actions.getChildAt(0).requestFocus();
            else replyBar.focusFirstChip();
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

    /** Re-reads the entry after the Hub changed. */
    public void reload() {
        if (item == null) return;
        final HubItem it = item;
        if (it.conv != null) {
            letter.setVisibility(GONE);
            list.setVisibility(VISIBLE);
            store.loadMessages(it.conv, messages -> {
                if (item != it) return;
                adapter.set(it, messages.isEmpty() ? single(it) : messages, newAfter, at);
                at = 0;
                HubItem.Msg in = adapter.newestIncoming();
                bindReply(in == null ? null : in.text);
            });
        } else {
            list.setVisibility(GONE);
            letter.setVisibility(VISIBLE);
            bindLetter(it);
            bindReply(it.text);
        }
        bindActions();
    }

    private static List<HubItem.Msg> single(HubItem it) {
        ArrayList<HubItem.Msg> one = new ArrayList<>();
        HubItem.Msg m = new HubItem.Msg();
        m.sender = it.title;
        m.text = it.text;
        m.time = it.time;
        m.pic = it.pic;
        one.add(m);
        return one;
    }

    private void bindLetter(HubItem it) {
        Context c = getContext();
        String text = it.text == null ? "" : it.text;
        String subject = null;
        // A letter's notification opens with its subject on a line of its own.
        int br = text.indexOf('\n');
        if (it.kind == HubItem.KIND_EMAIL && br > 0 && br < 160) {
            subject = text.substring(0, br).trim();
            text = text.substring(br + 1).trim();
        }
        letterSubject.setVisibility(subject == null ? GONE : VISIBLE);
        letterSubject.setText(subject);
        String when = DateUtils.formatDateTime(c, it.time, DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_SHOW_DATE
                | DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_ALL);
        letterMeta.setText(it.sub == null ? when : it.sub + " · " + when);
        letterBody.setText(text);
        showLetterPicture();
    }

    private void showLetterPicture() {
        if (item == null || item.conv != null || item.pic == null) {
            letterPicture.setVisibility(GONE);
            return;
        }
        Bitmap b = store.pictures().get(item.pic);
        letterPicture.setVisibility(VISIBLE);
        letterPicture.setImageBitmap(b);
        letterPicture.setBackgroundColor(b == null ? look.surface : 0);
        if (b != null && getWidth() > 0) {
            int w = getWidth() - Ui.u(60);
            int h = Math.min(Ui.u(420), Math.round(w * b.getHeight() / (float) b.getWidth()));
            if (letterPicture.getLayoutParams().height != h) {
                letterPicture.getLayoutParams().height = h;
                letterPicture.requestLayout();
            }
        }
    }

    private void bindReply(String newest) {
        boolean can = store.canReply(item);
        replyBar.show(item, can, newest);
        boolean chat = item.kind == HubItem.KIND_MESSAGE || item.kind == HubItem.KIND_EMAIL
                || item.kind == HubItem.KIND_SOCIAL;
        noReply.setVisibility(!can && chat ? VISIBLE : GONE);
    }

    private void bindActions() {
        boolean focusedAction = actions.hasFocus();
        actions.removeAllViews();
        final Context c = getContext();
        StatusBarNotification sbn = store.lastFor(item);
        final Notification.Action read = sbn == null ? null : Replies.findMarkRead(sbn.getNotification());
        // Only while the notification is there: once the app has taken it away the key has nothing to do.
        readKey.setVisibility(read != null && item.active ? VISIBLE : GONE);
        readKey.setOnClickListener(read == null ? null : v -> {
            if (Replies.fire(c, read.actionIntent)) {
                io.github.giannoccarol.mora10.Haptics.done(v);
            } else {
                Toast.makeText(c, R.string.hub_action_failed, Toast.LENGTH_SHORT).show();
            }
        });
        if (sbn != null && sbn.getNotification().actions != null) {
            for (final Notification.Action a : sbn.getNotification().actions) {
                if (a == null || a.actionIntent == null || a.title == null) continue;
                if (a.getRemoteInputs() != null && a.getRemoteInputs().length > 0) continue;
                // Marking as read has its key in the header.
                if (a == read) continue;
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
        // A call or a text message is the phone's own record: its keys are to call and to write.
        if (item.source != HubItem.SRC_NOTIFICATION && item.person != null && item.person.startsWith("tel:")) {
            final String number = item.person.substring(4);
            String[] labels = {c.getString(R.string.hub_card_call), c.getString(R.string.hub_card_text)};
            for (int i = 0; i < (item.source == HubItem.SRC_SMS ? 1 : 2); i++) {
                final boolean call = i == 0;
                KeyButton b = new KeyButton(c, look, call ? Glyph.PHONE : Glyph.SMS).label(labels[i]);
                b.setOnClickListener(v -> host.reach(number, call));
                LayoutParams lp = new LayoutParams(Math.round(Ui.uf(23) * 0.56f * labels[i].length()) + Ui.u(96), Ui.u(58));
                lp.setMargins(0, 0, Ui.u(8), 0);
                actions.addView(b, lp);
            }
        }
        actionScroll.setVisibility(actions.getChildCount() > 0 ? VISIBLE : GONE);
        if (focusedAction && actions.getChildCount() > 0) actions.getChildAt(0).requestFocus();
    }

    @Override
    public void sent() {
        reload();
    }

    @Override
    public void askToSend() {
        host.askToSend();
    }

    @Override
    public void bubbleMenu(HubItem.Msg m) {
        if (item != null) host.bubbleMenu(item, m);
    }

    @Override
    public void openPicture(HubItem.Msg m) {
        if (item != null) host.openInApp(item);
    }

    /** The words of the entry that a menu key pressed here is about: the newest message, or the letter. */
    public HubItem.Msg newest() {
        if (item == null) return null;
        if (item.conv != null) return adapter.newest();
        return single(item).get(0);
    }
}
