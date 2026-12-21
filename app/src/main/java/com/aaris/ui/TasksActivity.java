package com.aaris.ui;

import com.aaris.core.Result;
import com.aaris.data.entity.FarmTask;
import com.aaris.service.FarmLogService;

import java.util.ArrayList;
import java.util.List;

/** Farm tasks with due dates: work scheduling for every module (M04, M05, M13 ...). */
public class TasksActivity extends RecordListActivity<FarmTask> {
    public static final String EXTRA_MODULE = "module";
    private String module;

    @Override
    protected String moduleCode() {
        return module;
    }

    @Override
    protected String screenTitle() {
        return "Farm tasks";
    }

    @Override
    protected void prepare() {
        module = getIntent().getStringExtra(EXTRA_MODULE);
    }

    @Override
    protected List<FarmTask> load() {
        return s.logs.tasks();
    }

    @Override
    protected void onLoaded(List<FarmTask> items) {
        int open = 0;
        int overdue = 0;
        String today = Ui.today();
        for (FarmTask t : items) {
            if (!"DONE".equals(t.status)) {
                open++;
                if (t.dueDate != null && t.dueDate.compareTo(today) < 0) {
                    overdue++;
                }
            }
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? I18n.t("Plan farm work: add a task with a due date. Tap a task to update it.")
                : String.format(java.util.Locale.US, I18n.t("%d open · %d overdue · %d done"), open, overdue, items.size() - open));
    }

    @Override
    protected String title(FarmTask t) {
        String mark = "DONE".equals(t.status) ? "✔ " : t.dueDate != null && t.dueDate.compareTo(Ui.today()) < 0 ? "⚠ " : "";
        return mark + t.title + ("HIGH".equals(t.priority) ? " · " + I18n.t("high priority") : "");
    }

    @Override
    protected String subtitle(FarmTask t) {
        List<String> parts = new ArrayList<>();
        parts.add(I18n.t(t.status.replace('_', ' ').toLowerCase(java.util.Locale.ROOT)));
        if (t.dueDate != null) {
            parts.add(String.format(java.util.Locale.US, I18n.t("due %s"), t.dueDate));
        }
        if (t.module != null) {
            Modules.Module m = Modules.byCode(t.module);
            parts.add(m == null ? t.module : m.code + " " + I18n.t(m.name));
        }
        if (t.assignee != null) {
            parts.add(t.assignee);
        }
        if (t.notes != null) {
            parts.add(t.notes);
        }
        return String.join(" · ", parts);
    }

    @Override
    protected Form buildForm(FarmTask t) {
        List<String> labels = new ArrayList<>();
        List<String> values = new ArrayList<>();
        labels.add("General farm work");
        values.add("");
        for (Modules.Module m : Modules.ALL) {
            labels.add(m.code + " " + I18n.t(m.name));
            values.add(m.code);
        }
        Form f = new Form(this)
                .text("title", "What has to be done", true)
                .date("due", "Due date", false)
                .choice("status", "Status", FarmLogService.TASK_STATUS.toArray(new String[0]))
                .choice("priority", "Priority", FarmLogService.PRIORITY.toArray(new String[0]))
                .choice("module", "Module", labels.toArray(new String[0]), values.toArray(new String[0]))
                .text("who", "Assigned to", false)
                .multiline("notes", "Notes");
        if (t != null) {
            f.set("title", t.title).set("due", t.dueDate).set("status", t.status).set("priority", t.priority)
                    .set("module", t.module == null ? "" : t.module).set("who", t.assignee).set("notes", t.notes);
        } else {
            f.set("priority", "NORMAL").set("module", module == null ? "" : module);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, FarmTask existing) {
        FarmTask t = existing == null ? new FarmTask() : existing;
        t.title = f.str("title");
        t.dueDate = f.str("due");
        t.status = f.str("status");
        t.priority = f.str("priority");
        String m = f.str("module");
        t.module = m == null || m.isEmpty() ? null : m;
        t.assignee = f.str("who");
        t.notes = f.str("notes");
        return s.logs.save(t);
    }

    @Override
    protected Result<?> delete(FarmTask t) {
        return s.logs.delete(t);
    }
}
