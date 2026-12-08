package com.cs526.dosetracker.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.UserDao;
import com.cs526.dosetracker.util.AppPrefs;
import com.cs526.dosetracker.util.ThemeUtil;

/**
 * Shown after "Log out": two big buttons, "I already have an account" (PIN sign-in)
 * and "New user" (sign-up form). The very first start goes straight to sign-up instead.
 */
public class AccountChoiceActivity extends BaseActivity {

    @Override
    protected boolean requiresSignIn() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (new UserDao(this).count() == 0) {     // nobody to sign in as
            openAsNewTask(WelcomeActivity.class);
            return;
        }
        setContentView(R.layout.activity_account_choice);

        Button english = findViewById(R.id.lang_en);
        Button arabic = findViewById(R.id.lang_ar);
        boolean isArabic = "ar".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        styleLanguageButton(english, !isArabic);
        styleLanguageButton(arabic, isArabic);
        english.setOnClickListener(v -> switchLanguage(AppPrefs.LANGUAGE_ENGLISH));
        arabic.setOnClickListener(v -> switchLanguage(AppPrefs.LANGUAGE_ARABIC));

        // Explicit intents to the two account screens
        findViewById(R.id.choice_existing).setOnClickListener(
                v -> startActivity(new Intent(this, LoginActivity.class)));
        findViewById(R.id.choice_new).setOnClickListener(
                v -> startActivity(new Intent(this, WelcomeActivity.class)));
    }

    private void styleLanguageButton(Button button, boolean selected) {
        button.setBackgroundResource(selected ? R.drawable.bg_button_primary : R.drawable.bg_button_outline);
        button.setTextColor(ThemeUtil.color(this, selected ? R.attr.dtOnPrimary : R.attr.dtPrimary));
    }

    private void switchLanguage(String language) {
        AppPrefs.setLanguage(this, language);
        recreate();
    }
}
