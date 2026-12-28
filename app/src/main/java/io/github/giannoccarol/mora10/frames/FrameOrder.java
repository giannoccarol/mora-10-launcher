/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.frames;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The order the user gave the frames by hand, over the one the system gives them: the app used
 * last first. What has not been used since stays as it was arranged; what has goes before it, the
 * last one first, as a frame that has just been left always does.
 *
 * Nothing here says when an app was used. It is read from the two orders: the apps that have not
 * been used since are the end of the list the system gives now, in the order they had then.
 *
 * Plain Java, no Android in it.
 */
final class FrameOrder {
    private FrameOrder() {}

    /**
     * @param now the apps as the system gives them, the last used first
     * @param then the same as it was when the user arranged them
     * @param arranged the order the user gave them
     * @return the apps of {@code now}, each once, in the order to show them in
     */
    static List<String> apply(List<String> now, List<String> then, List<String> arranged) {
        int from = now.size();
        int at = then.size();
        while (from > 0) {
            int found = then.subList(0, at).lastIndexOf(now.get(from - 1));
            if (found < 0) break;
            at = found;
            from--;
        }
        ArrayList<String> out = new ArrayList<>(now.subList(0, from));
        ArrayList<String> rest = new ArrayList<>(now.subList(from, now.size()));
        Collections.sort(rest, (a, b) -> Integer.compare(place(arranged, a), place(arranged, b)));
        out.addAll(rest);
        return out;
    }

    private static int place(List<String> arranged, String name) {
        int i = arranged.indexOf(name);
        return i < 0 ? Integer.MAX_VALUE : i;
    }
}
