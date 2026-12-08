package com.cs526.dosetracker.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.model.AdherenceLog;
import com.cs526.dosetracker.model.DoseItem;
import com.cs526.dosetracker.model.Medication;
import com.cs526.dosetracker.model.PillStyle;
import com.cs526.dosetracker.util.DateTimeUtil;
import com.cs526.dosetracker.util.ThemeUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Rows of the Today timeline (item_dose.xml). */
public class DoseAdapter extends BaseAdapter {

    public interface Listener {
        void onTaken(DoseItem item);

        void onSkip(DoseItem item);

        void onUndo(DoseItem item);
    }

    private final Context context;
    private final Listener listener;
    private final LayoutInflater inflater;
    private final int dotStroke;
    private List<DoseItem> items = new ArrayList<>();
    private LocalDateTime now = LocalDateTime.now();
    private int threshold = 120;

    public DoseAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        this.inflater = LayoutInflater.from(context);
        this.dotStroke = Math.round(3 * context.getResources().getDisplayMetrics().density);
    }

    public void setItems(List<DoseItem> items, LocalDateTime now, int missedThresholdMinutes) {
        this.items = items;
        this.now = now;
        this.threshold = missedThresholdMinutes;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public DoseItem getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public boolean isEnabled(int position) {
        return false;          // rows are not clickable; their buttons are
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_dose, parent, false);
            h = new ViewHolder(convertView);
            convertView.setTag(h);
        } else {
            h = (ViewHolder) convertView.getTag();
        }

        final DoseItem item = getItem(position);
        Medication medication = item.getMedication();
        DoseItem.State state = item.getState(now, threshold);
        String timeText = DateTimeUtil.formatTime(context, item.getScheduledTime());

        // Timeline: hide the line above the first dot and below the last one.
        h.time.setText(timeText);
        h.lineTop.setVisibility(position == 0 ? View.INVISIBLE : View.VISIBLE);
        h.lineBottom.setVisibility(position == getCount() - 1 ? View.INVISIBLE : View.VISIBLE);

        PillStyle.apply(h.pill, medication);
        h.name.setText(medication.getName());
        h.dosage.setText(medication.getDosage());
        h.critical.setVisibility(medication.isCritical() ? View.VISIBLE : View.GONE);

        String status;
        int colorAttr;
        switch (state) {
            case TAKEN:
                AdherenceLog log = item.getLog();
                LocalDateTime takenAt = log == null ? null : DateTimeUtil.parseDateTime(log.getActualTime());
                status = takenAt == null ? context.getString(R.string.status_taken)
                        : context.getString(R.string.done_taken_at, DateTimeUtil.formatTime(context, takenAt));
                colorAttr = R.attr.dtTaken;
                break;
            case SKIPPED:
                status = context.getString(R.string.status_skipped);
                colorAttr = R.attr.dtSkipped;
                break;
            case MISSED:
                status = context.getString(R.string.status_missed);
                colorAttr = R.attr.dtMissed;
                break;
            case DUE:
                status = context.getString(R.string.status_due);
                colorAttr = R.attr.dtDue;
                break;
            default:
                status = context.getString(R.string.status_upcoming);
                colorAttr = R.attr.dtPrimary;
                break;
        }
        int color = ThemeUtil.color(context, colorAttr);
        h.status.setText(status);
        h.status.setTextColor(color);
        h.dot.setBackground(dot(state == DoseItem.State.UPCOMING, color));
        h.card.setBackgroundResource(state == DoseItem.State.DUE ? R.drawable.bg_card_due : R.drawable.bg_card);
        h.info.setContentDescription(context.getString(R.string.cd_dose_row, timeText,
                medication.getName(), medication.getDosage(), status));

        boolean answered = state == DoseItem.State.TAKEN || state == DoseItem.State.SKIPPED;
        h.actions.setVisibility(answered ? View.GONE : View.VISIBLE);
        h.undoButton.setVisibility(answered ? View.VISIBLE : View.GONE);
        if (state == DoseItem.State.MISSED) {
            h.takenButton.setText(R.string.action_take_now_late);
            h.skipButton.setVisibility(View.GONE);
        } else {
            h.takenButton.setText(R.string.action_taken);
            h.skipButton.setVisibility(View.VISIBLE);
        }

        h.takenButton.setOnClickListener(v -> listener.onTaken(item));
        h.skipButton.setOnClickListener(v -> listener.onSkip(item));
        h.undoButton.setOnClickListener(v -> listener.onUndo(item));
        return convertView;
    }

    /** Filled dot for answered or due doses, hollow ring for later ones. */
    private GradientDrawable dot(boolean hollow, int color) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        if (hollow) {
            dot.setColor(ThemeUtil.color(context, R.attr.dtBackground));
            dot.setStroke(dotStroke, color);
        } else {
            dot.setColor(color);
        }
        return dot;
    }

    private static class ViewHolder {
        final TextView time;
        final View lineTop;
        final View dot;
        final View lineBottom;
        final View card;
        final View info;
        final ImageView pill;
        final TextView name;
        final TextView dosage;
        final TextView status;
        final TextView critical;
        final View actions;
        final Button takenButton;
        final Button skipButton;
        final Button undoButton;

        ViewHolder(View v) {
            time = v.findViewById(R.id.dose_time);
            lineTop = v.findViewById(R.id.line_top);
            dot = v.findViewById(R.id.dose_dot);
            lineBottom = v.findViewById(R.id.line_bottom);
            card = v.findViewById(R.id.dose_card);
            info = v.findViewById(R.id.dose_info);
            pill = v.findViewById(R.id.dose_pill);
            name = v.findViewById(R.id.dose_name);
            dosage = v.findViewById(R.id.dose_dosage);
            status = v.findViewById(R.id.dose_status);
            critical = v.findViewById(R.id.dose_critical);
            actions = v.findViewById(R.id.dose_actions);
            takenButton = v.findViewById(R.id.dose_btn_taken);
            skipButton = v.findViewById(R.id.dose_btn_skip);
            undoButton = v.findViewById(R.id.dose_btn_undo);
        }
    }
}
