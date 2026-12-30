/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.apps;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import io.github.giannoccarol.mora10.App;
import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Look;
import io.github.giannoccarol.mora10.Motion;
import io.github.giannoccarol.mora10.Prefs;
import io.github.giannoccarol.mora10.R;
import io.github.giannoccarol.mora10.Shade;
import io.github.giannoccarol.mora10.Ui;

import java.util.ArrayList;

/** One cell of the home grid: an app icon or a folder, with its label, badge and focus highlight. */
public final class IconView extends View {
    /** The layout entry shown here; null for an app listed inside a folder. */
    public Layout.Item item;
    /** The app, or null for a folder. */
    public AppInfo app;
    /** Set when this icon is shown inside the folder overlay. */
    public Layout.Item parentFolder;
    /** Set when this icon is on the page of the most used apps: its entry is not one of the layout. */
    public boolean frequent;

    private final HomeActivity home;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path scratch = new Path();
    private final RectF rect = new RectF();
    private final Rect src = new Rect();
    private final ArrayList<Bitmap> mini = new ArrayList<>();
    private String label = "";
    private String line1 = "";
    private String line2 = "";
    private int shownWidth = -1;
    private int badge;
    private boolean edit;
    private boolean picked;
    private boolean dropTarget;
    private boolean hole;
    private boolean pinned;

    private float downX;
    private float downY;
    private boolean tracking;
    private boolean longFired;
    private final int slop;
    private final long phase = (long) (Math.random() * 600);
    /** Icon size in percent and whether names are shown, as set when this view was made. */
    private final int percent;
    private final boolean labels;
    private boolean singleLine;
    /** The shadow of the name, blurred once for as long as the name and the cell stay the same. */
    private Bitmap nameShade;
    private float shadeBase = -1f;
    private boolean warmed;

    /** How far the icon is pressed, lifted (under the trackpad) and marked (picked up with it). */
    private final Motion.Level press = Motion.Level.press(this);
    private final Motion.Level glow = Motion.Level.state(this);
    private final Motion.Level mark = Motion.Level.state(this);
    /** How much this icon is where a carried one would join it. */
    private final Motion.Level aim = Motion.Level.press(this);
    /** The badge and the bin of edit mode pop in and out. */
    private final Motion.Level badgeIn = Motion.Level.state(this);
    private final Motion.Level binIn = Motion.Level.state(this);
    private final Motion.Level pinIn = Motion.Level.state(this);
    private int badgeShown;
    /** Installing or updating: how far it has come, how much of the bar is there, how much of the icon. */
    private final Motion.Slide bar = new Motion.Slide(x -> invalidate());
    private final Motion.Level barIn = Motion.Level.state(this);
    private final Motion.Level here = Motion.Level.state(this);
    private boolean busy;

    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (!tracking) return;
            longFired = true;
            setPressed(false);
            home.onIconLongPress(IconView.this);
        }
    };

    public IconView(Context context) {
        super(context);
        home = (HomeActivity) context;
        percent = Prefs.iconPercent(context);
        labels = Prefs.bool(context, Prefs.ICON_LABELS, true);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);
        // Clickable, so that what clicks for the user finds it as it finds a button: TalkBack, and
        // the keyboards that work as a touchpad and click what they point at (the "slide and
        // click" of the Titan phones). A click opens the icon as a tap does (performClick).
        setClickable(true);
        // It shows the focus itself: none of Android's own grey rectangle over it.
        setDefaultFocusHighlightEnabled(false);
        text.setTypeface(Ui.regular);
        text.setTextSize(Ui.uf(22));
        text.setColor(Ui.TEXT);
        text.setTextAlign(Paint.Align.CENTER);
    }

    public void bindApp(AppInfo info) {
        app = info;
        label = info == null ? "" : info.label;
        shownWidth = -1;
        mini.clear();
        setContentDescription(info != null && info.arriving
                ? getContext().getString(R.string.app_arriving, label) : label);
        busy = false;
        showProgress();
        invalidate();
    }

    /** The bar of an app that is being installed or updated goes on to where that has come. */
    public void showProgress() {
        float p = home.installProgress(app);
        boolean on = p >= 0f;
        if (on) {
            if (busy && isAttachedToWindow() && Motion.on()) {
                if (Math.abs(p - bar.get()) > 0.001f) bar.to(p, Motion.OPEN, bar.speed(), null);
            } else {
                bar.hold(p);
            }
        }
        busy = on;
        barIn.set(on);
        here.set(app == null || !app.arriving);
    }

    /**
     * This view takes the place of another that showed the same entry: what was on its way there
     * goes on here. An app that has just been installed clears instead of being there at once.
     */
    void goOn(IconView before) {
        if (before == null || before.app == null || app == null || !before.busy) return;
        barIn.jump(true);
        here.jump(!before.app.arriving);
        if (!busy) bar.hold(1f);
        barIn.set(busy);
        here.set(!app.arriving);
    }

    public void bindFolder(Layout.Item folder, AppModel model) {
        app = null;
        label = folder.title == null ? "" : folder.title;
        shownWidth = -1;
        mini.clear();
        for (String key : folder.apps) {
            AppInfo a = model.get(key);
            if (a != null && a.icon != null) mini.add(a.icon);
            if (mini.size() == 4) break;
        }
        setContentDescription(label);
        invalidate();
    }

    public void setBadge(int count) {
        if (badge != count) {
            // A count that changes pops again; one that goes keeps its number while it leaves.
            if (count > 0) {
                badgeShown = count;
                if (isAttachedToWindow() && badge > 0) badgeIn.jump(false);
            }
            badge = count;
            badgeIn.set(count > 0 && !edit);
            invalidate();
        }
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        press.set(isPressed());
        glow.set(isFocused());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // A view that is being put on the page shows its state as it is; only changes move.
        press.jump(isPressed());
        glow.jump(isFocused());
        mark.jump(picked);
        aim.jump(dropTarget);
        badgeIn.jump(badge > 0 && !edit);
        binIn.jump(edit && deletable());
        pinIn.jump(edit && pinned);
        barIn.jump(busy);
        here.jump(app == null || !app.arriving);
    }

    /** The icon swells and settles: something was dropped on it or into it. */
    public void pop() {
        press.jump(true);
        press.set(false);
    }

    public void setEdit(boolean on) {
        if (edit != on) {
            edit = on;
            if (!on) {
                picked = false;
                mark.set(false);
            }
            binIn.set(on && deletable());
            pinIn.set(on && pinned);
            badgeIn.set(badge > 0 && !on);
            invalidate();
        }
    }

    /** On the page of the most used apps: this one is pinned there, which shows while the page is arranged. */
    public void setPinned(boolean on) {
        if (pinned != on) {
            pinned = on;
            pinIn.set(edit && on);
            invalidate();
        }
    }

    public void setPicked(boolean on) {
        picked = on;
        mark.set(picked);
        invalidate();
    }

    public boolean isPicked() {
        return picked;
    }

    public void setDropTarget(boolean on) {
        if (dropTarget != on) {
            dropTarget = on;
            aim.set(on);
            invalidate();
        }
    }

    /** While this icon is being dragged its cell is kept but drawn empty. */
    public void setHole(boolean on) {
        hole = on;
        invalidate();
    }

    /** Whether the mark of edit mode is on it: the bin, or on the page of the most used apps the sign that takes it off. */
    public boolean deletable() {
        return app != null && (frequent || !app.system);
    }

    /**
     * Side of the icon artwork: the size chosen in the settings (90 units at 100 %), as far as the
     * cell has room for it next to the name.
     */
    private int artSize() {
        int w = getWidth() > 0 ? getWidth() : Ui.u(144);
        int h = getHeight() > 0 ? getHeight() : Ui.u(190);
        int wanted = Ui.u(90 * percent / 100f);
        // At least a quarter of the cell stays empty between two icons that carry a name.
        int roomW = Math.round(w * (labels ? 0.75f : 0.86f));
        int size = Math.min(wanted, roomW);
        int twoLines = h - Ui.u(12) - (labels ? labelGap() + 2 * Ui.u(26) : 0);
        int oneLine = h - Ui.u(12) - (labels ? labelGap() + Ui.u(26) : 0);
        // An enlarged icon may take the room of the name's second line; the name is then cut to one.
        singleLine = labels && percent > 100 && size > twoLines;
        return Math.max(Ui.u(36), Math.min(size, singleLine ? oneLine : twoLines));
    }

    /** Area of the icon artwork inside this view. */
    public void iconBounds(Rect out) {
        int s = artSize();
        int left = (getWidth() - s) / 2;
        int top = iconTop();
        out.set(left, top, left + s, top + s);
    }

    private int iconTop() {
        // Room is kept for two lines of name, so icons line up whatever the names are.
        int art = artSize();
        int content = art + (labels ? labelGap() + (singleLine ? 1 : 2) * Ui.u(26) : 0);
        return Math.max(Ui.u(6), (getHeight() - content) / 2);
    }

    /** The space between the artwork and the top of its name. */
    private static int labelGap() {
        return Ui.u(12);
    }

    /** Splits the name over two lines at a space or a slash; what does not fit is cut with an ellipsis. */
    private void layoutLabel(int w) {
        // In a narrow cell the name is set a little smaller, rather than cut after a few letters.
        text.setTextSize(Math.max(Ui.uf(17), Math.min(Ui.uf(22), w * 0.18f)));
        float max = w - Ui.u(8);
        line2 = "";
        if (text.measureText(label) <= max) {
            line1 = label;
            return;
        }
        if (singleLine) {
            line1 = TextUtils.ellipsize(label, text, max, TextUtils.TruncateAt.END).toString();
            return;
        }
        int cut = -1;
        for (int i = 1; i < label.length() - 1; i++) {
            char ch = label.charAt(i);
            if (ch != ' ' && ch != '/' && ch != '-') continue;
            int end = ch == ' ' ? i : i + 1;
            if (text.measureText(label, 0, end) <= max) cut = i;
        }
        if (cut < 0) {
            line1 = TextUtils.ellipsize(label, text, max, TextUtils.TruncateAt.END).toString();
            return;
        }
        boolean space = label.charAt(cut) == ' ';
        line1 = label.substring(0, space ? cut : cut + 1);
        line2 = TextUtils.ellipsize(label.substring(cut + 1).trim(), text, max, TextUtils.TruncateAt.END).toString();
    }

    /** Renders the icon alone, for the drag ghost and launch animations. */
    public Bitmap snapshot() {
        int s = artSize();
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        drawArt(c, 0, 0, s);
        return b;
    }

    /** Icons let a tenth of the wallpaper through, as BB10's did. */
    private static final int ART = 0xE6FFFFFF;

    private void drawArt(Canvas c, float left, float top, int s) {
        paint.setColor(ART);
        if (app != null) {
            if (app.icon != null) {
                // Not there yet: faint, until it is.
                paint.setAlpha(Math.round((ART >>> 24) * (0.45f + 0.55f * here.get())));
                src.set(0, 0, app.icon.getWidth(), app.icon.getHeight());
                rect.set(left, top, left + s, top + s);
                c.drawBitmap(app.icon, src, rect, paint);
            }
            return;
        }
        // Folder: a flat tile holding up to four small icons.
        rect.set(left, top, left + s, top + s);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xD9262626);
        c.drawRoundRect(rect, s * 0.17f, s * 0.17f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.uf(2));
        paint.setColor(0x33FFFFFF);
        c.drawRoundRect(rect, s * 0.17f, s * 0.17f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ART);
        float pad = s * 0.12f;
        float gap = s * 0.06f;
        float m = (s - 2 * pad - gap) / 2f;
        for (int i = 0; i < mini.size(); i++) {
            Bitmap b = mini.get(i);
            float x = left + pad + (i % 2) * (m + gap);
            float y = top + pad + (i / 2) * (m + gap);
            src.set(0, 0, b.getWidth(), b.getHeight());
            rect.set(x, y, x + m, y + m);
            c.drawBitmap(b, src, rect, paint);
        }
    }

    /** The line the name stands on. */
    private float nameBase() {
        return iconTop() + artSize() + labelGap() + Ui.uf(20);
    }

    /** Where the picture of the name's shadow begins. */
    private int nameTop(float base) {
        return (int) Math.floor(base) - (int) Math.ceil(-text.ascent()) - Shade.margin(Ui.uf(4));
    }

    /** Sets the name in the width there is and makes the soft shadow that keeps it readable on any wallpaper. */
    private void shadeName() {
        int w = getWidth();
        if (shownWidth != w) {
            layoutLabel(w);
            shownWidth = w;
            shadeBase = -1f;
        }
        float base = nameBase();
        if (shadeBase == base) return;
        shadeBase = base;
        nameShade = null;
        if (line1 == null || line1.isEmpty()) return;
        float blur = Ui.uf(4);
        int m = Shade.margin(blur);
        float at = base - nameTop(base);
        // The page is made anew at every change of the apps, mostly with the same names.
        String key = line1 + '\n' + line2 + '\n' + w + ' ' + at + ' ' + text.getTextSize();
        nameShade = Shade.kept(key);
        if (nameShade != null) return;
        boolean two = !line2.isEmpty();
        float drop = Ui.uf(1.5f);
        nameShade = Shade.mask(w + 2 * m, (int) Math.ceil(at + text.descent() + drop + (two ? Ui.uf(26) : 0)) + m);
        Canvas on = new Canvas(nameShade);
        Paint p = Shade.blurred(text, blur);
        on.drawText(line1, m + w / 2f, at + drop, p);
        if (two) on.drawText(line2, m + w / 2f, at + drop + Ui.uf(26), p);
        Shade.keep(key, nameShade);
    }

    /**
     * Gets ready what the first drawing would need, for a page that has not been seen yet.
     *
     * @return false when it was ready already
     */
    boolean warm() {
        if (warmed || getWidth() == 0) return false;
        warmed = true;
        if (labels) shadeName();
        if (nameShade != null) nameShade.prepareToDraw();
        if (app != null && app.icon != null) app.icon.prepareToDraw();
        return true;
    }

    /** How far an app that is being installed or updated has come, along the foot of its icon. */
    private void drawBar(Canvas c, float left, float top, int s, float in) {
        float h = s * 0.13f;
        float side = s * 0.1f;
        float r = h / 2f;
        rect.set(left + side, top + s - side - h, left + s - side, top + s - side);
        paint.setColor(Ui.withAlpha(0xFF10131A, 0.86f * in));
        c.drawRoundRect(rect, r, r, paint);
        float edge = h * 0.24f;
        float w = rect.width() - 2 * edge;
        // Never less than a dot, so that there is something to see from the start.
        float done = Math.max(h - 2 * edge, w * Math.max(0f, Math.min(1f, bar.get())));
        rect.set(rect.left + edge, rect.top + edge, rect.left + edge + done, rect.bottom - edge);
        paint.setColor(Ui.withAlpha(0xFFFFFFFF, in));
        c.drawRoundRect(rect, r, r, paint);
        paint.setColor(0xFFFFFFFF);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        int s = artSize();
        float left = (w - s) / 2f;
        float top = iconTop();

        if (hole) return;

        // The artwork gives under the finger; in edit mode it breathes.
        // No highlight of any colour. Under a finger the icon gives; with the trackpad on it, it
        // grows, and more when it has been picked up to be moved; an icon that a carried one
        // would join grows to take it.
        float pulse = (1f - 0.085f * press.get())
                * (1f + 0.2f * glow.get() + 0.1f * mark.get() + 0.15f * aim.get());
        float bin = binIn.get();
        if (edit) {
            double t = ((SystemClock.uptimeMillis() + phase) % 900) / 900.0;
            pulse *= 1f - 0.045f * Math.min(1f, Math.max(0f, bin)) * (0.5f - 0.5f * (float) Math.cos(t * 2 * Math.PI));
            postInvalidateOnAnimation();
        }
        c.save();
        // It grows mostly upwards, so that it does not come down over its name.
        c.scale(pulse, pulse, w / 2f, top + s * (pulse > 1f ? 0.72f : 0.5f));
        drawArt(c, left, top, s);
        if (app != null && barIn.get() > 0.01f) drawBar(c, left, top, s, barIn.get());
        c.restore();

        if (labels) {
            shadeName();
            float base = nameBase();
            if (nameShade != null) Shade.draw(c, nameShade, -Shade.margin(Ui.uf(4)), nameTop(base), 0xE6000000);
            c.drawText(line1, w / 2f, base, text);
            if (!line2.isEmpty()) c.drawText(line2, w / 2f, base + Ui.uf(26), text);
        }

        float pop = badgeIn.get();
        if (pop > 0.01f && badgeShown > 0) {
            float r = Ui.uf(17) * pop;
            float cx = left + s - Ui.uf(6);
            float cy = top + Ui.uf(8);
            // In the accent, unless the counts were given a colour of their own.
            paint.setColor(Look.count());
            c.drawCircle(cx, cy, r, paint);
            Look.rimOnCount(c, cx, cy, r, paint, pop);
            Paint.Align old = text.getTextAlign();
            float size = text.getTextSize();
            text.setTextSize(Ui.uf(20) * pop);
            text.setTypeface(Ui.semibold);
            int ink = text.getColor();
            text.setColor(Look.countInk());
            c.drawText(badgeShown > 99 ? "99+" : String.valueOf(badgeShown), cx, cy + Ui.uf(7) * pop, text);
            text.setColor(ink);
            text.setTextSize(size);
            text.setTypeface(Ui.regular);
            text.setTextAlign(old);
        }
        if (bin > 0.01f && deletable()) {
            float r = Ui.uf(18) * bin;
            float cx = left + Ui.uf(6);
            float cy = top + Ui.uf(8);
            paint.setColor(0xF0181818);
            c.drawCircle(cx, cy, r, paint);
            paint.setColor(Ui.TEXT);
            // On the page of the most used apps nothing is uninstalled: the app is taken off the page.
            Glyph.draw(c, frequent ? Glyph.MINUS : Glyph.TRASH, cx - r * 0.62f, cy - r * 0.62f, r * 1.24f, paint,
                    frequent ? 2.6f : 2.2f, scratch);
        }
        float pin = pinIn.get();
        if (pin > 0.01f) {
            float r = Ui.uf(16) * pin;
            float cx = left + s - Ui.uf(6);
            float cy = top + Ui.uf(8);
            paint.setColor(Ui.TEXT);
            c.drawCircle(cx, cy, r, paint);
            paint.setColor(0xFF181818);
            Glyph.draw(c, Glyph.TACK, cx - r * 0.66f, cy - r * 0.66f, r * 1.32f, paint, 2.2f, scratch);
        }
    }

    private boolean onDeleteBadge(float x, float y) {
        if (!edit || !deletable()) return false;
        float left = (getWidth() - artSize()) / 2f;
        float cx = left + Ui.uf(6);
        float cy = iconTop() + Ui.uf(8);
        float r = Ui.uf(30);
        return Math.abs(x - cx) < r && Math.abs(y - cy) < r;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                tracking = true;
                longFired = false;
                setPressed(true);
                App.MAIN.postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (tracking && !longFired
                        && (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop)) {
                    App.MAIN.removeCallbacks(longPress);
                    setPressed(false);
                    if (edit) {
                        // In edit mode an icon follows the finger straight away.
                        longFired = true;
                        home.onIconLongPress(this);
                    } else {
                        tracking = false;
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                App.MAIN.removeCallbacks(longPress);
                setPressed(false);
                if (tracking && !longFired) {
                    if (onDeleteBadge(e.getX(), e.getY())) home.onIconDelete(this);
                    else performClick();
                }
                tracking = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                App.MAIN.removeCallbacks(longPress);
                setPressed(false);
                tracking = false;
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        home.onIconClick(this);
        return true;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) && event.isTracking() && !event.isCanceled()) {
            performClick();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            event.startTracking();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            home.showIconMenu(this);
            return true;
        }
        return super.onKeyLongPress(keyCode, event);
    }
}
