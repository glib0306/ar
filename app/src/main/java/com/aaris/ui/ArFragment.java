package com.aaris.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.ar.core.ArCoreApk;

/** Entry to the AR camera (ARCore) and the camera fallback with AI recognition (FR-002, FR-003). */
public class ArFragment extends Fragment {
    private TextView status;
    private MaterialButton arButton;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        android.content.Context c = requireContext();
        LinearLayout root = Ui.column(c, 16);
        root.addView(Ui.title(c, "AR measurement and placement"));
        root.addView(Ui.body(c, "Detects the ground and other surfaces, places markers, measures distances and "
                + "outlines areas in real space. Requires an ARCore-supported device."));
        status = Ui.body(c, "Checking ARCore support…");
        status.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        root.addView(status);
        arButton = Ui.button(c, "Open AR measure", v -> startActivity(new Intent(c, ArMeasureActivity.class)));
        arButton.setEnabled(false);
        root.addView(arButton);

        root.addView(Ui.title(c, "Camera recognition"));
        root.addView(Ui.body(c, "Capture or import a photo of a plant, leaf, fruit or pest. The installed AI model "
                + "classifies it on the phone's CPU, and you can save the result as a geotagged observation. "
                + "Works on every device with a camera."));
        root.addView(Ui.button(c, "Open camera", v -> startActivity(new Intent(c, CameraActivity.class))));
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        check();
    }

    @Override
    public void onPause() {
        super.onPause();
        handler.removeCallbacksAndMessages(null);
    }

    private void check() {
        if (!isAdded()) {
            return;
        }
        ArCoreApk.Availability a = ArCoreApk.getInstance().checkAvailability(requireContext());
        if (a.isTransient()) {
            handler.postDelayed(this::check, 300);
            return;
        }
        if (a == ArCoreApk.Availability.SUPPORTED_INSTALLED) {
            status.setText("ARCore is supported and installed.");
            arButton.setEnabled(true);
        } else if (a.isSupported()) {
            status.setText("ARCore is supported. Google Play Services for AR will be requested when you open AR. "
                    + "If no Play Store is available, install it from an offline APK.");
            arButton.setEnabled(true);
        } else {
            status.setText("This device does not support ARCore. Use camera recognition below; "
                    + "distance and area can still be measured with GPS under Farm > Fields.");
            arButton.setEnabled(false);
        }
    }
}
