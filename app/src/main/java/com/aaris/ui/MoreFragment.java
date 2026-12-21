package com.aaris.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.aaris.BuildConfig;
import com.aaris.core.Async;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Services;

/** Administration, AI models, backup, settings and logout. */
public class MoreFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        android.content.Context c = requireContext();
        Services s = Services.get();
        ScrollView sv = new ScrollView(c);
        LinearLayout root = Ui.column(c, 16);
        sv.addView(root);
        root.addView(Ui.text(c, s.session.user().displayName, com.google.android.material.R.attr.textAppearanceTitleLarge));
        root.addView(Ui.body(c, "@" + s.session.user().username + " · " + s.session.rolesLabel()));

        root.addView(Ui.title(c, "Intelligence"));
        root.addView(Ui.tonalButton(c, "AI assistant", v -> open(AssistantActivity.class)));
        root.addView(Ui.tonalButton(c, "AI models", v -> open(ModelsActivity.class)));
        root.addView(Ui.tonalButton(c, "Crop knowledge base", v -> open(CropsActivity.class)));
        root.addView(Ui.tonalButton(c, "Diseases and pests", v -> open(DiseasesActivity.class)));

        root.addView(Ui.title(c, "Data"));
        root.addView(Ui.tonalButton(c, "Backup and restore", v -> open(BackupActivity.class)));
        root.addView(Ui.tonalButton(c, "Audit log", v -> open(AuditActivity.class)));

        root.addView(Ui.title(c, "Account and app"));
        if (s.session.has(Perm.USER_MANAGE)) {
            root.addView(Ui.tonalButton(c, "Users and roles", v -> open(UsersActivity.class)));
        }
        root.addView(Ui.tonalButton(c, "Settings and security", v -> open(SettingsActivity.class)));
        root.addView(Ui.tonalButton(c, "About AARIS", v -> new AppDialog(c)
                .setTitle("AARIS " + BuildConfig.VERSION_NAME)
                .setMessage("Agricultural Augmented Reality Intelligence System.\n\n"
                        + "Runs fully offline: no account server, no cloud database, no remote AI. "
                        + "All records, images and models stay in this app's private storage until you export or back them up.\n\n"
                        + "AI results and assistant answers are decision support, not professional diagnoses.")
                .setPositiveButton("OK", null).show()));
        root.addView(Ui.button(c, "Log out", v -> Async.call(() -> {
            s.auth.logout();
            s.recognition.unload();
            return Result.ok(Boolean.TRUE);
        }, r -> {
            startActivity(new Intent(c, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        })));
        return sv;
    }

    private void open(Class<?> cls) {
        startActivity(new Intent(requireContext(), cls));
    }
}
