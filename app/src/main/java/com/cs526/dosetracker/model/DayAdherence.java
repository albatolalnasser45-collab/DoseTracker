package com.cs526.dosetracker.model;

import com.cs526.dosetracker.util.DoseSchedule;

import java.time.LocalDate;
import java.util.List;

/** Totals for one day on the History screen. */
public class DayAdherence {

    private final LocalDate date;
    private final List<AdherenceLog> logs;
    private int taken;
    private int skipped;
    private int missed;

    public DayAdherence(LocalDate date, List<AdherenceLog> logs) {
        this.date = date;
        this.logs = logs;
        for (AdherenceLog log : logs) {
            if (log.isTaken()) {
                taken++;
            } else if (log.isSkipped()) {
                skipped++;
            } else if (log.isMissed()) {
                missed++;
            }
        }
    }

    public int getTotal() {
        return taken + skipped + missed;
    }

    public int getPercent() {
        return DoseSchedule.adherencePercent(taken, getTotal());
    }

    public LocalDate getDate() {
        return date;
    }

    public List<AdherenceLog> getLogs() {
        return logs;
    }

    public int getTaken() {
        return taken;
    }

    public int getSkipped() {
        return skipped;
    }

    public int getMissed() {
        return missed;
    }
}
