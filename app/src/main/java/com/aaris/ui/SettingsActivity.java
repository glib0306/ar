package com.aaris.ui;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.security.PasswordHasher;
import com.aaris.service.SettingsService;

import java.util.Arrays;
import java.util.Locale;

/** Appearance, AI runtime settings and account security. */
public class SettingsActivity extends BaseActivity {
    private TextView aiSummary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        setTitle("Settings and security");
        ScrollView sv = new ScrollView(this);
        LinearLayout root = Ui.column(this, 16);
        sv.addView(root);

        root.addView(Ui.title(this, "Appearance"));
        root.addView(Ui.body(this, "Text size follows the system font size setting."));
        String[] modes = {ThemePrefs.SYSTEM, ThemePrefs.LIGHT, ThemePrefs.DARK};
        String[] modeNames = {"Follow system", "Light theme", "Dark theme"};
        int mode = Math.max(0, java.util.Arrays.asList(modes).indexOf(ThemePrefs.get(this)));
        root.addView(Ui.tonalButton(this, I18n.label("Theme:") + I18n.t(modeNames[mode]), v -> {
            new AppDialog(this).setTitle("Theme")
                    .setItems(modeNames, (d, w) -> {
                        ThemePrefs.set(this, modes[w]);
                        recreate();
                    }).show();
        }));
        int lang = java.util.Arrays.asList(I18n.CODES).indexOf(I18n.choice(this));
        root.addView(Ui.body(this, I18n.label("Interface language:") + I18n.t(I18n.NAMES[Math.max(0, lang)]) + "\n"
                + I18n.t("Labels, buttons and messages are translated; farm records and the knowledge base stay as written.")));
        root.addView(Ui.tonalButton(this, "Change language", v -> new AppDialog(this).setTitle("Language")
                .setSingleChoiceItems(I18n.NAMES, Math.max(0, lang), (d, w) -> {
                    d.dismiss();
                    I18n.set(this, I18n.CODES[w]);
                    // Rebuild every screen so labels already on display change too; the login session stays.
                    startActivity(new android.content.Intent(this, MainActivity.class)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK));
                }).show()));

        root.addView(Ui.title(this, "AI inference"));
        aiSummary = Ui.body(this, "");
        root.addView(aiSummary);
        if (s.session.has(Perm.SETTINGS_MANAGE)) {
            root.addView(Ui.tonalButton(this, "Change AI settings", v -> editAi()));
        }
        loadAi();

        root.addView(Ui.title(this, "Account security"));
        root.addView(Ui.tonalButton(this, "Change password", v -> changePassword()));
        root.addView(Ui.tonalButton(this, "Set or clear quick-login PIN", v -> setPin()));
        boolean bioAvailable = BiometricUnlock.available(this);
        boolean bioOn = BiometricUnlock.hasToken(this) && s.session.user().biometricEnabled;
        root.addView(Ui.tonalButton(this, !bioAvailable ? "Biometric unlock not available on this device"
                : bioOn ? "Turn off biometric unlock" : "Turn on biometric unlock", v -> {
            if (!bioAvailable) {
                return;
            }
            if (bioOn) {
                BiometricUnlock.clear(this);
                call(() -> s.auth.setBiometricEnabled(false), x -> {
                    toast("Biometric unlock turned off.");
                    recreate();
                });
            } else {
                BiometricUnlock.enable(this, s.session.user().id, s.session.user().username,
                        () -> call(() -> s.auth.setBiometricEnabled(true), x -> {
                            toast("Biometric unlock is on for this device.");
                            recreate();
                        }), this::toast);
            }
        }));
        setContentView(sv);
    }

    private void loadAi() {
        call(() -> Result.ok(new float[]{s.settings.getInt(SettingsService.AI_THREADS, 2),
                s.settings.getFloat(SettingsService.AI_CONFIDENCE, 0.6f)}), v -> aiSummary.setText(String.format(Locale.US,
                I18n.t("CPU threads: %d (this phone has %d cores)\nConfidence threshold: %.0f%% (below it a result is shown as uncertain)"),
                (int) v[0], Runtime.getRuntime().availableProcessors(), v[1] * 100)));
    }

    private void editAi() {
        Form f = new Form(this).integer("threads", "CPU threads (1-8)", true)
                .integer("conf", "Confidence threshold (%)", true);
        call(() -> Result.ok(new float[]{s.settings.getInt(SettingsService.AI_THREADS, 2),
                s.settings.getFloat(SettingsService.AI_CONFIDENCE, 0.6f)}), v -> {
            f.set("threads", (int) v[0]).set("conf", Math.round(v[1] * 100));
            AlertDialog d = new AppDialog(this).setTitle("AI settings").setView(f.view())
                    .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
            d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
                String err = f.validate();
                Integer threads = err == null ? f.integer("threads") : null;
                Integer conf = err == null ? f.integer("conf") : null;
                if (err == null && (threads < 1 || threads > 8 || conf < 1 || conf > 99)) {
                    err = "Threads must be 1-8 and the threshold 1-99 %.";
                }
                if (err != null) {
                    toast(err);
                    return;
                }
                call(() -> {
                    s.settings.put(SettingsService.AI_THREADS, String.valueOf(threads));
                    s.settings.put(SettingsService.AI_CONFIDENCE, String.valueOf(conf / 100f));
                    s.recognition.unload(); // reload with the new thread count
                    s.audit.log("UPDATE_SETTINGS", "app_settings", null, "ai.threads=" + threads + ", ai.confidence=" + conf);
                    return Result.ok(Boolean.TRUE);
                }, ok -> {
                    d.dismiss();
                    loadAi();
                });
            }));
            d.show();
        });
    }

    private void changePassword() {
        Form f = new Form(this).password("old", "Current password", true)
                .password("new1", "New password", true).password("new2", "Repeat new password", true);
        AlertDialog d = new AppDialog(this).setTitle("Change password").setView(f.view())
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String err = f.validate();
            if (err != null) {
                toast(err);
                return;
            }
            char[] old = f.chars("old");
            char[] n1 = f.chars("new1");
            char[] n2 = f.chars("new2");
            if (!Arrays.equals(n1, n2)) {
                toast("New passwords do not match.");
                return;
            }
            PasswordHasher.wipe(n2);
            call(() -> {
                try {
                    return s.auth.changePassword(old, n1);
                } finally {
                    PasswordHasher.wipe(old);
                    PasswordHasher.wipe(n1);
                }
            }, ok -> {
                d.dismiss();
                toast("Password changed.");
            });
        }));
        d.show();
    }

    private void setPin() {
        Form f = new Form(this).pin("pin", "New PIN, 4-8 digits (blank to remove)", false);
        new AppDialog(this).setTitle("Quick-login PIN").setView(f.view())
                .setPositiveButton("Save", (d, w) -> {
                    String pin = f.str("pin");
                    call(() -> s.auth.setPin(pin), ok -> toast(pin == null ? I18n.t("PIN removed.") : I18n.t("PIN set.")));
                })
                .setNegativeButton("Cancel", null).show();
    }
}
