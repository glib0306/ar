package com.aaris.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.aaris.R;

/** Launch screen: shows the AARIS poster briefly, then opens the sign-in screen. */
public class SplashActivity extends Activity {
    private static final long SHOW_MS = 1800;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable next = () -> {
        startActivity(new Intent(this, LoginActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundResource(R.drawable.bg_splash);
        ImageView poster = new ImageView(this);
        poster.setImageResource(R.drawable.splash_poster);
        poster.setScaleType(ImageView.ScaleType.FIT_XY);
        poster.setContentDescription("AARIS: Agricultural Augmented Reality Intelligence System");
        root.addView(poster, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        root.setOnClickListener(v -> { handler.removeCallbacks(next); next.run(); });
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.postDelayed(next, SHOW_MS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(next);
    }
}
