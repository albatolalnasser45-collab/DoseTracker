package com.cs526.dosetracker.model;

import com.cs526.dosetracker.util.DateTimeUtil;

import java.time.LocalDateTime;

/** One row on the Today screen: a medication at a scheduled time, plus its log entry if any. */
public class DoseItem implements Comparable<DoseItem> {

    /** What the row shows. TAKEN / SKIPPED / MISSED come from the log; DUE and UPCOMING are computed. */
    public enum State { TAKEN, SKIPPED, MISSED, DUE, UPCOMING }

    private final Medication medication;
    private final LocalDateTime scheduledTime;
    private final AdherenceLog log;

    public DoseItem(Medication medication, LocalDateTime scheduledTime, AdherenceLog log) {
        this.medication = medication;
        this.scheduledTime = scheduledTime;
        this.log = log;
    }

    public State getState(LocalDateTime now, int missedThresholdMinutes) {
        if (log != null) {
            if (log.isTaken()) {
                return State.TAKEN;
            } else if (log.isSkipped()) {
                return State.SKIPPED;
            }
            return State.MISSED;
        }
        if (now.isBefore(scheduledTime)) {
            return State.UPCOMING;
        }
        if (now.isAfter(scheduledTime.plusMinutes(missedThresholdMinutes))) {
            return State.MISSED;
        }
        return State.DUE;
    }

    public Medication getMedication() {
        return medication;
    }

    public LocalDateTime getScheduledTime() {
        return scheduledTime;
    }

    public String getScheduledTimeDb() {
        return DateTimeUtil.toDb(scheduledTime);
    }

    public AdherenceLog getLog() {
        return log;
    }

    @Override
    public int compareTo(DoseItem other) {
        int byTime = scheduledTime.compareTo(other.scheduledTime);
        if (byTime != 0) {
            return byTime;
        }
        return medication.getName().compareToIgnoreCase(other.medication.getName());
    }
}
