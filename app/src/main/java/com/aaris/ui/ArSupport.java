package com.aaris.ui;

import android.app.Activity;

import androidx.appcompat.app.AlertDialog;

import com.google.ar.core.ArCoreApk;

/**
 * Decides before starting AR whether this phone can run ARCore (NFR-006: AR only on supported
 * devices). Unsupported phones go straight to the fallback instead of being sent to the Play Store,
 * which an offline phone cannot reach anyway.
 */
final class ArSupport {
    interface Outcome {
        /** Go ahead with ArCoreApk.requestInstall and the session. */
        void proceed();

        /** Use the non-AR fallback with this reason. */
        void fallback(String reason);
    }

    private ArSupport() {
    }

    static void check(Activity a, boolean installAlreadyOffered, Outcome out) {
        ArCoreApk.Availability av;
        try {
            av = ArCoreApk.getInstance().checkAvailability(a);
        } catch (RuntimeException e) {
            out.fallback("AR could not be checked on this phone.");
            return;
        }
        if (av.isTransient()) {
            // Still checking: ask again shortly.
            a.getWindow().getDecorView().postDelayed(() -> {
                if (!a.isFinishing()) {
                    check(a, installAlreadyOffered, out);
                }
            }, 300);
            return;
        }
        switch (av) {
            case SUPPORTED_INSTALLED:
                out.proceed();
                return;
            case SUPPORTED_APK_TOO_OLD:
            case SUPPORTED_NOT_INSTALLED:
                if (installAlreadyOffered) {
                    out.proceed();
                    return;
                }
                new AppDialog(a).setTitle("AR needs Google Play Services for AR")
                        .setMessage(av == ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD
                                ? I18n.t("This phone supports AR, but Google Play Services for AR (ARCore) is out of date. "
                                + "Installing it needs the internet once. You can use the 3D view instead.")
                                : I18n.t("This phone supports AR, but Google Play Services for AR (ARCore) is not installed. "
                                + "Installing it needs the internet once. You can use the 3D view instead."))
                        .setPositiveButton("Install", (d, w) -> out.proceed())
                        .setNegativeButton("Use 3D view", (d, w) -> out.fallback("AR was not set up."))
                        .setOnCancelListener(d -> out.fallback("AR was not set up."))
                        .show();
                return;
            default:
                out.fallback("This phone does not support ARCore.");
        }
    }
}
