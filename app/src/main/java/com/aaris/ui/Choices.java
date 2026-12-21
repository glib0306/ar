package com.aaris.ui;

import java.util.List;
import java.util.function.Function;

/** Label/value arrays for a Form drop-down built from records. */
public final class Choices {
    public final String[] labels;
    public final String[] values;

    private Choices(String[] labels, String[] values) {
        this.labels = labels;
        this.values = values;
    }

    /** Values are record ids as strings; when noneLabel is given it comes first with the value "". */
    public static <T> Choices of(List<T> items, Function<T, String> label, Function<T, Long> id, String noneLabel) {
        int offset = noneLabel == null ? 0 : 1;
        String[] l = new String[items.size() + offset];
        String[] v = new String[items.size() + offset];
        if (noneLabel != null) {
            l[0] = noneLabel;
            v[0] = "";
        }
        for (int i = 0; i < items.size(); i++) {
            l[i + offset] = label.apply(items.get(i));
            v[i + offset] = String.valueOf(id.apply(items.get(i)));
        }
        return new Choices(l, v);
    }

    public static Long id(String value) {
        return value == null || value.isEmpty() ? null : Long.valueOf(value);
    }
}
