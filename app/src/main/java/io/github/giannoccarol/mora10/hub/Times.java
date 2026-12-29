/*
 * Copyright 2026 Lorenzo Giannoccaro
 * SPDX-License-Identifier: Apache-2.0
 */
package io.github.giannoccarol.mora10.hub;

/**
 * The time an app gives to its notification, which Android hands on as it is. Some count in seconds,
 * and would be in January 1970; some give the hour of what they remind of, which is still to come;
 * some a number that only puts them first or last. The Hub shows when a thing came.
 *
 * Plain Java, tried on the computer by tools/search-check.sh.
 */
public final class Times {
    private static final long HOUR = 60 * 60 * 1000L;
    private static final long DAY = 24 * HOUR;
    /** 2008, before the first Android phone: a time in milliseconds is never less. */
    private static final long OLDEST = 1_200_000_000_000L;
    /** The end of November 2026: the launcher came after, and so did all its Hub holds. */
    private static final long LAUNCHER = 1_796_000_000_000L;

    private Times() {}

    /**
     * The time of one message, in milliseconds, or 0 when what the app gives cannot be one. A chat
     * may be shown with messages of long ago, and a server's clock may be a little ahead: both stay.
     */
    public static long said(long time, long posted) {
        if (time > 0 && time < OLDEST) {
            long ms = time * 1000;
            return ms > posted - 365 * DAY && ms <= posted + DAY ? ms : 0;
        }
        return time < OLDEST || time > posted + DAY ? 0 : time;
    }

    /**
     * When an entry of the Hub came: the time the app gives, or when it was posted if that one is
     * still to come, or older than what the Hub keeps.
     */
    public static long came(long time, long posted, long keep) {
        long said = said(time, posted);
        return said > posted || said < posted - keep ? posted : said;
    }

    /** Whether the phone's clock is set: after a start without a network it may be years behind. */
    static boolean clockSet(long now) {
        return now > LAUNCHER;
    }

    /** From here on a time kept in the Hub's database is one that was still to come. */
    static long tooLate(long now) {
        return now + HOUR;
    }
}
