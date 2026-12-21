package com.aaris.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.aaris.R;
import com.aaris.core.Result;
import com.aaris.service.QuizBuilder;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/** A ten-question quiz built from the local knowledge base; the score is saved (M18). */
public class QuizActivity extends BaseActivity {
    public static final String EXTRA_TOPIC = "topic";
    private static final int COUNT = 10;

    private String topic;
    private List<QuizBuilder.Question> questions;
    private int index;
    private int score;
    private boolean answered;
    private LinearLayout body;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        topic = getIntent().getStringExtra(EXTRA_TOPIC);
        if (topic == null) {
            topic = QuizBuilder.MIXED;
        }
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        ScrollView sv = new ScrollView(this);
        body = Ui.column(this, 16);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        body.addView(Chrome.text(this, "Preparing questions…", 14, Chrome.TEXT_DIM, false));
        call(() -> Result.ok(QuizBuilder.build(s.crops.crops(), s.db.crops().allDiseases(), topic, COUNT, new Random())), q -> {
            questions = q;
            show();
        });
    }

    private void show() {
        body.removeAllViews();
        if (questions.isEmpty()) {
            body.addView(Chrome.text(this, "Not enough records in the library for this topic. A question needs at least "
                    + "four different answers; add crops, diseases or weeds first.", 14, Chrome.WHITE, false));
            return;
        }
        if (index >= questions.size()) {
            finishQuiz();
            return;
        }
        answered = false;
        QuizBuilder.Question q = questions.get(index);
        TextView progress = Chrome.text(this, String.format(Locale.US, I18n.t("%s · question %d of %d · score %d"),
                I18n.t(topic), index + 1, questions.size(), score), 13, Chrome.GLOW, true);
        body.addView(progress);
        TextView text = Chrome.text(this, q.text, 18, Chrome.WHITE, true);
        text.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 8));
        body.addView(text);
        TextView feedback = Chrome.text(this, "", 13, Chrome.TEXT_DIM, false);
        LinearLayout[] buttons = new LinearLayout[q.options.size()];
        for (int i = 0; i < q.options.size(); i++) {
            final int choice = i;
            buttons[i] = Chrome.action(this, q.options.get(i), Glyph.Kind.ARROW, true, v -> {
                if (answered) {
                    return;
                }
                answered = true;
                boolean right = choice == q.correct;
                if (right) {
                    score++;
                }
                buttons[q.correct].setBackgroundResource(R.drawable.bg_chip_on);
                if (!right) {
                    buttons[choice].setAlpha(0.4f);
                }
                feedback.setText((right ? I18n.t("✔ Correct.")
                        : String.format(Locale.US, I18n.t("✘ The answer is: %s."), q.options.get(q.correct))) + " " + q.source);
                feedback.setTextColor(right ? Chrome.GLOW : Chrome.AMBER);
                LinearLayout next = Chrome.action(this, index + 1 < questions.size() ? "Next question" : "See result", true, x -> {
                    index++;
                    show();
                });
                body.addView(next);
            });
            body.addView(buttons[i]);
        }
        feedback.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        body.addView(feedback);
    }

    private void finishQuiz() {
        int total = questions.size();
        boolean passed = score * 100 >= total * 80;
        TextView t = Chrome.text(this, I18n.t(passed ? "🎓 Passed" : "Keep practising") + "\n"
                + String.format(Locale.US, I18n.t("%d of %d"), score, total) + " (" + TrainingActivity.pct(score, total) + ")",
                24, passed ? Chrome.GLOW : Chrome.AMBER, true);
        t.setGravity(Gravity.CENTER);
        Chrome.glow(t);
        body.addView(t);
        body.addView(Chrome.text(this, "\n" + String.format(Locale.US,
                I18n.t("Topic: %s. The result is saved under Training and assessments."), I18n.t(topic)),
                13, Chrome.TEXT_DIM, false));
        call(() -> s.ops.recordQuiz(topic, score, total), r -> { });
        body.addView(Chrome.action(this, "Another quiz", true, v -> {
            index = 0;
            score = 0;
            body.removeAllViews();
            call(() -> Result.ok(QuizBuilder.build(s.crops.crops(), s.db.crops().allDiseases(), topic, COUNT, new Random())), q -> {
                questions = q;
                show();
            });
        }));
        body.addView(Chrome.action(this, "Done", true, v -> finish()));
    }
}
