package com.aaris.ui;

import android.content.Intent;

import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.TrainingResult;
import com.aaris.service.QuizBuilder;

import java.util.List;
import java.util.Locale;

/** Quiz results of all users; the add button starts a new quiz (M18). */
public class TrainingActivity extends RecordListActivity<TrainingResult> {

    @Override
    protected String moduleCode() {
        return "M18";
    }

    @Override
    protected String screenTitle() {
        return "Training and assessments";
    }

    @Override
    protected List<TrainingResult> load() {
        return s.ops.trainingResults();
    }

    @Override
    protected void onLoaded(List<TrainingResult> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText("Quizzes are drawn from the crop, disease, pest and weed library on this phone. "
                + "A score of 80 % or more counts as passed. Tap + to start.");
    }

    @Override
    protected boolean canAdd() {
        return true;
    }

    @Override
    protected boolean canEdit() {
        return false;
    }

    @Override
    protected boolean canDelete() {
        return false;
    }

    @Override
    protected void onAdd() {
        new AppDialog(this).setTitle("Choose a topic").setItems(QuizBuilder.TOPICS, (d, which) ->
                startActivity(new Intent(this, QuizActivity.class).putExtra(QuizActivity.EXTRA_TOPIC, QuizBuilder.TOPICS[which])))
                .show();
    }

    @Override
    protected String title(TrainingResult r) {
        int pct = Math.round(100f * r.score / r.total);
        return I18n.t(r.topic) + " · " + r.score + "/" + r.total + " (" + pct + " %)" + (pct >= 80 ? " · " + I18n.t("passed") : "");
    }

    @Override
    protected String subtitle(TrainingResult r) {
        return (r.username == null ? "" : r.username + " · ") + Ui.dateTime(r.takenAt);
    }

    @Override
    protected Result<?> delete(TrainingResult item) {
        return Result.fail("Results are kept as a training record.");
    }

    static String pct(int score, int total) {
        return String.format(Locale.US, "%d %%", Math.round(100f * score / total));
    }
}
