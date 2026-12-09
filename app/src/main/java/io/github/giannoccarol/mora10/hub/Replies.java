/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/**
 * Answering from the Hub. Messaging apps attach a "reply" action with a text input to their
 * notifications (the same one used by the notification shade, watches and cars); the Hub fills
 * that input and fires the action, so the app itself sends the message.
 */
public final class Replies {
    private Replies() {}

    /** The action that accepts free text, or null when the notification cannot be answered. */
    public static Notification.Action findReply(Notification n) {
        if (n == null) return null;
        Notification.Action best = null;
        if (n.actions != null) {
            for (Notification.Action a : n.actions) {
                if (!hasFreeForm(a)) continue;
                if (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_REPLY) return a;
                if (best == null) best = a;
            }
        }
        if (best != null) return best;
        try {
            for (Notification.Action a : new Notification.WearableExtender(n).getActions()) {
                if (hasFreeForm(a)) return a;
            }
        } catch (RuntimeException ignored) {
            // Malformed extender data: treat as "no reply".
        }
        return null;
    }

    public static Notification.Action findMarkRead(Notification n) {
        if (n == null || n.actions == null) return null;
        for (Notification.Action a : n.actions) {
            if (a.getSemanticAction() == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ && a.actionIntent != null) {
                return a;
            }
        }
        return null;
    }

    private static boolean hasFreeForm(Notification.Action a) {
        if (a == null || a.actionIntent == null) return false;
        RemoteInput[] inputs = a.getRemoteInputs();
        if (inputs == null) return false;
        for (RemoteInput ri : inputs) {
            if (ri.getAllowFreeFormInput()) return true;
        }
        return false;
    }

    /** Sends the text through the notification's reply action. */
    public static boolean send(Context c, Notification.Action action, CharSequence message) {
        if (action == null || action.actionIntent == null) return false;
        RemoteInput[] inputs = action.getRemoteInputs();
        if (inputs == null || inputs.length == 0) return false;
        Bundle results = new Bundle();
        for (RemoteInput ri : inputs) {
            if (ri.getAllowFreeFormInput()) results.putCharSequence(ri.getResultKey(), message);
        }
        Intent fill = new Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        RemoteInput.addResultsToIntent(inputs, fill, results);
        RemoteInput.setResultsSource(fill, RemoteInput.SOURCE_FREE_FORM_INPUT);
        try {
            action.actionIntent.send(c, 0, fill);
            return true;
        } catch (PendingIntent.CanceledException e) {
            return false;
        }
    }

    public static boolean fire(Context c, PendingIntent pi) {
        if (pi == null) return false;
        try {
            pi.send(c, 0, null);
            return true;
        } catch (PendingIntent.CanceledException e) {
            return false;
        }
    }
}
