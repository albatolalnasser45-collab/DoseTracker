package com.cs526.dosetracker.ui;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.data.MedicationDao;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.model.PillStyle;
import com.cs526.dosetracker.notify.DoseNotificationManager;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.DoseSchedule;
import com.cs526.dosetracker.util.ThemeUtil;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Add a new medicine, or edit / delete an existing one when started with
 * {@link #EXTRA_MEDICATION_ID} (FR-1).
 */
public class AddMedicationActivity extends BaseActivity {

    public static final String EXTRA_MEDICATION_ID = "medication_id";

    private static final String STATE_TIME = "state_time";
    private static final String STATE_START = "state_start";
    private static final String STATE_END = "state_end";
    private static final String STATE_SHAPE = "state_shape";
    private static final String STATE_COLOR = "state_color";

    private MedicationDao dao;
    private Medication editing;               // null when adding a new medicine

    private EditText nameInput;
    private EditText dosageInput;
    private Spinner frequencySpinner;
    private Button timeButton;
    private Button startDateButton;
    private Button endDateButton;
    private Switch criticalSwitch;
    private TextView previewText;

    private LocalTime firstDoseTime = LocalTime.of(8, 0);
    private LocalDate startDate = LocalDate.now();
    private LocalDate endDate;                // null = no end date
    private int shapeIndex;                   // PillStyle.SHAPES
    private int colorIndex;                   // PillStyle.COLORS

    private ImageView previewPill;
    private TextView previewPillLabel;
    private GridLayout shapeGrid;
    private GridLayout colorGrid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isRedirected()) {
            return;
        }
        setContentView(R.layout.activity_add_medication);
        dao = new MedicationDao(this);

        nameInput = findViewById(R.id.input_name);
        dosageInput = findViewById(R.id.input_dosage);
        frequencySpinner = findViewById(R.id.spinner_frequency);
        timeButton = findViewById(R.id.btn_time);
        startDateButton = findViewById(R.id.btn_start_date);
        endDateButton = findViewById(R.id.btn_end_date);
        criticalSwitch = findViewById(R.id.switch_critical);
        previewText = findViewById(R.id.text_preview);
        previewPill = findViewById(R.id.preview_pill);
        previewPillLabel = findViewById(R.id.preview_pill_label);
        shapeGrid = findViewById(R.id.shape_grid);
        colorGrid = findViewById(R.id.color_grid);
        Button saveButton = findViewById(R.id.btn_save);
        Button deleteButton = findViewById(R.id.btn_delete);

        ArrayAdapter<String> frequencyAdapter = new ArrayAdapter<>(this, R.layout.item_spinner,
                getResources().getStringArray(R.array.frequency_labels));
        frequencyAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        frequencySpinner.setAdapter(frequencyAdapter);

        long id = getIntent().getLongExtra(EXTRA_MEDICATION_ID, -1);
        if (id != -1) {
            editing = dao.getById(id);
            if (editing != null && editing.getUserId() != currentUserId()) {
                editing = null;                 // belongs to another account
            }
        }
        if (editing != null) {
            setTopBarTitle(R.string.title_edit_medicine);
            nameInput.setText(editing.getName());
            dosageInput.setText(editing.getDosage());
            frequencySpinner.setSelection(Medication.frequencyIndex(editing.getFrequency()));
            LocalDateTime start = editing.getStartDateTime();
            if (start != null) {
                firstDoseTime = start.toLocalTime();
                startDate = start.toLocalDate();
            }
            endDate = editing.getEndLocalDate();
            criticalSwitch.setChecked(editing.isCritical());
            shapeIndex = PillStyle.shapeIndex(editing.getPillShape());
            colorIndex = PillStyle.colorIndex(editing.getPillColor());
            deleteButton.setVisibility(View.VISIBLE);
        } else {
            setTopBarTitle(R.string.title_add_medicine);
        }

        if (savedInstanceState != null) {
            firstDoseTime = LocalTime.parse(savedInstanceState.getString(STATE_TIME));
            startDate = LocalDate.parse(savedInstanceState.getString(STATE_START));
            String end = savedInstanceState.getString(STATE_END);
            endDate = end == null ? null : LocalDate.parse(end);
            shapeIndex = savedInstanceState.getInt(STATE_SHAPE);
            colorIndex = savedInstanceState.getInt(STATE_COLOR);
        }
        buildShapeOptions();
        buildColorOptions();

        timeButton.setOnClickListener(v -> pickTime());
        startDateButton.setOnClickListener(v -> pickStartDate());
        endDateButton.setOnClickListener(v -> pickEndDate());
        saveButton.setOnClickListener(v -> save());
        deleteButton.setOnClickListener(v -> confirmDelete());
        frequencySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long rowId) {
                updatePreview();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        updateFieldTexts();
        updatePillLook();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TIME, firstDoseTime.toString());
        outState.putString(STATE_START, startDate.toString());
        outState.putString(STATE_END, endDate == null ? null : endDate.toString());
        outState.putInt(STATE_SHAPE, shapeIndex);
        outState.putInt(STATE_COLOR, colorIndex);
    }

    // =================================================================== pill look

    /** Six tiles: tablet, capsule, syrup, drops, injection, inhaler. */
    private void buildShapeOptions() {
        LayoutInflater inflater = LayoutInflater.from(this);
        int margin = getResources().getDimensionPixelSize(R.dimen.pin_key_margin);
        for (int i = 0; i < PillStyle.SHAPES.length; i++) {
            final int index = i;
            View tile = inflater.inflate(R.layout.item_shape_option, shapeGrid, false);
            ((ImageView) tile.findViewById(R.id.option_icon)).setImageResource(
                    PillStyle.iconFor(PillStyle.SHAPES[i]));
            ((TextView) tile.findViewById(R.id.option_label)).setText(PillStyle.shapeLabel(i));
            tile.setContentDescription(getString(PillStyle.shapeLabel(i)));
            tile.setOnClickListener(v -> {
                shapeIndex = index;
                updatePillLook();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 3), GridLayout.spec(i % 3, 1f));
            lp.width = 0;
            lp.setMargins(margin, margin, margin, margin);
            shapeGrid.addView(tile, lp);
        }
    }

    /** Eight round colour swatches; the chosen one shows a tick. */
    private void buildColorOptions() {
        int size = getResources().getDimensionPixelSize(R.dimen.button_height);
        int padding = getResources().getDimensionPixelSize(R.dimen.list_gap);
        for (int i = 0; i < PillStyle.COLORS.length; i++) {
            final int index = i;
            ImageView swatch = new ImageView(this);
            swatch.setPadding(padding, padding, padding, padding);
            swatch.setContentDescription(getString(PillStyle.colorLabel(i)));
            swatch.setOnClickListener(v -> {
                colorIndex = index;
                updatePillLook();
            });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 4), GridLayout.spec(i % 4, 1f));
            lp.width = size;
            lp.height = size;
            lp.setGravity(Gravity.CENTER);
            colorGrid.addView(swatch, lp);
        }
    }

    /** Highlights the chosen shape and colour and updates the big preview. */
    private void updatePillLook() {
        String shape = PillStyle.SHAPES[shapeIndex];
        String color = PillStyle.COLORS[colorIndex];
        PillStyle.apply(previewPill, shape, color);
        previewPillLabel.setText(PillStyle.describe(this, shape, color));

        for (int i = 0; i < shapeGrid.getChildCount(); i++) {
            View tile = shapeGrid.getChildAt(i);
            boolean selected = i == shapeIndex;
            tile.setSelected(selected);
            tile.setBackgroundResource(selected ? R.drawable.bg_option_selected : R.drawable.bg_option);
        }
        int strokeSelected = Math.round(4 * getResources().getDisplayMetrics().density);
        int strokeNormal = Math.max(1, Math.round(getResources().getDisplayMetrics().density));
        for (int i = 0; i < colorGrid.getChildCount(); i++) {
            ImageView swatch = (ImageView) colorGrid.getChildAt(i);
            boolean selected = i == colorIndex;
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(PillStyle.swatch(i));
            circle.setStroke(selected ? strokeSelected : strokeNormal,
                    ThemeUtil.color(this, selected ? R.attr.dtTextPrimary : R.attr.dtSurfaceStroke));
            swatch.setBackground(circle);
            swatch.setImageResource(selected ? R.drawable.ic_check : 0);
            swatch.setImageTintList(ColorStateList.valueOf(PillStyle.foreground(PillStyle.COLORS[i])));
            swatch.setSelected(selected);
        }
    }

    // =================================================================== pickers

    private void pickTime() {
        new TimePickerDialog(this, (view, hour, minute) -> {
            firstDoseTime = LocalTime.of(hour, minute);
            updateFieldTexts();
        }, firstDoseTime.getHour(), firstDoseTime.getMinute(), DateFormat.is24HourFormat(this)).show();
    }

    private void pickStartDate() {
        new DatePickerDialog(this, (view, year, month, day) -> {
            startDate = LocalDate.of(year, month + 1, day);      // DatePicker months start at 0
            if (endDate != null && endDate.isBefore(startDate)) {
                endDate = startDate;
            }
            updateFieldTexts();
        }, startDate.getYear(), startDate.getMonthValue() - 1, startDate.getDayOfMonth()).show();
    }

    private void pickEndDate() {
        LocalDate initial = endDate != null ? endDate : startDate.plusDays(6);
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, day) -> {
            endDate = LocalDate.of(year, month + 1, day);
            updateFieldTexts();
        }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dialog.getDatePicker().setMinDate(DateTimeUtil.toEpochMillis(startDate.atStartOfDay()));
        dialog.setButton(DialogInterface.BUTTON_NEUTRAL, getString(R.string.action_no_end_date),
                (d, which) -> {
                    endDate = null;
                    updateFieldTexts();
                });
        dialog.show();
    }

    private void updateFieldTexts() {
        timeButton.setText(DateTimeUtil.formatTime(this, firstDoseTime));
        startDateButton.setText(startDate.equals(LocalDate.now())
                ? getString(R.string.day_today_with_date, DateTimeUtil.formatDateMedium(this, startDate))
                : DateTimeUtil.formatDateMedium(this, startDate));
        endDateButton.setText(endDate == null
                ? getString(R.string.no_end_date)
                : DateTimeUtil.formatDateMedium(this, endDate));
        updatePreview();
    }

    private int selectedFrequency() {
        int index = frequencySpinner.getSelectedItemPosition();
        if (index < 0 || index >= Medication.FREQUENCY_OPTIONS.length) {
            index = 0;
        }
        return Medication.FREQUENCY_OPTIONS[index];
    }

    /** Shows the reminder times the chosen settings will produce. */
    private void updatePreview() {
        int frequency = selectedFrequency();
        String time = DateTimeUtil.formatTime(this, firstDoseTime);
        String text;
        if (frequency >= 7 * 24 * 60) {
            String weekday = DateTimeUtil.formatWeekday(this, startDate);
            text = getString(R.string.preview_weekly, weekday, time);
        } else if (frequency >= 24 * 60) {
            text = getString(R.string.preview_daily, time);
        } else {
            // A day after the start shows the full repeating pattern.
            List<LocalDateTime> times = DoseSchedule.doseTimesOnDay(
                    LocalDateTime.of(startDate, firstDoseTime), frequency, null, startDate.plusDays(1));
            List<String> labels = new ArrayList<>();
            for (LocalDateTime t : times) {
                labels.add(DateTimeUtil.formatTime(this, t));
            }
            text = getString(R.string.preview_times, times.size(), TextUtils.join("  ·  ", labels));
        }
        if (endDate != null) {
            text = text + "\n" + getString(R.string.preview_until, DateTimeUtil.formatDateMedium(this, endDate));
        }
        previewText.setText(text);
    }

    // =================================================================== save / delete

    private void save() {
        String name = nameInput.getText().toString().trim();
        String dosage = dosageInput.getText().toString().trim();
        if (name.isEmpty()) {
            nameInput.setError(getString(R.string.error_name_required));
            nameInput.requestFocus();
            return;
        }
        if (dosage.isEmpty()) {
            dosageInput.setError(getString(R.string.error_dosage_required));
            dosageInput.requestFocus();
            return;
        }
        if (endDate != null && endDate.isBefore(startDate)) {
            toast(R.string.error_end_before_start);
            return;
        }

        int frequency = selectedFrequency();
        LocalDateTime start = LocalDateTime.of(startDate, firstDoseTime);
        LocalDateTime now = LocalDateTime.now();
        boolean timingChanged = editing == null
                || frequency != editing.getFrequency()
                || !start.equals(editing.getStartDateTime());
        if (timingChanged && start.isBefore(now)) {
            // Doses before this moment are not tracked: keep the same timetable but
            // begin at the next dose, so earlier doses today are not marked "missed".
            LocalDateTime next = DoseSchedule.nextDoseAtOrAfter(start, frequency, endDate, now);
            if (next == null) {
                toast(R.string.error_no_future_doses);
                return;
            }
            start = next;
        }

        Medication medication = editing != null ? editing : new Medication();
        medication.setName(name);
        medication.setDosage(dosage);
        medication.setFrequency(frequency);
        medication.setStartDate(DateTimeUtil.toDb(start));
        medication.setEndDate(DateTimeUtil.toDb(endDate));
        medication.setCritical(criticalSwitch.isChecked());
        medication.setPillShape(PillStyle.SHAPES[shapeIndex]);
        medication.setPillColor(PillStyle.COLORS[colorIndex]);

        if (editing != null) {
            dao.update(medication);
        } else {
            medication.setUserId(currentUserId());
            dao.insert(medication);
        }
        medication.updateSchedule(this);          // register the reminder alarm

        LocalDateTime next = medication.calculateNextDose(now);
        toast(next == null
                ? getString(R.string.toast_saved)
                : getString(R.string.toast_saved_next, DateTimeUtil.friendlyDateTime(this, next)));
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_delete_med_title, editing.getName()))
                .setMessage(R.string.dialog_delete_med_message)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    new DoseNotificationManager(this).cancelPending(editing.getId());
                    dao.delete(editing.getId());           // its history is deleted too
                    toast(R.string.toast_deleted);
                    finish();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
