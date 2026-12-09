/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import io.github.giannoccarol.mora10.Glyph;
import io.github.giannoccarol.mora10.HomeActivity;
import io.github.giannoccarol.mora10.Ui;

/**
 * An Active Frame: the minimised app as a large tile. Under the picture a light strip carries the
 * app's icon and name and, at its right end, the cross that closes the app. The strip turns to
 * the accent colour on the frame that has the focus.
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
    private LinearGradient strip;
    private int stripTop = -1;

    public FrameView(Context context) {
        super(context);
        home = (HomeActivity) context;
        setFocusable(true);
        setClickable(true);
        text.setTypeface(Ui.regular);
        text.setTextSize(Ui.uf(23));
        small.setTypeface(Ui.regular);
        small.setTextSize(Ui.uf(21));
        small.setColor(0xE6FFFFFF);
    }

    /** Height of the strip under the picture. */
    public static int footer() {
        return Ui.u(46);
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

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        int foot = footer();
        int body = h - foot;
        if (info == null) return;
        boolean active = isFocused() || isPressed();

        // A soft shadow lifts the tile off the wallpaper.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        paint.setShadowLayer(Ui.uf(9), 0, Ui.uf(3), 0x70000000);
        c.drawRect(0, 0, w, h, paint);
        paint.clearShadowLayer();
        if (info.thumb != null) {
            Bitmap b = info.thumb;
            // Fill the tile's width and keep the top of the app, as a minimised window would.
            int from = Math.min(info.thumbTop, b.getHeight() - 1);
            int srcH = Math.min(b.getHeight() - from, Math.round(b.getWidth() * (body / (float) w)));
            src.set(0, from, b.getWidth(), from + srcH);
            dst.set(0, 0, w, body);
            paint.setColor(0xFF000000);
            c.drawRect(dst, paint);
            paint.setColor(0xFFFFFFFF);
            c.drawBitmap(b, src, dst, paint);
        } else {
            paint.setColor(info.app != null ? info.app.tint : 0xFF202020);
            c.drawRect(0, 0, w, body, paint);
            boolean hasText = snippet != null && snippet.length() > 0;
            int s = Ui.u(hasText ? 72 : 100);
            float top = hasText ? Ui.uf(20) : (body - s) / 2f;
            if (info.app != null && info.app.icon != null) {
                Bitmap icon = info.app.icon;
                src.set(0, 0, icon.getWidth(), icon.getHeight());
                dst.set((w - s) / 2f, top, (w + s) / 2f, top + s);
                paint.setColor(0xFFFFFFFF);
                c.drawBitmap(icon, src, dst, paint);
            }
            if (hasText) {
                int pad = Ui.u(16);
                if (snippetLayout == null || snippetLayout.getWidth() != w - 2 * pad) {
                    snippetLayout = StaticLayout.Builder.obtain(snippet, 0, snippet.length(), small, w - 2 * pad)
                            .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2)
                            .setEllipsize(TextUtils.TruncateAt.END).build();
                }
                c.save();
                c.translate(pad, top + s + Ui.uf(10));
                snippetLayout.draw(c);
                c.restore();
            }
        }

        // The strip: icon and name on the left, close on the right.
        if (active) {
            paint.setColor(Ui.ACCENT);
            c.drawRect(0, body, w, h, paint);
        } else {
            if (strip == null || stripTop != body) {
                strip = new LinearGradient(0, body, 0, h, 0xFFFCFCFC, 0xFFE2E2E2, Shader.TileMode.CLAMP);
                stripTop = body;
            }
            paint.setShader(strip);
            c.drawRect(0, body, w, h, paint);
            paint.setShader(null);
            paint.setColor(0xFFBDBDBD);
            c.drawRect(0, body, w, body + Math.max(1, Ui.u(1)), paint);
        }
        int ink = active ? 0xFFFFFFFF : 0xFF2B2B2B;
        float x = Ui.uf(8);
        if (info.app != null && info.app.icon != null && info.thumb != null) {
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
        text.setColor(ink);
        String label = TextUtils.ellipsize(info.label == null ? "" : info.label, text,
                w - x - closeW, TextUtils.TruncateAt.END).toString();
        c.drawText(label, x, body + foot / 2f + Ui.uf(8), text);
        if (closeArmed) {
            paint.setColor(Ui.DANGER);
            c.drawRect(w - closeW, body, w, h, paint);
            ink = 0xFFFFFFFF;
        }
        paint.setColor(active || closeArmed ? 0xFFFFFFFF : 0xFF5C5C5C);
        Glyph.draw(c, Glyph.CLOSE, w - closeW / 2f - cs / 2, body + (foot - cs) / 2f, cs, paint, 1.6f, scratch);

        if (badge > 0) {
            float r = Ui.uf(18);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.DANGER);
            c.drawCircle(w - r - Ui.uf(8), r + Ui.uf(8), r, paint);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Ui.semibold);
            text.setColor(0xFFFFFFFF);
            float size = text.getTextSize();
            text.setTextSize(Ui.uf(21));
            c.drawText(badge > 99 ? "99+" : String.valueOf(badge), w - r - Ui.uf(8), r + Ui.uf(15), text);
            text.setTextSize(size);
            text.setTypeface(Ui.regular);
            text.setTextAlign(Paint.Align.LEFT);
        }

        // A hairline all round; the frame with the focus gets the accent colour instead.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(active ? Ui.uf(3) : Math.max(1f, Ui.uf(1.2f)));
        paint.setColor(active ? Ui.ACCENT : 0x8C000000);
        float in = paint.getStrokeWidth() / 2f;
        c.drawRect(in, in, w - in, h - in, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private boolean onClose(float x, float y) {
        return y > getHeight() - footer() - Ui.u(16) && x > getWidth() - footer() - Ui.u(34);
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
