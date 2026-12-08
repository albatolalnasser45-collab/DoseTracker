package com.cs526.dosetracker.util;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

/**
 * In-app language switch (English / Arabic / phone language).
 * Activities apply it in BaseActivity.attachBaseContext; background code (notifications,
 * SMS text, voice) uses {@link #wrap} so it speaks the same language as the screens.
 */
public final class LocaleUtil {

    private LocaleUtil() {
    }

    /** The language the user chose in the app, or the phone's language. */
    public static Locale appLocale(Context context) {
        String language = AppPrefs.getLanguage(context);
        if (language == null || language.isEmpty()) {
            return Resources.getSystem().getConfiguration().getLocales().get(0);
        }
        return Locale.forLanguageTag(language);
    }

    /** The language a given (already wrapped) context is showing. */
    public static Locale locale(Context context) {
        return context.getResources().getConfiguration().getLocales().get(0);
    }

    public static boolean isArabic(Context context) {
        return "ar".equals(locale(context).getLanguage());
    }

    /** A context whose resources use the app language. */
    public static Context wrap(Context context) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(appLocale(context));
        return context.createConfigurationContext(config);
    }
}
