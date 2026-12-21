package com.aaris.ui;

import com.aaris.core.Result;
import com.aaris.data.entity.AnimalEvent;

import java.util.List;

/** Health, vaccination, breeding, production and weight records for one animal. */
public class AnimalEventsActivity extends RecordListActivity<AnimalEvent> {
    public static final String EXTRA_ANIMAL_ID = "animal_id";
    public static final String EXTRA_TITLE = "title";
    private static final String[] TYPES = {"HEALTH", "VACCINATION", "BREEDING", "PRODUCTION", "WEIGHT"};

    private long animalId() {
        return getIntent().getLongExtra(EXTRA_ANIMAL_ID, -1);
    }

    @Override
    protected String screenTitle() {
        return "Animal " + getIntent().getStringExtra(EXTRA_TITLE);
    }

    @Override
    protected List<AnimalEvent> load() {
        return s.livestock.events(animalId());
    }

    @Override
    protected String title(AnimalEvent e) {
        return e.eventDate + " · " + e.eventType.toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    protected String subtitle(AnimalEvent e) {
        String v = e.value == null ? "" : Ui.num(e.value) + (e.unit == null ? "" : " " + e.unit) + " · ";
        return v + (e.description == null ? "" : e.description);
    }

    @Override
    protected Form buildForm(AnimalEvent e) {
        Form f = new Form(this)
                .choice("type", "Event type", TYPES)
                .date("date", "Date", true)
                .multiline("desc", "Description (diagnosis, vaccine, sire used, ...)")
                .decimal("value", "Value (milk, eggs, weight, dose...)", false)
                .text("unit", "Unit (L, kg, mL...)", false);
        if (e != null) {
            f.set("type", e.eventType).set("date", e.eventDate).set("desc", e.description).set("value", e.value).set("unit", e.unit);
        } else {
            f.set("date", Ui.today());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, AnimalEvent existing) {
        AnimalEvent e = existing == null ? new AnimalEvent() : existing;
        e.animalId = animalId();
        e.eventType = f.str("type");
        e.eventDate = f.str("date");
        e.description = f.str("desc");
        e.value = f.dbl("value");
        e.unit = f.str("unit");
        return s.livestock.saveEvent(e);
    }

    @Override
    protected Result<?> delete(AnimalEvent e) {
        return s.livestock.deleteEvent(e);
    }
}
