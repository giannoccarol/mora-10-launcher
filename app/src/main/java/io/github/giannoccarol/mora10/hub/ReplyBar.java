/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.PersistableBundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Toast;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Haptics;
import io.github.giannoccarol.mora10.KeyButton;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Answering an entry: a row of ready words (a code to copy, the answers the app and Android
 * suggest, the user's own quick replies), a long soft field and a round key to send. What is
 * typed and not sent is kept as a draft and found again the next time.
 */
final class ReplyBar extends LinearLayout {
    interface Host {
        /** The text went to the app. */
        void sent();
    }

    private final Look look;
    private final HubStore store;
    private final Host host;
    private final HorizontalScrollView chipScroll;
    private final LinearLayout chips;
    private final LinearLayout row;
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

        chips = new LinearLayout(c);
        chips.setOrientation(HORIZONTAL);
        Ui.pad(chips, 14, 4, 14, 4);
        chipScroll = new HorizontalScrollView(c);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setOverScrollMode(OVER_SCROLL_NEVER);
        chipScroll.addView(chips);
        addView(chipScroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        Ui.pad(row, 14, 6, 14, 14);
        input = new EditText(c);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.uf(27));
        input.setTypeface(Ui.regular);
        input.setTextColor(look.text);
        input.setHintTextColor(look.textFaint);
        input.setHint(R.string.hub_reply_hint);
        input.setBackground(look.keycap(look.key, 32));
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
        if (chips.getChildCount() == 0) return false;
        chips.getChildAt(0).requestFocus();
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
        setVisibility(canReply || chips.getChildCount() > 0 ? VISIBLE : GONE);
    }

    /** Writes down what is in the field, for when the conversation is left with words unsent. */
    void keepDraft() {
        removeCallbacks(saveDraft);
        if (item != null && row.getVisibility() == VISIBLE) store.setDraft(item, input.getText().toString().trim());
    }

    private void buildChips(boolean canReply, String newest) {
        boolean focused = chips.hasFocus();
        chips.removeAllViews();
        final Context c = getContext();
        final String code = Codes.find(newest);
        if (code != null) {
            chip(c.getString(R.string.hub_copy_code, code), true, () -> copy(c, code, true));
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
                chip(s, false, () -> {
                    // The words go in the field, to be sent as they are or added to.
                    input.setText(s);
                    input.setSelection(s.length());
                    input.requestFocus();
                });
            }
        }
        chipScroll.setVisibility(chips.getChildCount() > 0 ? VISIBLE : GONE);
        if (focused && chips.getChildCount() > 0) chips.getChildAt(0).requestFocus();
    }

    private void chip(String label, boolean main, Runnable run) {
        Context c = getContext();
        String shown = label.length() > 34 ? label.substring(0, 33) + "…" : label;
        KeyButton b = new KeyButton(c, look, null).label(shown);
        if (main) b.primary();
        b.setContentDescription(label);
        b.setOnClickListener(v -> run.run());
        int width = Math.round(Ui.uf(23) * 0.56f * shown.length()) + Ui.u(52);
        LayoutParams lp = new LayoutParams(width, Ui.u(54));
        lp.setMargins(0, 0, Ui.u(8), 0);
        chips.addView(b, lp);
    }

    /** Puts text on the clipboard; a code is marked as something not to be shown around. */
    static void copy(Context c, String text, boolean secret) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) return;
        ClipData clip = ClipData.newPlainText("", text);
        if (secret) {
            PersistableBundle extras = new PersistableBundle();
            // ClipDescription.EXTRA_IS_SENSITIVE, by name: the ROM build is compiled against Android 11.
            extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
            clip.getDescription().setExtras(extras);
        }
        try {
            cm.setPrimaryClip(clip);
        } catch (RuntimeException e) {
            return;
        }
        // From Android 13 the system shows what was copied itself.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(c, R.string.hub_copied, Toast.LENGTH_SHORT).show();
    }

    private void send() {
        String text = input.getText().toString().trim();
        if (text.isEmpty() || item == null) return;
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
}
