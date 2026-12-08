# DoseTracker – CS 526 Final Project

Android app that helps elderly patients and people with chronic conditions take their
medicines on time. Java + XML layouts, local SQLite database, no internet needed.

**CS 526 Mobile Application Programming – CCSIT, Imam Abdulrahman Bin Faisal University**
Instructor: Ms. Maha Nasser · Group 7S01

| Name | Student ID |
|---|---|
| Albatool Fayez Alnasser | 2240003158 |
| Batool Mohammed Alwarsh | 2240003192 |
| Zahra Mohammed Alwarsh | 2240003191 |
| Zainab Malik Aldawood | 2240004791 |

## Screenshots

<p>
<img src="docs/screenshots/today.png" width="200" alt="Today screen with doses">
<img src="docs/screenshots/add_medicine.png" width="200" alt="Add medicine with pill shape and colour">
<img src="docs/screenshots/reminder.png" width="200" alt="Dose reminder with Taken and Skip">
</p>
<p>
<img src="docs/screenshots/sos.png" width="200" alt="SOS dialog">
<img src="docs/screenshots/history.png" width="200" alt="7-day history">
<img src="docs/screenshots/settings_arabic.png" width="200" alt="Settings in Arabic">
</p>

## 1. Open and run

1. Download the code (green **Code** button → *Download ZIP*, then unzip) or `git clone` it, and open
   the folder in **Android Studio** (File → Open).
2. Let Gradle sync finish. If Android Studio asks to install **SDK Platform 35**, accept.
   If sync fails with an "incompatible Java/JVM" message, open Settings → Build, Execution,
   Deployment → Build Tools → Gradle and set **Gradle JDK** to a version-21 JDK (for example the
   bundled JetBrains Runtime 21). Gradle 8.9 does not run on JDK 25.
3. Create or start an emulator (Device Manager → any phone, **Android 8.0 / API 26 or newer**;
   Android 13+ is best because it shows the notification permission prompt).
4. Press **Run ▶**.

Build settings: `minSdk 26`, `targetSdk 35`, `compileSdk 35`, Android Gradle Plugin 8.7.3,
Gradle 8.9. The app uses **only the Android SDK** (no external libraries).
Unit tests: `./gradlew test` (24 tests: scheduling and streaks in `DoseScheduleTest`, PIN hashing in `UserTest`).

## 2. Demo script (good for screenshots)

1. **First start → sign up**: choose English or العربية, type your name, create a 4-digit PIN →
   *Create account*. Allow notifications when asked.
2. **Add** → name `Amlodipine`, dose `5 mg`, pick **Capsule** + **Orange**, *Twice a day*,
   first dose = **2 minutes from now**, switch on **Critical medicine** → Save.
3. Add two or three more medicines with different looks and times so the timeline is full.
4. **Today**: progress ring, streak line, the *Next dose* card with countdown and 🔊 button,
   and the timeline. Answer doses with **Taken** / **Skip** / **Undo**.
5. Wait for the reminder: the notification shows the pill picture with **Taken** / **Skip**,
   and the phone reads it aloud ("Time for Amlodipine, the orange capsule. Take 5 mg").
6. **Contacts** → add a carer (or *Choose from phone contacts*) → allow SMS.
7. Red round **SOS** → call the carer, dial 997, or text all carers.
8. **History** → 7-day %, streak, tap a day for details, **Share report**.
9. **⚙ Settings** → change name / PIN, *Require PIN*, language, voice test, extra-large text,
   high contrast, test reminder, *Delete my account*.
10. **Log out** (Settings) → the **two-button screen**: *I already have an account* or
    *New user – create an account*. Create a second account: it starts empty; each account
    has its own medicines, contacts, history and streak.
11. *I already have an account* with two accounts → **"Who is using DoseTracker?"** list → PIN.
    Wrong PIN shakes the dots; 5 wrong tries lock the pad for 30 s; *Forgot your PIN?* deletes
    only that account. SOS still works without the PIN.
12. Reminders keep coming for every account on the phone; with two accounts the notification
    says whose medicine it is ("Albatool: time for Metformin").

Tip: to see a **Missed** dose quickly, add a critical medicine due in 2 minutes and do not
answer it. Then on the emulator turn off automatic time (Settings → System → Date & time)
and move the clock forward 3 hours, then reopen DoseTracker. The dose shows as *Missed* and
the "missed critical dose" alert appears. (Doses earlier than the moment you add a medicine
are not tracked, so adding a medicine "in the past" will not create missed doses.)

> The emulator cannot deliver real SMS or calls. Use a real phone with a SIM to demo
> the automatic carer text, or show the dialer / SMS screen that opens.
> For the Arabic voice, the phone may need to download it: Settings → Voice → *Install voices*.

**Updating from an older version:** installing over it keeps every medicine, log and contact
(database upgrade to version 3). If you already had an account you go straight to its PIN
screen; from version 1 the sign-up screen appears once and the new account keeps the old data.

## 3. Project structure

```
app/src/main/java/com/cs526/dosetracker/
├── model/    Medication, AdherenceLog, EmergencyContact, User, PillStyle, DoseItem, DayAdherence
├── data/     DatabaseHelper (SQLiteOpenHelper, v2), MedicationDao, AdherenceLogDao,
│             EmergencyContactDao, UserDao
├── notify/   DoseNotificationManager, ReminderReceiver, DoseActionReceiver,
│             BootReceiver, RescheduleJobService, ReminderSpeaker
├── ui/       BaseActivity + 10 activities + 4 list adapters + ProgressRingView (custom view)
└── util/     DoseSchedule (pure Java), DateTimeUtil, LocaleUtil, Session, Speaker,
              AppPrefs, ThemeUtil, AppExecutors
app/src/main/res/
├── layout/   21 layouts (10 screens, Today header, 4 list rows, top bar, dialogs, pickers)
├── values/   strings (English), colours, two themes (normal + high contrast), styles, dimens
└── values-ar/ Arabic strings
```

## 4. Components (for the report: "Details of Intents, Services and SQLite")

### Activities (10)
| Activity | Purpose |
|---|---|
| `WelcomeActivity` | Sign up: language, name, create PIN. Opens by itself on the first start |
| `AccountChoiceActivity` | After log out: *I already have an account* / *New user* |
| `LoginActivity` | Choose the account (if several), then PIN with a large keypad; lock-out after 5 wrong tries; SOS without PIN; forgot PIN deletes that account |
| `MainActivity` (launcher) | Progress ring + streak, next-dose card with countdown and read-aloud, timeline, SOS, navigation |
| `AddMedicationActivity` | Add, edit or delete a medicine; pill shape and colour picker; time and date pickers; live preview |
| `MedicationListActivity` | All medicines with next dose; tap to edit |
| `HistoryActivity` | 7-day adherence %, streak, per-day breakdown, shareable text report |
| `EmergencyContactsActivity` | Carers list, call button |
| `ContactEditActivity` | Add / edit / delete a carer, pick from phone contacts, alert threshold |
| `SettingsActivity` | Account (name, PIN, require PIN, log out, delete account), language, voice, extra-large text, high contrast, reminder checks |

### Broadcast receivers (4) and services (1)
| Component | Type | Triggered by | Job |
|---|---|---|---|
| `ReminderReceiver` | Manifest receiver | AlarmManager | Shows the dose notification (with pill picture), reads it aloud, plans the missed-dose check, chains the next alarm; on the missed check records MISSED and texts carers for critical medicines |
| `DoseActionReceiver` | Manifest receiver | Notification buttons | Records TAKEN / SKIPPED from the notification |
| `BootReceiver` | Manifest receiver | `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`, exact-alarm permission change | Starts `RescheduleJobService` |
| `dataChangedReceiver` in `MainActivity` | Registered in code (`onResume` / `onPause`) | App-internal `DATA_CHANGED` broadcast | Refreshes the Today list |
| `RescheduleJobService` | `JobService` (JobScheduler) | Boot, app start, contact changes | Marks old unanswered doses MISSED and re-registers every alarm |

### Intents used
| Kind | Where | Intent |
|---|---|---|
| Explicit | Main → every screen | `new Intent(this, XActivity.class)` |
| Explicit + extra | Medicines → edit | `EXTRA_MEDICATION_ID`, `EXTRA_CONTACT_ID` |
| Explicit broadcast | Alarms, notification buttons | `ReminderReceiver`, `DoseActionReceiver` via `PendingIntent` |
| Implicit `ACTION_CALL` | SOS → carer | `tel:` URI (needs `CALL_PHONE`; falls back to `ACTION_DIAL`) |
| Implicit `ACTION_DIAL` | SOS → ambulance 997, contact list call button | `tel:` URI |
| Implicit `ACTION_SENDTO` | SOS "text carers", missed-dose notification | `smsto:` URI + `sms_body` |
| Implicit `ACTION_PICK` (for result) | Contact editor | `ContactsContract.CommonDataKinds.Phone.CONTENT_URI` |
| Implicit `ACTION_SEND` + chooser | History → Share report | `text/plain` |
| Settings intents | Settings / banner | `ACTION_APP_NOTIFICATION_SETTINGS`, `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` |
| Implicit TTS intent | Settings → Install voices | `TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA` |
| Explicit + clear task | Sign-in flow | `FLAG_ACTIVITY_NEW_TASK \| FLAG_ACTIVITY_CLEAR_TASK` to Welcome / Login / Today |

### SQLite (`dosetracker.db`, version 3, `SQLiteOpenHelper`)
The three tables from the proposal, plus (version 2):
- new table `users` (`full_name`, `pin_hash`, `pin_salt`, `require_pin`, `created_at`);
  the PIN is stored only as SHA-256(salt + PIN) with a random 16-byte salt
- new columns `medications.pill_shape` and `medications.pill_color`
- `onUpgrade` migrates version 1 → 2 with `ALTER TABLE` + `CREATE TABLE`, keeping all data

Version 3 (several accounts on one phone):
- `medications.user_id` and `emergency_contacts.user_id` → `users(id) ON DELETE CASCADE`,
  with indexes; history belongs to an account through its medication (queries use a `JOIN`)
- the upgrade gives existing rows to the first account; deleting an account deletes its
  medicines, history and contacts and nothing else

Also:
- `adherence_logs.medication_id` → `FOREIGN KEY … ON DELETE CASCADE` (foreign keys switched on in `onConfigure`)
- unique index on `(medication_id, scheduled_time)` so each dose is recorded once
- `CHECK` constraints on `status`, `frequency > 0`, `is_critical IN (0,1)`
- times stored as ISO-8601 text (`2026-11-18T08:00`), which sorts in time order

### Permissions
`POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM` (Android 12) / `USE_EXACT_ALARM` (13+),
`RECEIVE_BOOT_COMPLETED`, `CALL_PHONE`, `SEND_SMS`. Backups are disabled so health data
never leaves the phone.

## 5. Changes from the proposal
- `NotificationManager` class is named `DoseNotificationManager` (avoids a clash with
  `android.app.NotificationManager`).
- Missed-dose alerts follow each contact's own `notification_threshold`.
- Added in version 3: several accounts per phone (log out → existing / new account), each
  with its own data.
- Added in version 2: sign up / PIN sign-in with auto-lock, pill shape + colour,
  progress ring, next-dose card, timeline, streaks, spoken reminders (Text-to-Speech),
  in-app English / Arabic switch.
- Also added: Undo, test reminder, high-contrast theme, share report, pick contact from
  phone book.

## 6. Known limitations
- Reminders depend on the phone allowing exact alarms; some phone brands with aggressive
  battery savers may still delay them (the app warns when exact alarms are off).
- SMS alerts need a SIM card and the SMS permission; they are not sent from the emulator.
- Data lives on one phone only: no cloud backup and no sync with a carer's phone.
- No drug-interaction checks or refill tracking.
- A forgotten PIN cannot be recovered (only its hash is stored), so "Forgot your PIN?"
  deletes that account and its data; other accounts on the phone are not affected.
- Accounts live on one phone only; there is no sync between phones.
- Spoken reminders need a Text-to-Speech voice for the chosen language; if the Arabic
  voice is not installed, English is used.
- The ambulance number (997) is for Saudi Arabia; change `emergency_number` in `strings.xml`
  for other countries.
