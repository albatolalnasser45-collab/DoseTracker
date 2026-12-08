package com.cs526.dosetracker.util;

import android.os.SystemClock;

/**
 * Which account has entered its PIN since the app started (-1 = none).
 * The app locks again when it has been in the background for {@link #AUTO_LOCK_MS}.
 */
public final class Session {

    /** Lock after 5 minutes away from the app. */
    public static final long AUTO_LOCK_MS = 5 * 60 * 1000L;

    private static long unlockedUserId = -1;
    private static long pausedAt;

    private Session() {
    }

    public static boolean isUnlocked(long userId) {
        return userId > 0 && unlockedUserId == userId;
    }

    public static void unlock(long userId) {
        unlockedUserId = userId;
        pausedAt = 0;
    }

    public static void lock() {
        unlockedUserId = -1;
        pausedAt = 0;
    }

    /** Called when any screen pauses. */
    public static void markPaused() {
        pausedAt = SystemClock.elapsedRealtime();
    }

    /** Called when any screen resumes: true if the app was away long enough to lock. */
    public static boolean expiredOnResume() {
        boolean expired = pausedAt > 0 && SystemClock.elapsedRealtime() - pausedAt > AUTO_LOCK_MS;
        pausedAt = 0;
        return expired;
    }
}
