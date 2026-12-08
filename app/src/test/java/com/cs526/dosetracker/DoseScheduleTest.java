package com.cs526.dosetracker;

import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.DoseSchedule;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** Local unit tests for the dose-scheduling logic (run with: gradlew test). */
public class DoseScheduleTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 18, 8, 0);
    private static final int TWICE_A_DAY = 720;
    private static final int EVERY_8_HOURS = 480;
    private static final int ONCE_A_WEEK = 10080;

    private static LocalDateTime at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 11, day, hour, minute);
    }

    @Test
    public void nextDose_beforeStart_returnsStart() {
        assertEquals(START, DoseSchedule.nextDoseAtOrAfter(START, TWICE_A_DAY, null, at(17, 10, 0)));
    }

    @Test
    public void nextDose_exactlyAtDoseTime_returnsThatDose() {
        assertEquals(START, DoseSchedule.nextDoseAtOrAfter(START, TWICE_A_DAY, null, START));
        assertEquals(at(18, 20, 0), DoseSchedule.nextDoseAtOrAfter(START, TWICE_A_DAY, null, at(18, 20, 0)));
    }

    @Test
    public void nextDose_justAfterDose_returnsFollowingDose() {
        assertEquals(at(18, 20, 0),
                DoseSchedule.nextDoseAtOrAfter(START, TWICE_A_DAY, null, START.plusSeconds(1)));
        assertEquals(at(18, 20, 0),
                DoseSchedule.nextDoseAtOrAfter(START, TWICE_A_DAY, null, START.plusNanos(1)));
    }

    @Test
    public void nextDose_rollsOverToNextDay() {
        assertEquals(at(19, 8, 0), DoseSchedule.nextDoseAtOrAfter(START, TWICE_A_DAY, null, at(18, 20, 1)));
    }

    @Test
    public void nextDose_afterEndDate_returnsNull() {
        LocalDate end = LocalDate.of(2026, 11, 18);
        assertNull(DoseSchedule.nextDoseAtOrAfter(START, TWICE_A_DAY, end, at(18, 20, 1)));
    }

    @Test
    public void nextDose_endDateIsInclusive() {
        LocalDate end = LocalDate.of(2026, 11, 19);
        assertEquals(at(19, 20, 0), DoseSchedule.nextDoseAtOrAfter(START, TWICE_A_DAY, end, at(19, 19, 0)));
    }

    @Test
    public void nextDose_invalidFrequency_returnsNull() {
        assertNull(DoseSchedule.nextDoseAtOrAfter(START, 0, null, START));
    }

    @Test
    public void dosesOnStartDay_onlyFromFirstDose() {
        List<LocalDateTime> expected = Arrays.asList(at(18, 8, 0), at(18, 16, 0));
        assertEquals(expected, DoseSchedule.doseTimesOnDay(START, EVERY_8_HOURS, null, LocalDate.of(2026, 11, 18)));
    }

    @Test
    public void dosesOnLaterDay_includeMidnightDose() {
        List<LocalDateTime> expected = Arrays.asList(at(19, 0, 0), at(19, 8, 0), at(19, 16, 0));
        assertEquals(expected, DoseSchedule.doseTimesOnDay(START, EVERY_8_HOURS, null, LocalDate.of(2026, 11, 19)));
    }

    @Test
    public void weeklyDose_onlyOnSameWeekday() {
        assertEquals(Collections.singletonList(at(25, 8, 0)),
                DoseSchedule.doseTimesOnDay(START, ONCE_A_WEEK, null, LocalDate.of(2026, 11, 25)));
        assertEquals(Collections.<LocalDateTime>emptyList(),
                DoseSchedule.doseTimesOnDay(START, ONCE_A_WEEK, null, LocalDate.of(2026, 11, 20)));
    }

    @Test
    public void dosesBetween_stopAtEndDate() {
        LocalDate end = LocalDate.of(2026, 11, 19);
        List<LocalDateTime> doses = DoseSchedule.doseTimesBetween(START, TWICE_A_DAY, end,
                at(18, 0, 0), at(25, 0, 0));
        assertEquals(Arrays.asList(at(18, 8, 0), at(18, 20, 0), at(19, 8, 0), at(19, 20, 0)), doses);
    }

    @Test
    public void adherencePercent_rounds() {
        assertEquals(0, DoseSchedule.adherencePercent(0, 0));
        assertEquals(75, DoseSchedule.adherencePercent(3, 4));
        assertEquals(67, DoseSchedule.adherencePercent(2, 3));
        assertEquals(100, DoseSchedule.adherencePercent(5, 5));
    }

    // ------------------------------------------------------------------ streak

    private static Map<LocalDate, int[]> days(int[]... takenTotalPerDayEndingToday) {
        Map<LocalDate, int[]> map = new HashMap<>();
        LocalDate today = LocalDate.of(2026, 11, 18);
        for (int i = 0; i < takenTotalPerDayEndingToday.length; i++) {
            int daysAgo = takenTotalPerDayEndingToday.length - 1 - i;
            if (takenTotalPerDayEndingToday[i] != null) {
                map.put(today.minusDays(daysAgo), takenTotalPerDayEndingToday[i]);
            }
        }
        return map;
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 18);

    @Test
    public void streak_countsPerfectDaysIncludingToday() {
        assertEquals(3, DoseSchedule.streakDays(TODAY, days(new int[]{2, 2}, new int[]{3, 3}, new int[]{1, 1}), 365));
    }

    @Test
    public void streak_todayNotStartedStillKeepsYesterday() {
        assertEquals(2, DoseSchedule.streakDays(TODAY, days(new int[]{2, 2}, new int[]{3, 3}, null), 365));
    }

    @Test
    public void streak_brokenByMissedDay() {
        assertEquals(1, DoseSchedule.streakDays(TODAY, days(new int[]{2, 2}, new int[]{1, 3}, new int[]{2, 2}), 365));
    }

    @Test
    public void streak_resetBySkipToday() {
        assertEquals(0, DoseSchedule.streakDays(TODAY, days(new int[]{2, 2}, new int[]{1, 2}), 365));
    }

    @Test
    public void streak_emptyHistoryIsZero() {
        assertEquals(0, DoseSchedule.streakDays(TODAY, new HashMap<LocalDate, int[]>(), 365));
    }

    @Test
    public void databaseStrings_roundTrip() {
        LocalDateTime t = LocalDateTime.of(2026, 11, 18, 8, 5, 42);
        assertEquals("2026-11-18T08:05", DateTimeUtil.toDb(t));
        assertEquals(LocalDateTime.of(2026, 11, 18, 8, 5), DateTimeUtil.parseDateTime("2026-11-18T08:05"));
        assertEquals(LocalDate.of(2026, 11, 18), DateTimeUtil.parseDate("2026-11-18T08:05"));
        assertEquals("2026-11-19", DateTimeUtil.toDb(LocalDate.of(2026, 11, 19)));
        assertNull(DateTimeUtil.parseDateTime("not a date"));
        assertNull(DateTimeUtil.parseDateTime(null));
    }
}
