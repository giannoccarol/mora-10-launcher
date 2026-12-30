/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10;

import android.content.Context;
import android.view.KeyEvent;
import android.view.ViewConfiguration;

import io.github.giannoccarol.mora10.hub.HubPanel;
import io.github.giannoccarol.mora10.settings.Shortcuts;

import java.util.function.Consumer;

/** The keys of the phone while the Hub is open, wherever it is shown. */
final class HubKeys {
    private final Context context;
    /** Runs the shortcut of a letter ({@link Shortcuts}). */
    private final Consumer<String> shortcut;
    /** The letter pressed last, which waits to know whether it is held. */
    private KeyEvent letter;
    /** The letter whose shortcut has run while it was held: the rest of its press says nothing. */
    private int spent;

    HubKeys(Context context, Consumer<String> shortcut) {
        this.context = context;
        this.shortcut = shortcut;
    }

    /** The Hub has opened or closed. */
    void forget() {
        letter = null;
    }

    /** @return true when the key has been dealt with here */
    boolean take(KeyEvent e, HubPanel hub) {
        if (letter(e, hub)) return true;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
        int code = e.getKeyCode();
        boolean arrow = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_TAB;
        // Opened with a finger, the Hub has no focus yet: the first move of the trackpad gives it one.
        return arrow && hub.takeFocus() || hub.onShortcut(code, e);
    }

    /**
     * A letter held in the Hub runs its shortcut, as on the home. The letter's own command there
     * (N for the next entry) then waits for it to be let go; a letter without a shortcut does not
     * wait.
     */
    private boolean letter(KeyEvent e, HubPanel hub) {
        int code = e.getKeyCode();
        KeyEvent waiting = letter;
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
            spent = 0;
            letter = null;
            // Two letters typed one over the other: the first is let go by the second.
            if (waiting != null) hub.onShortcut(waiting.getKeyCode(), waiting);
            if (!hub.takesLetters() || !types(e) || e.isShiftPressed() || e.isAltPressed()
                    || Shortcuts.forKey(context, (char) e.getUnicodeChar()) == null) {
                return false;
            }
            letter = new KeyEvent(e);
            return true;
        }
        if (code == spent) {
            if (e.getAction() == KeyEvent.ACTION_UP) spent = 0;
            return true;
        }
        if (waiting == null || code != waiting.getKeyCode()) return false;
        if (e.getAction() == KeyEvent.ACTION_UP) {
            letter = null;
            if (!e.isCanceled()) hub.onShortcut(code, waiting);
        } else if (e.isLongPress() || e.getEventTime() - e.getDownTime() >= ViewConfiguration.getLongPressTimeout()) {
            letter = null;
            spent = code;
            Haptics.hold(hub);
            shortcut.accept(Shortcuts.forKey(context, (char) waiting.getUnicodeChar()));
        }
        return true;
    }

    /** A key that writes a letter, a digit or one of the signs a search may begin with. */
    static boolean types(KeyEvent e) {
        if (e.isCtrlPressed() || e.isMetaPressed()) return false;
        int code = e.getKeyCode();
        if (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_SPACE || code == KeyEvent.KEYCODE_TAB
                || code == KeyEvent.KEYCODE_DEL || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            return false;
        }
        int ch = e.getUnicodeChar();
        return ch > ' ' && (Character.isLetterOrDigit(ch) || ch == '+' || ch == '*' || ch == '#' || ch == '@');
    }
}
