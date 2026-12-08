package com.cs526.dosetracker.model;

import android.content.Context;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.notify.DoseNotificationManager;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.DoseSchedule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** One medicine the user takes. Maps to the "medications" table. */
public class Medication {

    /** Frequency choices shown in the form, in minutes between doses. Order matches R.array.frequency_labels. */
    public static final int[] FREQUENCY_OPTIONS = {1440, 720, 480, 360, 240, 10080};

    private long id = -1;
    private long userId;            // owner account (database v3); 0 = none
    private String name;
    private String dosage;
    private int frequency;          // minutes between doses
    private String startDate;       // ISO-8601 date-time of the first dose, e.g. 2026-11-18T08:00
    private String endDate;         // ISO-8601 date of the last day (inclusive), or null
    private boolean critical;
    private String pillShape = PillStyle.SHAPES[0];   // since database v2
    private String pillColor = PillStyle.COLORS[0];

    public Medication() {
    }

    public Medication(String name, String dosage, int frequency, String startDate,
                      String endDate, boolean critical) {
        this.name = name;
        this.dosage = dosage;
        this.frequency = frequency;
        this.startDate = startDate;
        this.endDate = endDate;
        this.critical = critical;
    }

    // ------------------------------------------------------------------ behaviour

    /** Next dose at or after {@code from}; null when the course has ended. */
    public LocalDateTime calculateNextDose(LocalDateTime from) {
        return DoseSchedule.nextDoseAtOrAfter(getStartDateTime(), frequency, getEndLocalDate(), from);
    }

    /** All dose times on a given calendar day. */
    public List<LocalDateTime> getDoseTimesOn(LocalDate day) {
        return DoseSchedule.doseTimesOnDay(getStartDateTime(), frequency, getEndLocalDate(), day);
    }

    /** Re-registers this medication's reminder alarm after it is created or edited. */
    public void updateSchedule(Context context) {
        new DoseNotificationManager(context).scheduleNotification(this);
    }

    public LocalDateTime getStartDateTime() {
        return DateTimeUtil.parseDateTime(startDate);
    }

    public LocalDate getEndLocalDate() {
        return DateTimeUtil.parseDate(endDate);
    }

    /** Human label such as "Twice a day" for the stored frequency. */
    public static String frequencyLabel(Context context, int minutes) {
        String[] labels = context.getResources().getStringArray(R.array.frequency_labels);
        for (int i = 0; i < FREQUENCY_OPTIONS.length && i < labels.length; i++) {
            if (FREQUENCY_OPTIONS[i] == minutes) {
                return labels[i];
            }
        }
        if (minutes % 60 == 0) {
            return context.getString(R.string.frequency_every_hours, minutes / 60);
        }
        return context.getString(R.string.frequency_every_minutes, minutes);
    }

    public static int frequencyIndex(int minutes) {
        for (int i = 0; i < FREQUENCY_OPTIONS.length; i++) {
            if (FREQUENCY_OPTIONS[i] == minutes) {
                return i;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ getters / setters

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDosage() {
        return dosage;
    }

    public void setDosage(String dosage) {
        this.dosage = dosage;
    }

    public int getFrequency() {
        return frequency;
    }

    public void setFrequency(int frequency) {
        this.frequency = frequency;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public boolean isCritical() {
        return critical;
    }

    public void setCritical(boolean critical) {
        this.critical = critical;
    }

    public String getPillShape() {
        return pillShape;
    }

    public void setPillShape(String pillShape) {
        this.pillShape = pillShape;
    }

    public String getPillColor() {
        return pillColor;
    }

    public void setPillColor(String pillColor) {
        this.pillColor = pillColor;
    }
}
