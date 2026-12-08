package com.cs526.dosetracker.ui;

import android.animation.ObjectAnimator;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.MedicationDao;
import com.cs526.dosetracker.data.UserDao;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.model.User;
import com.cs526.dosetracker.notify.DoseNotificationManager;
import com.cs526.dosetracker.util.AppPrefs;
import com.cs526.dosetracker.util.Session;

import java.util.List;

/**
 * Sign-in for an existing account.
 * <ul>
 *   <li>Several accounts: "Who is using DoseTracker?" list of names first.</li>
 *   <li>Then "Welcome back, Albatool" and a large PIN pad.</li>
 * </ul>
 * SOS works here without the PIN, because an emergency should never wait for a password.
 */
public class LoginActivity extends BaseActivity {

    /** Optional: go straight to this account's PIN pad. */
    public static final String EXTRA_USER_ID = "user_id";

    private static final int PIN_LENGTH = 4;
    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCKOUT_MS = 30_000L;
    private static final String STATE_USER = "selected_user";
    private static final String STATE_ATTEMPTS = "attempts";

    private UserDao userDao;
    private User selected;                      // account whose PIN is being entered
    private final StringBuilder entered = new StringBuilder();
    private int failedAttempts;

    private View pickSection;
    private LinearLayout accountsList;
    private View pinSection;
    private TextView nameText;
    private LinearLayout dotsRow;
    private TextView errorText;
    private GridLayout pad;
    private CountDownTimer lockoutTimer;

    @Override
    protected boolean requiresSignIn() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        userDao = new UserDao(this);
        if (userDao.count() == 0) {
            openAsNewTask(WelcomeActivity.class);
            return;
        }
        setContentView(R.layout.activity_login);

        pickSection = findViewById(R.id.login_pick_section);
        accountsList = findViewById(R.id.login_accounts);
        pinSection = findViewById(R.id.login_pin_section);
        nameText = findViewById(R.id.login_name);
        dotsRow = findViewById(R.id.login_dots);
        errorText = findViewById(R.id.login_error);
        pad = findViewById(R.id.login_pad);
        buildPad();

        findViewById(R.id.login_sos).setOnClickListener(v -> showSosDialog(
                selected == null ? 0 : selected.getId(),
                selected == null ? getString(R.string.default_user_name) : selected.getFirstName()));
        findViewById(R.id.login_forgot).setOnClickListener(v -> confirmDeleteAccount());
        findViewById(R.id.login_switch).setOnClickListener(v -> switchAccount());
        findViewById(R.id.login_pick_back).setOnClickListener(v -> openAsNewTask(AccountChoiceActivity.class));

        long userId = getIntent().getLongExtra(EXTRA_USER_ID, -1);
        if (savedInstanceState != null) {
            userId = savedInstanceState.getLong(STATE_USER, userId);
            failedAttempts = savedInstanceState.getInt(STATE_ATTEMPTS);
        }
        User user = userDao.getById(userId);
        List<User> all = userDao.getAll();
        if (user == null && all.size() == 1) {
            user = all.get(0);
        }
        if (user != null) {
            showPinFor(user);
        } else {
            showAccountList(all);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_USER, selected == null ? -1 : selected.getId());
        outState.putInt(STATE_ATTEMPTS, failedAttempts);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (lockoutTimer != null) {
            lockoutTimer.cancel();
        }
    }

    // =================================================================== choose an account

    /** One big button per account. */
    private void showAccountList(List<User> users) {
        selected = null;
        pinSection.setVisibility(View.GONE);
        pickSection.setVisibility(View.VISIBLE);
        accountsList.removeAllViews();
        int gap = getResources().getDimensionPixelSize(R.dimen.list_gap);
        for (final User user : users) {
            Button button = new Button(this, null, 0, R.style.DT_Button_Outline);
            button.setText(user.getFullName());
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_contacts, 0, 0, 0);
            button.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
            button.setMinHeight(getResources().getDimensionPixelSize(R.dimen.account_button_height));
            button.setContentDescription(getString(R.string.cd_account, user.getFullName()));
            button.setOnClickListener(v -> showPinFor(user));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = gap;
            accountsList.addView(button, lp);
        }
    }

    private void showPinFor(User user) {
        if (!user.isRequirePin()) {            // this account chose not to use a PIN
            signIn(user);
            return;
        }
        selected = user;
        entered.setLength(0);
        if (lockoutTimer == null) {
            failedAttempts = 0;
        }
        pickSection.setVisibility(View.GONE);
        pinSection.setVisibility(View.VISIBLE);
        nameText.setText(user.getFirstName());
        errorText.setVisibility(View.INVISIBLE);
        updateDots();
    }

    /** "Not you?": the list of accounts, or the account screen when there is only one. */
    private void switchAccount() {
        List<User> all = userDao.getAll();
        if (all.size() > 1) {
            showAccountList(all);
        } else {
            openAsNewTask(AccountChoiceActivity.class);
        }
    }

    private void signIn(User user) {
        AppPrefs.setCurrentUser(this, user.getId());
        Session.unlock(user.getId());
        openAsNewTask(MainActivity.class);
    }

    // =================================================================== PIN pad

    /** 1-9, then [empty] 0 [delete]. Always left-to-right, like a phone keypad. */
    private void buildPad() {
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "DEL"};
        for (int i = 0; i < keys.length; i++) {
            View key;
            final String value = keys[i];
            if (value.equals("DEL")) {
                ImageButton delete = new ImageButton(this, null, 0, R.style.DT_PinKey);
                delete.setImageResource(R.drawable.ic_backspace);
                delete.setContentDescription(getString(R.string.cd_delete_digit));
                delete.setOnClickListener(v -> deleteDigit());
                key = delete;
            } else if (value.isEmpty()) {
                key = new View(this);
            } else {
                Button digit = new Button(this, null, 0, R.style.DT_PinKey);
                digit.setText(value);
                digit.setOnClickListener(v -> addDigit(value));
                key = digit;
            }
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 3), GridLayout.spec(i % 3, 1f));
            lp.width = 0;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            int margin = getResources().getDimensionPixelSize(R.dimen.pin_key_margin);
            lp.setMargins(margin, margin, margin, margin);
            pad.addView(key, lp);
        }
    }

    private void addDigit(String digit) {
        if (selected == null || entered.length() >= PIN_LENGTH) {
            return;
        }
        entered.append(digit);
        errorText.setVisibility(View.INVISIBLE);
        updateDots();
        if (entered.length() == PIN_LENGTH) {
            checkPin();
        }
    }

    private void deleteDigit() {
        if (entered.length() > 0) {
            entered.deleteCharAt(entered.length() - 1);
            updateDots();
        }
    }

    private void updateDots() {
        for (int i = 0; i < dotsRow.getChildCount(); i++) {
            dotsRow.getChildAt(i).setBackgroundResource(i < entered.length()
                    ? R.drawable.bg_pin_dot_filled : R.drawable.bg_pin_dot_empty);
        }
        dotsRow.setContentDescription(getString(R.string.cd_pin_progress, entered.length(), PIN_LENGTH));
    }

    private void checkPin() {
        if (selected.checkPin(entered.toString())) {
            signIn(selected);
            return;
        }
        failedAttempts++;
        entered.setLength(0);
        updateDots();
        ObjectAnimator.ofFloat(dotsRow, "translationX", 0, 24, -24, 16, -16, 8, -8, 0)
                .setDuration(450).start();
        if (failedAttempts >= MAX_ATTEMPTS) {
            startLockout();
        } else {
            showError(getString(R.string.login_wrong_pin, MAX_ATTEMPTS - failedAttempts));
        }
    }

    /** After 5 wrong PINs the pad is disabled for 30 seconds. */
    private void startLockout() {
        setPadEnabled(false);
        lockoutTimer = new CountDownTimer(LOCKOUT_MS, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                showError(getString(R.string.login_locked, (int) (millisUntilFinished / 1000) + 1));
            }

            @Override
            public void onFinish() {
                lockoutTimer = null;
                failedAttempts = 0;
                setPadEnabled(true);
                errorText.setVisibility(View.INVISIBLE);
            }
        }.start();
    }

    private void setPadEnabled(boolean enabled) {
        for (int i = 0; i < pad.getChildCount(); i++) {
            pad.getChildAt(i).setEnabled(enabled);
            pad.getChildAt(i).setAlpha(enabled ? 1f : 0.4f);
        }
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
        errorText.announceForAccessibility(message);
    }

    // =================================================================== forgot PIN

    /**
     * The PIN cannot be recovered (only its hash is stored), so the only way back is to
     * delete this one account. Other accounts on the phone are not touched.
     */
    private void confirmDeleteAccount() {
        if (selected == null) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_reset_title, selected.getFirstName()))
                .setMessage(R.string.dialog_reset_message)
                .setPositiveButton(R.string.action_reset_app, (dialog, which) -> {
                    deleteAccount(this, selected.getId());
                    openAsNewTask(userDao.count() == 0 ? WelcomeActivity.class : AccountChoiceActivity.class);
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** Cancels the account's reminders, then deletes it with all of its data. */
    static void deleteAccount(BaseActivity screen, long userId) {
        DoseNotificationManager notifier = new DoseNotificationManager(screen);
        for (Medication medication : new MedicationDao(screen).getAll(userId)) {
            notifier.cancelPending(medication.getId());
        }
        new UserDao(screen).delete(userId);          // ON DELETE CASCADE removes the rest
        if (AppPrefs.getCurrentUserId(screen) == userId) {
            AppPrefs.signOut(screen);
        }
        Session.lock();
    }
}
