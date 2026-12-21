package com.aaris.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.aaris.core.Result;
import com.aaris.data.entity.Disease;

import java.util.ArrayList;
import java.util.List;

/** Shows one offline guide from {@link Guides}, with links to the related tools. */
public class GuideActivity extends BaseActivity {
    public static final String EXTRA_GUIDE = "guide";

    public static Intent intent(Context c, String id) {
        return new Intent(c, GuideActivity.class).putExtra(EXTRA_GUIDE, id);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        Guides.Guide g = Guides.byId(getIntent().getStringExtra(EXTRA_GUIDE));
        if (g == null) {
            finish();
            return;
        }
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        ScrollView sv = new ScrollView(this);
        LinearLayout body = Ui.column(this, 14);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        Modules.Module m = Modules.byCode(g.module);
        if (m != null) {
            body.addView(ModuleBanner.create(this, m));
        }
        TextView title = Chrome.text(this, g.title, 20, Chrome.WHITE, true);
        title.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        body.addView(title);
        body.addView(Chrome.text(this, g.intro, 13, Chrome.TEXT_DIM, false));
        for (int i = 0; i + 1 < g.sections.length; i += 2) {
            body.addView(section(g.sections[i], g.sections[i + 1]));
        }
        LinearLayout dynamic = Ui.column(this, 0);
        body.addView(dynamic);
        if (g.links.length > 0) {
            LinearLayout links = Chrome.section(this, "Related tools");
            for (String item : g.links) {
                links.addView(Chrome.action(this, Modules.label(item), true, v -> ModuleActivity.open(this, Modules.target(item))));
            }
            body.addView(links);
        }
        if ("herbicide".equals(g.id)) {
            call(() -> {
                List<Disease> weeds = new ArrayList<>();
                for (Disease d : s.db.crops().allDiseases()) {
                    if ("WEED".equals(d.category)) {
                        weeds.add(d);
                    }
                }
                return Result.ok(weeds);
            }, weeds -> {
                if (weeds.isEmpty()) {
                    dynamic.addView(section("Your weeds", "No weeds in the library yet. Add them under Weed profiles."));
                }
                for (Disease w : weeds) {
                    StringBuilder sb = new StringBuilder();
                    if (w.causalAgent != null) {
                        sb.append(w.causalAgent).append("\n\n");
                    }
                    if (w.conditions != null) {
                        sb.append(I18n.label("Where it thrives:")).append(w.conditions).append("\n\n");
                    }
                    sb.append(I18n.label("Control:")).append(w.treatmentReference == null
                            ? I18n.t("no control notes recorded; add them in the weed profile.") : w.treatmentReference);
                    dynamic.addView(section(w.name, sb.toString()));
                }
            });
        }
    }

    private LinearLayout section(String heading, String text) {
        LinearLayout box = Chrome.section(this, heading);
        TextView t = Chrome.text(this, text, 14, Chrome.WHITE, false);
        t.setLineSpacing(0, 1.15f);
        box.addView(t);
        return box;
    }
}
