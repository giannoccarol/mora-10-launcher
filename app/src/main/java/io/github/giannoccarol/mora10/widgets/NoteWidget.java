/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.widgets;

import android.content.Context;
import android.graphics.Canvas;
import android.text.InputType;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.widget.EditText;

import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Sheet;
import io.github.giannoccarol.mora10.Ui;

/** A few words to keep in sight. A touch changes them; they stay on the phone, with the page. */
final class NoteWidget extends MoraWidget {
    private final TextPaint tp = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private StaticLayout layout;
    private String laidOut;
    private int laidWidth;

    NoteWidget(final HomeActivity home, Look look, WidgetModel.Item item) {
        super(home, look, item);
        setContentDescription(home.getString(R.string.widget_note));
    }

    private Runnable edit;

    @Override
    public Runnable settings(final Context c, final Runnable changed) {
        edit = () -> {
            Sheet s = new Sheet(c, c.getString(R.string.widget_note));
            final Sheet.Typed done = text -> {
                item.conf = text;
                changed.run();
                invalidate();
            };
            final EditText field = s.field(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
                    c.getString(R.string.widget_note_hint), done);
            field.setText(item.conf);
            field.setSelection(item.conf.length());
            s.key(c.getString(R.string.set_hub_quick_save), true, false, () -> done.onTyped(field.getText().toString().trim()));
            s.show();
        };
        setOnClickListener(v -> edit.run());
        return edit;
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        boolean empty = TextUtils.isEmpty(item.conf);
        String text = empty ? getContext().getString(R.string.widget_note_hint) : item.conf;
        int room = w - Ui.u(52);
        if (layout == null || !text.equals(laidOut) || room != laidWidth) {
            tp.setTypeface(Ui.regular);
            tp.setTextSize(Ui.uf(28));
            laidOut = text;
            laidWidth = room;
            layout = StaticLayout.Builder.obtain(text, 0, text.length(), tp, Math.max(1, room))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(Ui.uf(4), 1f)
                    .setMaxLines(Math.max(1, (int) ((h - Ui.uf(40)) / Ui.uf(38))))
                    .setEllipsize(TextUtils.TruncateAt.END).build();
        }
        tp.setColor(empty ? look.textFaint : look.text);
        c.save();
        c.translate(Ui.uf(26), Math.max(Ui.uf(18), (h - layout.getHeight()) / 2f));
        layout.draw(c);
        c.restore();
    }
}
