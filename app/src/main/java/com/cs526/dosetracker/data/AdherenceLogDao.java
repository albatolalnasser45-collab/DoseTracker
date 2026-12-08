package com.cs526.dosetracker.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.cs526.dosetracker.model.AdherenceLog;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.DoseSchedule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.cs526.dosetracker.data.DatabaseHelper.LOG_ACTUAL_TIME;
import static com.cs526.dosetracker.data.DatabaseHelper.LOG_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.LOG_MEDICATION_ID;
import static com.cs526.dosetracker.data.DatabaseHelper.LOG_SCHEDULED_TIME;
import static com.cs526.dosetracker.data.DatabaseHelper.LOG_STATUS;
import static com.cs526.dosetracker.data.DatabaseHelper.TABLE_LOGS;

/** Reads and writes the adherence_logs table (FR-2, FR-5). */
public class AdherenceLogDao {

    private final DatabaseHelper helper;

    public AdherenceLogDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    /** Inserts the entry, or replaces the existing entry for the same dose. */
    public long upsert(AdherenceLog log) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.insertWithOnConflict(TABLE_LOGS, null, toValues(log),
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Inserts only if the dose has no entry yet. Returns -1 if one already existed. */
    public long insertIfAbsent(AdherenceLog log) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.insertWithOnConflict(TABLE_LOGS, null, toValues(log),
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    /** Removes the entry for one dose ("Undo"). */
    public int delete(long medicationId, String scheduledTime) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(TABLE_LOGS,
                LOG_MEDICATION_ID + " = ? AND " + LOG_SCHEDULED_TIME + " = ?",
                new String[]{String.valueOf(medicationId), scheduledTime});
    }

    public AdherenceLog find(long medicationId, String scheduledTime) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(TABLE_LOGS, null,
                LOG_MEDICATION_ID + " = ? AND " + LOG_SCHEDULED_TIME + " = ?",
                new String[]{String.valueOf(medicationId), scheduledTime},
                null, null, null)) {
            return c.moveToFirst() ? fromCursor(c) : null;
        }
    }

    /** One account's entries with scheduled time in [from, to), keyed by {@link AdherenceLog#key()}. */
    public Map<String, AdherenceLog> getLogsBetween(long userId, LocalDateTime from, LocalDateTime to) {
        Map<String, AdherenceLog> map = new HashMap<>();
        for (AdherenceLog log : queryBetween(userId, from, to)) {
            map.put(log.key(), log);
        }
        return map;
    }

    /** {taken, total recorded} per day from {@code from} to {@code to} inclusive, for one account. */
    public Map<LocalDate, int[]> getDailyCounts(long userId, LocalDate from, LocalDate to) {
        Map<LocalDate, int[]> days = new HashMap<>();
        for (AdherenceLog log : queryBetween(userId, from.atStartOfDay(), to.plusDays(1).atStartOfDay())) {
            LocalDate day = DateTimeUtil.parseDate(log.getScheduledTime());
            if (day == null) {
                continue;
            }
            int[] counts = days.get(day);
            if (counts == null) {
                counts = new int[2];
                days.put(day, counts);
            }
            if (log.isTaken()) {
                counts[0]++;
            }
            counts[1]++;
        }
        return days;
    }

    /** Current streak of fully-taken days (see {@link DoseSchedule#streakDays}). */
    public int getStreakDays(long userId, LocalDate today, int maxDays) {
        return DoseSchedule.streakDays(today,
                getDailyCounts(userId, today.minusDays(maxDays), today), maxDays);
    }

    /** One account's entries for one calendar day, oldest first. */
    public List<AdherenceLog> getHistoryByDate(long userId, LocalDate day) {
        return queryBetween(userId, day.atStartOfDay(), day.plusDays(1).atStartOfDay());
    }

    /** Logs belong to a medicine, and the medicine to an account, so this joins the two tables. */
    private List<AdherenceLog> queryBetween(long userId, LocalDateTime from, LocalDateTime to) {
        List<AdherenceLog> list = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        // ISO-8601 strings sort in time order, so a text range works.
        String sql = "SELECT l.* FROM " + TABLE_LOGS + " l"
                + " JOIN " + DatabaseHelper.TABLE_MEDICATIONS + " m"
                + " ON l." + LOG_MEDICATION_ID + " = m." + DatabaseHelper.MED_ID
                + " WHERE m." + DatabaseHelper.MED_USER_ID + " = ?"
                + " AND l." + LOG_SCHEDULED_TIME + " >= ? AND l." + LOG_SCHEDULED_TIME + " < ?"
                + " ORDER BY l." + LOG_SCHEDULED_TIME + " ASC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId),
                DateTimeUtil.toDb(from), DateTimeUtil.toDb(to)})) {
            while (c.moveToNext()) {
                list.add(fromCursor(c));
            }
        }
        return list;
    }

    /**
     * Records MISSED for every past dose (within the look-back window) that is older than the
     * threshold and has no entry yet. Returns how many rows were added.
     */
    public int markMissedDoses(List<Medication> medications, LocalDateTime now,
                               int thresholdMinutes, int lookBackDays) {
        LocalDateTime windowStart = now.toLocalDate().minusDays(lookBackDays).atStartOfDay();
        LocalDateTime cutoff = now.minusMinutes(thresholdMinutes);
        if (!cutoff.isAfter(windowStart)) {
            return 0;
        }
        int added = 0;
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            for (Medication med : medications) {
                List<LocalDateTime> due = DoseSchedule.doseTimesBetween(med.getStartDateTime(),
                        med.getFrequency(), med.getEndLocalDate(), windowStart, cutoff);
                for (LocalDateTime time : due) {
                    AdherenceLog missed = new AdherenceLog(med.getId(), DateTimeUtil.toDb(time),
                            null, AdherenceLog.STATUS_MISSED);
                    if (insertIfAbsent(missed) != -1) {
                        added++;
                    }
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return added;
    }

    private static ContentValues toValues(AdherenceLog log) {
        ContentValues v = new ContentValues();
        v.put(LOG_MEDICATION_ID, log.getMedicationId());
        v.put(LOG_SCHEDULED_TIME, log.getScheduledTime());
        v.put(LOG_ACTUAL_TIME, log.getActualTime());
        v.put(LOG_STATUS, log.getStatus());
        return v;
    }

    private static AdherenceLog fromCursor(Cursor c) {
        AdherenceLog log = new AdherenceLog();
        log.setId(c.getLong(c.getColumnIndexOrThrow(LOG_ID)));
        log.setMedicationId(c.getLong(c.getColumnIndexOrThrow(LOG_MEDICATION_ID)));
        log.setScheduledTime(c.getString(c.getColumnIndexOrThrow(LOG_SCHEDULED_TIME)));
        log.setActualTime(c.getString(c.getColumnIndexOrThrow(LOG_ACTUAL_TIME)));
        log.setStatus(c.getString(c.getColumnIndexOrThrow(LOG_STATUS)));
        return log;
    }
}
