package com.cs526.dosetracker.util;

import android.content.Context;
import android.content.SharedPreferences;

/** Small settings kept in SharedPreferences: accessibility, language and voice. */
public final class AppPrefs {

    private static final String FILE = "dosetracker_prefs";
    private static final String KEY_LARGE_TEXT = "large_text";
    private static final String KEY_HIGH_CONTRAST = "high_contrast";
    private static final String KEY_ASKED_NOTIFICATIONS = "asked_notifications";
    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_SPEAK_REMINDERS = "speak_reminders";
    private static final String KEY_CURRENT_USER = "current_user_id";
    private static final String KEY_SIGNED_OUT = "signed_out";

    /** Language codes for {@link #setLanguage}. Empty = follow the phone. */
    public static final String LANGUAGE_SYSTEM = "";
    public static final String LANGUAGE_ENGLISH = "en";
    public static final String LANGUAGE_ARABIC = "ar";

    /** Extra text scaling applied on top of the phone's own font size when "Extra large text" is on. */
    public static final float LARGE_TEXT_SCALE = 1.25f;

    private AppPrefs() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean isLargeText(Context context) {
        return prefs(context).getBoolean(KEY_LARGE_TEXT, false);
    }

    public static void setLargeText(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_LARGE_TEXT, value).apply();
    }

    public static boolean isHighContrast(Context context) {
        return prefs(context).getBoolean(KEY_HIGH_CONTRAST, false);
    }

    public static void setHighContrast(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_HIGH_CONTRAST, value).apply();
    }

    public static String getLanguage(Context context) {
        return prefs(context).getString(KEY_LANGUAGE, LANGUAGE_SYSTEM);
    }

    public static void setLanguage(Context context, String language) {
        prefs(context).edit().putString(KEY_LANGUAGE, language).apply();
    }

    /** Speak the medicine name aloud when a reminder arrives. On by default. */
    public static boolean isSpeakReminders(Context context) {
        return prefs(context).getBoolean(KEY_SPEAK_REMINDERS, true);
    }

    public static void setSpeakReminders(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_SPEAK_REMINDERS, value).apply();
    }

    /** The account that is using the app now, or -1. */
    public static long getCurrentUserId(Context context) {
        return prefs(context).getLong(KEY_CURRENT_USER, -1);
    }

    /** Remembers who signed in (or signed up) and clears the "signed out" state. */
    public static void setCurrentUser(Context context, long userId) {
        prefs(context).edit().putLong(KEY_CURRENT_USER, userId).putBoolean(KEY_SIGNED_OUT, false).apply();
    }

    /** "Log out": no current account; the next start shows the two-button account screen. */
    public static void signOut(Context context) {
        prefs(context).edit().remove(KEY_CURRENT_USER).putBoolean(KEY_SIGNED_OUT, true).apply();
    }

    public static boolean isSignedOut(Context context) {
        return prefs(context).getBoolean(KEY_SIGNED_OUT, false);
    }

    public static boolean hasAskedNotifications(Context context) {
        return prefs(context).getBoolean(KEY_ASKED_NOTIFICATIONS, false);
    }

    public static void setAskedNotifications(Context context) {
        prefs(context).edit().putBoolean(KEY_ASKED_NOTIFICATIONS, true).apply();
    }

    /** Changes whenever a setting that affects the look or language of the screens changes. */
    public static String styleKey(Context context) {
        return isLargeText(context) + "|" + isHighContrast(context) + "|" + getLanguage(context);
    }
}
