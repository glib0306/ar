package com.aaris.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.core.Services;

import java.util.concurrent.Callable;

/** Common activity behaviour: login guard, up navigation, background calls with error toasts. */
public abstract class BaseActivity extends AppCompatActivity {
    protected Services s;
    /** True when the activity sent the user to the login screen and is finishing. */
    protected boolean redirected;

    public interface OnOk<T> {
        void accept(T value);
    }

    protected boolean requiresLogin() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        s = Services.get();
        if (requiresLogin() && !s.session.isLoggedIn()) {
            redirected = true;
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }
        if (getSupportActionBar() != null && !isTaskRoot()) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    public void toast(String msg) {
        Toast.makeText(this, I18n.t(msg), Toast.LENGTH_LONG).show();
    }

    protected boolean alive() {
        return !isFinishing() && !isDestroyed();
    }

    /** Runs work off the main thread; shows the error on failure, otherwise calls onOk. */
    public <T> void call(Callable<Result<T>> work, OnOk<T> onOk) {
        Async.call(work, r -> {
            if (!alive()) {
                return;
            }
            if (r.isOk()) {
                if (onOk != null) {
                    onOk.accept(r.data);
                }
            } else {
                toast(r.error);
            }
        });
    }

    protected void info(String title, CharSequence message) {
        new AppDialog(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show();
    }

    protected void confirm(String title, String message, Runnable onYes) {
        new AppDialog(this).setTitle(title).setMessage(message)
                .setPositiveButton("Yes", (d, w) -> onYes.run())
                .setNegativeButton("Cancel", null).show();
    }
}
