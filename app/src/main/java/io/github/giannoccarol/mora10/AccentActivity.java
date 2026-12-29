/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Calendar;

/**
 * Where the accent is chosen: a berry whose drupelets are the colours ({@link BerryView}), and
 * under it a strip along which it ripens, from white through the full colour to black. The colour
 * spills over the page from the drupelet that was touched, and a few pieces of the Hub beside the
 * berry show it at work. The berry can also be made of the colours of the wallpaper. What is
 * chosen is kept when the page is left.
 */
public final class AccentActivity extends Activity {
    private static final String KEPT = "kept";
    private static final String DROP = "drop";
    private static final String RIPE = "ripe";
    /** So near to the full colour, to white and to black, the strip stops at them. */
    private static final int CATCH = 6;

    private Look look;
    private Berry.Shape shape;
    private int before;
    /** A colour that is not on the berry, or not yet: of this wallpaper, or of one there was before; 0 for none. */
    private int kept;
    /** The wallpaper's colours, none until they are read, and the berry made of them. */
    private int[] ofWallpaper;
    private boolean wall;
    private int drop;
    private int ripe;

    private Page page;
    private KeyButton back;
    private BerryView berry;
    private Sample sample;
    private SeekBar strip;
    private Band band;
    private Knob knob;
    private Source fromBerry;
    private Source fromWall;

    // The colour on its way from one to the next: the wave, the berry and the samples are one movement.
    private Tints from;
    private Tints to;
    private int[] berryFrom;
    private int[] berryTo;
    private final Motion.Slide spill = new Motion.Slide(this::place);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.init(this);
        look = Look.get(this);
        shape = Berry.shape(this);
        before = Prefs.accent(this);
        int[] at = Berry.find(before, Berry.COLOURS);
        drop = at == null ? Berry.TEN : at[0];
        ripe = at == null ? 0 : at[1];
        kept = at == null ? before : 0;
        if (state != null) {
            kept = state.getInt(KEPT);
            drop = state.getInt(DROP);
            ripe = state.getInt(RIPE);
        }
        setUp();
        show(false);
        // The system may take its time, the first time after a new wallpaper.
        App.IO.execute(() -> {
            final int[] three = Berry.wallpaper(getApplicationContext());
            App.MAIN.post(() -> {
                if (isDestroyed() || three.length == 0) return;
                ofWallpaper = Berry.fromWallpaper(three, shape);
                fromWall.disc(Berry.awake(three));
                ((View) fromWall.getParent()).setVisibility(View.VISIBLE);
                int[] there = kept != 0 ? Berry.find(kept, ofWallpaper) : null;
                if (there == null) return;
                drop = there[0];
                if (there[1] != 0) ripe = there[1];
                from(true, false);
            });
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        // One of the wallpaper's is found again once these have been read.
        out.putInt(KEPT, wall ? full() : kept);
        out.putInt(DROP, drop);
        out.putInt(RIPE, ripe);
    }

    private void setUp() {
        page = new Page(this);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(top, 12, 6, 24, 0);
        back = new KeyButton(this, look, Glyph.BACK).round().bare();
        back.setContentDescription(getString(R.string.back));
        back.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.u(60), Ui.u(60));
        blp.rightMargin = Ui.u(6);
        top.addView(back, blp);
        TextView title = Ui.line(this, 44, look.text, Ui.light);
        title.setText(R.string.set_accent);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout sources = new LinearLayout(this);
        sources.setBackground(look.keycap(look.key, 28));
        Ui.pad(sources, 5, 5, 5, 5);
        fromBerry = new Source(this, look, getString(R.string.accent_berry));
        fromBerry.setOnClickListener(v -> from(false, true));
        sources.addView(fromBerry);
        fromWall = new Source(this, look, getString(R.string.set_wallpaper));
        fromWall.setOnClickListener(v -> from(true, true));
        sources.addView(fromWall);
        // Until the wallpaper's colours are known there is nothing to choose between.
        sources.setVisibility(View.INVISIBLE);
        top.addView(sources);

        berry = new BerryView(this, look, shape, at -> {
            drop = at;
            kept = 0;
            // From white or black, where all the drupelets are one, back to their colours.
            if (Math.abs(ripe) == Berry.BLACK) ripe = 0;
            show(true);
        });
        sample = new Sample(this, look);

        strip = new SeekBar(this);
        strip.setMax(Berry.BLACK - Berry.WHITE);
        strip.setKeyProgressIncrement(10);
        band = new Band(look);
        knob = new Knob(look);
        strip.setProgressDrawable(band);
        strip.setMinHeight(Ui.u(60));
        strip.setMaxHeight(Ui.u(60));
        strip.setThumb(knob);
        strip.setThumbOffset(knob.getIntrinsicWidth() / 2);
        strip.setSplitTrack(false);
        strip.setBackground(null);
        // From where the knob can get to at one end to the other, so that it stays under the finger;
        // the band is drawn beyond them.
        strip.setPadding(knob.getIntrinsicWidth() / 2, 0, knob.getIntrinsicWidth() / 2, 0);
        strip.setDefaultFocusHighlightEnabled(false);
        strip.setContentDescription(getString(R.string.accent_ripe));
        strip.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean byUser) {
                if (!byUser) return;
                int r = progress + Berry.WHITE;
                int stop = Math.abs(r) < CATCH ? 0 : r > Berry.BLACK - CATCH ? Berry.BLACK
                        : r < Berry.WHITE + CATCH ? Berry.WHITE : r;
                if (stop == ripe) {
                    // Held at one of the three while the finger goes on a little.
                    if (stop != r) bar.setProgress(stop - Berry.WHITE);
                    return;
                }
                if (stop == 0 || Math.abs(stop) == Berry.BLACK) Haptics.tick(bar);
                ripe = stop;
                show(false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {}

            @Override
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        page.put(top, berry, sample, strip);
        setContentView(Bars.wrap(this, page));
    }

    /** The launcher's colours on the berry, or the wallpaper's. */
    private void from(boolean wallpaper, boolean spilt) {
        if (wallpaper == wall) return;
        wall = wallpaper;
        kept = 0;
        if (spilt) {
            Haptics.tick(wallpaper ? fromWall : fromBerry);
            if (Math.abs(ripe) == Berry.BLACK) ripe = 0;
        }
        show(spilt);
    }

    /** The colour chosen before the berry ripened. */
    private int full() {
        return kept != 0 ? kept : (wall ? ofWallpaper : Berry.COLOURS)[drop];
    }

    private int colour() {
        return Berry.ripe(full(), ripe);
    }

    /** Puts the colour chosen everywhere on the page. @param spilt from its drupelet over the rest, or at once */
    private void show(boolean spilt) {
        int[] full = wall ? ofWallpaper : Berry.COLOURS;
        int[] next = new int[Berry.DROPS];
        for (int i = 0; i < next.length; i++) next[i] = Berry.ripe(full[i], ripe);
        Tints tints = new Tints(look, colour());
        boolean moves = spilt && Motion.on() && to != null;
        from = moves ? new Tints(from, to, spill.get()) : tints;
        berryFrom = moves ? mix(berryFrom, berryTo, spill.get()) : next;
        to = tints;
        berryTo = next;

        String name = Berry.name(this, wall || kept != 0 ? -1 : drop, ripe);
        berry.choose(drop, kept != 0 || Math.abs(ripe) == Berry.BLACK, name);
        sample.name = name;
        strip.setProgress(ripe - Berry.WHITE);
        strip.setStateDescription(name);
        band.colour(full());
        back.look(look.with(colour()));
        fromBerry.setSelected(!wall);
        fromWall.setSelected(wall);
        if (moves) {
            page.x = berry.getLeft() + berry.x(drop);
            page.y = berry.getTop() + berry.y(drop);
            spill.hold(0f);
            spill.to(1f, Motion.OPEN, 0f, null);
        } else {
            spill.hold(1f);
        }
    }

    private void place(float at) {
        Tints now = at >= 1f ? to : new Tints(from, to, at);
        berry.paint(at >= 1f ? berryTo : mix(berryFrom, berryTo, at), now.fill, now.wash);
        sample.paint(now);
        knob.colour(now.fill);
        page.at = at;
        page.invalidate();
        Bars.set(this, now.wash, !look.dark);
    }

    private static int[] mix(int[] a, int[] b, float t) {
        int[] out = new int[a.length];
        for (int i = 0; i < out.length; i++) out[i] = Ui.blend(a[i], b[i], t);
        return out;
    }

    @Override
    protected void onPause() {
        super.onPause();
        int chosen = colour();
        if (chosen == before) return;
        before = chosen;
        if (chosen == Accent.BLUE) Prefs.get(this).edit().remove(Prefs.ACCENT).apply();
        else Prefs.put(this, Prefs.ACCENT, chosen);
        Look.readAccent(this);
        Wallpapers.follow(this);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.page_close_enter, R.anim.page_close_exit);
    }

    // A keyboard that feels the finger moves the focus here too (see Touchpad).
    @Override
    public boolean onGenericMotionEvent(MotionEvent e) {
        return Touchpad.onMotion(e, getWindow(), this) || super.onGenericMotionEvent(e);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        Touchpad.onKey(e);
        return super.dispatchKeyEvent(e);
    }

    /** All that is made of one accent on this page, or half way from one to another. */
    private static final class Tints {
        final int fill;
        final int ink;
        final int words;
        final int quiet;
        final int edge;
        /** The page: the ground of the settings with a little of the colour in it. */
        final int wash;
        /** The front of the wave. */
        final int crest;

        Tints(Look look, int fill) {
            this.fill = fill;
            ink = Accent.ink(fill);
            wash = Ui.blend(look.base, fill, 0.1f);
            boolean lost = Accent.lost(fill, wash);
            words = Accent.words(fill, look.dark, look.dark ? 0xFF141822 : look.surface);
            quiet = look.quiet(fill, lost);
            edge = lost ? Ui.withAlpha(look.text, 0.42f) : 0;
            crest = Ui.blend(wash, fill, 0.6f);
        }

        Tints(Tints a, Tints b, float t) {
            fill = Ui.blend(a.fill, b.fill, t);
            ink = Ui.blend(a.ink, b.ink, t);
            words = Ui.blend(a.words, b.words, t);
            quiet = Ui.blend(a.quiet, b.quiet, t);
            edge = Ui.blend(a.edge, b.edge, t);
            wash = Ui.blend(a.wash, b.wash, t);
            crest = b.crest;
        }
    }

    /** The page and what is on it: the berry with the samples beside it, or above them where it is tall. */
    private final class Page extends ViewGroup {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private View top;
        /** Where the wave sets off, and how far it is. */
        float x;
        float y;
        float at = 1f;

        Page(Context c) {
            super(c);
            setWillNotDraw(false);
            setClipChildren(false);
        }

        void put(View top, View berry, View sample, View strip) {
            this.top = top;
            for (View v : new View[] {top, berry, sample, strip}) addView(v);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
        }

        private void put(View v, float left, float up, float w, float h) {
            int l = Math.round(left);
            int t = Math.round(up);
            v.measure(MeasureSpec.makeMeasureSpec(Math.round(w), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.round(h), MeasureSpec.EXACTLY));
            v.layout(l, t, l + Math.round(w), t + Math.round(h));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            float w = r - l;
            float h = b - t;
            float side = Ui.uf(34);
            float head = Ui.uf(100);
            float stripH = Ui.uf(60);
            float stripTop = h - Ui.uf(26) - stripH;
            put(top, 0, 0, w, head);
            float stripW = Math.min(w - 2 * side, Ui.uf(900));
            put(strip, (w - stripW) / 2f, stripTop, stripW, stripH);

            float room = stripTop - Ui.uf(14) - head;
            float gap = Ui.uf(38);
            float around = Ui.uf(BerryView.ROOM);
            if (w >= h * 0.9f) {
                float bh = Math.min(room, (w - 2 * side - gap - Ui.uf(180)) / berry.aspect());
                float bw = bh * berry.aspect();
                float sw = Math.min(w - 2 * side - gap - bw, Ui.uf(320));
                float left = (w - bw - gap - sw) / 2f;
                put(berry, left - around, head + (room - bh) / 2f - around, bw + 2 * around, bh + 2 * around);
                float sh = Math.min(room, Ui.uf(Sample.TALL));
                put(sample, left + bw + gap, head + (room - sh) / 2f, sw, sh);
            } else {
                float under = Ui.uf(28);
                float sh = Math.min(Ui.uf(Sample.TALL), room * 0.4f);
                float bh = Math.min(room - under - sh, (w - 2 * side) * 0.92f / berry.aspect());
                float bw = bh * berry.aspect();
                float up = head + (room - bh - under - sh) / 2f;
                put(berry, (w - bw) / 2f - around, up - around, bw + 2 * around, bh + 2 * around);
                float sw = Math.min(w - 2 * side, Ui.uf(480));
                put(sample, (w - sw) / 2f, up + bh + under, sw, sh);
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            if (to == null) return;
            if (at >= 1f) {
                c.drawColor(to.wash);
                return;
            }
            c.drawColor(from.wash);
            float w = getWidth();
            float h = getHeight();
            float line = Ui.uf(14);
            float far = (float) Math.hypot(Math.max(x, w - x), Math.max(y, h - y)) + line;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(to.crest);
            c.drawCircle(x, y, far * at, paint);
            paint.setColor(to.wash);
            c.drawCircle(x, y, Math.max(0f, far * at - line), paint);
        }
    }

    /** Where the colours come from: one half of the key at the top, raised while it is the present one. */
    private static final class Source extends View {
        private final Look look;
        private final String words;
        private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path round = new Path();
        private final Motion.Level chosen = Motion.Level.state(this);
        private int[] disc;

        Source(Context c, Look look, String words) {
            super(c);
            this.look = look;
            this.words = words;
            setFocusable(true);
            setClickable(true);
            setDefaultFocusHighlightEnabled(false);
            setContentDescription(words);
            paint.setTypeface(Ui.semibold);
            paint.setTextSize(Ui.uf(20));
        }

        /** The colours of the wallpaper, in a small disc before the word. */
        void disc(int[] three) {
            disc = three;
            requestLayout();
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            chosen.set(isSelected());
            invalidate();
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            float mark = disc == null ? 0f : Ui.uf(28);
            setMeasuredDimension(Math.round(paint.measureText(words) + Ui.uf(44) + mark), Ui.u(46));
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            rect.set(0, 0, w, h);
            float on = Math.max(0f, Math.min(1f, chosen.get()));
            paint.setStyle(Paint.Style.FILL);
            if (on > 0f) {
                paint.setColor(Ui.withAlpha(look.dark ? Ui.blend(look.key, look.text, 0.13f) : look.surface, on));
                c.drawRoundRect(rect, h / 2f, h / 2f, paint);
            }
            float x = Ui.uf(22);
            if (disc != null) {
                float r = Ui.uf(16);
                float cx = Ui.uf(8) + r;
                c.save();
                round.rewind();
                round.addCircle(cx, h / 2f, r, Path.Direction.CW);
                c.clipPath(round);
                float each = 2 * r / disc.length;
                for (int i = 0; i < disc.length; i++) {
                    paint.setColor(disc[i]);
                    c.drawRect(cx - r, h / 2f - r + each * i, cx + r, h / 2f - r + each * (i + 1), paint);
                }
                c.restore();
                x = cx + r + Ui.uf(10);
            }
            paint.setColor(look.text);
            c.drawText(words, x, h / 2f + Ui.uf(7), paint);
            if (isFocused()) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Ui.uf(3));
                float in = Ui.uf(1.5f);
                rect.inset(in, in);
                c.drawRoundRect(rect, h / 2f - in, h / 2f - in, paint);
            }
        }
    }

    /** The strip the berry ripens along. */
    private static final class Band extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Look look;
        private int colour;

        Band(Look look) {
            this.look = look;
        }

        void colour(int colour) {
            if (colour == this.colour) return;
            this.colour = colour;
            onBoundsChange(getBounds());
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect b) {
            if (b.isEmpty()) return;
            paint.setShader(new LinearGradient(b.left, 0, b.right, 0, new int[] {0xFFFFFFFF, colour, 0xFF000000},
                    null, Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas c) {
            rect.set(getBounds());
            float r = rect.height() / 2f;
            rect.inset(-r, 0);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF000000);
            c.drawRoundRect(rect, r, r, paint);
            Shader band = paint.getShader();
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.uf(2));
            paint.setColor(Ui.withAlpha(look.text, 0.28f));
            float in = Ui.uf(1);
            rect.inset(in, in);
            c.drawRoundRect(rect, r - in, r - in, paint);
            paint.setShader(band);
        }

        @Override
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(ColorFilter filter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** What is held on the strip: the colour in a white ring, with a wider one while it has the focus or a finger. */
    private static final class Knob extends Drawable {
        private final Look look;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int colour;
        private boolean lit;

        Knob(Look look) {
            this.look = look;
        }

        void colour(int colour) {
            this.colour = colour;
            invalidateSelf();
        }

        @Override
        public int getIntrinsicWidth() {
            return Ui.u(60);
        }

        @Override
        public int getIntrinsicHeight() {
            return Ui.u(60);
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean now = false;
            for (int s : state) now |= s == android.R.attr.state_pressed || s == android.R.attr.state_focused;
            if (now == lit) return false;
            lit = now;
            invalidateSelf();
            return true;
        }

        @Override
        public void draw(Canvas c) {
            float x = getBounds().exactCenterX();
            float y = getBounds().exactCenterY();
            if (lit) {
                paint.setColor(look.text);
                c.drawCircle(x, y, Ui.uf(38), paint);
            }
            paint.setColor(lit ? 0xFF10131A : 0x73000000);
            c.drawCircle(x, y, Ui.uf(lit ? 34 : 30), paint);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(x, y, Ui.uf(28), paint);
            paint.setColor(colour);
            c.drawCircle(x, y, Ui.uf(23), paint);
            if (!Accent.lost(colour, 0xFFFFFFFF)) return;
            // White in its white ring.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.uf(2));
            paint.setColor(0x40000000);
            c.drawCircle(x, y, Ui.uf(23), paint);
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(ColorFilter filter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** The colour at work: its name, a new message, one's own answer, the key that writes and a switch. */
    private static final class Sample extends View {
        /** Its height, in design units; with less room all of it is smaller. */
        static final int TALL = 368;

        private final Look look;
        private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path scratch = new Path();
        private final String who;
        private final String asks;
        private final String answer;
        private final String time;
        String name = "";
        private Tints tints;

        Sample(Context c, Look look) {
            super(c);
            this.look = look;
            who = c.getString(R.string.accent_sample_who);
            asks = c.getString(R.string.accent_sample_asks);
            answer = c.getString(R.string.accent_sample_answer);
            Calendar at = Calendar.getInstance();
            at.set(Calendar.HOUR_OF_DAY, 11);
            at.set(Calendar.MINUTE, 24);
            time = DateFormat.getTimeFormat(c).format(at.getTime());
            // The berry says the colour's name.
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void paint(Tints tints) {
            this.tints = tints;
            invalidate();
        }

        private void font(android.graphics.Typeface face, float size, int colour) {
            paint.setTypeface(face);
            paint.setTextSize(Ui.uf(size));
            paint.setColor(colour);
        }

        private void rim(Canvas c, float radius) {
            if (tints.edge >>> 24 == 0) return;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.uf(2));
            paint.setColor(tints.edge);
            float in = Ui.uf(1);
            c.drawRoundRect(rect.left + in, rect.top + in, rect.right - in, rect.bottom - in, radius - in, radius - in, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (tints == null) return;
            float k = Math.min(1f, getHeight() / Ui.uf(TALL));
            float w = getWidth() / k;
            c.save();
            c.scale(k, k);
            float big = Ui.uf(Look.R_KEY);

            font(Ui.light, 30, tints.words);
            StaticLayout called = StaticLayout.Builder.obtain(name, 0, name.length(), paint, Math.max(1, Math.round(w)))
                    .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
            c.save();
            c.translate(0, Ui.uf(72) - called.getHeight());
            called.draw(c);
            c.restore();

            // A message of the Hub that has just come.
            float y = Ui.uf(92);
            rect.set(0, y, w, y + Ui.uf(96));
            paint.setColor(tints.quiet);
            c.drawRoundRect(rect, big, big, paint);
            float in = Ui.uf(18);
            font(Ui.semibold, 18, tints.words);
            float late = paint.measureText(time);
            c.drawText(time, w - in - late, y + Ui.uf(39), paint);
            font(Ui.semibold, 24, look.text);
            c.drawText(Ui.fit(who, paint, w - 2 * in - late - Ui.uf(8), 0.8f), in, y + Ui.uf(39), paint);
            paint.setColor(tints.words);
            c.drawCircle(in + Ui.uf(5.5f), y + Ui.uf(63.5f), Ui.uf(5.5f), paint);
            font(Ui.regular, 20, look.textDim);
            c.drawText(Ui.fit(asks, paint, w - 2 * in - Ui.uf(19), 0.8f), in + Ui.uf(19), y + Ui.uf(70.5f), paint);

            // One's own answer.
            y = Ui.uf(208);
            font(Ui.regular, 22, tints.ink);
            String says = Ui.fit(answer, paint, w - Ui.uf(36), 0.8f);
            rect.set(w - paint.measureText(says) - Ui.uf(36), y, w, y + Ui.uf(52));
            float small = Ui.uf(8);
            scratch.rewind();
            scratch.addRoundRect(rect, new float[] {big, big, big, big, small, small, big, big}, Path.Direction.CW);
            paint.setColor(tints.fill);
            c.drawPath(scratch, paint);
            if (tints.edge >>> 24 != 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Ui.uf(2));
                paint.setColor(tints.edge);
                c.drawPath(scratch, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            paint.setColor(tints.ink);
            c.drawText(says, rect.left + Ui.uf(18), y + Ui.uf(34), paint);

            // The key that writes, and a switch turned on.
            y = Ui.uf(280);
            float disc = Ui.uf(88);
            rect.set(0, y, disc, y + disc);
            paint.setColor(tints.fill);
            c.drawOval(rect, paint);
            rim(c, disc / 2f);
            paint.setColor(tints.ink);
            float g = Ui.uf(38);
            Glyph.draw(c, Glyph.solid(Glyph.COMPOSE), (disc - g) / 2f, y + (disc - g) / 2f, g, paint, 2f, scratch);
            paint.setStyle(Paint.Style.FILL);
            float sw = Ui.uf(78);
            float sh = Ui.uf(44);
            rect.set(w - sw, y + (disc - sh) / 2f, w, y + (disc + sh) / 2f);
            paint.setColor(tints.fill);
            c.drawRoundRect(rect, sh / 2f, sh / 2f, paint);
            rim(c, sh / 2f);
            paint.setColor(tints.ink);
            c.drawCircle(w - sh / 2f, y + disc / 2f, sh / 2f - Ui.uf(6), paint);
            c.restore();
        }
    }
}
