package com.aaris.ui;

import android.content.Intent;
import android.net.Uri;
import android.view.Menu;
import android.view.MenuItem;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.data.entity.BackupRecord;
import com.aaris.security.PasswordHasher;
import com.aaris.service.BackupService;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Encrypted backup, verification, export to any storage (USB OTG, SD card) and restore (FR-009).
 */
public class BackupActivity extends RecordListActivity<BackupRecord> {
    private BackupRecord exporting;

    private final ActivityResultLauncher<String> exporter =
            registerForActivityResult(new ActivityResultContracts.CreateDocument(), this::exportTo);
    private final ActivityResultLauncher<String[]> restorer =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    askPassphrase("Restore backup", false, p -> restore(() -> getContentResolver().openInputStream(uri), p));
                }
            });

    private interface Source {
        InputStream open() throws Exception;
    }

    @Override
    protected String screenTitle() {
        return "Backup and restore";
    }

    @Override
    protected List<BackupRecord> load() {
        return s.backup.history();
    }

    @Override
    protected void onLoaded(List<BackupRecord> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(I18n.t("Backups contain the database, photos, AI models and knowledge files, encrypted with AES-256-GCM "
                + "using your passphrase. Without the passphrase a backup cannot be opened, so store it safely.")
                + "\n\n" + String.format(Locale.US, I18n.t("Backups are saved in %s (visible over USB). "
                + "Use \"Export copy\" to put one on a USB drive or SD card."), s.backup.backupDir().getAbsolutePath()));
    }

    @Override
    protected boolean canAdd() {
        return s.session.has(Perm.BACKUP_MANAGE);
    }

    @Override
    protected boolean canDelete() {
        return false;
    }

    @Override
    protected String title(BackupRecord r) {
        return String.format(Locale.US, I18n.t(r.kind.equals("CREATE") ? "Backup %s" : "Restore %s"), Ui.dateTime(r.createdAt))
                + " · " + r.status;
    }

    @Override
    protected String subtitle(BackupRecord r) {
        if (r.filePath == null) {
            return r.message == null ? "" : r.message;
        }
        return new File(r.filePath).getName() + " · " + (r.sizeBytes / 1024) + " KB";
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (s.session.has(Perm.BACKUP_MANAGE)) {
            menu.add(0, 1, 0, "Restore from file…");
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            restorer.launch(new String[]{"*/*"});
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onAdd() {
        askPassphrase("Create encrypted backup", true, p -> {
            toast("Creating backup…");
            call(() -> {
                try {
                    return s.backup.create(p);
                } finally {
                    PasswordHasher.wipe(p);
                }
            }, r -> {
                info("Backup created", new File(r.filePath).getName() + "\n" + (r.sizeBytes / 1024) + " KB\nSHA-256: " + r.sha256);
                reload();
            });
        });
    }

    @Override
    protected void onItemClick(BackupRecord r) {
        if (!"CREATE".equals(r.kind) || !"OK".equals(r.status) || !s.session.has(Perm.BACKUP_MANAGE)) {
            return;
        }
        String[] options = {"Verify checksum", "Export copy (USB / SD card)…", "Restore this backup"};
        new AppDialog(this).setTitle(new File(r.filePath).getName()).setItems(options, (d, which) -> {
            if (which == 0) {
                call(() -> s.backup.verifyStored(r), this::toast);
            } else if (which == 1) {
                exporting = r;
                exporter.launch(new File(r.filePath).getName());
            } else {
                askPassphrase("Restore backup", false, p -> restore(() -> new FileInputStream(r.filePath), p));
            }
        }).show();
    }

    private void exportTo(Uri uri) {
        BackupRecord r = exporting;
        if (uri == null || r == null) {
            return;
        }
        call(() -> {
            try (InputStream in = new FileInputStream(r.filePath);
                 OutputStream out = getContentResolver().openOutputStream(uri)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            }
            return Result.ok(Boolean.TRUE);
        }, v -> toast("Backup copied."));
    }

    private void restore(Source source, char[] passphrase) {
        confirm("Replace all data?", "Restoring replaces every record, photo and model on this device with the backup's "
                + "contents. The backup is fully checked before anything is replaced.", () -> {
            toast("Decrypting and verifying…");
            call(() -> {
                try (InputStream in = source.open()) {
                    if (in == null) {
                        return Result.fail("Cannot open the backup file.");
                    }
                    return s.backup.restore(in, passphrase);
                } finally {
                    PasswordHasher.wipe(passphrase);
                }
            }, msg -> new AppDialog(this).setTitle("Restore complete").setMessage(msg).setCancelable(false)
                    .setPositiveButton("Close AARIS", (d, w) -> {
                        s.session.end();
                        finishAffinity();
                        // The database was swapped underneath the running process; start clean.
                        System.exit(0);
                    }).show());
        });
    }

    private void askPassphrase(String title, boolean confirmTwice, OnOk<char[]> onOk) {
        Form f = new Form(this).password("p1", "Backup passphrase (10+ characters)", true);
        if (confirmTwice) {
            f.password("p2", "Repeat passphrase", true);
        }
        AlertDialog d = new AppDialog(this).setTitle(title).setView(f.view())
                .setPositiveButton("Continue", null).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            char[] p1 = f.chars("p1");
            String err = BackupService.validatePassphrase(p1);
            if (err == null && confirmTwice) {
                char[] p2 = f.chars("p2");
                if (!Arrays.equals(p1, p2)) {
                    err = "The passphrases do not match.";
                }
                PasswordHasher.wipe(p2);
            }
            if (err != null) {
                PasswordHasher.wipe(p1);
                toast(err);
                return;
            }
            d.dismiss();
            onOk.accept(p1);
        }));
        d.show();
    }
}
