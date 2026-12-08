package com.cs526.dosetracker.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Switch;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.UserDao;
import com.cs526.dosetracker.model.User;
import com.cs526.dosetracker.util.AppPrefs;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.Session;
import com.cs526.dosetracker.util.ThemeUtil;

import java.time.LocalDateTime;

/**
 * Sign up: choose a language, enter your name and create a 4-digit PIN.
 * Opens by itself on the very first start; after a log out it is reached from the
 * account screen ("New user"), and then it has a back button.
 */
public class WelcomeActivity extends BaseActivity {

    private EditText nameInput;
    private EditText pinInput;
    private EditText pinConfirmInput;
    private Switch requirePinSwitch;

    @Override
    protected boolean requiresSignIn() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);
        if (new UserDao(this).count() > 0) {           // another account exists: allow going back
            View back = findViewById(R.id.welcome_back);
            back.setVisibility(View.VISIBLE);
            back.setOnClickListener(v -> finish());
        }

        nameInput = findViewById(R.id.welcome_name);
        pinInput = findViewById(R.id.welcome_pin);
        pinConfirmInput = findViewById(R.id.welcome_pin_confirm);
        requirePinSwitch = findViewById(R.id.welcome_require_pin);

        Button english = findViewById(R.id.lang_en);
        Button arabic = findViewById(R.id.lang_ar);
        boolean isArabic = "ar".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        styleLanguageButton(english, !isArabic);
        styleLanguageButton(arabic, isArabic);
        english.setOnClickListener(v -> switchLanguage(AppPrefs.LANGUAGE_ENGLISH));
        arabic.setOnClickListener(v -> switchLanguage(AppPrefs.LANGUAGE_ARABIC));

        findViewById(R.id.welcome_start).setOnClickListener(v -> signUp());
    }

    /** The chosen language button is filled; the other is outlined. */
    private void styleLanguageButton(Button button, boolean selected) {
        button.setBackgroundResource(selected ? R.drawable.bg_button_primary : R.drawable.bg_button_outline);
        button.setTextColor(ThemeUtil.color(this, selected ? R.attr.dtOnPrimary : R.attr.dtPrimary));
    }

    private void switchLanguage(String language) {
        AppPrefs.setLanguage(this, language);
        recreate();                  // typed text survives because the EditTexts have ids
    }

    private void signUp() {
        String name = nameInput.getText().toString().trim();
        String pin = pinInput.getText().toString();
        String confirm = pinConfirmInput.getText().toString();

        UserDao userDao = new UserDao(this);
        if (name.isEmpty()) {
            nameInput.setError(getString(R.string.error_contact_name));
            nameInput.requestFocus();
            return;
        }
        if (userDao.nameExists(name, -1)) {
            nameInput.setError(getString(R.string.error_name_taken));
            nameInput.requestFocus();
            return;
        }
        if (!User.isValidPin(pin)) {
            pinInput.setError(getString(R.string.error_pin_format));
            pinInput.requestFocus();
            return;
        }
        if (!pin.equals(confirm)) {
            pinConfirmInput.setError(getString(R.string.error_pin_mismatch));
            pinConfirmInput.requestFocus();
            return;
        }

        boolean firstAccount = userDao.count() == 0;
        User user = User.create(name, pin, DateTimeUtil.toDb(LocalDateTime.now()));
        user.setRequirePin(requirePinSwitch.isChecked());
        userDao.insert(user);
        if (firstAccount) {
            userDao.adoptUnownedData(user.getId());    // medicines saved before accounts existed
        }
        AppPrefs.setCurrentUser(this, user.getId());
        Session.unlock(user.getId());
        toast(getString(R.string.toast_welcome, user.getFirstName()));
        openToday();
    }

    private void openToday() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
