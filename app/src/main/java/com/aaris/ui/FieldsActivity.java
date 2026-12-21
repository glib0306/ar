package com.aaris.ui;

import android.content.Intent;
import android.net.Uri;
import android.view.Menu;
import android.view.MenuItem;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.aaris.core.Result;
import com.aaris.data.entity.Field;
import com.aaris.gis.GeoUtils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Field list with offline GeoJSON import and export, GeoPackage import and the farm map. */
public class FieldsActivity extends RecordListActivity<Field> {
    private static final int MAX_GEOJSON_BYTES = 20 * 1024 * 1024;

    private final ActivityResultLauncher<String[]> importer =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::importFrom);
    private final ActivityResultLauncher<String[]> gpkgImporter =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::importGeoPackage);
    private final ActivityResultLauncher<String> exporter =
            registerForActivityResult(new ActivityResultContracts.CreateDocument(), this::exportTo);

    @Override
    protected String screenTitle() {
        return "Fields and maps";
    }

    @Override
    protected List<Field> load() {
        return s.fields.fields();
    }

    @Override
    protected String title(Field f) {
        return f.name;
    }

    @Override
    protected String subtitle(Field f) {
        return String.format(Locale.US, I18n.t("%s · perimeter %.0f m · %s%s"), GeoUtils.formatArea(f.areaM2), f.perimeterM,
                f.measurementMethod == null ? "" : f.measurementMethod.replace('_', ' ').toLowerCase(Locale.ROOT),
                f.accuracyM == null ? "" : String.format(Locale.US, " (±%.0f m)", f.accuracyM));
    }

    @Override
    protected void onAdd() {
        startActivity(new Intent(this, FieldEditorActivity.class));
    }

    @Override
    protected void onItemClick(Field f) {
        startActivity(new Intent(this, FieldEditorActivity.class).putExtra(FieldEditorActivity.EXTRA_FIELD_ID, f.id));
    }

    @Override
    protected Result<?> delete(Field f) {
        return s.fields.deleteField(f);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 4, 0, "Show on map");
        menu.add(0, 1, 0, "Import GeoJSON");
        menu.add(0, 3, 0, "Import GeoPackage");
        menu.add(0, 2, 0, "Export GeoJSON");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            importer.launch(new String[]{"application/geo+json", "application/json", "*/*"});
            return true;
        }
        if (item.getItemId() == 3) {
            gpkgImporter.launch(new String[]{"application/geopackage+sqlite3", "application/octet-stream", "*/*"});
            return true;
        }
        if (item.getItemId() == 4) {
            // Return to an open map instead of stacking a second one.
            startActivity(new Intent(this, MapActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            return true;
        }
        if (item.getItemId() == 2) {
            exporter.launch("aaris_fields.geojson");
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void importFrom(Uri uri) {
        if (uri == null) {
            return;
        }
        call(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) {
                    return Result.fail("Cannot open the file.");
                }
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[32 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                    if (bos.size() > MAX_GEOJSON_BYTES) {
                        return Result.fail("The file is larger than 20 MB.");
                    }
                }
                return s.fields.importGeoJson(new String(bos.toByteArray(), StandardCharsets.UTF_8));
            }
        }, count -> {
            toast(String.format(Locale.US, I18n.t("Imported %d field(s)."), count));
            reload();
        });
    }

    private void importGeoPackage(Uri uri) {
        if (uri == null) {
            return;
        }
        String name = null;
        try (android.database.Cursor c = getContentResolver().query(uri,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) {
                name = c.getString(0);
            }
        } catch (RuntimeException ignored) {
            // The name is only used in the message.
        }
        String shown = name;
        toast("Reading the GeoPackage…");
        call(() -> s.maps.importGeoPackageFields(getContentResolver().openInputStream(uri), shown), msg -> {
            info("GeoPackage import", msg);
            reload();
        });
    }

    private void exportTo(Uri uri) {
        if (uri == null) {
            return;
        }
        call(() -> {
            Result<String> text = s.fields.exportGeoJson();
            if (!text.isOk()) {
                return text;
            }
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                out.write(text.data.getBytes(StandardCharsets.UTF_8));
            }
            return text;
        }, t -> toast("Fields exported as GeoJSON."));
    }
}
