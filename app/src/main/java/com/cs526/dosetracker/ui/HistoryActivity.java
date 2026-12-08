package com.cs526.dosetracker.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.AdherenceLogDao;
import com.cs526.dosetracker.data.EmergencyContactDao;
import com.cs526.dosetracker.data.MedicationDao;
import com.cs526.dosetracker.data.UserDao;
import com.cs526.dosetracker.model.AdherenceLog;
import com.cs526.dosetracker.model.DayAdherence;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.model.User;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.DoseSchedule;
import com.cs526.dosetracker.util.ThemeUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Adherence over the last 7 days, with a per-day breakdown and a shareable report (FR-5). */
public class HistoryActivity extends BaseActivity {

    private static final int DAYS = 7;
    private static final int LOOK_BACK_DAYS = 30;
    private static final int STREAK_MAX_DAYS = 365;

    private MedicationDao medicationDao;
    private AdherenceLogDao logDao;
    private EmergencyContactDao contactDao;
    private HistoryDayAdapter adapter;

    private TextView percentText;
    private TextView countsText;
    private TextView streakText;
    private int streak;

    private final List<DayAdherence> days = new ArrayList<>();
    private List<Medication> medications = new ArrayList<>();
    private int taken;
    private int skipped;
    private int missed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isRedirected()) {
            return;
        }
        setContentView(R.layout.activity_history);
        setTopBarTitle(R.string.title_history);

        medicationDao = new MedicationDao(this);
        logDao = new AdherenceLogDao(this);
        contactDao = new EmergencyContactDao(this);

        percentText = findViewById(R.id.history_percent);
        countsText = findViewById(R.id.history_counts);
        streakText = findViewById(R.id.history_streak);
        ListView list = findViewById(R.id.list_days);
        adapter = new HistoryDayAdapter(this);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) ->
                showDayDetails(adapter.getItem(position)));
        findViewById(R.id.btn_share_report).setOnClickListener(v -> shareReport());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) {
            load();
        }
    }

    private void load() {
        LocalDateTime now = LocalDateTime.now();
        long userId = currentUserId();
        medications = medicationDao.getAll(userId);
        logDao.markMissedDoses(medications, now, contactDao.getMissedThresholdMinutes(userId), LOOK_BACK_DAYS);

        days.clear();
        taken = 0;
        skipped = 0;
        missed = 0;
        LocalDate today = now.toLocalDate();
        for (int i = 0; i < DAYS; i++) {
            DayAdherence day = new DayAdherence(today.minusDays(i),
                    AdherenceLog.getHistoryByDate(this, userId, today.minusDays(i)));
            days.add(day);
            taken += day.getTaken();
            skipped += day.getSkipped();
            missed += day.getMissed();
        }
        adapter.setDays(days);

        int total = taken + skipped + missed;
        int percent = DoseSchedule.adherencePercent(taken, total);
        percentText.setText(total == 0 ? getString(R.string.history_no_data_percent)
                : getString(R.string.percent_value, percent));
        percentText.setTextColor(ThemeUtil.color(this, colorForPercent(percent, total)));
        countsText.setText(getString(R.string.history_counts, taken, skipped, missed));
        streak = logDao.getStreakDays(userId, now.toLocalDate(), STREAK_MAX_DAYS);
        streakText.setText(streak > 0
                ? getResources().getQuantityString(R.plurals.streak_days, streak, streak)
                : getString(R.string.streak_start));
    }

    private String userFullName() {
        User user = currentUser();
        return user == null ? getString(R.string.default_user_name) : user.getFullName();
    }

    static int colorForPercent(int percent, int total) {
        if (total == 0) {
            return R.attr.dtTextSecondary;
        } else if (percent >= 80) {
            return R.attr.dtTaken;
        } else if (percent >= 50) {
            return R.attr.dtDue;
        }
        return R.attr.dtMissed;
    }

    /** Lists every dose recorded on one day. */
    private void showDayDetails(DayAdherence day) {
        Map<Long, Medication> byId = new HashMap<>();
        for (Medication medication : medications) {
            byId.put(medication.getId(), medication);
        }
        List<String> lines = new ArrayList<>();
        for (AdherenceLog log : day.getLogs()) {
            lines.add(describe(log, byId.get(log.getMedicationId())));
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(DateTimeUtil.friendlyDay(this, day.getDate()) + " – "
                        + DateTimeUtil.formatDateMedium(this, day.getDate()))
                .setPositiveButton(R.string.action_close, null);
        if (lines.isEmpty()) {
            builder.setMessage(R.string.history_day_empty);
        } else {
            builder.setAdapter(new ArrayAdapter<>(this, R.layout.item_dialog_option, lines), null);
        }
        builder.show();
    }

    private String describe(AdherenceLog log, Medication medication) {
        LocalDateTime scheduled = DateTimeUtil.parseDateTime(log.getScheduledTime());
        String time = scheduled == null ? "" : DateTimeUtil.formatTime(this, scheduled);
        String name = medication == null ? "?" : medication.getName();
        String status;
        if (log.isTaken()) {
            LocalDateTime actual = DateTimeUtil.parseDateTime(log.getActualTime());
            status = actual == null ? getString(R.string.status_taken)
                    : getString(R.string.done_taken_at, DateTimeUtil.formatTime(this, actual));
        } else if (log.isSkipped()) {
            status = getString(R.string.status_skipped);
        } else {
            status = getString(R.string.status_missed);
        }
        return getString(R.string.history_line, time, name, status);
    }

    /** Builds a plain-text report and opens the share sheet (implicit ACTION_SEND intent). */
    private void shareReport() {
        StringBuilder report = new StringBuilder();
        LocalDate today = LocalDate.now();
        report.append(getString(R.string.report_title)).append('\n')
                .append(getString(R.string.report_for, userFullName())).append('\n')
                .append(DateTimeUtil.formatDateMedium(this, today.minusDays(DAYS - 1)))
                .append(" – ").append(DateTimeUtil.formatDateMedium(this, today)).append("\n\n");

        int total = taken + skipped + missed;
        report.append(getString(R.string.report_overall,
                DoseSchedule.adherencePercent(taken, total), taken, skipped, missed)).append('\n');
        if (streak > 0) {
            report.append(getResources().getQuantityString(R.plurals.streak_days, streak, streak)).append('\n');
        }
        report.append('\n');

        for (int i = days.size() - 1; i >= 0; i--) {
            DayAdherence day = days.get(i);
            report.append(DateTimeUtil.formatDayShort(this, day.getDate())).append(": ");
            if (day.getTotal() == 0) {
                report.append(getString(R.string.history_day_none));
            } else {
                report.append(getString(R.string.report_day, day.getTaken(), day.getTotal(),
                        day.getPercent()));
            }
            report.append('\n');
        }

        if (!medications.isEmpty()) {
            report.append('\n').append(getString(R.string.report_medicines)).append('\n');
            for (Medication medication : medications) {
                report.append("• ").append(medication.getName()).append(" – ")
                        .append(medication.getDosage()).append(", ")
                        .append(Medication.frequencyLabel(this, medication.getFrequency()))
                        .append('\n');
            }
        }

        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.report_title));
        send.putExtra(Intent.EXTRA_TEXT, report.toString());
        startSafely(Intent.createChooser(send, getString(R.string.action_share_report)));
    }
}
