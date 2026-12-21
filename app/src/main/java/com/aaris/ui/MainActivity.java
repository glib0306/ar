package com.aaris.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.fragment.app.Fragment;

/**
 * Main screen in the layout of the design: AARIS header, and a six-item
 * bottom bar (Dashboard, AR Camera, AI Identify, Farm Manage, Maps &amp; GIS, My Data).
 */
public class MainActivity extends BaseActivity {
    private static final String KEY_TAB = "tab";
    private static final String[] TABS = {"Dashboard", "AR Camera", "AI Identify", "Farm Manage", "Maps & GIS", "My Data"};
    private static final Glyph.Kind[] KINDS = {Glyph.Kind.HOME, Glyph.Kind.CUBE, Glyph.Kind.SCAN, Glyph.Kind.SPROUT,
            Glyph.Kind.PIN, Glyph.Kind.DATABASE};

    private LinearLayout bar;
    private int tab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, false, "Agricultural Augmented Reality Intelligence System"));
        FrameLayout content = new FrameLayout(this);
        content.setId(com.aaris.R.id.content);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        bar = Chrome.bottomBar(this, TABS, KINDS, 0, (i, item) -> onTab(i));
        root.addView(bar);
        setContentView(root);
        tab = savedInstanceState == null ? 0 : savedInstanceState.getInt(KEY_TAB, 0);
        show(tab);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(KEY_TAB, tab);
    }

    private void onTab(int i) {
        if (i == 2) {
            startActivity(new Intent(this, CameraActivity.class));
        } else if (i == 4) {
            startActivity(new Intent(this, MapActivity.class));
        } else if (i != tab) {
            show(i);
        }
    }

    private void show(int i) {
        tab = i;
        Chrome.select(bar, i);
        Fragment f;
        switch (i) {
            case 1:
                f = new ArFragment();
                break;
            case 3:
                f = new FarmFragment();
                break;
            case 5:
                f = new MoreFragment();
                break;
            default:
                f = new HomeFragment();
        }
        getSupportFragmentManager().beginTransaction().replace(com.aaris.R.id.content, f).commit();
    }
}
