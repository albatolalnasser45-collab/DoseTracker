package com.cs526.dosetracker.util;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java scheduling maths (no Android classes) so it can be unit tested.
 *
 * A medication's doses form a fixed grid:  start, start + f, start + 2f, ...
 * where f is the frequency in minutes. The grid stops after the end date (inclusive).
 */
public final class DoseSchedule {

    /** Safety cap so a bad frequency can never produce an endless loop. */
    private static final int MAX_DOSES = 5000;

    private DoseSchedule() {
    }

    /**
     * Returns the first dose time that is at or after {@code from},
     * or {@code null} if the course has already finished.
     */
    public static LocalDateTime nextDoseAtOrAfter(LocalDateTime start, int frequencyMinutes,
                                                  LocalDate endDate, LocalDateTime from) {
        if (start == null || from == null || frequencyMinutes <= 0) {
            return null;
        }
        LocalDateTime candidate;
        if (!from.isAfter(start)) {
            candidate = start;
        } else {
            long diffMillis = Duration.between(start, from).toMillis();
            long freqMillis = frequencyMinutes * 60_000L;
            long steps = (diffMillis + freqMillis - 1) / freqMillis;   // ceiling division
            candidate = start.plusMinutes(steps * frequencyMinutes);
            if (candidate.isBefore(from)) {                            // sub-millisecond leftovers
                candidate = candidate.plusMinutes(frequencyMinutes);
            }
        }
        if (endDate != null && candidate.toLocalDate().isAfter(endDate)) {
            return null;
        }
        return candidate;
    }

    /** All dose times in the half-open window [fromInclusive, toExclusive). */
    public static List<LocalDateTime> doseTimesBetween(LocalDateTime start, int frequencyMinutes,
                                                       LocalDate endDate,
                                                       LocalDateTime fromInclusive,
                                                       LocalDateTime toExclusive) {
        List<LocalDateTime> result = new ArrayList<>();
        LocalDateTime t = nextDoseAtOrAfter(start, frequencyMinutes, endDate, fromInclusive);
        while (t != null && t.isBefore(toExclusive) && result.size() < MAX_DOSES) {
            result.add(t);
            t = t.plusMinutes(frequencyMinutes);
            if (endDate != null && t.toLocalDate().isAfter(endDate)) {
                break;
            }
        }
        return result;
    }

    /** All dose times that fall on the given calendar day. */
    public static List<LocalDateTime> doseTimesOnDay(LocalDateTime start, int frequencyMinutes,
                                                     LocalDate endDate, LocalDate day) {
        return doseTimesBetween(start, frequencyMinutes, endDate,
                day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    }

    /**
     * Days in a row on which every recorded dose was taken.
     * {@code days} maps a date to {taken, total recorded}. Today counts if everything
     * recorded so far was taken; a skipped or missed dose today resets the streak to 0.
     */
    public static int streakDays(LocalDate today, Map<LocalDate, int[]> days, int maxDays) {
        int streak = 0;
        int[] todayCounts = days.get(today);
        if (todayCounts != null && todayCounts[1] > 0) {
            if (todayCounts[0] < todayCounts[1]) {
                return 0;
            }
            streak = 1;
        }
        for (LocalDate day = today.minusDays(1); streak < maxDays; day = day.minusDays(1)) {
            int[] counts = days.get(day);
            if (counts == null || counts[1] == 0 || counts[0] < counts[1]) {
                break;
            }
            streak++;
        }
        return streak;
    }

    /** Adherence as a whole-number percentage; 0 when nothing was due. */
    public static int adherencePercent(int taken, int total) {
        if (total <= 0) {
            return 0;
        }
        return Math.round(taken * 100f / total);
    }
}
