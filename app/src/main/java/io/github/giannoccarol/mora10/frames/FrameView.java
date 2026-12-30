/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.Shade;
import io.github.giannoccarol.mora10.Stray;
import io.github.giannoccarol.mora10.Ui;

/**
 * An Active Frame: the minimised app as a large tile with the corners of a key. Under the picture
 * a strip in the colours of the launcher's panels carries the app's icon and name and, at its
 * right end, the cross that closes the app.
 *
 * With a task screenshot (privileged mode) the tile shows the app as it was left. Without one it
 * shows the app's icon on a colour taken from it, and the newest Hub item of that app under the
 * icon: who wrote on one line, what they wrote on the next, neither of them broken in two.
 */
public final class FrameView extends View {
    public FrameInfo info;

    private final HomeActivity home;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final Look look;
    /** The picture part and the strip, each with its own two round corners. */
    private final Path above = new Path();
    private final Path below = new Path();
    private final Path whole = new Path();
    private final Path corner = new Path();
    private final Matrix fit = new Matrix();
    private final RectF from = new RectF();
    private int shapedW;
    private int shapedH;
    private Bitmap shaded;
    private BitmapShader shade;
    /** The lines under the icon: who wrote and what, or one of the two alone. */
    private String snippet;
    private String who;
    private String what;
    private int badge;
    private boolean closeArmed;
    /** What the words under the icon take: the gap over them and the height of each line. */
    private static final int WORDS_GAP = 10;
    private static final int WHO_H = 28;
    private static final int WHAT_H = 26;

    public FrameView(Context context) {
        super(context);
        home = (HomeActivity) context;
        look = Look.get(context);
        setFocusable(true);
        // It shows the focus itself: none of Android's own grey rectangle over it.
        setDefaultFocusHighlightEnabled(false);
        setClickable(true);
        // Held by a finger, a frame is lifted: it can be carried to another place, and let go
        // where it is it says what can be done with it: pin it, close it. Held with a key it
        // says so at once.
        setLongClickable(true);
        setOnLongClickListener(v -> {
            closeArmed = false;
            if (touched) {
                held = true;
                home.frames().hold(this, touchX, touchY);
            } else {
                home.showFrameMenu(this);
            }
            return true;
        });
        text.setTypeface(Ui.regular);
        text.setTextSize(Ui.uf(24));
        small.setTextAlign(Paint.Align.CENTER);
    }

    /** Height of the strip under the picture. */
    public static int footer() {
        return Ui.u(44);
    }

    /** A frame this short (one of the half frames of a full page) has no room for words. */
    public static boolean roomForText(int body) {
        return body >= Ui.u(150);
    }

    /** What is left of the icon's full size, for each choice of Prefs.FRAME_ICON. */
    private static final float[] ART = {1f, 0.74f, 0.5f};

    /** Side of the app's icon in the picture part of a frame of that height. */
    public static int artSize(int body, boolean withText) {
        int chosen = Prefs.get(App.get()).getInt(Prefs.FRAME_ICON, 0);
        float full = Math.min(Ui.uf(withText ? 72 : 100), body * 0.72f);
        return Math.max(Ui.u(28), Math.round(full * ART[Math.max(0, Math.min(ART.length - 1, chosen))]));
    }

    /** How much of a frame's ground is there, 0 to 1: the settings can have the wallpaper come through it. */
    public static float solid(Context c) {
        return 1f - Math.max(0, Math.min(75, Prefs.get(c).getInt(Prefs.FRAME_CLEAR, 0))) / 100f;
    }

    /** The strip under the picture lets less through than the rest: a name is written on it. */
    public static float solidStrip(float solid) {
        return 1f - (1f - solid) * 0.5f;
    }

    /** How many lines the words from the Hub make under the icon: none, one, or who and what. */
    private static int lines(String words) {
        if (words == null || words.isEmpty()) return 0;
        int cut = words.indexOf('\n');
        return cut > 0 && cut < words.length() - 1 ? 2 : 1;
    }

    /** Where the icon begins, so that it and the words under it stand in the middle together. */
    public static float artTop(int body, int s, int lines) {
        if (lines == 0) return (body - s) / 2f;
        float words = Ui.uf(WORDS_GAP + WHO_H + (lines == 2 ? WHAT_H : 0));
        return Math.max(Ui.uf(8), (body - s - words) / 2f);
    }

    /**
     * Where a frame draws its app's icon when it stands in a slot with these bounds, or the
     * middle of the slot's picture when the frame shows a picture of the app instead.
     *
     * @param picture the frame has a picture of the app
     * @param words what the frame shows from the Hub under the icon, or null
     */
    public static void artIn(Rect slot, boolean picture, String words, Rect out) {
        int body = slot.height() - footer();
        int n = picture || !roomForText(body) ? 0 : lines(words);
        int s = artSize(body, n > 0);
        int top = Math.round(artTop(body, s, n));
        out.set(slot.left + (slot.width() - s) / 2, slot.top + top, slot.left + (slot.width() + s) / 2, slot.top + top + s);
    }

    /** Its icon is still on the way here from the page it was touched on: it is not drawn twice. */
    public void setAwaiting(boolean on) {
        awaiting = on;
        invalidate();
    }

    private boolean awaiting;

    public void bind(FrameInfo f) {
        info = f;
        setContentDescription(f.label);
        invalidate();
    }

    /** @param s the words from the Hub: who wrote, a new line, what they wrote; or one line; or null */
    public void setSnippet(String s) {
        if (!TextUtils.equals(s, snippet)) {
            snippet = s;
            int cut = s == null ? -1 : s.indexOf('\n');
            if (lines(s) == 2) {
                who = s.substring(0, cut);
                what = s.substring(cut + 1).replace('\n', ' ');
            } else {
                who = null;
                what = s == null ? null : s.replace('\n', ' ').trim();
            }
            invalidate();
        }
    }

    public void setBadge(int count) {
        if (badge != count) {
            badge = count;
            invalidate();
        }
    }

    private final Motion.Level press = Motion.Level.press(this);
    private final Motion.Level glow = Motion.Level.state(this);

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        press.set(isPressed() && !closeArmed);
        glow.set(isFocused());
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        press.jump(false);
        glow.jump(isFocused());
    }

    /** The two halves of the tile for its size now: round above for the picture, round below for the strip. */
    private void shape(int w, int h, int body) {
        if (shapedW == w && shapedH == h) return;
        shapedW = w;
        shapedH = h;
        float r = Ui.uf(Look.R_KEY);
        whole.rewind();
        whole.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW);
        above.rewind();
        above.addRoundRect(new RectF(0, 0, w, body), new float[] {r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
        below.rewind();
        below.addRoundRect(new RectF(0, body, w, h), new float[] {0, 0, 0, 0, r, r, r, r}, Path.Direction.CW);
        float closeW = footer() + Ui.uf(6);
        corner.rewind();
        corner.addRoundRect(new RectF(w - closeW, body, w, h), new float[] {0, 0, 0, 0, r, r, 0, 0}, Path.Direction.CW);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        int foot = footer();
        int body = h - foot;
        if (info == null) return;
        shape(w, h, body);
        float round = Ui.uf(Look.R_KEY);
        // No colour marks a frame: under a finger the tile gives a little, with the trackpad on
        // it, it grows over its neighbours.
        float sink = (1f - 0.035f * press.get()) * (1f + 0.06f * glow.get());
        c.save();
        c.scale(sink, sink, w / 2f, h / 2f);

        // A soft shadow lifts the tile off the wallpaper. Behind a ground that lets the wallpaper
        // through it would darken it: there it is only round the tile.
        final float solid = solid(getContext());
        final boolean clear = solid < 1f;
        if (clear) {
            c.save();
            c.clipOutPath(whole);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        paint.setShadowLayer(Ui.uf(9), 0, Ui.uf(3), 0x70000000);
        dst.set(0, 0, w, h);
        c.drawRoundRect(dst, round, round, paint);
        paint.clearShadowLayer();
        if (clear) c.restore();
        if (info.thumb != null) {
            Bitmap b = info.thumb;
            // Fill the tile's width and keep the top of the app, as a minimised window would.
            int top = Math.min(info.thumbTop, b.getHeight() - 1);
            int srcH = Math.min(b.getHeight() - top, Math.round(b.getWidth() * (body / (float) w)));
            if (shaded != b) {
                shaded = b;
                shade = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            }
            from.set(0, top, b.getWidth(), top + srcH);
            dst.set(0, 0, w, body);
            fit.setRectToRect(from, dst, Matrix.ScaleToFit.FILL);
            shade.setLocalMatrix(fit);
            paint.setColor(Ui.withAlpha(0xFFFFFFFF, solid));
            paint.setShader(shade);
            c.drawPath(above, paint);
            paint.setShader(null);
        } else {
            paint.setColor(Ui.withAlpha(info.app != null ? info.app.tint : 0xFF202020, solid));
            c.drawPath(above, paint);
            int n = roomForText(body) ? lines(snippet) : 0;
            int s = artSize(body, n > 0);
            float top = artTop(body, s, n);
            if (!awaiting && info.app != null && info.app.icon != null) {
                Bitmap icon = info.app.icon;
                src.set(0, 0, icon.getWidth(), icon.getHeight());
                dst.set((w - s) / 2f, top, (w + s) / 2f, top + s);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(icon, src, dst, paint);
            }
            if (info.resting) {
                // Pinned and not open: the frame stands back until its app is opened.
                paint.setColor(0x52000000);
                c.drawPath(above, paint);
                paint.setColor(0xFFFFFFFF);
            }
            if (n > 0) {
                // Who wrote, then what: each on a line of its own that is cut short, never broken.
                float room = w - 2 * Ui.uf(16);
                float y = top + s + Ui.uf(WORDS_GAP);
                if (n == 2) {
                    small.setTypeface(Ui.semibold);
                    small.setTextSize(Ui.uf(22));
                    small.setColor(0xFFFFFFFF);
                    words(c, who, room, w / 2f, y + Ui.uf(21), clear);
                    y += Ui.uf(WHO_H);
                }
                small.setTypeface(Ui.regular);
                small.setTextSize(Ui.uf(n == 2 ? 21 : 22));
                small.setColor(0xE6FFFFFF);
                words(c, what, room, w / 2f, y + Ui.uf(20), clear);
            }
        }

        // The strip, in the colours of a panel: icon and name on the left, close on the right.
        paint.setColor(Ui.withAlpha(look.surface, solidStrip(solid)));
        c.drawPath(below, paint);
        paint.setColor(look.line);
        c.drawRect(0, body, w, body + Math.max(1, Ui.u(1)), paint);
        float x = Ui.uf(8);
        // The app's own small icon stands before its name, whatever the picture above shows.
        if (info.app != null && info.app.icon != null) {
            float is = foot - Ui.uf(12);
            dst.set(x, body + Ui.uf(6), x + is, body + Ui.uf(6) + is);
            paint.setColor(0xFFFFFFFF);
            c.drawBitmap(info.app.icon, null, dst, paint);
            x += is + Ui.uf(8);
        } else {
            x += Ui.uf(4);
        }
        float cs = Ui.uf(24);
        float closeW = foot + Ui.uf(6);
        text.setColor(look.text);
        String label = TextUtils.ellipsize(info.label == null ? "" : info.label, text,
                w - x - closeW, TextUtils.TruncateAt.END).toString();
        c.drawText(label, x, body + foot / 2f + Ui.uf(8), text);
        if (closeArmed) {
            paint.setColor(look.danger);
            c.drawPath(corner, paint);
        }
        // An app that is not open has nothing to close: its place shows the pin instead.
        paint.setColor(closeArmed ? (look.dark ? 0xFF1F0605 : 0xFFFFFFFF) : look.textDim);
        Glyph.draw(c, info.resting ? Glyph.TACK : Glyph.CLOSE, w - closeW / 2f - cs / 2, body + (foot - cs) / 2f, cs,
                paint, 1.6f, scratch);
        if (info.pinned && !info.resting) {
            // The pin of an open app: a small disc at the corner of its picture.
            float r = Ui.uf(17);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xB3101216);
            c.drawCircle(r + Ui.uf(8), r + Ui.uf(8), r, paint);
            paint.setColor(0xFFFFFFFF);
            float g = Ui.uf(21);
            Glyph.draw(c, Glyph.TACK, r + Ui.uf(8) - g / 2f, r + Ui.uf(8) - g / 2f, g, paint, 1.8f, scratch);
        }

        if (badge > 0) {
            // The count of what is new, in the colour it has on the icons.
            float r = Ui.uf(18);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Look.count());
            c.drawCircle(w - r - Ui.uf(8), r + Ui.uf(8), r, paint);
            Look.rimOnCount(c, w - r - Ui.uf(8), r + Ui.uf(8), r, paint, 1f);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Ui.semibold);
            text.setColor(Look.countInk());
            float size = text.getTextSize();
            text.setTextSize(Ui.uf(21));
            c.drawText(badge > 99 ? "99+" : String.valueOf(badge), w - r - Ui.uf(8), r + Ui.uf(15), text);
            text.setTextSize(size);
            text.setTypeface(Ui.regular);
            text.setTextAlign(Paint.Align.LEFT);
        }

        // A hairline all round.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, Ui.uf(1.2f)));
        paint.setColor(0x8C000000);
        float in = paint.getStrokeWidth() / 2f;
        dst.set(in, in, w - in, h - in);
        c.drawRoundRect(dst, round - in, round - in, paint);
        paint.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /** A line under the icon. On a ground that lets the wallpaper through it has a shadow, as the names of the icons. */
    private void words(Canvas c, String line, float room, float x, float y, boolean clear) {
        String cut = TextUtils.ellipsize(line, small, room, TextUtils.TruncateAt.END).toString();
        if (clear) Shade.word(c, cut, x, y + Ui.uf(1), small, Ui.uf(4), 0xB0000000);
        c.drawText(cut, x, y, small);
    }

    private boolean onClose(float x, float y) {
        if (info != null && info.resting) return false;
        return y > getHeight() - footer() - Ui.u(16) && x > getWidth() - footer() - Ui.u(34);
    }

    /** A finger is on the frame, there on the screen; and it has stayed long enough to lift it. */
    private boolean touched;
    private boolean held;
    private float touchX;
    private float touchY;
    private final Stray stray = new Stray(getContext());

    /** The finger that lifted the frame carries it, and nothing of its touch presses anything. */
    private boolean carry(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE) {
            home.frames().carry(touchX, touchY);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            held = false;
            touched = false;
            MotionEvent over = MotionEvent.obtain(e);
            over.setAction(MotionEvent.ACTION_CANCEL);
            super.onTouchEvent(over);
            over.recycle();
            home.frames().letGo(action == MotionEvent.ACTION_CANCEL);
        }
        return true;
    }

    @Override
    protected void onFocusChanged(boolean on, int direction, android.graphics.Rect from) {
        super.onFocusChanged(on, direction, from);
        // Picked up with the trackpad, it is put down where it is when the focus leaves it.
        if (!on) home.frames().putDown();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        touchX = e.getRawX();
        touchY = e.getRawY();
        if (held) return carry(e);
        int action = e.getActionMasked();
        touched = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
        if (stray.gone(e, super::onTouchEvent)) {
            // A swipe that began here: it opens nothing, and closes nothing.
            touched = false;
            closeArmed = false;
            invalidate();
            return true;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                closeArmed = onClose(e.getX(), e.getY());
                break;
            case MotionEvent.ACTION_UP:
                if (closeArmed && onClose(e.getX(), e.getY())) {
                    closeArmed = false;
                    // The touch ends here: nothing of it is left to press the frame later, which
                    // shows on a pinned frame, the only one that stays after it is closed.
                    MotionEvent over = MotionEvent.obtain(e);
                    over.setAction(MotionEvent.ACTION_CANCEL);
                    super.onTouchEvent(over);
                    over.recycle();
                    invalidate();
                    home.closeFrame(this);
                    return true;
                }
                closeArmed = false;
                break;
            case MotionEvent.ACTION_CANCEL:
                closeArmed = false;
                break;
            default:
                break;
        }
        invalidate();
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        home.openFrame(this);
        return true;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (home.frames().moveKey(this, keyCode)) return true;
        if (keyCode == KeyEvent.KEYCODE_DEL || keyCode == KeyEvent.KEYCODE_FORWARD_DEL) {
            if (info != null && !info.resting) home.closeFrame(this);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            performClick();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}
