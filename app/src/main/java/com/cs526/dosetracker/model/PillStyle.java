package com.cs526.dosetracker.model;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;

import com.cs526.dosetracker.R;

import java.util.Locale;

/**
 * What a medicine looks like: a shape (tablet, capsule, syrup…) and a colour.
 * Older users often recognise medicines by look rather than by name, so every screen
 * and the reminder notification show this "pill avatar".
 * Stored as text keys in medications.pill_shape / medications.pill_color.
 */
public final class PillStyle {

    public static final String[] SHAPES = {"TABLET", "CAPSULE", "SYRUP", "DROPS", "INJECTION", "INHALER"};
    private static final int[] SHAPE_ICONS = {
            R.drawable.ic_shape_tablet, R.drawable.ic_shape_capsule, R.drawable.ic_shape_syrup,
            R.drawable.ic_shape_drops, R.drawable.ic_shape_injection, R.drawable.ic_shape_inhaler};
    private static final int[] SHAPE_LABELS = {
            R.string.shape_tablet, R.string.shape_capsule, R.string.shape_syrup,
            R.string.shape_drops, R.string.shape_injection, R.string.shape_inhaler};

    public static final String[] COLORS = {"WHITE", "RED", "ORANGE", "YELLOW", "GREEN", "BLUE", "PINK", "PURPLE"};
    private static final int[] COLOR_LABELS = {
            R.string.color_white, R.string.color_red, R.string.color_orange, R.string.color_yellow,
            R.string.color_green, R.string.color_blue, R.string.color_pink, R.string.color_purple};
    /** Pale circle behind the icon. Fixed colours, so they read the same in both themes. */
    private static final int[] COLOR_BACKGROUND = {
            0xFFF1EFE8, 0xFFFAECE7, 0xFFFAEEDA, 0xFFFFF4C2,
            0xFFEAF3DE, 0xFFE6F1FB, 0xFFFBEAF0, 0xFFEEEDFE};
    /** Dark icon colour from the same colour family (contrast 4.5:1 or better on the background). */
    private static final int[] COLOR_FOREGROUND = {
            0xFF444441, 0xFF993C1D, 0xFF854F0B, 0xFF6B5300,
            0xFF3B6D11, 0xFF185FA5, 0xFF993556, 0xFF534AB7};
    /** Strong colour used for the swatches in the picker. */
    private static final int[] COLOR_SWATCH = {
            0xFFFFFFFF, 0xFFD85A30, 0xFFEF9F27, 0xFFF5D33F,
            0xFF639922, 0xFF378ADD, 0xFFD4537E, 0xFF7F77DD};

    private PillStyle() {
    }

    // ------------------------------------------------------------------ lookups

    public static int shapeIndex(String shape) {
        for (int i = 0; i < SHAPES.length; i++) {
            if (SHAPES[i].equals(shape)) {
                return i;
            }
        }
        return 0;
    }

    public static int colorIndex(String color) {
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i].equals(color)) {
                return i;
            }
        }
        return 0;
    }

    public static int iconFor(String shape) {
        return SHAPE_ICONS[shapeIndex(shape)];
    }

    public static int shapeLabel(int index) {
        return SHAPE_LABELS[index];
    }

    public static int colorLabel(int index) {
        return COLOR_LABELS[index];
    }

    public static int swatch(int index) {
        return COLOR_SWATCH[index];
    }

    public static int background(String color) {
        return COLOR_BACKGROUND[colorIndex(color)];
    }

    public static int foreground(String color) {
        return COLOR_FOREGROUND[colorIndex(color)];
    }

    /** "White capsule" – read by TalkBack and used in the spoken reminder. */
    public static String describe(Context context, String shape, String color) {
        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        // "Orange capsule": the shape is lower-case after the colour (no effect in Arabic).
        return context.getString(R.string.pill_description,
                context.getString(COLOR_LABELS[colorIndex(color)]),
                context.getString(SHAPE_LABELS[shapeIndex(shape)]).toLowerCase(locale));
    }

    // ------------------------------------------------------------------ drawing

    /** Shows the pill avatar in an ImageView: coloured circle with the shape icon. */
    public static void apply(ImageView view, String shape, String color) {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(background(color));
        view.setBackground(circle);
        view.setImageResource(iconFor(shape));
        view.setImageTintList(ColorStateList.valueOf(foreground(color)));
        view.setContentDescription(describe(view.getContext(), shape, color));
    }

    public static void apply(ImageView view, Medication medication) {
        apply(view, medication.getPillShape(), medication.getPillColor());
    }

    /** Bitmap version for the notification's large icon. */
    public static Bitmap toBitmap(Context context, String shape, String color, int sizePx) {
        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(background(color));
        circle.setBounds(0, 0, sizePx, sizePx);
        circle.draw(canvas);
        Drawable icon = context.getDrawable(iconFor(shape));
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(foreground(color));
            int inset = sizePx / 5;
            icon.setBounds(inset, inset, sizePx - inset, sizePx - inset);
            icon.draw(canvas);
        }
        return bitmap;
    }
}
