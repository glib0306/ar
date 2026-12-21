package com.aaris.ui;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/** Builds simple validated input forms in code. */
public final class Form {
    private enum Type { TEXT, MULTILINE, NUMBER, DECIMAL, SIGNED_DECIMAL, PASSWORD, PIN, DATE, CHOICE }

    private static final class Spec {
        String label;
        Type type;
        boolean required;
        String[] values;
        View input;
    }

    private final Context context;
    private final LinearLayout root;
    private final Map<String, Spec> specs = new LinkedHashMap<>();

    public Form(Context context) {
        this.context = context;
        root = Ui.column(context, 20);
        root.setPadding(Ui.dp(context, 20), Ui.dp(context, 8), Ui.dp(context, 20), 0);
    }

    public Form text(String key, String label, boolean required) {
        return add(key, label, Type.TEXT, required);
    }

    public Form multiline(String key, String label) {
        return add(key, label, Type.MULTILINE, false);
    }

    public Form integer(String key, String label, boolean required) {
        return add(key, label, Type.NUMBER, required);
    }

    public Form decimal(String key, String label, boolean required) {
        return add(key, label, Type.DECIMAL, required);
    }

    public Form signedDecimal(String key, String label, boolean required) {
        return add(key, label, Type.SIGNED_DECIMAL, required);
    }

    public Form password(String key, String label, boolean required) {
        return add(key, label, Type.PASSWORD, required);
    }

    public Form pin(String key, String label, boolean required) {
        return add(key, label, Type.PIN, required);
    }

    public Form date(String key, String label, boolean required) {
        return add(key, label + " (YYYY-MM-DD)", Type.DATE, required);
    }

    /** A drop-down. A null value means "not set". */
    public Form choice(String key, String label, String[] labels, String[] values) {
        Spec s = new Spec();
        s.label = label;
        s.type = Type.CHOICE;
        s.values = values;
        TextView caption = Ui.text(context, label, com.google.android.material.R.attr.textAppearanceBodySmall);
        caption.setPadding(Ui.dp(context, 4), Ui.dp(context, 10), 0, 0);
        root.addView(caption);
        Spinner spinner = new Spinner(context);
        spinner.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, I18n.all(labels)));
        root.addView(spinner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 48)));
        s.input = spinner;
        specs.put(key, s);
        return this;
    }

    public Form choice(String key, String label, String[] values) {
        return choice(key, label, values, values);
    }

    public Form note(String text) {
        TextView t = Ui.body(context, text);
        t.setPadding(Ui.dp(context, 4), Ui.dp(context, 8), 0, Ui.dp(context, 4));
        root.addView(t);
        return this;
    }

    private Form add(String key, String label, Type type, boolean required) {
        Spec s = new Spec();
        s.label = label;
        s.type = type;
        s.required = required;
        TextInputLayout til = new TextInputLayout(context);
        til.setHint(required ? label + " *" : label);
        TextInputEditText edit = new TextInputEditText(til.getContext());
        switch (type) {
            case MULTILINE:
                edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
                edit.setMinLines(2);
                break;
            case NUMBER:
                edit.setInputType(InputType.TYPE_CLASS_NUMBER);
                break;
            case DECIMAL:
                edit.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                break;
            case SIGNED_DECIMAL:
                edit.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
                break;
            case PASSWORD:
                edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                til.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
                break;
            case PIN:
                edit.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
                break;
            case DATE:
                edit.setInputType(InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
                break;
            default:
                edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        }
        til.addView(edit);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(context, 6);
        root.addView(til, lp);
        s.input = edit;
        specs.put(key, s);
        return this;
    }

    /** Calls the listener with the chosen value whenever a drop-down selection changes. */
    public Form onChoice(String key, BaseActivity.OnOk<String> listener) {
        Spec s = specs.get(key);
        ((Spinner) s.input).setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                listener.accept(s.values[position]);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
        return this;
    }

    public View view() {
        ScrollView sv = new ScrollView(context);
        sv.addView(root);
        return sv;
    }

    public LinearLayout container() {
        return root;
    }

    public Form set(String key, Object value) {
        Spec s = specs.get(key);
        if (s == null || value == null) {
            return this;
        }
        if (s.type == Type.CHOICE) {
            int idx = Arrays.asList(s.values).indexOf(String.valueOf(value));
            if (idx >= 0) {
                ((Spinner) s.input).setSelection(idx);
            }
        } else {
            String text = value instanceof Double ? Ui.num((Double) value) : String.valueOf(value);
            ((TextView) s.input).setText(text);
        }
        return this;
    }

    public String str(String key) {
        Spec s = specs.get(key);
        if (s.type == Type.CHOICE) {
            int pos = ((Spinner) s.input).getSelectedItemPosition();
            return pos < 0 ? null : s.values[pos];
        }
        CharSequence cs = ((TextView) s.input).getText();
        String v = cs == null ? "" : cs.toString().trim();
        return v.isEmpty() ? null : v;
    }

    public char[] chars(String key) {
        CharSequence cs = ((TextView) specs.get(key).input).getText();
        char[] out = new char[cs == null ? 0 : cs.length()];
        for (int i = 0; i < out.length; i++) {
            out[i] = cs.charAt(i);
        }
        return out;
    }

    public Double dbl(String key) {
        String v = str(key);
        return v == null ? null : Double.valueOf(v.replace(',', '.'));
    }

    public double dbl(String key, double fallback) {
        Double d = dbl(key);
        return d == null ? fallback : d;
    }

    public Integer integer(String key) {
        String v = str(key);
        return v == null ? null : Integer.valueOf(v);
    }

    /** Returns the first validation problem, or null when the form is valid. */
    public String validate() {
        for (Spec s : specs.values()) {
            if (s.type == Type.CHOICE) {
                continue;
            }
            CharSequence cs = ((TextView) s.input).getText();
            String v = cs == null ? "" : cs.toString().trim();
            if (v.isEmpty()) {
                if (s.required) {
                    return String.format(I18n.t("%s is required."), I18n.t(s.label));
                }
                continue;
            }
            try {
                switch (s.type) {
                    case NUMBER:
                        Integer.parseInt(v);
                        break;
                    case DECIMAL:
                    case SIGNED_DECIMAL:
                        double d = Double.parseDouble(v.replace(',', '.'));
                        if (Double.isNaN(d) || Double.isInfinite(d) || (s.type == Type.DECIMAL && d < 0)) {
                            return String.format(I18n.t("%s must be a positive number."), I18n.t(s.label));
                        }
                        break;
                    case DATE:
                        if (!v.matches("\\d{4}-\\d{2}-\\d{2}")) {
                            return String.format(I18n.t("%s must look like 2026-03-31."), I18n.t(s.label));
                        }
                        break;
                    default:
                        if (v.length() > 2000) {
                            return String.format(I18n.t("%s is too long."), I18n.t(s.label));
                        }
                }
            } catch (NumberFormatException e) {
                return String.format(I18n.t("%s must be a number."), I18n.t(s.label));
            }
        }
        return null;
    }
}
