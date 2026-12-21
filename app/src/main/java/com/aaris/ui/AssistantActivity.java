package com.aaris.ui;

import android.os.Bundle;
import android.widget.FrameLayout;

/** Hosts the offline agricultural assistant (M20 Smart Search, header chat button). */
public class AssistantActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        setTitle("Agricultural Assistant");
        FrameLayout box = new FrameLayout(this);
        box.setId(android.R.id.custom);
        setContentView(box);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction().replace(android.R.id.custom, new AssistantFragment()).commit();
        }
    }
}
