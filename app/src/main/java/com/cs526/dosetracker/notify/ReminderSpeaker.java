package com.cs526.dosetracker.notify;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import com.cs526.dosetracker.util.LocaleUtil;
import com.cs526.dosetracker.util.Speaker;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Speaks a reminder out loud from {@link ReminderReceiver} (setting "Read reminders aloud").
 * A receiver only lives about 10 seconds after goAsync(), so speech is cut off after
 * {@link #MAX_MS} and {@code done} is always called exactly once.
 */
final class ReminderSpeaker {

    private static final long MAX_MS = 9_000L;
    /** Short pause so the notification sound plays first. */
    private static final long LEAD_IN_MS = 1_200L;

    private ReminderSpeaker() {
    }

    static void speak(final Context localizedContext, final String text, final Runnable done) {
        final Handler main = new Handler(Looper.getMainLooper());
        main.post(() -> start(localizedContext, text, done, main));
    }

    private static void start(Context context, String text, Runnable done, Handler main) {
        final AtomicBoolean finished = new AtomicBoolean(false);
        final TextToSpeech[] holder = new TextToSpeech[1];
        final Runnable finish = () -> {
            if (finished.compareAndSet(false, true)) {
                if (holder[0] != null) {
                    holder[0].shutdown();
                }
                done.run();
            }
        };
        main.postDelayed(finish, MAX_MS);

        holder[0] = new TextToSpeech(context.getApplicationContext(), status -> {
            if (status != TextToSpeech.SUCCESS) {
                main.post(finish);
                return;
            }
            TextToSpeech tts = holder[0];
            Speaker.useLanguageQuietly(tts, LocaleUtil.locale(context));
            tts.setSpeechRate(Speaker.SPEECH_RATE);
            // Notification usage: respects the phone's silent mode.
            tts.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {
                }

                @Override
                public void onDone(String utteranceId) {
                    if ("reminder".equals(utteranceId)) {
                        main.post(finish);
                    }
                }

                @Override
                @SuppressWarnings("deprecation")
                public void onError(String utteranceId) {
                    main.post(finish);
                }
            });
            tts.playSilentUtterance(LEAD_IN_MS, TextToSpeech.QUEUE_FLUSH, "lead-in");
            tts.speak(text, TextToSpeech.QUEUE_ADD, null, "reminder");
        });
    }
}
