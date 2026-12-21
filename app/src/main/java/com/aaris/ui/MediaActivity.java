package com.aaris.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.MediaItem;

import java.util.List;

/**
 * Learning library (M18 Video Lessons, M20 Video Library and 3D/AR models): videos, documents and
 * model files already on the phone or an SD card, organised by category and opened offline.
 */
public class MediaActivity extends RecordListActivity<MediaItem> {
    public static final String EXTRA_CATEGORY = "category";
    static final String[] CATEGORIES = {"Video lessons", "Manuals and guides", "3D models", "Training packages", "General"};

    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::onPicked);

    public static Intent intent(Context c, String category) {
        return new Intent(c, MediaActivity.class).putExtra(EXTRA_CATEGORY, category);
    }

    @Override
    protected String moduleCode() {
        return "M18";
    }

    @Override
    protected String screenTitle() {
        return "Learning library";
    }

    @Override
    protected List<MediaItem> load() {
        return s.logs.media();
    }

    @Override
    protected void onLoaded(List<MediaItem> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty()
                ? "Add videos, PDF manuals or 3D model files that are on this phone or its SD card (copy them from a "
                + "computer or an extension office). They play offline. Tap + to choose a file."
                : I18n.t("Tap to open. Long-press to remove from the library (the file itself stays on the phone)."));
    }

    @Override
    protected String title(MediaItem m) {
        return m.title;
    }

    @Override
    protected String subtitle(MediaItem m) {
        return m.category + (m.mimeType == null ? "" : " · " + m.mimeType) + (m.notes == null ? "" : " · " + m.notes);
    }

    @Override
    protected void onAdd() {
        String cat = getIntent().getStringExtra(EXTRA_CATEGORY);
        String[] types = "3D models".equals(cat) ? new String[]{"model/*", "application/octet-stream", "*/*"}
                : "Video lessons".equals(cat) ? new String[]{"video/*"}
                : new String[]{"video/*", "application/pdf", "image/*", "text/*", "model/*", "*/*"};
        try {
            picker.launch(types);
        } catch (ActivityNotFoundException e) {
            toast("No file picker on this phone.");
        }
    }

    private void onPicked(Uri uri) {
        if (uri == null) {
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException e) {
            // Some providers only grant temporary access; the item will open while the grant lasts.
        }
        String name = uri.getLastPathSegment();
        try (android.database.Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                name = c.getString(0);
            }
        } catch (RuntimeException ignored) {
            // Keep the path segment as the name.
        }
        String mime = getContentResolver().getType(uri);
        String title = name == null ? "Untitled" : name.replaceFirst("\\.[A-Za-z0-9]{1,5}$", "").replace('_', ' ');
        String cat = getIntent().getStringExtra(EXTRA_CATEGORY);
        if (cat == null) {
            cat = mime != null && mime.startsWith("video/") ? "Video lessons" : mime != null && mime.equals("application/pdf")
                    ? "Manuals and guides" : "General";
        }
        Form f = new Form(this).text("title", "Title", true).choice("cat", "Category", CATEGORIES).text("notes", "Notes", false);
        f.set("title", title).set("cat", cat);
        AlertDialog dialog = new AppDialog(this).setTitle("Add to library").setView(f.view())
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String err = f.validate();
            if (err != null) {
                toast(err);
                return;
            }
            MediaItem m = new MediaItem();
            m.title = f.str("title");
            m.category = f.str("cat");
            m.notes = f.str("notes");
            m.uri = uri.toString();
            m.mimeType = mime;
            call(() -> s.logs.save(m), ok -> {
                dialog.dismiss();
                reload();
            });
        }));
        dialog.show();
    }

    @Override
    protected void onItemClick(MediaItem m) {
        Uri uri = Uri.parse(m.uri);
        if (m.mimeType != null && m.mimeType.startsWith("video/")) {
            startActivity(new Intent(this, VideoPlayerActivity.class).setData(uri).putExtra(VideoPlayerActivity.EXTRA_TITLE, m.title));
            return;
        }
        Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, m.mimeType == null ? "*/*" : m.mimeType)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(view, m.title));
        } catch (ActivityNotFoundException e) {
            toast("No app on this phone can open this file type.");
        }
    }

    @Override
    protected Result<?> delete(MediaItem m) {
        Result<Void> r = s.logs.delete(m);
        if (r.isOk()) {
            try {
                getContentResolver().releasePersistableUriPermission(Uri.parse(m.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // No persisted grant to release.
            }
        }
        return r;
    }
}
