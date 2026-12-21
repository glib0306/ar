package com.aaris.ui;

import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.CommunityNote;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Knowledge Community (M18): tips and questions shared between the people who use this phone's
 * farm, with replies. Everything stays on the phone; a backup carries it to another device.
 */
public class NotesActivity extends RecordListActivity<CommunityNote> {
    private static final String[] TOPICS = {"General", "Crops", "Pests and diseases", "Soil and water", "Livestock",
            "Machinery", "Market", "Question"};
    private final Map<Long, Integer> replyCounts = new HashMap<>();

    @Override
    protected String moduleCode() {
        return "M18";
    }

    @Override
    protected String screenTitle() {
        return "Knowledge community";
    }

    @Override
    protected List<CommunityNote> load() {
        List<CommunityNote> topics = s.logs.topics();
        replyCounts.clear();
        for (CommunityNote n : topics) {
            replyCounts.put(n.id, s.logs.replyCount(n.id));
        }
        return topics;
    }

    @Override
    protected void onLoaded(List<CommunityNote> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText("Share what works on this farm and ask questions. Tap a post to read and reply; long-press "
                + "your own post to delete it.");
    }

    @Override
    protected boolean canEdit() {
        return true;
    }

    @Override
    protected boolean canDelete() {
        return true;
    }

    @Override
    protected String title(CommunityNote n) {
        return n.topic + " · " + n.author + " · " + Ui.dateTime(n.createdAt);
    }

    @Override
    protected String subtitle(CommunityNote n) {
        String text = n.text.length() > 160 ? n.text.substring(0, 157) + "…" : n.text;
        int replies = replyCounts.getOrDefault(n.id, 0);
        return text + (replies == 0 ? "" : "\n" + String.format(java.util.Locale.US, replies == 1 ? I18n.t("%d reply") : I18n.t("%d replies"), replies));
    }

    @Override
    protected Form buildForm(CommunityNote n) {
        return new Form(this).choice("topic", "Topic", TOPICS).multiline("text", "Your tip or question");
    }

    @Override
    protected Result<?> save(Form f, CommunityNote n) {
        return s.logs.post(f.str("topic"), f.str("text"), null);
    }

    @Override
    protected void onItemClick(CommunityNote topic) {
        call(() -> Result.ok(s.logs.replies(topic.id)), replies -> {
            StringBuilder sb = new StringBuilder(topic.text);
            for (CommunityNote r : replies) {
                sb.append("\n\n— ").append(r.author).append(", ").append(Ui.dateTime(r.createdAt)).append(":\n").append(r.text);
            }
            new AppDialog(this)
                    .setTitle(topic.topic + " · " + topic.author)
                    .setMessage(sb)
                    .setPositiveButton("Reply", (d, w) -> reply(topic))
                    .setNegativeButton("Close", null)
                    .show();
        });
    }

    private void reply(CommunityNote topic) {
        Form f = new Form(this).multiline("text", "Your reply");
        AlertDialog dialog = new AppDialog(this).setTitle("Reply").setView(f.view())
                .setPositiveButton("Post", null).setNegativeButton("Cancel", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
                call(() -> s.logs.post(topic.topic, f.str("text"), topic.id), ok -> {
                    dialog.dismiss();
                    reload();
                })));
        dialog.show();
    }

    @Override
    protected Result<?> delete(CommunityNote n) {
        return s.logs.delete(n);
    }
}
