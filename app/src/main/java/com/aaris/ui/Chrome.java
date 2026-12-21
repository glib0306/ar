package com.aaris.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.aaris.R;
import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.core.Services;
import com.aaris.data.entity.AuditLog;

import java.util.List;

/** The design's shared chrome: AARIS header, tab strips, glowing buttons and bottom bars. */
public final class Chrome {
    public static final int WHITE = 0xFFFFFFFF;
    public static final int GLOW = 0xFF3DDC5A;
    public static final int TEXT_DIM = 0xFFB9D8BE;
    public static final int AMBER = 0xFFFFD54F;

    public interface OnItem {
        void onItem(int index, String item);
    }

    private Chrome() {
    }

    public static ImageView glyph(Context c, Glyph.Kind kind, int color, int sizeDp, boolean glow) {
        ImageView iv = new ImageView(c);
        int px = Ui.dp(c, sizeDp);
        iv.setImageDrawable(new Glyph(kind, color, px, glow));
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return iv;
    }

    public static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    public static void glow(TextView t) {
        t.setShadowLayer(14, 0, 0, 0xCC3DDC5A);
    }

    /** "AARIS" in a bold italic green gradient with the leaf mark. */
    public static LinearLayout logo(Context c, float sp) {
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView leaf = new ImageView(c);
        leaf.setImageResource(R.drawable.ic_launcher_foreground);
        int s = Ui.dp(c, sp * 2.1f);
        row.addView(leaf, new LinearLayout.LayoutParams(s, s));
        TextView name = text(c, "AARIS", sp, WHITE, true);
        name.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC));
        name.setLetterSpacing(0.06f);
        float h = name.getPaint().getTextSize();
        name.getPaint().setShader(new LinearGradient(0, 0, h * 3.4f, h, 0xFFE8FFE8, 0xFF3DDC5A, Shader.TileMode.CLAMP));
        name.setShadowLayer(10, 0, 0, 0x993DDC5A);
        row.addView(name);
        return row;
    }

    /**
     * Screen header: back arrow (optional), AARIS logo, assistant, alerts and settings.
     * The subtitle is shown under the logo on the dashboard.
     */
    public static LinearLayout header(Activity a, boolean back, String subtitle) {
        LinearLayout box = Ui.column(a, 0);
        box.setBackgroundResource(R.drawable.bg_header);
        box.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));

        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
                if (back) {
            ImageView b = iconButton(a, Glyph.Kind.BACK, v -> a.finish());
            b.setContentDescription("Back");
            row.addView(b);
        }
        LinearLayout brand = Ui.column(a, 0);
        brand.addView(logo(a, back ? 22 : 26));
        if (subtitle != null) {
            TextView sub = text(a, subtitle, 11, TEXT_DIM, false);
            brand.addView(sub);
        }
        row.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView chat = iconButton(a, Glyph.Kind.CHAT, v -> a.startActivity(new Intent(a, AssistantActivity.class)));
        chat.setContentDescription("Assistant");
        row.addView(chat);
        ImageView bell = iconButton(a, Glyph.Kind.BELL, v -> showActivity(a));
        bell.setContentDescription("Recent activity");
        row.addView(bell);
        ImageView gear = iconButton(a, Glyph.Kind.GEAR, v -> a.startActivity(new Intent(a, SettingsActivity.class)));
        gear.setContentDescription("Settings");
        row.addView(gear);
        box.addView(row);
        return box;
    }

    private static ImageView iconButton(Context c, Glyph.Kind kind, View.OnClickListener l) {
        ImageView iv = glyph(c, kind, WHITE, 26, false);
        int p = Ui.dp(c, 8);
        iv.setPadding(p, p, p, p);
        int s = Ui.dp(c, 42);
        iv.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        TypedValue tv = new TypedValue();
        c.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true);
        iv.setBackgroundResource(tv.resourceId);
        iv.setOnClickListener(l);
        return iv;
    }

    /** The bell: the latest entries of the local audit log (there is no push service in an offline app). */
    private static void showActivity(Activity a) {
        Async.call(() -> Result.ok(Services.get().audit.recent(12)), r -> {
            if (a.isFinishing()) {
                return;
            }
            StringBuilder sb = new StringBuilder();
            List<AuditLog> logs = r.isOk() ? r.data : null;
            if (logs == null || logs.isEmpty()) {
                sb.append(I18n.t("Nothing recorded yet."));
            } else {
                for (AuditLog l : logs) {
                    sb.append("• ").append(Ui.dateTime(l.createdAt)).append("  ")
                            .append(l.username == null ? "system" : l.username).append(": ")
                            .append(l.action).append(l.entity == null ? "" : " " + l.entity).append('\n');
                }
            }
            new AppDialog(a).setTitle("Recent activity").setMessage(sb.toString().trim())
                    .setPositiveButton("OK", null).show();
        });
    }

    /** A horizontally scrolling strip of icon tabs; the selected one is filled bright green. */
    public static HorizontalScrollView tabStrip(Context c, String[] items, int selected, OnItem listener) {
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(c);
        row.setPadding(Ui.dp(c, 6), Ui.dp(c, 4), Ui.dp(c, 6), Ui.dp(c, 4));
        for (int i = 0; i < items.length; i++) {
            View cell = cell(c, items[i], null, i == selected, 13, 30);
            final int idx = i;
            cell.setOnClickListener(v -> listener.onItem(idx, items[idx]));
            cell.setMinimumWidth(Ui.dp(c, 82));
            row.addView(cell);
        }
        hs.addView(row);
        return hs;
    }

    /** A full-width bottom bar of equal cells. kinds may be null to choose icons from the labels. */
    public static LinearLayout bottomBar(Context c, String[] items, Glyph.Kind[] kinds, int selected, OnItem listener) {
        LinearLayout bar = Ui.row(c);
        bar.setBackgroundResource(R.drawable.bg_bottom_bar);
        bar.setPadding(Ui.dp(c, 4), Ui.dp(c, 6), Ui.dp(c, 4), Ui.dp(c, 6));
        for (int i = 0; i < items.length; i++) {
            View cell = cell(c, items[i], kinds == null ? null : kinds[i], i == selected, 11, 26);
            final int idx = i;
            cell.setOnClickListener(v -> listener.onItem(idx, items[idx]));
            bar.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return bar;
    }

    /** Re-styles the cells of a bar or strip so that only {@code selected} is highlighted. */
    public static void select(ViewGroup row, int selected) {
        for (int i = 0; i < row.getChildCount(); i++) {
            row.getChildAt(i).setBackgroundResource(i == selected ? R.drawable.bg_tab_on : R.drawable.bg_tab_off);
        }
    }

    private static View cell(Context c, String item, Glyph.Kind kind, boolean on, float sp, int iconDp) {
        String label = Modules.label(item);
        LinearLayout col = Ui.column(c, 0);
        col.setGravity(Gravity.CENTER);
        col.setPadding(Ui.dp(c, 6), Ui.dp(c, 8), Ui.dp(c, 6), Ui.dp(c, 8));
        col.setBackgroundResource(on ? R.drawable.bg_tab_on : R.drawable.bg_tab_off);
        ImageView icon = glyph(c, kind != null ? kind : Glyph.forLabel(label), WHITE, iconDp, false);
        col.addView(icon);
        TextView t = text(c, label, sp, WHITE, on);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, Ui.dp(c, 3), 0, 0);
        col.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        int m = Ui.dp(c, 2);
        lp.setMargins(m, 0, m, 0);
        col.setLayoutParams(lp);
        return col;
    }

    /** A glowing green action button with an outline icon, as in the module side panels. */
    public static LinearLayout action(Context c, String label, boolean available, View.OnClickListener l) {
        return action(c, label, Glyph.forLabel(label), available, l);
    }

    /** As {@link #action(Context, String, boolean, View.OnClickListener)}, with a fixed icon. */
    public static LinearLayout action(Context c, String label, Glyph.Kind icon, boolean available, View.OnClickListener l) {
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_action);
        row.setPadding(Ui.dp(c, 10), Ui.dp(c, 9), Ui.dp(c, 8), Ui.dp(c, 9));
        row.addView(glyph(c, icon, WHITE, 20, false));
        TextView t = text(c, label, 13, WHITE, false);
        t.setPadding(Ui.dp(c, 10), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (!available) {
            row.setAlpha(0.6f);
        }
        row.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 6);
        row.setLayoutParams(lp);
        return row;
    }

    /** A small filled status pill: kind is "ok", "warn", "bad" or "info". */
    public static TextView badge(Context c, String text, String kind) {
        TextView t = text(c, text, 11, "warn".equals(kind) ? 0xFF2A1F00 : WHITE, true);
        int bg;
        switch (kind == null ? "ok" : kind) {
            case "warn":
                bg = R.drawable.bg_badge_warn;
                break;
            case "bad":
                bg = R.drawable.bg_badge_bad;
                break;
            case "info":
                bg = R.drawable.bg_badge_info;
                break;
            default:
                bg = R.drawable.bg_badge_ok;
        }
        t.setBackgroundResource(bg);
        t.setPadding(Ui.dp(c, 8), Ui.dp(c, 1), Ui.dp(c, 8), Ui.dp(c, 2));
        return t;
    }

    /** A titled dark section card with a thin glowing border. */
    public static LinearLayout section(Context c, String title) {
        LinearLayout box = Ui.column(c, 12);
        box.setBackgroundResource(R.drawable.bg_section);
        if (title != null) {
            TextView t = text(c, title, 16, WHITE, true);
            t.setPadding(0, 0, 0, Ui.dp(c, 8));
            box.addView(t);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        int m = Ui.dp(c, 8);
        lp.setMargins(m, m, m, 0);
        box.setLayoutParams(lp);
        return box;
    }

    /** A compact glowing button for a bottom tool bar: icon above a one-line label, sharing the width. */
    public static LinearLayout barButton(Context c, String label, Glyph.Kind icon, View.OnClickListener l) {
        LinearLayout b = Ui.column(c, 0);
        b.setGravity(android.view.Gravity.CENTER);
        b.setBackgroundResource(com.aaris.R.drawable.bg_action);
        b.setPadding(0, Ui.dp(c, 7), 0, Ui.dp(c, 6));
        b.addView(glyph(c, icon, WHITE, 22, false));
        TextView t = text(c, label, 12, WHITE, false);
        t.setMaxLines(1);
        t.setGravity(android.view.Gravity.CENTER);
        // Long labels (and some translations) shrink to fit the button instead of being cut off.
        t.setAutoSizeTextTypeUniformWithConfiguration(8, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        t.setPadding(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
        b.addView(t, new LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 20)));
        b.setOnClickListener(l);
        b.setContentDescription(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int m = Ui.dp(c, 3);
        lp.setMargins(m, 0, m, 0);
        b.setLayoutParams(lp);
        return b;
    }
}
