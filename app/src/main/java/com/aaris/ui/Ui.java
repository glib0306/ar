package com.aaris.ui;

import android.content.Context;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

/** Small helpers for building screens in code. */
public final class Ui {
    private Ui() {
    }

    /** A photo file decoded at roughly {@code maxPx} on its long side, or null if it cannot be read. */
    public static android.graphics.Bitmap decodeSampled(String path, int maxPx) {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(path, o);
        if (o.outWidth <= 0 || o.outHeight <= 0) {
            return null;
        }
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= maxPx) {
            sample *= 2;
        }
        o = new android.graphics.BitmapFactory.Options();
        o.inSampleSize = sample;
        return android.graphics.BitmapFactory.decodeFile(path, o);
    }

    public static int dp(Context c, float dp) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, c.getResources().getDisplayMetrics()));
    }

    public static int attr(Context c, int attr) {
        TypedValue tv = new TypedValue();
        c.getTheme().resolveAttribute(attr, tv, true);
        return tv.resourceId != 0 ? c.getResources().getColor(tv.resourceId, c.getTheme()) : tv.data;
    }

    public static LinearLayout column(Context c, int paddingDp) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = dp(c, paddingDp);
        l.setPadding(p, p, p, p);
        return l;
    }

    public static TextView text(Context c, CharSequence s, int appearanceAttr) {
        TextView t = new TextView(c);
        TypedValue tv = new TypedValue();
        if (c.getTheme().resolveAttribute(appearanceAttr, tv, true)) {
            t.setTextAppearance(tv.resourceId);
        }
        t.setText(s);
        return t;
    }

    public static TextView title(Context c, CharSequence s) {
        TextView t = text(c, s, com.google.android.material.R.attr.textAppearanceTitleMedium);
        t.setPadding(0, dp(c, 16), 0, dp(c, 6));
        t.setTextColor(attr(c, androidx.appcompat.R.attr.colorPrimary));
        return t;
    }

    public static TextView body(Context c, CharSequence s) {
        return text(c, s, com.google.android.material.R.attr.textAppearanceBodyMedium);
    }

    public static MaterialButton button(Context c, String label, View.OnClickListener l) {
        MaterialButton b = new MaterialButton(c);
        b.setText(label);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    public static MaterialButton tonalButton(Context c, String label, View.OnClickListener l) {
        MaterialButton b = new MaterialButton(c, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(label);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    /** A card with a large value and a caption, for dashboard statistics. */
    public static MaterialCardView statCard(Context c, String value, String caption, View.OnClickListener onClick) {
        MaterialCardView card = new MaterialCardView(c);
        LinearLayout inner = column(c, 14);
        TextView v = text(c, value, com.google.android.material.R.attr.textAppearanceHeadlineSmall);
        v.setTextColor(attr(c, androidx.appcompat.R.attr.colorPrimary));
        inner.addView(v);
        inner.addView(text(c, caption, com.google.android.material.R.attr.textAppearanceBodySmall));
        card.addView(inner);
        if (onClick != null) {
            card.setOnClickListener(onClick);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int m = dp(c, 4);
        lp.setMargins(m, m, m, m);
        card.setLayoutParams(lp);
        return card;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    public static String dateTime(long millis) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(millis));
    }

    /** "YYYY-MM-DD HH:MM" in the phone's time zone, the format forms accept. */
    public static String isoDateTime(long millis) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(millis));
    }

    public static String num(Double v) {
        if (v == null) {
            return "–";
        }
        return v == Math.rint(v) && Math.abs(v) < 1e12 ? String.valueOf(v.longValue()) : String.format(Locale.US, "%.2f", v);
    }

    public static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }
}
