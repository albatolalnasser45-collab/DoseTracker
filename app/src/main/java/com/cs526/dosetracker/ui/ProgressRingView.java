package com.cs526.dosetracker.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.cs526.dosetracker.R;
import com.cs526.dosetracker.util.ThemeUtil;

/**
 * Custom view: a ring that fills up as today's doses are taken, with "2/4" in the middle.
 * Turns green and animates when the progress changes.
 */
public final class ProgressRingView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    private int done;
    private int total;
    /** 0..1, animated. */
    private float fraction;
    private ValueAnimator animator;

    public ProgressRingView(Context context) {
        this(context, null);
    }

    public ProgressRingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float stroke = getResources().getDimension(R.dimen.ring_stroke);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(ThemeUtil.color(context, R.attr.dtSurface));
        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(stroke);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(ThemeUtil.color(context, R.attr.dtPrimary));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        textPaint.setColor(ThemeUtil.color(context, R.attr.dtTextPrimary));
        textPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 26,
                getResources().getDisplayMetrics()));
    }

    /** Sets "done of total" and animates the ring to the new position. */
    public void setProgress(int done, int total) {
        this.done = done;
        this.total = total;
        float target = total == 0 ? 0f : Math.min(1f, done / (float) total);
        progressPaint.setColor(ThemeUtil.color(getContext(),
                total > 0 && done >= total ? R.attr.dtTaken : R.attr.dtPrimary));
        setContentDescription(getContext().getString(R.string.today_progress, done, total));
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(fraction, target);
        animator.setDuration(700);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            fraction = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float half = trackPaint.getStrokeWidth() / 2f;
        float size = Math.min(getWidth(), getHeight());
        float left = (getWidth() - size) / 2f;
        float top = (getHeight() - size) / 2f;
        oval.set(left + half, top + half, left + size - half, top + size - half);

        canvas.drawArc(oval, 0, 360, false, trackPaint);
        if (fraction > 0f) {
            canvas.drawArc(oval, -90, 360 * fraction, false, progressPaint);
        }
        String label = total == 0 ? "–" : done + "/" + total;
        float baseline = getHeight() / 2f - (textPaint.descent() + textPaint.ascent()) / 2f;
        canvas.drawText(label, getWidth() / 2f, baseline, textPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) {
            animator.cancel();
        }
    }
}
