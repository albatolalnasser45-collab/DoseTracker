package com.cs526.dosetracker.util;

import android.content.Context;
import android.content.Intent;
import android.speech.tts.TextToSpeech;
import android.widget.Toast;

import com.cs526.dosetracker.R;

import java.util.Locale;

/**
 * Reads text aloud with Android's Text-to-Speech engine, in the app's language.
 * One Speaker per screen: create it in onCreate and call {@link #shutdown()} in onDestroy.
 */
public final class Speaker implements TextToSpeech.OnInitListener {

    /** A little slower than normal, easier to follow for older listeners. */
    public static final float SPEECH_RATE = 0.9f;

    private final Context context;
    private final TextToSpeech tts;
    private boolean ready;
    private boolean voiceMissing;
    private String pendingText;

    public Speaker(Context screenContext) {
        context = screenContext;
        tts = new TextToSpeech(screenContext.getApplicationContext(), this);
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS) {
            return;
        }
        voiceMissing = !useLanguage(tts, LocaleUtil.locale(context));
        tts.setSpeechRate(SPEECH_RATE);
        ready = true;
        if (pendingText != null) {
            speak(pendingText);
            pendingText = null;
        }
    }

    /** Sets the voice language; falls back to English if the phone has no voice for it. */
    static boolean useLanguage(TextToSpeech tts, Locale locale) {
        int result = tts.setLanguage(locale);
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.ENGLISH);
            return false;
        }
        return true;
    }

    /** Same as {@link #useLanguage} for background use, where there is no screen to show a message. */
    public static void useLanguageQuietly(TextToSpeech tts, Locale locale) {
        useLanguage(tts, locale);
    }

    public void speak(String text) {
        if (!ready) {
            pendingText = text;          // spoken as soon as the engine is ready
            return;
        }
        if (voiceMissing) {
            Toast.makeText(context, R.string.toast_voice_missing, Toast.LENGTH_LONG).show();
            voiceMissing = false;        // tell the user only once
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "dosetracker-" + System.nanoTime());
    }

    /** Opens the system screen to download voice data (e.g. the Arabic voice). */
    public static Intent installVoiceIntent() {
        return new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    public void shutdown() {
        tts.stop();
        tts.shutdown();
    }
}
