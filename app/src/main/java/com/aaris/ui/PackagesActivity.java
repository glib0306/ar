package com.aaris.ui;

import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.service.KnowledgePackage;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Offline learning packages (M18, M20 "Update (Local Package)"): import crops, diseases, pests and
 * weeds from a JSON file on the phone or SD card, or export this phone's library to share.
 */
public class PackagesActivity extends BaseActivity {
    private static final int MAX_BYTES = 5 * 1024 * 1024;

    private final ActivityResultLauncher<String[]> opener = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::onOpen);
    private final ActivityResultLauncher<String> saver = registerForActivityResult(
            new ActivityResultContracts.CreateDocument() {
                @Override
                public android.content.Intent createIntent(@androidx.annotation.NonNull android.content.Context c,
                                                           @androidx.annotation.NonNull String name) {
                    return super.createIntent(c, name).setType("application/json");
                }
            }, this::onSave);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        ScrollView sv = new ScrollView(this);
        LinearLayout body = Ui.column(this, 14);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        Modules.Module m = Modules.byCode("M20");
        if (m != null) {
            body.addView(ModuleBanner.create(this, m));
        }
        TextView title = Chrome.text(this, "Learning packages", 20, Chrome.WHITE, true);
        title.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        body.addView(title);
        body.addView(Chrome.text(this, "A package is a file of crops, diseases, pests and weeds. Extension officers or "
                + "other farms can pass one on a memory card or by Bluetooth; importing it needs no internet. Entries "
                + "whose names are already in your library are skipped, so nothing you have is overwritten.", 13, Chrome.TEXT_DIM, false));
        body.addView(Chrome.action(this, "Import a package", Glyph.Kind.DOWNLOAD, true,
                v -> opener.launch(new String[]{"application/json", "text/*", "application/octet-stream"})));
        body.addView(Chrome.action(this, "Export this phone's library", Glyph.Kind.SAVE, true,
                v -> saver.launch("aaris-library-" + Ui.today() + ".json")));
        LinearLayout format = Chrome.section(this, "Package format");
        format.addView(Chrome.text(this, "{\n  \"format\": \"aaris-knowledge\", \"version\": 1,\n  \"title\": \"Coastal vegetables 2026\",\n"
                + "  \"crops\": [{\"commonName\": \"Okra\", \"family\": \"Malvaceae\",\n      \"daysToMaturity\": 60, \"soilPhMin\": 6, \"soilPhMax\": 6.8}],\n"
                + "  \"diseases\": [{\"name\": \"Okra yellow vein mosaic\",\n      \"category\": \"DISEASE\", \"crop\": \"Okra\",\n"
                + "      \"symptoms\": \"...\", \"treatmentReference\": \"...\"}]\n}\n\n"
                + I18n.t("Categories: DISEASE, PEST, DISORDER, WEED. Every field except the name is optional."),
                12, Chrome.WHITE, false));
        body.addView(format);
    }

    private void onOpen(Uri uri) {
        if (uri == null) {
            return;
        }
        call(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) {
                    return Result.fail("Could not open the file.");
                }
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] b = new byte[16384];
                int n;
                while ((n = in.read(b)) > 0) {
                    buf.write(b, 0, n);
                    if (buf.size() > MAX_BYTES) {
                        return Result.fail("The file is larger than 5 MB; it is not a knowledge package.");
                    }
                }
                return Result.ok(KnowledgePackage.parse(buf.toString("UTF-8")));
            } catch (IllegalArgumentException e) {
                return Result.fail(e.getMessage());
            }
        }, p -> new AppDialog(this)
                .setTitle(p.title == null ? "Import package" : p.title)
                .setMessage(String.format(Locale.US, I18n.t("The package holds %s and %s. Add the ones not already in your library?"),
                        count(p.crops.size(), "%d crop", "%d crops"),
                        count(p.diseases.size(), "%d disease, pest or weed entry", "%d disease, pest and weed entries")))
                .setPositiveButton("Import", (d, w) -> call(() -> s.crops.importPackage(p), c ->
                        info("Imported", String.format(Locale.US, I18n.t("Added %s and %s."), count(c[0], "%d crop", "%d crops"),
                                count(c[1], "%d library entry", "%d library entries"))
                                + (c[2] == 0 ? "" : " " + String.format(Locale.US, c[2] == 1
                                ? I18n.t("Skipped %d because its name was already in your library.")
                                : I18n.t("Skipped %d because their names were already in your library."), c[2])))))
                .setNegativeButton("Cancel", null)
                .show());
    }

    private void onSave(Uri uri) {
        if (uri == null) {
            return;
        }
        call(() -> {
            String json = s.crops.exportPackage(String.format(I18n.t("Library from %s"),
                    s.fields.currentFarm() == null ? "AARIS" : s.fields.currentFarm().name));
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    return Result.fail("Could not create the file.");
                }
                out.write(json.getBytes(StandardCharsets.UTF_8));
            }
            return Result.ok(Boolean.TRUE);
        }, ok -> toast("Library exported."));
    }

    /** "%d crop" / "%d crops", translated. */
    private static String count(int n, String one, String many) {
        return String.format(Locale.US, I18n.t(n == 1 ? one : many), n);
    }
}
