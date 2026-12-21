package com.aaris.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.aaris.R;
import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.data.entity.User;
import com.aaris.security.PasswordHasher;
import com.google.android.material.button.MaterialButton;

import java.util.Arrays;

/** First-run administrator setup, then password, PIN or biometric login (FR-001). */
public class LoginActivity extends BaseActivity {
    private enum Mode { SETUP, PASSWORD, PIN }

    private Mode mode;
    private Form form;
    private LinearLayout formHost;
    private TextView title;
    private TextView hint;
    private MaterialButton primary;
    private MaterialButton secondary;
    private MaterialButton biometric;
    private ProgressBar progress;

    @Override
    protected boolean requiresLogin() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        formHost = findViewById(R.id.form);
        title = findViewById(R.id.mode_title);
        hint = findViewById(R.id.mode_hint);
        primary = findViewById(R.id.primary);
        secondary = findViewById(R.id.secondary);
        biometric = findViewById(R.id.biometric);
        progress = findViewById(R.id.progress);
        busy(true);
        Async.call(() -> {
            String err = s.awaitReady();
            if (err != null) {
                return Result.fail(err);
            }
            return Result.ok(s.auth.hasUsers());
        }, r -> {
            busy(false);
            if (!r.isOk()) {
                info("Startup problem", r.error);
                return;
            }
            setMode(r.data ? Mode.PASSWORD : Mode.SETUP);
            String restored = s.backup.consumeRestoreMessage();
            if (restored != null) {
                info("Backup restored", restored);
            }
        });
        primary.setOnClickListener(v -> submit());
        secondary.setOnClickListener(v -> setMode(mode == Mode.PIN ? Mode.PASSWORD : Mode.PIN));
        biometric.setOnClickListener(v -> BiometricUnlock.unlock(this,
                uid -> call(() -> s.auth.loginWithBiometricToken(uid), this::enter),
                this::toast));
    }

    private void setMode(Mode m) {
        mode = m;
        form = new Form(this);
        switch (m) {
            case SETUP:
                title.setText("Set up AARIS");
                hint.setText("Create the administrator account and name your farm. Everything is stored on this device only.");
                form.text("farm", "Farm name", true)
                        .text("display", "Your name", false)
                        .text("username", "Username", true)
                        .password("password", "Password (8+ characters, letters and digits)", true)
                        .password("confirm", "Confirm password", true)
                        .pin("pin", "Quick-login PIN (4-8 digits, optional)", false);
                primary.setText("Create account");
                secondary.setVisibility(View.GONE);
                break;
            case PIN:
                title.setText("Log in with PIN");
                hint.setText("");
                form.text("username", "Username", true).pin("pin", "PIN", true);
                primary.setText(R.string.login);
                secondary.setText(R.string.login_with_password);
                secondary.setVisibility(View.VISIBLE);
                break;
            default:
                title.setText("Log in");
                hint.setText("");
                form.text("username", "Username", true).password("password", "Password", true);
                primary.setText(R.string.login);
                secondary.setText(R.string.login_with_pin);
                secondary.setVisibility(View.VISIBLE);
        }
        formHost.removeAllViews();
        formHost.addView(form.container());
        String remembered = BiometricUnlock.username(this);
        if (m != Mode.SETUP && remembered != null) {
            form.set("username", remembered);
        }
        biometric.setVisibility(m != Mode.SETUP && BiometricUnlock.hasToken(this) && BiometricUnlock.available(this)
                ? View.VISIBLE : View.GONE);
    }

    private void submit() {
        if (form == null) {
            return;
        }
        String err = form.validate();
        if (err != null) {
            toast(err);
            return;
        }
        busy(true);
        String username = form.str("username");
        if (mode == Mode.SETUP) {
            char[] pw = form.chars("password");
            char[] confirm = form.chars("confirm");
            if (!Arrays.equals(pw, confirm)) {
                busy(false);
                PasswordHasher.wipe(pw);
                PasswordHasher.wipe(confirm);
                toast("Passwords do not match.");
                return;
            }
            PasswordHasher.wipe(confirm);
            String farm = form.str("farm");
            String display = form.str("display");
            String pin = form.str("pin");
            Async.call(() -> {
                Result<User> r = s.auth.registerFirstAdmin(username, display, pw, pin, farm);
                return r.isOk() ? s.auth.login(username, pw) : r;
            }, this::handle);
        } else if (mode == Mode.PIN) {
            String pin = form.str("pin");
            Async.call(() -> s.auth.loginWithPin(username, pin), this::handle);
        } else {
            char[] pw = form.chars("password");
            Async.call(() -> s.auth.login(username, pw), this::handle);
        }
    }

    private void handle(Result<User> r) {
        if (!alive()) {
            return;
        }
        busy(false);
        if (r.isOk()) {
            enter(r.data);
        } else {
            toast(r.error);
        }
    }

    private void enter(User user) {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void busy(boolean b) {
        progress.setVisibility(b ? View.VISIBLE : View.GONE);
        primary.setEnabled(!b);
    }
}
