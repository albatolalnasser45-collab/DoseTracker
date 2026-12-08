package com.cs526.dosetracker.util;

import android.content.Context;
import android.text.format.DateFormat;

import com.cs526.dosetracker.R;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.FormatStyle;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Conversions between java.time values, the ISO-8601 strings stored in SQLite, and screen text. */
public final class DateTimeUtil {

    /** Format used in the database, e.g. 2026-11-18T08:00 (sorts chronologically as text). */
    public static final DateTimeFormatter DB_DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm", Locale.US);
    public static final DateTimeFormatter DB_DATE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US);

    private DateTimeUtil() {
    }

    // ------------------------------------------------------------------ database strings

    public static String toDb(LocalDateTime time) {
        return time == null ? null : time.truncatedTo(ChronoUnit.MINUTES).format(DB_DATE_TIME);
    }

    public static String toDb(LocalDate date) {
        return date == null ? null : date.format(DB_DATE);
    }

    public static LocalDateTime parseDateTime(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        try {
            if (text.length() == 10) {                       // date only
                return LocalDate.parse(text, DB_DATE).atStartOfDay();
            }
            return LocalDateTime.parse(text.length() > 16 ? text.substring(0, 16) : text, DB_DATE_TIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static LocalDate parseDate(String text) {
        if (text == null || text.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(text.substring(0, 10), DB_DATE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static long toEpochMillis(LocalDateTime time) {
        return time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    // ------------------------------------------------------------------ screen text
    // Every display method takes a Context so dates use the app's language (LocaleUtil).

    /** "08:00" or "8:00 AM" depending on the phone's 24-hour setting. */
    public static String formatTime(Context context, LocalTime time) {
        String pattern = DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm a";
        return time.format(DateTimeFormatter.ofPattern(pattern, LocaleUtil.locale(context)));
    }

    public static String formatTime(Context context, LocalDateTime time) {
        return formatTime(context, time.toLocalTime());
    }

    /** "Wednesday, 18 November 2026" */
    public static String formatDateLong(Context context, LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
                .withLocale(LocaleUtil.locale(context)));
    }

    /** "Wednesday, 18 November" (Today header). */
    public static String formatDateNoYear(Context context, LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", LocaleUtil.locale(context)));
    }

    /** "18 Nov 2026" */
    public static String formatDateMedium(Context context, LocalDate date) {
        return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(LocaleUtil.locale(context)));
    }

    /** "Wed 18 Nov" */
    public static String formatDayShort(Context context, LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("EEE d MMM", LocaleUtil.locale(context)));
    }

    /** "Wednesday" */
    public static String formatWeekday(Context context, LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("EEEE", LocaleUtil.locale(context)));
    }

    /** Today / Tomorrow / Yesterday, otherwise a short date. */
    public static String friendlyDay(Context context, LocalDate date) {
        LocalDate today = LocalDate.now();
        if (date.equals(today)) {
            return context.getString(R.string.day_today);
        } else if (date.equals(today.plusDays(1))) {
            return context.getString(R.string.day_tomorrow);
        } else if (date.equals(today.minusDays(1))) {
            return context.getString(R.string.day_yesterday);
        }
        return formatDayShort(context, date);
    }

    /** "Today 20:00", "Tomorrow 8:00 AM", "Mon 23 Nov 08:00". */
    public static String friendlyDateTime(Context context, LocalDateTime time) {
        return friendlyDay(context, time.toLocalDate()) + " " + formatTime(context, time);
    }
}
