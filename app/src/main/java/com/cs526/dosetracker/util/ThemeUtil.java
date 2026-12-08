package com.cs526.dosetracker.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.TypedValue;

/** Reads colours from the current theme so both normal and high-contrast themes work. */
public final class ThemeUtil {

    private ThemeUtil() {
    }

    public static int color(Context context, int attr) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        if (value.resourceId != 0) {
            return context.getColor(value.resourceId);
        }
        return value.data;
    }

    public static ColorStateList colorList(Context context, int attr) {
        return ColorStateList.valueOf(color(context, attr));
    }
}
