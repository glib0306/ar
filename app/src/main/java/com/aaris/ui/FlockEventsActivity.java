package com.aaris.ui;

import com.aaris.core.Result;
import com.aaris.data.entity.FlockEvent;

import java.util.List;
import java.util.Locale;

/** Eggs, mortality, sales, feed, weight, vaccination and health records of one flock. */
public class FlockEventsActivity extends RecordListActivity<FlockEvent> {
    public static final String EXTRA_ID = "flock_id";
    public static final String EXTRA_TITLE = "title";
    private static final String[] TYPES = {"EGGS", "MORTALITY", "SOLD", "FEED", "WEIGHT", "VACCINATION", "HEALTH"};
    private static final String[] LABELS = {"Eggs collected (count)", "Mortality (birds)", "Sold / culled (birds)",
            "Feed used (kg)", "Average weight (kg per bird)", "Vaccination", "Health note"};
    private static final String[] UNITS = {"eggs", "birds", "birds", "kg feed", "kg/bird", "", ""};

    private long flockId() {
        return getIntent().getLongExtra(EXTRA_ID, -1);
    }

    @Override
    protected String screenTitle() {
        return String.format(Locale.US, I18n.t("Flock %s"), getIntent().getStringExtra(EXTRA_TITLE));
    }

    @Override
    protected List<FlockEvent> load() {
        return s.ops.flockEvents(flockId());
    }

    @Override
    protected String title(FlockEvent e) {
        return e.eventDate + " · " + I18n.t(e.eventType.toLowerCase(Locale.ROOT));
    }

    @Override
    protected String subtitle(FlockEvent e) {
        int i = java.util.Arrays.asList(TYPES).indexOf(e.eventType);
        String q = e.quantity == null ? "" : (Ui.num(e.quantity) + " " + (i < 0 ? "" : I18n.t(UNITS[i]))).trim();
        String d = e.description == null ? "" : e.description.trim();
        return q.isEmpty() || d.isEmpty() ? q + d : q + " · " + d;
    }

    @Override
    protected Form buildForm(FlockEvent e) {
        Form f = new Form(this)
                .choice("type", "Record", LABELS, TYPES)
                .date("date", "Date", true)
                .decimal("qty", "Quantity", false)
                .multiline("desc", "Details (vaccine and route, symptoms, buyer...)");
        if (e != null) {
            f.set("type", e.eventType).set("date", e.eventDate).set("qty", e.quantity).set("desc", e.description);
        } else {
            f.set("date", Ui.today());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, FlockEvent existing) {
        FlockEvent e = existing == null ? new FlockEvent() : existing;
        e.flockId = flockId();
        e.eventType = f.str("type");
        e.eventDate = f.str("date");
        e.quantity = f.dbl("qty");
        e.description = f.str("desc");
        return s.ops.save(e);
    }

    @Override
    protected Result<?> delete(FlockEvent e) {
        return s.ops.delete(e);
    }
}
