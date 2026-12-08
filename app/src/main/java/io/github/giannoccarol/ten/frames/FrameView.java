/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.ten.frames;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import io.github.giannoccarol.ten.Glyph;
import io.github.giannoccarol.ten.HomeActivity;
import io.github.giannoccarol.ten.Ui;

/**
 * An Active Frame: the minimised app as a large tile, with its name and a close button.
 *
 * With a task screenshot (privileged mode) the tile shows the app as it was left. Without one it
 * shows the app's icon on a colour taken from it, and the newest Hub item of that app.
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
    private String snippet;
    private StaticLayout snippetLayout;
    private int badge;
    private boolean closeArmed;

    public FrameView(Context context) {
        super(context);
        home = (HomeActivity) context;
        setFocusable(true);
        setClickable(true);
        text.setTypeface(Ui.regular);
        text.setTextSize(Ui.uf(24));
        text.setColor(Ui.TEXT);
        small.setTypeface(Ui.regular);
        small.setTextSize(Ui.uf(21));
        small.setColor(0xE6FFFFFF);
    }

    public void bind(FrameInfo f) {
        info = f;
        setContentDescription(f.label);
        invalidate();
    }

    public void setSnippet(String s) {
        if (!TextUtils.equals(s, snippet)) {
            snippet = s;
            snippetLayout = null;
            invalidate();
        }
    }

    public void setBadge(int count) {
        if (badge != count) {
            badge = count;
            invalidate();
        }
    }

    private int footer() {
        return Ui.u(50);
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        int body = h - footer();
        if (info == null) return;

        paint.setStyle(Paint.Style.FILL);
        if (info.thumb != null) {
            Bitmap b = info.thumb;
            // Fill the tile's width and keep the top of the app, as a minimised window would.
            int srcH = Math.min(b.getHeight(), Math.round(b.getWidth() * (body / (float) w)));
            src.set(0, 0, b.getWidth(), srcH);
            dst.set(0, 0, w, body);
            paint.setColor(0xFF000000);
            c.drawRect(dst, paint);
            paint.setColor(0xFFFFFFFF);
            c.drawBitmap(b, src, dst, paint);
        } else {
            paint.setColor(info.app != null ? info.app.tint : 0xFF202020);
            c.drawRect(0, 0, w, body, paint);
            boolean hasText = snippet != null && snippet.length() > 0;
            int s = Ui.u(hasText ? 76 : 104);
            float top = hasText ? Ui.uf(22) : (body - s) / 2f;
            if (info.app != null && info.app.icon != null) {
                Bitmap icon = info.app.icon;
                src.set(0, 0, icon.getWidth(), icon.getHeight());
                dst.set((w - s) / 2f, top, (w + s) / 2f, top + s);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(icon, src, dst, paint);
            }
            if (hasText) {
                int pad = Ui.u(18);
                if (snippetLayout == null || snippetLayout.getWidth() != w - 2 * pad) {
                    snippetLayout = StaticLayout.Builder.obtain(snippet, 0, snippet.length(), small, w - 2 * pad)
                            .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2)
                            .setEllipsize(TextUtils.TruncateAt.END).build();
                }
                c.save();
                c.translate(pad, top + s + Ui.uf(12));
                snippetLayout.draw(c);
                c.restore();
            }
        }

        // Footer: name on the left, close on the right.
        paint.setColor(0xF20C0C0C);
        c.drawRect(0, body, w, h, paint);
        float cs = Ui.uf(26);
        float cx = w - footer() / 2f - Ui.uf(4);
        String label = TextUtils.ellipsize(info.label == null ? "" : info.label, text,
                w - footer() - Ui.u(28), TextUtils.TruncateAt.END).toString();
        c.drawText(label, Ui.uf(14), body + footer() / 2f + Ui.uf(8), text);
        if (closeArmed) {
            paint.setColor(Ui.withAlpha(Ui.DANGER, 0.9f));
            c.drawRect(w - footer() - Ui.uf(8), body, w, h, paint);
        }
        paint.setColor(Ui.TEXT);
        Glyph.draw(c, Glyph.CLOSE, cx - cs / 2, body + (footer() - cs) / 2f, cs, paint, 2.2f, scratch);

        if (badge > 0) {
            float r = Ui.uf(18);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.DANGER);
            c.drawCircle(w - r - Ui.uf(8), r + Ui.uf(8), r, paint);
            Paint.Align old = text.getTextAlign();
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Ui.semibold);
            float size = text.getTextSize();
            text.setTextSize(Ui.uf(21));
            c.drawText(badge > 99 ? "99+" : String.valueOf(badge), w - r - Ui.uf(8), r + Ui.uf(15), text);
            text.setTextSize(size);
            text.setTypeface(Ui.regular);
            text.setTextAlign(old);
        }

        boolean active = isFocused() || isPressed();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.uf(active ? 5 : 1.5f));
        paint.setColor(active ? Ui.ACCENT : 0x40FFFFFF);
        float in = paint.getStrokeWidth() / 2f;
        c.drawRect(in, in, w - in, h - in, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private boolean onClose(float x, float y) {
        return y > getHeight() - footer() - Ui.u(14) && x > getWidth() - footer() - Ui.u(30);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                closeArmed = onClose(e.getX(), e.getY());
                break;
            case MotionEvent.ACTION_UP:
                if (closeArmed && onClose(e.getX(), e.getY())) {
                    closeArmed = false;
                    setPressed(false);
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
        if (keyCode == KeyEvent.KEYCODE_DEL || keyCode == KeyEvent.KEYCODE_FORWARD_DEL) {
            home.closeFrame(this);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            performClick();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}
