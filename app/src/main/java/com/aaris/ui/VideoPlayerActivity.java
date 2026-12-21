package com.aaris.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;

/** Plays a video lesson from the learning library, offline. */
public class VideoPlayerActivity extends BaseActivity {
    public static final String EXTRA_TITLE = "title";
    private VideoView video;
    private int position;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        video = new VideoView(this);
        root.addView(video, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        TextView error = Chrome.text(this, "", 14, Chrome.WHITE, false);
        error.setGravity(Gravity.CENTER);
        root.addView(error, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        setContentView(root);
        setTitle(getIntent().getStringExtra(EXTRA_TITLE));
        MediaController controls = new MediaController(this);
        controls.setAnchorView(video);
        video.setMediaController(controls);
        video.setVideoURI(getIntent().getData());
        video.setOnErrorListener((mp, what, extra) -> {
            error.setText("This video cannot be played. The file may have been moved or deleted, or its format is not "
                    + "supported by this phone.");
            return true;
        });
        if (savedInstanceState != null) {
            position = savedInstanceState.getInt("pos");
        }
        video.setOnPreparedListener(mp -> {
            video.seekTo(position);
            video.start();
            controls.show(3000);
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (video != null) {
            position = video.getCurrentPosition();
            video.pause();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("pos", position);
    }
}
