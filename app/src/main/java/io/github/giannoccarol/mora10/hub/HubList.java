/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * The Hub's entries: newest first, grouped by day, each day one soft-cornered block of rows. It
 * is told which entries to show; what a touch on a row does is up to its host.
 */
final class HubList extends ListView {
    interface Host {
        void open(HubItem it);

        void menu(HubItem it);

        /** The mark that removes an entry, shown while tidying, was touched. */
        void remove(HubItem it);
    }

    private static final int ROW_H = 104;
    private static final int DAY_H = 58;
    private static final int ACTION_W = 82;
    static final int SIDE = 14;

    private final Look look;
    private final Rows adapter = new Rows();
    private final ArrayList<HubItem> visible = new ArrayList<>();
    private final ArrayList<String> headers = new ArrayList<>();
    /** Tidying up: every row shows a mark that removes it at a touch. Off unless asked for. */
    private boolean tidy;
    private float lastTouchX = -1;

    HubList(Context c, Look look, final Host host) {
        super(c);
        this.look = look;
        setDivider(null);
        // Rows draw their own highlight, so that it follows the rounded block.
        setSelector(new ColorDrawable(0));
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setCacheColorHint(0);
        setClipToPadding(false);
        setPadding(0, 0, 0, Ui.u(10));
        setAdapter(adapter);
        setOnItemClickListener((parent, view, position, id) -> {
            final HubItem it = visible.get(position);
            // While tidying, the mark at the right end of a row removes it without opening it.
            // Deleting waits for the touch to finish, so the list is not rebuilt under the finger.
            if (tidy && isInTouchMode() && lastTouchX > getWidth() - Ui.u(SIDE + ACTION_W)) {
                post(() -> host.remove(it));
            } else {
                host.open(it);
            }
        });
        setOnItemLongClickListener((parent, view, position, id) -> {
            host.menu(visible.get(position));
            return true;
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        lastTouchX = e.getX();
        return super.dispatchTouchEvent(e);
    }

    /** The entries in sight, in order. */
    List<HubItem> visible() {
        return visible;
    }

    boolean tidy() {
        return tidy;
    }

    void setTidy(boolean on) {
        if (tidy == on) return;
        tidy = on;
        adapter.notifyDataSetChanged();
    }

    /**
     * Shows these entries. The same list changed moves its rows from where they were; another
     * list altogether (an account, a search) clears in.
     */
    void show(List<HubItem> items, boolean otherList) {
        visible.clear();
        headers.clear();
        long lastDay = -1;
        Calendar cal = Calendar.getInstance();
        for (HubItem it : items) {
            cal.setTimeInMillis(it.time);
            long day = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR);
            headers.add(day != lastDay ? dayLabel(it.time) : null);
            lastDay = day;
            visible.add(it);
        }
        settleRows(otherList);
        adapter.notifyDataSetChanged();
    }

    /** Redraws the rows in sight, for something that changed in how they look and not in what they are. */
    void redraw() {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).invalidate();
    }

    void select(int position) {
        if (visible.isEmpty()) return;
        requestFocus();
        setSelection(Math.max(0, Math.min(visible.size() - 1, position)));
    }

    HubItem selectedItem() {
        Object o = getSelectedItem();
        return o instanceof HubItem ? (HubItem) o : null;
    }

    /**
     * Called before the list is told its content changed: once it is laid out again, every row
     * that stays slides from where it was to where it is, and a row that is new comes in from
     * above. A removed row leaves the others to close over it. Another list altogether (an
     * account, a search) simply clears in.
     */
    private void settleRows(boolean otherList) {
        if (!Motion.on() || !isShown() || getWidth() == 0) return;
        if (otherList) {
            setAlpha(0f);
            animate().alpha(1f).setDuration(Motion.MOVE).setInterpolator(Motion.OUT).start();
            return;
        }
        final java.util.HashMap<String, Integer> before = new java.util.HashMap<>();
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v instanceof ItemRow && ((ItemRow) v).item != null) {
                before.put(same(((ItemRow) v).item), ((ItemRow) v).entryTop() + Math.round(v.getTranslationY()));
            }
        }
        if (before.isEmpty()) return;
        Motion.beforeDraw(this, () -> {
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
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
}
