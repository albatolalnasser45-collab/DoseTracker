package com.cs526.dosetracker.ui;

import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.UserDao;
import com.cs526.dosetracker.model.User;
import com.cs526.dosetracker.notify.DoseNotificationManager;
import com.cs526.dosetracker.util.AppPrefs;
import com.cs526.dosetracker.util.Session;
import com.cs526.dosetracker.util.Speaker;

/** Account, language, voice, accessibility (NFR-3) and reminder checks (NFR-1). */
public class SettingsActivity extends BaseActivity {

    private static final int TEST_DELAY_SECONDS = 10;

    private UserDao userDao;
    private User user;
    private Speaker speaker;
    private TextView accountText;
    private TextView statusText;
    private Button exactAlarmButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isRedirected()) {
            return;
        }
        setContentView(R.layout.activity_settings);
        setTopBarTitle(R.string.title_settings);
        userDao = new UserDao(this);
        user = currentUser();
        speaker = new Speaker(this);

        accountText = findViewById(R.id.text_account);
        statusText = findViewById(R.id.text_reminder_status);
        exactAlarmButton = findViewById(R.id.btn_exact_alarms);

        setUpAccount();
        setUpLanguage();
        setUpDisplayAndVoice();

        findViewById(R.id.btn_test_reminder).setOnClickListener(v -> sendTestReminder());
        exactAlarmButton.setOnClickListener(v -> openExactAlarmSettings(this));
        findViewById(R.id.btn_notification_settings).setOnClickListener(
                v -> openNotificationSettings(this));
        ((TextView) findViewById(R.id.text_about)).setText(getString(R.string.about_text, versionName()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (statusText != null) {
            updateStatus();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speaker != null) {
            speaker.shutdown();
        }
    }

    // =================================================================== account

    private void setUpAccount() {
        accountText.setText(getString(R.string.account_signed_in_as, user.getFullName()));
        Switch requirePin = findViewById(R.id.switch_require_pin);
        requirePin.setChecked(user.isRequirePin());
        requirePin.setOnCheckedChangeListener((button, checked) -> {
            user.setRequirePin(checked);
            userDao.update(user);
        });
        findViewById(R.id.btn_change_name).setOnClickListener(v -> changeName());
        findViewById(R.id.btn_change_pin).setOnClickListener(v -> changePin());
        // Log out → the two-button screen (existing account / new account).
        findViewById(R.id.btn_log_out).setOnClickListener(v -> {
            Session.lock();
            AppPrefs.signOut(this);
            openAsNewTask(AccountChoiceActivity.class);
        });
        findViewById(R.id.btn_delete_account).setOnClickListener(v -> confirmDeleteAccount());
    }

    /** Deletes this account and its medicines, history and contacts; other accounts stay. */
    private void confirmDeleteAccount() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_delete_account_title, user.getFirstName()))
                .setMessage(R.string.dialog_delete_account_message)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    LoginActivity.deleteAccount(this, user.getId());
                    toast(R.string.toast_account_deleted);
                    openAsNewTask(userDao.count() == 0 ? WelcomeActivity.class : AccountChoiceActivity.class);
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void changeName() {
        final EditText input = new EditText(this, null, 0, R.style.DT_Input);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setText(user.getFullName());
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.action_change_name)
                .setView(padded(input))
                .setPositiveButton(R.string.action_save, null)
                .setNegativeButton(R.string.action_cancel, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                input.setError(getString(R.string.error_contact_name));
                return;
            }
            if (userDao.nameExists(name, user.getId())) {
                input.setError(getString(R.string.error_name_taken));
                return;
            }
            user.setFullName(name);
            userDao.update(user);
            accountText.setText(getString(R.string.account_signed_in_as, name));
            dialog.dismiss();
        });
    }

    private void changePin() {
        View form = LayoutInflater.from(this).inflate(R.layout.dialog_change_pin, null);
        final EditText current = form.findViewById(R.id.pin_current);
        final EditText fresh = form.findViewById(R.id.pin_new);
        final EditText confirm = form.findViewById(R.id.pin_confirm);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.action_change_pin)
                .setView(form)
                .setPositiveButton(R.string.action_save, null)
                .setNegativeButton(R.string.action_cancel, null)
                .show();
        // Validate before closing: the dialog stays open while a field is wrong.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!user.checkPin(current.getText().toString())) {
                current.setError(getString(R.string.error_pin_wrong));
            } else if (!User.isValidPin(fresh.getText().toString())) {
                fresh.setError(getString(R.string.error_pin_format));
            } else if (!fresh.getText().toString().equals(confirm.getText().toString())) {
                confirm.setError(getString(R.string.error_pin_mismatch));
            } else {
                user.setPin(fresh.getText().toString());
                userDao.update(user);
                toast(R.string.toast_pin_changed);
                dialog.dismiss();
            }
        });
    }

    private View padded(View child) {
        FrameLayout frame = new FrameLayout(this);
        int pad = getResources().getDimensionPixelSize(R.dimen.dialog_padding);
        frame.setPadding(pad, pad / 2, pad, 0);
        frame.addView(child, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        return frame;
    }

    // =================================================================== language

    private void setUpLanguage() {
        RadioGroup group = findViewById(R.id.language_group);
        String language = AppPrefs.getLanguage(this);
        if (AppPrefs.LANGUAGE_ENGLISH.equals(language)) {
            group.check(R.id.lang_option_en);
        } else if (AppPrefs.LANGUAGE_ARABIC.equals(language)) {
            group.check(R.id.lang_option_ar);
        } else {
            group.check(R.id.lang_option_system);
        }
        group.setOnCheckedChangeListener((g, checkedId) -> {
            String chosen = AppPrefs.LANGUAGE_SYSTEM;
            if (checkedId == R.id.lang_option_en) {
                chosen = AppPrefs.LANGUAGE_ENGLISH;
            } else if (checkedId == R.id.lang_option_ar) {
                chosen = AppPrefs.LANGUAGE_ARABIC;
            }
            AppPrefs.setLanguage(this, chosen);
            refreshChannelNames();
            recreate();
        });
    }

    /** Notification channel names (shown in the phone's settings) follow the new language. */
    private void refreshChannelNames() {
        new DoseNotificationManager(this);
    }

    // =================================================================== display + voice

    private void setUpDisplayAndVoice() {
        Switch largeText = findViewById(R.id.switch_large_text);
        Switch highContrast = findViewById(R.id.switch_high_contrast);
        Switch speak = findViewById(R.id.switch_speak);
        // Set the current values before adding listeners so they don't fire on start-up.
        largeText.setChecked(AppPrefs.isLargeText(this));
        highContrast.setChecked(AppPrefs.isHighContrast(this));
        speak.setChecked(AppPrefs.isSpeakReminders(this));
        largeText.setOnCheckedChangeListener((button, checked) -> {
            AppPrefs.setLargeText(this, checked);
            recreate();
        });
        highContrast.setOnCheckedChangeListener((button, checked) -> {
            AppPrefs.setHighContrast(this, checked);
            recreate();
        });
        speak.setOnCheckedChangeListener((button, checked) -> AppPrefs.setSpeakReminders(this, checked));
        findViewById(R.id.btn_test_voice).setOnClickListener(
                v -> speaker.speak(getString(R.string.tts_test, userFirstName())));
        findViewById(R.id.btn_install_voice).setOnClickListener(
                v -> startSafely(Speaker.installVoiceIntent()));
    }

    // =================================================================== reminders

    private void updateStatus() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        boolean notificationsOn = manager == null || manager.areNotificationsEnabled();
        boolean exact = DoseNotificationManager.canScheduleExact(this);
        if (!notificationsOn) {
            statusText.setText(R.string.status_reminders_off);
        } else if (!exact) {
            statusText.setText(R.string.status_reminders_inexact);
        } else {
            statusText.setText(R.string.status_reminders_ok);
        }
        exactAlarmButton.setVisibility(exact ? View.GONE : View.VISIBLE);
    }

    private void sendTestReminder() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null && !manager.areNotificationsEnabled()) {
            toast(R.string.status_reminders_off);
            openNotificationSettings(this);
            return;
        }
        new DoseNotificationManager(this).scheduleTestReminder(TEST_DELAY_SECONDS);
        toast(getString(R.string.toast_test_scheduled, TEST_DELAY_SECONDS));
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "2.0";
        }
    }

    /** Opens this app's notification settings page. */
    public static void openNotificationSettings(Context context) {
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
        context.startActivity(intent);
    }

    /** Android 12+: opens the "Alarms & reminders" permission page for this app. */
    public static void openExactAlarmSettings(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + context.getPackageName()));
            context.startActivity(intent);
        }
    }
}
