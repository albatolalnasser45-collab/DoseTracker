package com.cs526.dosetracker.model;

import android.content.Context;

import com.cs526.dosetracker.data.AdherenceLogDao;

import java.time.LocalDate;
import java.util.List;

/** What happened to one scheduled dose. Maps to the "adherence_logs" table. */
public class AdherenceLog {

    public static final String STATUS_TAKEN = "TAKEN";
    public static final String STATUS_SKIPPED = "SKIPPED";
    public static final String STATUS_MISSED = "MISSED";

    private long id = -1;
    private long medicationId;
    private String scheduledTime;   // ISO-8601, e.g. 2026-11-18T08:00
    private String actualTime;      // when it was taken; null if skipped or missed
    private String status;

    public AdherenceLog() {
    }

    public AdherenceLog(long medicationId, String scheduledTime, String actualTime, String status) {
        this.medicationId = medicationId;
        this.scheduledTime = scheduledTime;
        this.actualTime = actualTime;
        this.status = status;
    }

    /** Saves this entry, replacing any earlier entry for the same dose. */
    public long recordEntry(Context context) {
        id = new AdherenceLogDao(context).upsert(this);
        return id;
    }

    /** One account's entries whose scheduled time falls on the given day. */
    public static List<AdherenceLog> getHistoryByDate(Context context, long userId, LocalDate day) {
        return new AdherenceLogDao(context).getHistoryByDate(userId, day);
    }

    public boolean isTaken() {
        return STATUS_TAKEN.equals(status);
    }

    public boolean isSkipped() {
        return STATUS_SKIPPED.equals(status);
    }

    public boolean isMissed() {
        return STATUS_MISSED.equals(status);
    }

    /** Key that identifies one dose: medication id + scheduled time. */
    public static String key(long medicationId, String scheduledTime) {
        return medicationId + "|" + scheduledTime;
    }

    public String key() {
        return key(medicationId, scheduledTime);
    }

    // ------------------------------------------------------------------ getters / setters

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getMedicationId() {
        return medicationId;
    }

    public void setMedicationId(long medicationId) {
        this.medicationId = medicationId;
    }

    public String getScheduledTime() {
        return scheduledTime;
    }

    public void setScheduledTime(String scheduledTime) {
        this.scheduledTime = scheduledTime;
    }

    public String getActualTime() {
        return actualTime;
    }

    public void setActualTime(String actualTime) {
        this.actualTime = actualTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
