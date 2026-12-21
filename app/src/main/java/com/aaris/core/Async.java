package com.aaris.core;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs service calls off the main thread and delivers the result back on it. */
public final class Async {
    private static final String TAG = "AARIS";
    private static final ExecutorService IO = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback<T> {
        void onResult(Result<T> result);
    }

    private Async() {
    }

    public static <T> void call(Callable<Result<T>> work, Callback<T> callback) {
        IO.execute(() -> {
            Result<T> result;
            try {
                result = work.call();
            } catch (Exception e) {
                // Log the type only: messages can contain user data (NFR-004).
                Log.w(TAG, "Background operation failed: " + e.getClass().getSimpleName());
                result = Result.fail(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            }
            final Result<T> r = result;
            if (callback != null) {
                MAIN.post(() -> callback.onResult(r));
            }
        });
    }

    public static void io(Runnable r) {
        IO.execute(r);
    }

    public static void main(Runnable r) {
        MAIN.post(r);
    }
}
