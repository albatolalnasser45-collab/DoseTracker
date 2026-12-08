package com.cs526.dosetracker.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.AdherenceLogDao;
import com.cs526.dosetracker.data.EmergencyContactDao;
import com.cs526.dosetracker.data.MedicationDao;
import com.cs526.dosetracker.model.AdherenceLog;
import com.cs526.dosetracker.model.DoseItem;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.model.PillStyle;
import com.cs526.dosetracker.notify.DoseNotificationManager;
import com.cs526.dosetracker.notify.RescheduleJobService;
import com.cs526.dosetracker.util.AppPrefs;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.Speaker;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Home screen ("Today"): progress ring with streak, a spotlight on the next dose with a
 * countdown and read-aloud button, the day's timeline, the SOS button and navigation.
 */
public class MainActivity extends BaseActivity implements DoseAdapter.Listener {

    private static final int REQUEST_NOTIFICATIONS = 10;
    private static final int LOOK_BACK_DAYS = 30;
    private static final int STREAK_MAX_DAYS = 365;
    private static final long TICK_MS = 60_000L;

    private MedicationDao medicationDao;
    private AdherenceLogDao logDao;
    private EmergencyContactDao contactDao;
    private DoseNotificationManager notifier;
    private Speaker speaker;

    private DoseAdapter adapter;
    private TextView greetingText;
    private TextView dateText;
    private TextView bannerText;
    private ProgressRingView ring;
    private TextView heroTitle;
    private TextView heroStreak;
    private View nextCard;
    private TextView nextLabel;
    private ImageView nextPill;
    private TextView nextName;
    private TextView nextDetails;
    private TextView scheduleTitle;
    private TextView emptyText;

    /** The dose shown in the "Next dose" card. */
    private DoseItem nextItem;
    private boolean receiverRegistered;

    /** Refreshes the countdown and the due / missed states once a minute. */
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            ticker.postDelayed(this, TICK_MS);
        }
    };

    /** Dynamically registered receiver: reloads the list when a notification button is used. */
    private final BroadcastReceiver dataChangedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isRedirected()) {
            return;                       // not signed in: the welcome / PIN screen opened instead
        }
        setContentView(R.layout.activity_main);

        medicationDao = new MedicationDao(this);
        logDao = new AdherenceLogDao(this);
        contactDao = new EmergencyContactDao(this);
        notifier = new DoseNotificationManager(this);
        speaker = new Speaker(this);

        greetingText = findViewById(R.id.main_greeting);
        dateText = findViewById(R.id.main_date);
        bannerText = findViewById(R.id.main_banner);

        ListView list = findViewById(R.id.main_list);
        View header = LayoutInflater.from(this).inflate(R.layout.view_today_header, list, false);
        list.addHeaderView(header, null, false);
        ring = header.findViewById(R.id.progress_ring);
        heroTitle = header.findViewById(R.id.hero_title);
        heroStreak = header.findViewById(R.id.hero_streak);
        nextCard = header.findViewById(R.id.next_card);
        nextLabel = header.findViewById(R.id.next_label);
        nextPill = header.findViewById(R.id.next_pill);
        nextName = header.findViewById(R.id.next_name);
        nextDetails = header.findViewById(R.id.next_details);
        scheduleTitle = header.findViewById(R.id.schedule_title);
        emptyText = header.findViewById(R.id.main_empty);
        adapter = new DoseAdapter(this, this);
        list.setAdapter(adapter);

        header.findViewById(R.id.next_take).setOnClickListener(v -> {
            if (nextItem != null) {
                onTaken(nextItem);
            }
        });
        header.findViewById(R.id.next_speak).setOnClickListener(v -> {
            if (nextItem != null) {
                speaker.speak(notifier.spokenText(nextItem.getMedication()));
            }
        });

        // Explicit intents to the other screens
        findViewById(R.id.nav_add).setOnClickListener(
                v -> startActivity(new Intent(this, AddMedicationActivity.class)));
        findViewById(R.id.nav_medicines).setOnClickListener(
                v -> startActivity(new Intent(this, MedicationListActivity.class)));
        findViewById(R.id.nav_history).setOnClickListener(
                v -> startActivity(new Intent(this, HistoryActivity.class)));
        findViewById(R.id.nav_contacts).setOnClickListener(
                v -> startActivity(new Intent(this, EmergencyContactsActivity.class)));
        findViewById(R.id.btn_settings).setOnClickListener(
                v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btn_sos).setOnClickListener(v -> showSosDialog(currentUserId(), userFirstName()));
        bannerText.setOnClickListener(v -> fixReminderProblem());

        RescheduleJobService.enqueue(this);     // make sure every reminder alarm exists
        askForNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isRedirected() || isFinishing()) {
            return;
        }
        IntentFilter filter = new IntentFilter(DoseNotificationManager.ACTION_DATA_CHANGED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dataChangedReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(dataChangedReceiver, filter);
        }
        receiverRegistered = true;
        refresh();
        updateBanner();
        ticker.postDelayed(tick, TICK_MS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ticker.removeCallbacks(tick);
        if (receiverRegistered) {
            unregisterReceiver(dataChangedReceiver);
            receiverRegistered = false;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speaker != null) {
            speaker.shutdown();
        }
    }

    // =================================================================== today's schedule

    private void refresh() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        long userId = currentUserId();
        int threshold = contactDao.getMissedThresholdMinutes(userId);
        List<Medication> medications = medicationDao.getAll(userId);
        logDao.markMissedDoses(medications, now, threshold, LOOK_BACK_DAYS);

        List<DoseItem> items = buildTodayItems(userId, medications, today);
        adapter.setItems(items, now, threshold);

        int taken = 0;
        int open = 0;
        nextItem = null;
        for (DoseItem item : items) {
            DoseItem.State state = item.getState(now, threshold);
            if (state == DoseItem.State.TAKEN) {
                taken++;
            } else if (state == DoseItem.State.DUE || state == DoseItem.State.UPCOMING) {
                open++;
                if (nextItem == null || (state == DoseItem.State.DUE
                        && nextItem.getState(now, threshold) != DoseItem.State.DUE)) {
                    nextItem = item;     // first due dose wins, otherwise the first upcoming one
                }
            }
        }

        greetingText.setText(getString(greetingFor(now.getHour()), userFirstName()));
        dateText.setText(DateTimeUtil.formatDateNoYear(this, today));
        ring.setProgress(taken, items.size());
        if (items.isEmpty()) {
            heroTitle.setText(R.string.today_progress_none);
        } else if (open == 0) {
            heroTitle.setText(taken == items.size() ? R.string.hero_all_done : R.string.hero_day_over);
        } else {
            heroTitle.setText(getResources().getQuantityString(R.plurals.doses_left, open, open));
        }
        int streak = logDao.getStreakDays(userId, today, STREAK_MAX_DAYS);
        heroStreak.setText(streak > 0
                ? getResources().getQuantityString(R.plurals.streak_days, streak, streak)
                : getString(R.string.streak_start));

        showNextDose(now, threshold);
        scheduleTitle.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        emptyText.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** Today's doses from each schedule, plus answers logged at times no longer scheduled. */
    private List<DoseItem> buildTodayItems(long userId, List<Medication> medications, LocalDate today) {
        Map<String, AdherenceLog> logs = logDao.getLogsBetween(userId, today.atStartOfDay(),
                today.plusDays(1).atStartOfDay());
        Map<Long, Medication> byId = new HashMap<>();
        List<DoseItem> items = new ArrayList<>();
        for (Medication medication : medications) {
            byId.put(medication.getId(), medication);
            for (LocalDateTime time : medication.getDoseTimesOn(today)) {
                String key = AdherenceLog.key(medication.getId(), DateTimeUtil.toDb(time));
                items.add(new DoseItem(medication, time, logs.remove(key)));
            }
        }
        for (AdherenceLog log : logs.values()) {
            Medication medication = byId.get(log.getMedicationId());
            LocalDateTime time = DateTimeUtil.parseDateTime(log.getScheduledTime());
            if (medication != null && time != null) {
                items.add(new DoseItem(medication, time, log));
            }
        }
        Collections.sort(items);
        return items;
    }

    private void showNextDose(LocalDateTime now, int threshold) {
        if (nextItem == null) {
            nextCard.setVisibility(View.GONE);
            return;
        }
        nextCard.setVisibility(View.VISIBLE);
        Medication medication = nextItem.getMedication();
        LocalDateTime time = nextItem.getScheduledTime();
        if (nextItem.getState(now, threshold) == DoseItem.State.DUE) {
            nextLabel.setText(R.string.next_due_now);
        } else {
            long minutes = Math.max(1, (Duration.between(now, time).getSeconds() + 59) / 60);
            String when = minutes < 60
                    ? getResources().getQuantityString(R.plurals.in_minutes, (int) minutes, (int) minutes)
                    : getString(R.string.in_hours_minutes, (int) (minutes / 60), (int) (minutes % 60));
            nextLabel.setText(getString(R.string.next_dose_in, when));
        }
        PillStyle.apply(nextPill, medication);
        nextName.setText(medication.getName());
        nextDetails.setText(getString(R.string.med_details, medication.getDosage(),
                DateTimeUtil.formatTime(this, time)));
    }

    private int greetingFor(int hour) {
        if (hour < 12) {
            return R.string.greeting_morning;
        } else if (hour < 17) {
            return R.string.greeting_afternoon;
        }
        return R.string.greeting_evening;
    }

    // =================================================================== answering doses

    @Override
    public void onTaken(DoseItem item) {
        long id = item.getMedication().getId();
        new AdherenceLog(id, item.getScheduledTimeDb(), DateTimeUtil.toDb(LocalDateTime.now()),
                AdherenceLog.STATUS_TAKEN).recordEntry(this);
        notifier.cancelDoseReminder(id, item.getScheduledTimeDb());
        toast(getString(R.string.toast_taken, item.getMedication().getName()));
        refresh();
    }

    @Override
    public void onSkip(final DoseItem item) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_skip_title, item.getMedication().getName()))
                .setMessage(R.string.dialog_skip_message)
                .setPositiveButton(R.string.action_skip, (dialog, which) -> {
                    long id = item.getMedication().getId();
                    new AdherenceLog(id, item.getScheduledTimeDb(), null,
                            AdherenceLog.STATUS_SKIPPED).recordEntry(this);
                    notifier.cancelDoseReminder(id, item.getScheduledTimeDb());
                    refresh();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    @Override
    public void onUndo(DoseItem item) {
        logDao.delete(item.getMedication().getId(), item.getScheduledTimeDb());
        refresh();
    }

    // =================================================================== reminder health

    private void askForNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
                && !AppPrefs.hasAskedNotifications(this)) {
            AppPrefs.setAskedNotifications(this);
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) {
            updateBanner();
        }
    }

    /** Shows a warning strip when reminders cannot work properly. */
    private void updateBanner() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null && !manager.areNotificationsEnabled()) {
            bannerText.setText(R.string.banner_notifications_off);
            bannerText.setVisibility(View.VISIBLE);
        } else if (!DoseNotificationManager.canScheduleExact(this)) {
            bannerText.setText(R.string.banner_exact_alarms_off);
            bannerText.setVisibility(View.VISIBLE);
        } else {
            bannerText.setVisibility(View.GONE);
        }
    }

    private void fixReminderProblem() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null && !manager.areNotificationsEnabled()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQUEST_NOTIFICATIONS);
            } else {
                SettingsActivity.openNotificationSettings(this);
            }
        } else {
            SettingsActivity.openExactAlarmSettings(this);
        }
    }
}
