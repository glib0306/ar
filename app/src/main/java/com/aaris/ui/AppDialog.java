package com.aaris.ui;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

/** AlertDialog builder whose dialogs show their labels in the chosen language (see {@link I18n}). */
public class AppDialog extends AlertDialog.Builder {
    public AppDialog(@NonNull Context context) {
        super(context);
    }

    @NonNull
    @Override
    public AlertDialog create() {
        AlertDialog d = super.create();
        if (d.getWindow() != null) {
            I18n.attach(d.getWindow().getDecorView());
        }
        return d;
    }
}
