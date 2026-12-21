package com.aaris.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.aaris.R;

/** The module header from the design: glowing icon frame, "M06. Name" and a tagline. */
public final class ModuleBanner {
    private ModuleBanner() {
    }

    public static View create(Context c, Modules.Module m) {
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_banner);
        int p = Ui.dp(c, 12);
        row.setPadding(p, p, p, p);

        TextView icon = new TextView(c);
        icon.setText(m.emoji);
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        icon.setGravity(Gravity.CENTER);
        icon.setBackgroundResource(R.drawable.bg_icon_frame);
        int size = Ui.dp(c, 60);
        row.addView(icon, new LinearLayout.LayoutParams(size, size));

        LinearLayout text = Ui.column(c, 0);
        text.setPadding(Ui.dp(c, 14), 0, 0, 0);
        TextView title = Ui.text(c, m.title(), com.google.android.material.R.attr.textAppearanceTitleLarge);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        text.addView(title);
        TextView tag = Ui.text(c, m.tagline, com.google.android.material.R.attr.textAppearanceBodyMedium);
        tag.setTextColor(Ui.attr(c, androidx.appcompat.R.attr.colorPrimary));
        text.addView(tag);
        row.addView(text, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        int m8 = Ui.dp(c, 10);
        lp.setMargins(m8, m8, m8, 0);
        row.setLayoutParams(lp);
        return row;
    }
}
