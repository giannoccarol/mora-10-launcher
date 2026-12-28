/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * What a page shows when it has nothing to show: a picture, a few words and, when something can
 * be done about it, one key. The picture gives way first where there is little room (a square
 * screen, a keyboard on screen).
 */
public final class EmptyState extends LinearLayout {
    private final Picture picture;
    private final TextView title;
    private final TextView text;
    private final KeyButton key;
    private Runnable action;

    /**
     * @param look the look of the page behind, or null on the wallpaper, where the words are white
     */
    public EmptyState(Context c, Look look) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        Ui.pad(this, 40, 10, 40, 10);
        boolean wall = look == null;
        picture = new Picture(c, Picture.SPOT_INBOX).calm();
        addView(picture, new LayoutParams(Ui.u(310), Ui.u(310)));

        title = Ui.label(c, 33, wall ? 0xFFFFFFFF : look.text, Ui.regular);
        title.setGravity(Gravity.CENTER);
        LayoutParams tlp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.u(2);
        addView(title, tlp);

        text = Ui.label(c, 24, wall ? 0xD9FFFFFF : look.textDim, Ui.regular);
        text.setGravity(Gravity.CENTER);
        text.setLineSpacing(Ui.uf(4), 1f);
        text.setMaxWidth(Ui.u(440));
        LayoutParams xlp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        xlp.topMargin = Ui.u(8);
        addView(text, xlp);
        if (wall) {
            title.setShadowLayer(Ui.uf(5), 0, Ui.uf(1), 0xCC000000);
            text.setShadowLayer(Ui.uf(5), 0, Ui.uf(1), 0xCC000000);
            // Blurred once, not at every step of the page they move with.
            title.setLayerType(LAYER_TYPE_HARDWARE, null);
            text.setLayerType(LAYER_TYPE_HARDWARE, null);
        }

        key = new KeyButton(c, wall ? Look.get(c) : look, null).primary();
        key.setOnClickListener(v -> {
            if (action != null) action.run();
        });
        key.setVisibility(GONE);
        LayoutParams klp = new LayoutParams(Ui.u(320), Ui.u(70));
        klp.topMargin = Ui.u(24);
        addView(key, klp);
    }

    public void set(int[] art, CharSequence heading, CharSequence words) {
        picture.setArt(art);
        title.setText(heading);
        text.setText(words);
        text.setVisibility(words == null || words.length() == 0 ? GONE : VISIBLE);
    }

    /** The one thing to do about it, or null when there is nothing to do. */
    public void action(String label, Runnable run) {
        action = run;
        key.setVisibility(run == null ? GONE : VISIBLE);
        if (run != null) {
            key.label(label);
            key.setContentDescription(label);
            key.invalidate();
        }
    }

    public KeyButton key() {
        return key;
    }

    public boolean hasAction() {
        return key.getVisibility() == VISIBLE;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        // The words and the key take what they need; the picture gets the rest, up to its size,
        // and steps aside when the rest is too little to draw in.
        // Where not even the words have room, on a small screen with large type, the title and
        // the key are what stays.
        LayoutParams plp = (LayoutParams) picture.getLayoutParams();
        int full = Ui.u(310);
        LayoutParams xlp = (LayoutParams) text.getLayoutParams();
        xlp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        xlp.topMargin = Ui.u(8);
        if (MeasureSpec.getMode(heightSpec) != MeasureSpec.UNSPECIFIED) {
            plp.width = 0;
            plp.height = 0;
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int words = getMeasuredHeight();
            int room = MeasureSpec.getSize(heightSpec) - words;
            int side = Math.min(full, room);
            if (side < Ui.u(140)) side = 0;
            plp.width = side;
            plp.height = side;
            if (room < 0 && key.getVisibility() == VISIBLE) {
                xlp.height = 0;
                xlp.topMargin = 0;
            }
        } else {
            plp.width = full;
            plp.height = full;
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
