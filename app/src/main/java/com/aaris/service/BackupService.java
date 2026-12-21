package com.aaris.service;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.sqlite.db.SimpleSQLiteQuery;

import com.aaris.BuildConfig;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.BackupRecord;
import com.aaris.security.BackupCrypto;
import com.aaris.security.Hashing;
import com.aaris.ui.I18n;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.crypto.AEADBadTagException;

/**
 * Encrypted backup and verified restore of the database, images, AI models and knowledge files
 * (FR-009, SRS 15). A restore is unpacked and fully verified in a staging folder before
 * anything live is replaced (NFR-003: no incomplete restoration).
 */
public final class BackupService extends BaseService {
    public static final String EXTENSION = ".aarisbak";
    private static final String[] FILE_DIRS = {"images", "models", "knowledge", "models3d"};
    private static final int MAX_ENTRIES = 200_000;
    private static final String PREFS = "aaris_restore";

    private final Context context;
    private final Runnable closeDatabase;

    public BackupService(Context context, AppDatabase db, Session session, AuditService audit, Runnable closeDatabase) {
        super(db, session, audit);
        this.context = context.getApplicationContext();
        this.closeDatabase = closeDatabase;
    }

    /** App-specific external storage, reachable over USB (MTP) under Android/data/com.aaris/files/backups. */
    public File backupDir() {
        File ext = context.getExternalFilesDir("backups");
        File dir = ext != null ? ext : new File(context.getFilesDir(), "backups");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    public List<BackupRecord> history() {
        return db.backups().all();
    }

    public BackupRecord lastBackup() {
        return db.backups().lastSuccessfulBackup();
    }

    public static String validatePassphrase(char[] p) {
        return p == null || p.length < 10 ? "Use a backup passphrase of at least 10 characters." : null;
    }

    public Result<BackupRecord> create(char[] passphrase) {
        Result<BackupRecord> denied = deny(Perm.BACKUP_MANAGE);
        if (denied != null) {
            return denied;
        }
        String err = validatePassphrase(passphrase);
        if (err != null) {
            return Result.fail(err);
        }
        File dbFile = context.getDatabasePath(AppDatabase.NAME);
        // Offline maps (files/maps) are large, can be imported again, and are not backed up.
        long needed = dbFile.length();
        for (String dir : FILE_DIRS) {
            needed += sizeOf(new File(context.getFilesDir(), dir));
        }
        if (context.getCacheDir().getUsableSpace() < needed * 2 + 50L * 1024 * 1024) {
            return Result.fail("Not enough free storage to create a backup.");
        }
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File zip = new File(context.getCacheDir(), "backup_" + stamp + ".zip");
        File part = new File(backupDir(), "AARIS_" + stamp + EXTENSION + ".part");
        File out = new File(backupDir(), "AARIS_" + stamp + EXTENSION);
        BackupRecord rec = new BackupRecord();
        rec.kind = "CREATE";
        rec.createdAt = System.currentTimeMillis();
        try {
            // Move WAL content into the main file so a single file copy is consistent.
            Cursor c = db.query(new SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)"));
            c.moveToFirst();
            c.close();
            writeZip(zip, dbFile);
            try (InputStream in = new BufferedInputStream(new FileInputStream(zip));
                 OutputStream os = new BufferedOutputStream(new FileOutputStream(part))) {
                BackupCrypto.encrypt(in, os, passphrase);
            }
            if (!part.renameTo(out)) {
                throw new IOException("Could not finalize the backup file.");
            }
            rec.filePath = out.getAbsolutePath();
            rec.sizeBytes = out.length();
            rec.sha256 = Hashing.sha256(out);
            rec.status = "OK";
            rec.id = db.backups().insert(rec);
            audit.log("BACKUP_CREATE", "backup_records", rec.id, out.getName() + " sha256=" + rec.sha256);
            return Result.ok(rec);
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            rec.status = "FAILED";
            rec.message = e.getClass().getSimpleName();
            db.backups().insert(rec);
            return Result.fail(String.format(Locale.US, I18n.t("Backup failed: %s"), I18n.t(e.getMessage())));
        } finally {
            //noinspection ResultOfMethodCallIgnored
            zip.delete();
        }
    }

    /** Re-hashes a stored backup file and compares it with its record (FR-009 integrity check). */
    public Result<String> verifyStored(BackupRecord rec) {
        try {
            File f = new File(rec.filePath);
            if (!f.isFile()) {
                return Result.fail("The backup file is no longer on this device.");
            }
            String actual = Hashing.sha256(f);
            return actual.equals(rec.sha256)
                    ? Result.ok(String.format(Locale.US, I18n.t("Checksum matches (SHA-256 %s…)."), actual.substring(0, 16)))
                    : Result.fail("Checksum mismatch: the file changed after it was created.");
        } catch (IOException e) {
            return Result.fail(e.getMessage());
        }
    }

    private void writeZip(File zip, File dbFile) throws Exception {
        JSONArray entries = new JSONArray();
        try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(zip)))) {
            addFile(zos, dbFile, "database/" + AppDatabase.NAME, entries);
            for (String dir : FILE_DIRS) {
                addTree(zos, new File(context.getFilesDir(), dir), "files/" + dir, entries);
            }
            JSONObject manifest = new JSONObject()
                    .put("format", 1)
                    .put("app", "AARIS")
                    .put("appVersion", BuildConfig.VERSION_NAME)
                    .put("dbVersion", db.getOpenHelper().getReadableDatabase().getVersion())
                    .put("createdAt", System.currentTimeMillis())
                    .put("entries", entries);
            zos.putNextEntry(new ZipEntry("manifest.json"));
            zos.write(manifest.toString(2).getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
    }

    private static void addTree(ZipOutputStream zos, File dir, String prefix, JSONArray entries) throws Exception {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File f : children) {
            if (f.isDirectory()) {
                addTree(zos, f, prefix + "/" + f.getName(), entries);
            } else {
                addFile(zos, f, prefix + "/" + f.getName(), entries);
            }
        }
    }

    private static void addFile(ZipOutputStream zos, File f, String name, JSONArray entries) throws Exception {
        MessageDigest md = Hashing.newDigest();
        zos.putNextEntry(new ZipEntry(name));
        long size = 0;
        try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
                zos.write(buf, 0, n);
                size += n;
            }
        }
        zos.closeEntry();
        entries.put(new JSONObject().put("path", name).put("size", size).put("sha256", Hashing.hex(md.digest())));
    }

    /**
     * Decrypts, unpacks and verifies a backup in a staging folder, then swaps it in.
     * On success the database is closed and the app must restart.
     */
    public Result<String> restore(InputStream source, char[] passphrase) {
        Result<String> denied = deny(Perm.BACKUP_MANAGE);
        if (denied != null) {
            return denied;
        }
        File staging = new File(context.getCacheDir(), "restore");
        deleteTree(staging);
        //noinspection ResultOfMethodCallIgnored
        staging.mkdirs();
        File payload = new File(staging, "payload.zip");
        File unpacked = new File(staging, "unpacked");
        try {
            try (OutputStream os = new BufferedOutputStream(new FileOutputStream(payload))) {
                BackupCrypto.decrypt(new BufferedInputStream(source), os, passphrase);
            } catch (AEADBadTagException e) {
                return Result.fail("Wrong passphrase, or the backup file is damaged.");
            }
            Map<String, String> hashes = unzip(payload, unpacked);
            //noinspection ResultOfMethodCallIgnored
            payload.delete();

            File manifestFile = new File(unpacked, "manifest.json");
            if (!manifestFile.isFile()) {
                return Result.fail("Backup has no manifest.");
            }
            JSONObject manifest = new JSONObject(readUtf8(manifestFile));
            if (manifest.optInt("format") != 1 || !"AARIS".equals(manifest.optString("app"))) {
                return Result.fail("Unsupported backup format.");
            }
            JSONArray entries = manifest.getJSONArray("entries");
            for (int i = 0; i < entries.length(); i++) {
                JSONObject e = entries.getJSONObject(i);
                String expected = e.getString("sha256");
                String actual = hashes.get(e.getString("path"));
                if (!expected.equals(actual)) {
                    return Result.fail(String.format(Locale.US, I18n.t("Integrity check failed for %s."), e.getString("path")));
                }
            }
            File stagedDb = new File(unpacked, "database/" + AppDatabase.NAME);
            if (!stagedDb.isFile()) {
                return Result.fail("Backup does not contain a database.");
            }
            int currentVersion = db.getOpenHelper().getReadableDatabase().getVersion();
            String check = checkDatabase(stagedDb, currentVersion);
            if (check != null) {
                return Result.fail(check);
            }

            audit.log("BACKUP_RESTORE", "backup_records", null, "verified " + entries.length() + " files");
            swapIn(stagedDb, unpacked);
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString("last_restore", String.format(Locale.US, I18n.t("Restored %d files from a backup created by AARIS %s on %s."),
                            entries.length(), manifest.optString("appVersion"), new Date(manifest.optLong("createdAt"))))
                    .apply();
            return Result.ok("Restore complete. AARIS will now close. Open it again and log in with an account from the backup.");
        } catch (Exception e) {
            return Result.fail(String.format(Locale.US, I18n.t("Restore failed: %s"), I18n.t(e.getMessage())));
        } finally {
            deleteTree(staging);
        }
    }

    public String consumeRestoreMessage() {
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String msg = p.getString("last_restore", null);
        if (msg != null) {
            p.edit().remove("last_restore").apply();
        }
        return msg;
    }

    private static String checkDatabase(File file, int currentVersion) {
        SQLiteDatabase sdb = null;
        try {
            sdb = SQLiteDatabase.openDatabase(file.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            if (sdb.getVersion() > currentVersion) {
                return "This backup was made by a newer version of AARIS. Update the app first.";
            }
            try (Cursor c = sdb.rawQuery("PRAGMA integrity_check", null)) {
                if (!c.moveToFirst() || !"ok".equalsIgnoreCase(c.getString(0))) {
                    return "The database in the backup failed the SQLite integrity check.";
                }
            }
            try (Cursor c = sdb.rawQuery("SELECT COUNT(*) FROM users", null)) {
                if (!c.moveToFirst() || c.getInt(0) == 0) {
                    return "The backup contains no user accounts.";
                }
            }
            return null;
        } catch (Exception e) {
            return "The database in the backup cannot be opened.";
        } finally {
            if (sdb != null) {
                sdb.close();
            }
        }
    }

    /** Replaces live data. The previous database is kept until the new one is in place. */
    private void swapIn(File stagedDb, File unpacked) throws IOException {
        closeDatabase.run();
        File live = context.getDatabasePath(AppDatabase.NAME);
        File previous = new File(live.getPath() + ".pre-restore");
        //noinspection ResultOfMethodCallIgnored
        previous.delete();
        if (live.exists() && !live.renameTo(previous)) {
            throw new IOException("Could not move the current database aside.");
        }
        for (String suffix : new String[]{"-wal", "-shm", "-journal"}) {
            //noinspection ResultOfMethodCallIgnored
            new File(live.getPath() + suffix).delete();
        }
        if (!stagedDb.renameTo(live)) {
            //noinspection ResultOfMethodCallIgnored
            previous.renameTo(live);
            throw new IOException("Could not install the restored database.");
        }
        for (String dir : FILE_DIRS) {
            File target = new File(context.getFilesDir(), dir);
            File old = new File(context.getFilesDir(), dir + ".old");
            File staged = new File(unpacked, "files/" + dir);
            deleteTree(old);
            if (target.exists() && !target.renameTo(old)) {
                throw new IOException(String.format(Locale.US, I18n.t("Could not replace %s."), dir));
            }
            if (staged.exists()) {
                if (!staged.renameTo(target)) {
                    //noinspection ResultOfMethodCallIgnored
                    old.renameTo(target);
                    throw new IOException(String.format(Locale.US, I18n.t("Could not restore %s."), dir));
                }
            } else {
                //noinspection ResultOfMethodCallIgnored
                target.mkdirs();
            }
            deleteTree(old);
        }
        //noinspection ResultOfMethodCallIgnored
        previous.delete();
    }

    /** Unzips with path-traversal, entry-count and size protections; returns path to SHA-256. */
    private static Map<String, String> unzip(File zip, File dest) throws IOException {
        Map<String, String> hashes = new HashMap<>();
        //noinspection ResultOfMethodCallIgnored
        dest.mkdirs();
        String root = dest.getCanonicalPath() + File.separator;
        long budget = dest.getUsableSpace() - 20L * 1024 * 1024;
        long written = 0;
        int count = 0;
        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))) {
            ZipEntry e;
            byte[] buf = new byte[64 * 1024];
            while ((e = zis.getNextEntry()) != null) {
                if (++count > MAX_ENTRIES) {
                    throw new IOException("Backup has too many files.");
                }
                File out = new File(dest, e.getName());
                if (!out.getCanonicalPath().startsWith(root)) {
                    throw new IOException("Backup contains an unsafe path.");
                }
                if (e.isDirectory()) {
                    //noinspection ResultOfMethodCallIgnored
                    out.mkdirs();
                    continue;
                }
                //noinspection ResultOfMethodCallIgnored
                out.getParentFile().mkdirs();
                MessageDigest md = Hashing.newDigest();
                try (OutputStream os = new BufferedOutputStream(new FileOutputStream(out))) {
                    int n;
                    while ((n = zis.read(buf)) > 0) {
                        written += n;
                        if (written > budget) {
                            throw new IOException("Not enough free storage to restore this backup.");
                        }
                        md.update(buf, 0, n);
                        os.write(buf, 0, n);
                    }
                }
                hashes.put(e.getName(), Hashing.hex(md.digest()));
            }
        }
        return hashes;
    }

    private static String readUtf8(File f) throws IOException {
        if (f.length() > 50L * 1024 * 1024) {
            throw new IOException("Manifest is too large.");
        }
        byte[] data = new byte[(int) f.length()];
        try (InputStream in = new FileInputStream(f)) {
            int off = 0;
            int n;
            while (off < data.length && (n = in.read(data, off, data.length - off)) > 0) {
                off += n;
            }
        }
        return new String(data, StandardCharsets.UTF_8);
    }

    private static long sizeOf(File f) {
        if (f.isFile()) {
            return f.length();
        }
        long total = 0;
        File[] kids = f.listFiles();
        if (kids != null) {
            for (File k : kids) {
                total += sizeOf(k);
            }
        }
        return total;
    }

    static void deleteTree(File f) {
        if (f == null || !f.exists()) {
            return;
        }
        File[] kids = f.listFiles();
        if (kids != null) {
            for (File k : kids) {
                deleteTree(k);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
