package com.aaris.ui;

import com.aaris.core.Result;
import com.aaris.data.entity.PriceRecord;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Market prices noted by the farmer, with the latest, average and range per product (M10). */
public class PricesActivity extends RecordListActivity<PriceRecord> {
    @Override
    protected String moduleCode() {
        return "M10";
    }

    @Override
    protected String screenTitle() {
        return "Market & price";
    }

    @Override
    protected List<PriceRecord> load() {
        return s.logs.prices();
    }

    @Override
    protected void onLoaded(List<PriceRecord> items) {
        // Newest first, so the first record seen for a product is its latest price.
        Map<String, double[]> stats = new LinkedHashMap<>();
        Map<String, String> unit = new LinkedHashMap<>();
        for (PriceRecord p : items) {
            String key = p.product + " /" + p.unit;
            double[] st = stats.get(key);
            if (st == null) {
                stats.put(key, new double[]{p.price, p.price, p.price, p.price, 1});
                unit.put(key, p.unit);
            } else {
                st[1] += p.price;
                st[2] = Math.min(st[2], p.price);
                st[3] = Math.max(st[3], p.price);
                st[4]++;
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, double[]> e : stats.entrySet()) {
            double[] st = e.getValue();
            sb.append(sb.length() == 0 ? "" : "\n").append(String.format(Locale.US, I18n.t("%s: latest %s"), e.getKey(), Ui.num(st[0])))
                    .append(String.format(Locale.US, I18n.t(", average %.2f, range %s-%s (%d records)"), st[1] / st[4],
                            Ui.num(st[2]), Ui.num(st[3]), (int) st[4]));
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? "Note the prices you see at markets or from buyers. AARIS works offline, so "
                + "prices are what you enter." : sb);
    }

    @Override
    protected String title(PriceRecord p) {
        return p.product + " · " + String.format(Locale.US, I18n.t("%s per %s"), Ui.num(p.price), p.unit);
    }

    @Override
    protected String subtitle(PriceRecord p) {
        return p.priceDate + (p.market == null ? "" : " · " + p.market) + (p.grade == null ? "" : " · " + String.format(Locale.US, I18n.t("grade %s"), p.grade))
                + (p.notes == null ? "" : " · " + p.notes);
    }

    @Override
    protected Form buildForm(PriceRecord p) {
        Form f = new Form(this)
                .date("date", "Date", true)
                .text("product", "Product", true)
                .decimal("price", "Price", true)
                .choice("unit", "Per", new String[]{"kg", "t", "crate", "bag", "piece", "dozen", "litre"})
                .text("market", "Market or buyer", false)
                .text("grade", "Grade", false)
                .multiline("notes", "Notes");
        if (p != null) {
            f.set("date", p.priceDate).set("product", p.product).set("price", p.price).set("unit", p.unit)
                    .set("market", p.market).set("grade", p.grade).set("notes", p.notes);
        } else {
            f.set("date", Ui.today());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, PriceRecord existing) {
        PriceRecord p = existing == null ? new PriceRecord() : existing;
        p.priceDate = f.str("date");
        p.product = f.str("product");
        p.price = f.dbl("price", 0);
        p.unit = f.str("unit");
        p.market = f.str("market");
        p.grade = f.str("grade");
        p.notes = f.str("notes");
        return s.logs.save(p);
    }

    @Override
    protected Result<?> delete(PriceRecord p) {
        return s.logs.delete(p);
    }
}
