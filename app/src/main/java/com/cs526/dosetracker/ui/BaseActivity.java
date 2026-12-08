package com.cs526.dosetracker.ui;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.EmergencyContactDao;
import com.cs526.dosetracker.data.UserDao;
import com.cs526.dosetracker.model.EmergencyContact;
import com.cs526.dosetracker.model.User;
import com.cs526.dosetracker.notify.DoseNotificationManager;
import com.cs526.dosetracker.util.AppPrefs;
import com.cs526.dosetracker.util.LocaleUtil;
import com.cs526.dosetracker.util.Session;

import java.util.ArrayList;
import java.util.List;

/**
 * Parent of every screen. It
 * <ul>
 *   <li>applies the app language, extra-large text and high-contrast theme (NFR-3),</li>
 *   <li>sends the user to sign-up, the account choice or the PIN screen when needed,</li>
 *   <li>locks the app after {@link Session#AUTO_LOCK_MS} in the background,</li>
 *   <li>provides the SOS dialog used by the Today and PIN screens,</li>
 *   <li>keeps content clear of the status and navigation bars.</li>
 * </ul>
 */
public abstract class BaseActivity extends Activity {

    private static final int REQUEST_CALL = 900;
    private static final String STATE_PENDING_CALL = "pending_call";

    private String appliedStyleKey;
    private boolean redirected;
    private User currentUser;
    /** Number waiting for the CALL_PHONE permission answer. */
    private String pendingCallNumber;

    // =================================================================== set-up

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(newBase);
        Configuration override = new Configuration();
        override.setLocale(LocaleUtil.appLocale(newBase));
        if (AppPrefs.isLargeText(newBase)) {
            override.fontScale = newBase.getResources().getConfiguration().fontScale
                    * AppPrefs.LARGE_TEXT_SCALE;
        }
        applyOverrideConfiguration(override);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(AppPrefs.isHighContrast(this)
                ? R.style.Theme_DoseTracker_HighContrast
                : R.style.Theme_DoseTracker);
        appliedStyleKey = AppPrefs.styleKey(this);
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            pendingCallNumber = savedInstanceState.getString(STATE_PENDING_CALL);
        }
        if (requiresSignIn()) {
            checkSignedIn();
        }
    }

    /** Screens that may open without signing in (welcome, PIN) return false. */
    protected boolean requiresSignIn() {
        return true;
    }

    /** True when this screen was replaced by the welcome / PIN screen in onCreate. */
    protected boolean isRedirected() {
        return redirected;
    }

    /**
     * 1) no account on the phone yet → sign-up form (first run);
     * 2) the user logged out → two-button screen (existing account / new account);
     * 3) updating from the one-account version → keep using that account;
     * 4) the account needs its PIN → PIN screen for that account.
     */
    private void checkSignedIn() {
        UserDao userDao = new UserDao(this);
        if (userDao.count() == 0) {
            redirectTo(WelcomeActivity.class, -1);
            return;
        }
        User user = userDao.getById(AppPrefs.getCurrentUserId(this));
        if (user == null) {
            if (AppPrefs.isSignedOut(this)) {
                redirectTo(AccountChoiceActivity.class, -1);
                return;
            }
            user = userDao.getFirst();
            AppPrefs.setCurrentUser(this, user.getId());
        }
        if (user.isRequirePin() && !Session.isUnlocked(user.getId())) {
            redirectTo(LoginActivity.class, user.getId());
            return;
        }
        currentUser = user;
    }

    private void redirectTo(Class<? extends Activity> screen, long userId) {
        redirected = true;
        Intent intent = new Intent(this, screen)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (userId > 0) {
            intent.putExtra(LoginActivity.EXTRA_USER_ID, userId);
        }
        startActivity(intent);
        finish();
    }

    /** Opens a screen as the only screen of the app (used by the account flow). */
    protected void openAsNewTask(Class<? extends Activity> screen) {
        startActivity(new Intent(this, screen)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    /** The signed-in account (loaded by the sign-in check), or null on the account screens. */
    protected User currentUser() {
        if (currentUser == null) {
            currentUser = new UserDao(this).getById(AppPrefs.getCurrentUserId(this));
        }
        return currentUser;
    }

    protected long currentUserId() {
        User user = currentUser();
        return user == null ? 0 : user.getId();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Session.expiredOnResume() && requiresSignIn()) {
            Session.lock();
            checkSignedIn();
            if (redirected) {
                return;
            }
        }
        // Settings changed while this screen was in the back stack: rebuild it.
        if (!AppPrefs.styleKey(this).equals(appliedStyleKey)) {
            recreate();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        Session.markPaused();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PENDING_CALL, pendingCallNumber);
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        applySystemBarInsets();
        View back = findViewById(R.id.top_bar_back);
        if (back != null) {
            back.setOnClickListener(v -> finish());
        }
    }

    protected void setTopBarTitle(int titleRes) {
        TextView title = findViewById(R.id.top_bar_title);
        if (title != null) {
            title.setText(titleRes);
        }
        setTitle(titleRes);
    }

    // =================================================================== helpers

    /** Starts another app (dialer, SMS, share sheet) without crashing if none is installed. */
    protected void startSafely(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.toast_no_app, Toast.LENGTH_LONG).show();
        }
    }

    protected void toast(int messageRes) {
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
    }

    protected void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    /** First name of the signed-in user, or a neutral word if there is none. */
    protected String userFirstName() {
        User user = currentUser();
        return user == null ? getString(R.string.default_user_name) : user.getFirstName();
    }

    // =================================================================== SOS (FR-4)

    /** Big list of help options for an account: call a carer, call the ambulance, text all carers. */
    protected void showSosDialog(long userId, final String firstName) {
        final List<EmergencyContact> contacts = userId > 0
                ? new EmergencyContactDao(this).getAll(userId)
                : new ArrayList<EmergencyContact>();
        final String emergencyNumber = getString(R.string.emergency_number);
        List<String> options = new ArrayList<>();
        for (EmergencyContact contact : contacts) {
            String who = contact.getRelationship() == null || contact.getRelationship().isEmpty()
                    ? contact.getPhoneNumber() : contact.getRelationship();
            options.add(getString(R.string.sos_call_contact, contact.getFullName(), who));
        }
        final int ambulanceIndex = options.size();
        options.add(getString(R.string.sos_call_ambulance, emergencyNumber));
        final int textIndex = contacts.isEmpty() ? -1 : options.size();
        if (!contacts.isEmpty()) {
            options.add(getString(R.string.sos_text_carers));
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.sos_title)
                .setAdapter(new ArrayAdapter<>(this, R.layout.item_dialog_option, options),
                        (dialog, which) -> {
                            if (which < contacts.size()) {
                                callCarer(contacts.get(which).getPhoneNumber());
                            } else if (which == ambulanceIndex) {
                                // Android only lets apps open the dialer for emergency numbers.
                                startSafely(new Intent(Intent.ACTION_DIAL, telUri(emergencyNumber)));
                            } else if (which == textIndex) {
                                startSafely(DoseNotificationManager.smsIntent(this, contacts,
                                        getString(R.string.sos_sms_body, firstName)));
                            }
                        })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /** Calls straight away when allowed (implicit ACTION_CALL intent), otherwise asks first. */
    private void callCarer(String number) {
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            startSafely(new Intent(Intent.ACTION_CALL, telUri(number)));
        } else {
            pendingCallNumber = number;
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, REQUEST_CALL);
        }
    }

    protected static Uri telUri(String number) {
        return Uri.parse("tel:" + Uri.encode(number));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CALL && pendingCallNumber != null) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            // Without the permission, open the dialer with the number filled in instead.
            startSafely(new Intent(granted ? Intent.ACTION_CALL : Intent.ACTION_DIAL,
                    telUri(pendingCallNumber)));
            pendingCallNumber = null;
        }
    }

    // =================================================================== edge-to-edge

    /** Android 15 draws apps edge-to-edge, so pad the content by the system bar sizes. */
    private void applySystemBarInsets() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            return;
        }
        View content = findViewById(android.R.id.content);
        content.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            }
        });
    }
}
