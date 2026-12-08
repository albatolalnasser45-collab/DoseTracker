package com.cs526.dosetracker.notify;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import com.cs526.dosetracker.data.AdherenceLogDao;
import com.cs526.dosetracker.data.EmergencyContactDao;
import com.cs526.dosetracker.data.MedicationDao;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.util.AppExecutors;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Background service (run by JobScheduler) that
 * 1) records MISSED for old doses nobody answered, and
 * 2) re-registers every reminder alarm.
 * Started after boot / time change ({@link BootReceiver}) and whenever the app opens.
 */
public class RescheduleJobService extends JobService {

    private static final int JOB_ID = 526;
    private static final int LOOK_BACK_DAYS = 7;

    /** Asks the system to run this service as soon as possible. */
    public static void enqueue(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler == null) {
            return;
        }
        JobInfo job = new JobInfo.Builder(JOB_ID,
                new ComponentName(context, RescheduleJobService.class))
                .setOverrideDeadline(0)        // no constraints: run right away
                .build();
        scheduler.schedule(job);
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context app = getApplicationContext();
        AppExecutors.db().execute(new Runnable() {
            @Override
            public void run() {
                boolean retry = false;
                try {
                    // Group medicines by account: each account has its own missed-dose threshold.
                    Map<Long, List<Medication>> byUser = new HashMap<>();
                    for (Medication medication : new MedicationDao(app).getEverything()) {
                        List<Medication> list = byUser.get(medication.getUserId());
                        if (list == null) {
                            list = new ArrayList<>();
                            byUser.put(medication.getUserId(), list);
                        }
                        list.add(medication);
                    }
                    EmergencyContactDao contactDao = new EmergencyContactDao(app);
                    AdherenceLogDao logDao = new AdherenceLogDao(app);
                    for (Map.Entry<Long, List<Medication>> entry : byUser.entrySet()) {
                        logDao.markMissedDoses(entry.getValue(), LocalDateTime.now(),
                                contactDao.getMissedThresholdMinutes(entry.getKey()), LOOK_BACK_DAYS);
                    }
                    new DoseNotificationManager(app).rescheduleAll();
                } catch (RuntimeException e) {
                    retry = true;
                } finally {
                    jobFinished(params, retry);
                }
            }
        });
        return true;    // work continues on the background thread
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;    // stopped early: run again later
    }
}
