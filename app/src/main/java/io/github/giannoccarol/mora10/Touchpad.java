/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.app.Instrumentation;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

/**
 * A keyboard whose keys feel the finger (the Unihertz Titan phones). Android hands what the
 * finger does on it to the window in front as a touchpad that is not the screen: positions on
 * the keyboard, which no view of the launcher reads. Here a slide becomes the moves of a
 * trackpad, so the focus goes from icon to icon and from row to row as it does on a Classic, and
 * a short tap presses what has the focus.
 *
 * The moves are given to the window as arrow keys, the way Android gives it a trackpad's: they
 * go to whoever handles keys (the home, the Hub, the search) and, when nobody does, move the
 * focus to the next view that way. An app may not send keys through Android's own path, not
 * even to itself, so the last step of that path, the move of the focus, is done here. Android
 * itself leaves the touch mode when a finger lands on such a keyboard, which shows the focus.
 *
 * Pressing a key touches the keyboard too. A touch during which a key went down is typing, and
 * moves nothing; so is one that starts right after a key.
 */
public final class Touchpad {
    private Touchpad() {
    }

    /** Parts of the wider side of the keyboard the finger crosses for one move. */
    private static final float STEPS = 7f;
    /** The step when the keyboard does not say how large it is. */
    private static final float STEP = 130f;
    /** A tap lasts no longer than this. */
    private static final long TAP = 300;
    /** A touch this soon after a key is still typing. */
    private static final long TYPING = 250;

    private static boolean touching;
    private static boolean typing;
    private static boolean moved;
    private static float downX;
    private static float downY;
    private static float fromX;
    private static float fromY;
    private static long downAt;
    private static long keyAt;

    /**
     * For onGenericMotionEvent of an activity or a dialog, where the motions no view took end.
     *
     * @param window the window the motion came to
     * @param target who takes its keys: the activity or the dialog itself
     * @return true when it came from a keyboard that feels the finger, and was used
     */
    public static boolean onMotion(MotionEvent e, Window window, Window.Callback target) {
        int source = e.getSource();
        // A touchpad that is not a pointer: a mouse, or a laptop's touchpad that moves an arrow
        // on the screen, clicks and scrolls by itself.
        if ((source & InputDevice.SOURCE_TOUCHPAD) != InputDevice.SOURCE_TOUCHPAD
                || (source & InputDevice.SOURCE_CLASS_POINTER) != 0 || window == null) {
            return false;
        }
        float x = e.getX();
        float y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touching = true;
                typing = e.getEventTime() - keyAt < TYPING;
                moved = false;
                downX = fromX = x;
                downY = fromY = y;
                downAt = e.getEventTime();
                return true;
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP: {
                boolean up = e.getActionMasked() == MotionEvent.ACTION_UP;
                if (!touching || typing) {
                    if (up) touching = false;
                    return true;
                }
                float step = step(e);
                // A few moves at most for one report of the finger, however far it jumped.
                for (int i = 0; i < 4; i++) {
                    float dx = x - fromX;
                    float dy = y - fromY;
                    if (Math.abs(dx) >= step && Math.abs(dx) >= Math.abs(dy)) {
                        send(window, target, dx > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT);
                        fromX += Math.signum(dx) * step;
                        // What the finger drifted the other way is forgotten: a slide along a
                        // row does not end a row lower.
                        fromY = y;
                    } else if (Math.abs(dy) >= step) {
                        send(window, target, dy > 0 ? KeyEvent.KEYCODE_DPAD_DOWN : KeyEvent.KEYCODE_DPAD_UP);
                        fromY += Math.signum(dy) * step;
                        fromX = x;
                    } else {
                        break;
                    }
                    moved = true;
                }
                if (up) {
                    // The finger left: where it lifted counted as the end of the slide, or it
                    // never went anywhere and was a tap.
                    touching = false;
                    float still = step / 3f;
                    if (!moved && e.getEventTime() - downAt <= TAP && Math.abs(x - downX) < still
                            && Math.abs(y - downY) < still) {
                        send(window, target, KeyEvent.KEYCODE_DPAD_CENTER);
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN:
                // A second finger: the hand is resting on the keys, or typing with two thumbs.
                typing = true;
                return true;
            case MotionEvent.ACTION_CANCEL:
                touching = false;
                return true;
            default:
                return true;
        }
    }

    /** For dispatchKeyEvent of the same windows: a key of the keyboard means the finger is typing. */
    public static void onKey(KeyEvent e) {
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
                // The moves made here, or a trackpad's: not typing.
                return;
            default:
                keyAt = e.getEventTime();
                if (touching) typing = true;
        }
    }

    private static float step(MotionEvent e) {
        InputDevice d = e.getDevice();
        if (d == null) return STEP;
        InputDevice.MotionRange rx = d.getMotionRange(MotionEvent.AXIS_X, e.getSource());
        InputDevice.MotionRange ry = d.getMotionRange(MotionEvent.AXIS_Y, e.getSource());
        float wide = Math.max(rx == null ? 0f : rx.getRange(), ry == null ? 0f : ry.getRange());
        return wide > 0f ? wide / STEPS : STEP;
    }

    private static void send(Window window, Window.Callback target, int code) {
        View decor = window.peekDecorView();
        if (decor == null) return;
        if (decor.isInTouchMode()) {
            // Android left the touch mode when the finger landed, on the versions tried (11 and
            // 16). Where it did not, it is asked to: the focus shows, and the next move moves it.
            try {
                new Instrumentation().setInTouchMode(false);
            } catch (RuntimeException refused) {
                // The focus stays hidden: the keyboard's surface moves nothing on this phone.
            }
            return;
        }
        long now = SystemClock.uptimeMillis();
        boolean taken = target.dispatchKeyEvent(key(now, KeyEvent.ACTION_DOWN, code));
        if (!taken && code != KeyEvent.KEYCODE_DPAD_CENTER) moveFocus(decor, code);
        target.dispatchKeyEvent(key(now, KeyEvent.ACTION_UP, code));
    }

    private static KeyEvent key(long at, int action, int code) {
        return new KeyEvent(at, at, action, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0,
                InputDevice.SOURCE_DPAD);
    }

    /** What Android does with an arrow nobody took: the focus goes to the next view that way. */
    private static void moveFocus(View decor, int code) {
        int direction = code == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT
                : code == KeyEvent.KEYCODE_DPAD_RIGHT ? View.FOCUS_RIGHT
                : code == KeyEvent.KEYCODE_DPAD_UP ? View.FOCUS_UP : View.FOCUS_DOWN;
        View focused = decor.findFocus();
        if (focused == null) {
            decor.restoreDefaultFocus();
            return;
        }
        View next = focused.focusSearch(direction);
        if (next != null && next != focused) {
            // Where the focus was, as the next view sees it: it picks its nearest part.
            Rect from = new Rect();
            focused.getFocusedRect(from);
            if (decor instanceof ViewGroup) {
                ((ViewGroup) decor).offsetDescendantRectToMyCoords(focused, from);
                ((ViewGroup) decor).offsetRectIntoDescendantCoords(next, from);
            }
            if (next.requestFocus(direction, from)) return;
        }
        decor.dispatchUnhandledMove(focused, direction);
    }
}
