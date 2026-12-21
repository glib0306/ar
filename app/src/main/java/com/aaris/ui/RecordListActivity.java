package com.aaris.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aaris.R;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

/**
 * A list of records with add (FAB), edit (tap) and delete (long press), all through services.
 * Subclasses describe how to load, show, edit and delete one record type.
 */
public abstract class RecordListActivity<T> extends BaseActivity {
    protected TwoLineAdapter<T> adapter;
    protected TextView header;
    private TextView empty;

    protected abstract String screenTitle();

    /** SRS module code (e.g. "M06") shown as a banner above the list, or null. */
    protected String moduleCode() {
        return null;
    }

    protected abstract List<T> load() throws Exception;

    protected abstract String title(T item);

    protected abstract String subtitle(T item);

    /** Builds the form, pre-filled from item when editing. Return null for no form. */
    protected Form buildForm(T itemOrNull) {
        return null;
    }

    protected Result<?> save(Form form, T itemOrNull) {
        return Result.fail("Not supported");
    }

    protected Result<?> delete(T item) {
        return Result.fail("Not supported");
    }

    protected boolean canAdd() {
        return s.session.has(Perm.RECORD_CREATE);
    }

    protected boolean canEdit() {
        return s.session.has(Perm.RECORD_EDIT);
    }

    protected boolean canDelete() {
        return s.session.has(Perm.RECORD_DELETE);
    }

    protected void onAdd() {
        openForm(null);
    }

    protected void onItemClick(T item) {
        if (canEdit()) {
            openForm(item);
        }
    }

    /** Runs once before the first load, on a background thread (for example to load choices). */
    protected void prepare() throws Exception {
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        setContentView(R.layout.activity_list);
        setTitle(screenTitle());
        header = findViewById(R.id.header);
        Modules.Module module = moduleCode() == null ? null : Modules.byCode(moduleCode());
        if (module != null) {
            ((android.widget.LinearLayout) findViewById(R.id.column)).addView(ModuleBanner.create(this, module), 0);
        }
        empty = findViewById(R.id.empty);
        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.addItemDecoration(new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));
        adapter = new TwoLineAdapter<>(new TwoLineAdapter.Binder<T>() {
            @Override
            public String title(T item) {
                return RecordListActivity.this.title(item);
            }

            @Override
            public String subtitle(T item) {
                return RecordListActivity.this.subtitle(item);
            }
        }, this::onItemClick, item -> {
            if (canDelete()) {
                confirm("Delete", String.format(I18n.t("Delete \"%s\"? This cannot be undone."), title(item)), () ->
                        call(() -> {
                            @SuppressWarnings("unchecked") Result<Object> r = (Result<Object>) delete(item);
                            return r;
                        }, v -> reload()));
            }
        });
        list.setAdapter(adapter);
        FloatingActionButton fab = findViewById(R.id.fab);
        fab.setVisibility(canAdd() ? View.VISIBLE : View.GONE);
        fab.setOnClickListener(v -> onAdd());
        call(() -> {
            prepare();
            return Result.ok(Boolean.TRUE);
        }, v -> reload());
    }

    private boolean prepared;

    @Override
    protected void onResume() {
        super.onResume();
        if (prepared) {
            reload();
        }
    }

    public void reload() {
        prepared = true;
        call(() -> Result.ok(load()), items -> {
            adapter.submit(items);
            empty.setVisibility(items == null || items.isEmpty() ? View.VISIBLE : View.GONE);
            onLoaded(items);
        });
    }

    protected void onLoaded(List<T> items) {
    }

    protected void openForm(T item) {
        Form form = buildForm(item);
        if (form == null) {
            return;
        }
        AlertDialog dialog = new AppDialog(this)
                .setTitle(item == null ? "Add" : "Edit")
                .setView(form.view())
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String err = form.validate();
            if (err != null) {
                toast(err);
                return;
            }
            call(() -> {
                @SuppressWarnings("unchecked") Result<Object> r = (Result<Object>) save(form, item);
                return r;
            }, saved -> {
                dialog.dismiss();
                reload();
            });
        }));
        dialog.show();
    }
}
