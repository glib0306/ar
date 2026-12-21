package com.aaris.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.aaris.core.Result;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shows one calculator from {@link Calcs}: inputs, a Calculate button and the result rows. */
public class CalcActivity extends BaseActivity {
    public static final String EXTRA_CALC = "calc";

    private Calcs.Calc calc;
    private Form form;
    private LinearLayout results;
    private final Map<String, Object> data = new HashMap<>();

    public static Intent intent(Context c, String id) {
        return new Intent(c, CalcActivity.class).putExtra(EXTRA_CALC, id);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        calc = Calcs.byId(getIntent().getStringExtra(EXTRA_CALC));
        if (calc == null) {
            finish();
            return;
        }
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        ScrollView sv = new ScrollView(this);
        LinearLayout body = Ui.column(this, 14);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        Modules.Module m = Modules.byCode(calc.module);
        if (m != null) {
            body.addView(ModuleBanner.create(this, m));
        }
        TextView title = Chrome.text(this, calc.title, 20, Chrome.WHITE, true);
        title.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        body.addView(title);
        body.addView(Chrome.text(this, calc.intro, 13, Chrome.TEXT_DIM, false));
        LinearLayout formBox = Ui.column(this, 0);
        body.addView(formBox);
        LinearLayout calculate = Chrome.action(this, "Calculate", Glyph.Kind.CHART, true, v -> compute());
        body.addView(calculate);
        results = Chrome.section(this, "Result");
        body.addView(results);

        call(() -> {
            if (calc.loader != null) {
                calc.loader.load(s, data);
            }
            return Result.ok(Boolean.TRUE);
        }, ok -> {
            Object context = data.get("context");
            if (context != null) {
                TextView t = Chrome.text(this, context.toString(), 12, Chrome.GLOW, false);
                t.setPadding(0, Ui.dp(this, 6), 0, 0);
                formBox.addView(t);
            }
            form = new Form(this);
            calc.inputs.build(form, data);
            LinearLayout fields = form.container();
            fields.setPadding(0, Ui.dp(this, 8), 0, 0);
            formBox.addView(fields);
            // The defaults are a worked example: show their result straight away.
            results.post(this::compute);
        });
    }

    private void compute() {
        if (form == null) {
            return;
        }
        String err = form.validate();
        if (err != null) {
            toast(err);
            return;
        }
        List<Calcs.Row> rows;
        try {
            rows = calc.compute.run(form, data);
        } catch (RuntimeException e) {
            toast(I18n.label("Check the values:") + e.getMessage());
            return;
        }
        while (results.getChildCount() > 1) {
            results.removeViewAt(1);
        }
        for (Calcs.Row row : rows) {
            results.addView(rowView(row));
        }
    }

    private android.view.View rowView(Calcs.Row row) {
        if ("head".equals(row.kind)) {
            TextView h = Chrome.text(this, row.label, 14, Chrome.GLOW, true);
            h.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
            return h;
        }
        LinearLayout line = Ui.row(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        if (row.label.isEmpty()) {
            TextView note = Chrome.text(this, row.value, 12, Chrome.TEXT_DIM, false);
            line.addView(note);
            return line;
        }
        TextView label = Chrome.text(this, row.label, 14, Chrome.TEXT_DIM, false);
        line.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (row.kind != null && row.value != null && row.value.length() <= 14) {
            line.addView(Chrome.badge(this, row.value, row.kind));
        } else {
            TextView value = Chrome.text(this, row.value == null ? "" : row.value, 14,
                    row.kind == null ? Chrome.WHITE : Chrome.GLOW, true);
            value.setGravity(Gravity.END);
            line.addView(value, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        }
        return line;
    }
}
