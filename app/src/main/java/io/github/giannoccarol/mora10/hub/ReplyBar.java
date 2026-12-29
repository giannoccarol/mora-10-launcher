/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Answering an entry: ready words (the answers the app and Android suggest, the user's own quick
 * replies), a long soft field and a round key to send. The ready words are drawn as bubbles of
 * one's own that have not been sent yet, at the right where one's messages go, each with the mark
 * of sending: a touch sends them as they are, a held one puts them in the field to be added to. A
 * code found in the last message has a key before them, to copy it. What is typed and not sent
 * is kept as a draft and found again the next time.
 */
final class ReplyBar extends LinearLayout {
    interface Host {
        /** The text went to the app. */
        void sent();

        /** A text message cannot be sent until the user allows the phone to. */
        void askToSend();
    }

    private final Look look;
    private final HubStore store;
    private final Host host;
    private final Flow words;
    private final LinearLayout row;
    /** When ready words were last sent, so that a second touch on the same place does not send them twice. */
    private long sentAt;
    private final EditText input;
    private final Runnable saveDraft = this::keepDraft;
    private HubItem item;
    private boolean binding;

    ReplyBar(Context c, Look look, HubStore store, Host host) {
        super(c);
        this.look = look;
        this.store = store;
        this.host = host;
        setOrientation(VERTICAL);

        words = new Flow(c);
        Ui.pad(words, 14, 4, 14, 4);
        addView(words, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        Ui.pad(row, 14, 6, 14, 14);
        input = new EditText(c);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(27));
        input.setTypeface(Ui.regular);
        input.setTextColor(look.text);
        input.setHintTextColor(look.textFaint);
        look.mark(input);
        input.setHint(R.string.hub_reply_hint);
        input.setBackground(look.keycap(look.key, Look.R_KEY));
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
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (binding) return;
                removeCallbacks(saveDraft);
                postDelayed(saveDraft, 600);
            }
        });
        row.addView(input, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        KeyButton send = new KeyButton(c, look, Glyph.SEND_SOLID).round().primary().glyphSize(28);
        send.setContentDescription(c.getString(R.string.send));
        send.setOnClickListener(v -> send());
        LayoutParams sendLp = new LayoutParams(Ui.u(64), Ui.u(64));
        sendLp.leftMargin = Ui.u(10);
        row.addView(send, sendLp);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    boolean typing() {
        return input.hasFocus();
    }

    boolean canReply() {
        return row.getVisibility() == VISIBLE;
    }

    void focus() {
        input.requestFocus();
    }

    boolean focusFirstChip() {
        if (words.getChildCount() == 0) return false;
        words.getChildAt(0).requestFocus();
        return true;
    }

    /**
     * Sets the bar for an entry.
     *
     * @param canReply the entry can be answered from here
     * @param newest the words of the newest message from the other side, looked through for a code
     */
    void show(HubItem it, boolean canReply, String newest) {
        boolean other = item != it;
        if (other) keepDraft();
        item = it;
        row.setVisibility(canReply ? VISIBLE : GONE);
        if (other) {
            binding = true;
            String draft = canReply ? store.draftFor(it) : "";
            input.setText(draft);
            input.setSelection(draft.length());
            binding = false;
        }
        buildChips(canReply, newest);
        setVisibility(canReply || words.getChildCount() > 0 ? VISIBLE : GONE);
    }

    /** Writes down what is in the field, for when the conversation is left with words unsent. */
    void keepDraft() {
        removeCallbacks(saveDraft);
        if (item != null && row.getVisibility() == VISIBLE) store.setDraft(item, input.getText().toString().trim());
    }

    private void buildChips(boolean canReply, String newest) {
        boolean focused = words.hasFocus();
        words.removeAllViews();
        final Context c = getContext();
        final String code = Codes.find(newest);
        if (code != null) {
            // Not words to send: a key, as the other keys are.
            String label = c.getString(R.string.hub_copy_code, code);
            KeyButton b = new KeyButton(c, look, null).label(label).primary();
            b.setContentDescription(label);
            b.setOnClickListener(v -> copy(c, code, true));
            words.addView(b, new ViewGroup.LayoutParams(Math.round(Ui.uf(23) * 0.56f * label.length()) + Ui.u(52), Ui.u(54)));
        }
        if (canReply && item != null) {
            ArrayList<String> said = new ArrayList<>();
            List<CharSequence> offered = store.suggestionsFor(item);
            for (int i = 0; i < offered.size() && said.size() < 4; i++) {
                String s = String.valueOf(offered.get(i)).trim();
                if (!s.isEmpty() && !said.contains(s)) said.add(s);
            }
            for (String q : store.quickReplies()) {
                if (said.size() >= 9) break;
                if (!said.contains(q)) said.add(q);
            }
            for (final String s : said) {
                Ghost g = new Ghost(c, s);
                g.setOnClickListener(v -> sendWords(s));
                g.setOnLongClickListener(v -> {
                    // Held, the words go in the field instead, to be added to before they are sent.
                    Haptics.hold(v);
                    input.setText(s);
                    input.setSelection(s.length());
                    input.requestFocus();
                    return true;
                });
                words.addView(g, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.u(54)));
            }
        }
        words.setVisibility(words.getChildCount() > 0 ? VISIBLE : GONE);
        if (focused && words.getChildCount() > 0) words.getChildAt(0).requestFocus();
    }

    static void copy(Context c, String text, boolean secret) {
        io.github.giannoccarol.mora10.Clip.copy(c, text, secret);
    }

    /** Sends ready words as they are; what is being written in the field stays there. */
    private void sendWords(String text) {
        if (item == null) return;
        long now = SystemClock.uptimeMillis();
        if (now - sentAt < 900) return;
        if (store.replyNeedsPermission(item)) {
            host.askToSend();
            return;
        }
        if (store.reply(item, text)) {
            sentAt = now;
            Haptics.done(words);
            host.sent();
        } else {
            Haptics.refuse(words);
            Toast.makeText(getContext(), R.string.hub_reply_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void send() {
        String text = input.getText().toString().trim();
        if (text.isEmpty() || item == null) return;
        if (store.replyNeedsPermission(item)) {
            host.askToSend();
            return;
        }
        if (store.reply(item, text)) {
            Haptics.done(input);
            removeCallbacks(saveDraft);
            binding = true;
            input.setText("");
            binding = false;
            store.setDraft(item, "");
            host.sent();
        } else {
            Haptics.refuse(input);
            Toast.makeText(getContext(), R.string.hub_reply_failed, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Ready words as a bubble of one's own not sent yet: an outline in the accent with the small
     * corner where a sent bubble has it, and the mark of sending at its end. Under the finger or
     * the trackpad it fills, as a key does.
     */
    private final class Ghost extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path shape = new Path();
        private final Path scratch = new Path();
        private final RectF rect = new RectF();
        private final Motion.Level press = Motion.Level.press(this);
        private final Motion.Level glow = Motion.Level.press(this);
        private final String shown;

        Ghost(Context c, String text) {
            super(c);
            shown = text.length() > 34 ? text.substring(0, 33) + "…" : text;
            setContentDescription(text);
            setClickable(true);
            setFocusable(true);
            // It shows the focus itself: none of Android's own grey rectangle over it.
            setDefaultFocusHighlightEnabled(false);
            tp.setTypeface(Ui.semibold);
            tp.setTextSize(Ui.uf(23));
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int w = Math.round(tp.measureText(shown)) + Ui.u(22 + 10 + 24 + 16);
            setMeasuredDimension(w, getDefaultSize(Ui.u(54), heightSpec));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            float in = Ui.uf(1);
            float r = Math.min(Ui.uf(Look.R_KEY), h / 2f);
            float small = Ui.uf(8);
            rect.set(in, in, w - in, h - in);
            shape.rewind();
            shape.addRoundRect(rect, new float[] {r, r, r, r, small, small, r, r}, Path.Direction.CW);
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            press.set(isPressed());
            glow.set(isPressed() || isFocused());
            invalidate();
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            if ((keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) && !event.isCanceled()) {
                performClick();
                return true;
            }
            return super.onKeyUp(keyCode, event);
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            float lit = Math.max(0f, Math.min(1f, glow.get()));
            float sink = 1f - 0.045f * press.get();
            c.save();
            c.scale(sink, sink, w / 2f, h / 2f);
            if (lit > 0f) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Ui.withAlpha(look.accentFill, lit));
                c.drawPath(shape, paint);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.uf(2));
            paint.setColor(Ui.blend(look.accent, look.accentLine, lit));
            c.drawPath(shape, paint);
            int ink = Ui.blend(look.accent, look.onAccent, lit);
            tp.setColor(ink);
            c.drawText(shown, Ui.uf(22), h / 2f + Ui.uf(8), tp);
            float g = Ui.uf(24);
            paint.setColor(ink);
            Glyph.draw(c, Glyph.SEND, w - Ui.uf(16) - g, (h - g) / 2f, g, paint, 1.9f, scratch);
            paint.setStyle(Paint.Style.FILL);
            c.restore();
        }
    }

    /**
     * Lays its children out in lines that end at the right, where one's own messages go. No more
     * than two lines: what would make a third is left out.
     */
    private static final class Flow extends ViewGroup {
        private static final int LINES = 2;
        private final int gap = Ui.u(8);
        /** The line each child is on, as found when measuring. */
        private int[] lineOf = new int[0];

        Flow(Context c) {
            super(c);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int room = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
            int n = getChildCount();
            if (lineOf.length != n) lineOf = new int[n];
            int line = 0;
            int x = 0;
            int lineH = 0;
            int height = 0;
            for (int i = 0; i < n; i++) {
                View v = getChildAt(i);
                measureChild(v, MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST), heightSpec);
                int w = Math.min(room, v.getMeasuredWidth());
                if (x > 0 && x + gap + w > room) {
                    line++;
                    height += lineH + gap;
                    x = 0;
                    lineH = 0;
                }
                lineOf[i] = line;
                if (line >= LINES) continue;
                x += (x > 0 ? gap : 0) + w;
                lineH = Math.max(lineH, v.getMeasuredHeight());
            }
            height += lineH;
            // A line begun past the last one allowed added its gap and nothing else.
            if (line >= LINES) height -= gap;
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), n == 0 ? 0 : height + getPaddingTop() + getPaddingBottom());
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int room = r - l - getPaddingLeft() - getPaddingRight();
            int n = getChildCount();
            int y = getPaddingTop();
            int i = 0;
            while (i < n) {
                int line = lineOf[i];
                int end = i;
                int width = 0;
                int lineH = 0;
                while (end < n && lineOf[end] == line) {
                    View v = getChildAt(end);
                    width += (end > i ? gap : 0) + Math.min(room, v.getMeasuredWidth());
                    lineH = Math.max(lineH, v.getMeasuredHeight());
                    end++;
                }
                int x = getPaddingLeft() + room - width;
                for (int k = i; k < end; k++) {
                    View v = getChildAt(k);
                    int w = Math.min(room, v.getMeasuredWidth());
                    if (line >= LINES) {
                        // Left out: no place, and the trackpad does not stop on it.
                        v.layout(0, 0, 0, 0);
                        v.setFocusable(false);
                    } else {
                        v.layout(x, y, x + w, y + v.getMeasuredHeight());
                        x += w + gap;
                    }
                }
                if (line < LINES) y += lineH + gap;
                i = end;
            }
        }
    }
}
