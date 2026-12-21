package com.aaris.service;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.aaris.core.BleScan;
import com.aaris.core.BleSensorFormats;
import com.aaris.core.Services;
import com.aaris.data.entity.SensorDevice;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Background sensor logging (FR-007): about every 15 minutes, even with the app closed, listens for
 * up to {@link #LISTEN_SECONDS} seconds for the sensors the user added and writes a climate-log
 * entry for each one whose own interval has passed. The scan is filtered to those sensors'
 * addresses, because Android stops unfiltered scans while the screen is off.
 */
public final class SensorLogWorker extends Worker {
    public static final String NAME = "aaris-sensor-logging";
    static final int LISTEN_SECONDS = 20;
    private static final String TAG = "AARIS-sensors";

    public SensorLogWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    /** Starts or stops the periodic job to match the setting. Safe to call at every app start. */
    public static void schedule(Context context, boolean on) {
        WorkManager wm = WorkManager.getInstance(context);
        if (on) {
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP,
                    new PeriodicWorkRequest.Builder(SensorLogWorker.class, 15, TimeUnit.MINUTES).build());
        } else {
            wm.cancelUniqueWork(NAME);
        }
    }

    /** Permissions a background scan needs on this Android version. */
    public static String[] neededPermissions() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION};
    }

    /** The first missing permission, or null when background scanning is allowed. */
    public static String missingPermission(Context context) {
        for (String p : neededPermissions()) {
            if (ContextCompat.checkSelfPermission(context, p) != PackageManager.PERMISSION_GRANTED) {
                return p;
            }
        }
        return null;
    }

    @NonNull
    @Override
    public Result doWork() {
        Services s = Services.get();
        if (s == null) {
            return Result.retry();
        }
        String error = s.awaitReady();
        if (error != null) {
            return Result.failure();
        }
        if (!s.logs.backgroundLogging(s.settings)) {
            return Result.success();
        }
        long now = System.currentTimeMillis();
        Map<String, SensorDevice> due = new HashMap<>();
        for (SensorDevice d : s.logs.sensors()) {
            if (d.logEveryMin > 0 && now - d.lastLoggedAt >= d.logEveryMin * 60_000L - 60_000L) {
                due.put(d.address.toUpperCase(Locale.ROOT), d);
            }
        }
        if (due.isEmpty()) {
            return Result.success();
        }
        String missing = missingPermission(getApplicationContext());
        if (missing != null) {
            Log.i(TAG, "Background logging skipped: missing " + missing);
            return Result.success();
        }
        BluetoothManager bm = (BluetoothManager) getApplicationContext().getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
        BluetoothLeScanner scanner = adapter == null || !adapter.isEnabled() ? null : adapter.getBluetoothLeScanner();
        if (scanner == null) {
            Log.i(TAG, "Background logging skipped: Bluetooth is off or missing");
            return Result.success();
        }
        Map<String, BleSensorFormats.Reading> heard = listen(scanner, due);
        int saved = 0;
        for (Map.Entry<String, BleSensorFormats.Reading> e : heard.entrySet()) {
            if (s.logs.logFromSensorInBackground(due.get(e.getKey()), e.getValue()).isOk()) {
                saved++;
            }
        }
        Log.i(TAG, "Background logging: " + due.size() + " due, " + heard.size() + " heard, " + saved + " saved");
        return Result.success();
    }

    /** Scans until every due sensor was heard with climate values, or the time is up. */
    private Map<String, BleSensorFormats.Reading> listen(BluetoothLeScanner scanner, Map<String, SensorDevice> due) {
        Map<String, BleSensorFormats.Reading> heard = new HashMap<>();
        CountDownLatch all = new CountDownLatch(1);
        ScanCallback cb = new ScanCallback() {
            @Override
            public void onScanResult(int type, ScanResult result) {
                String address = result.getDevice().getAddress().toUpperCase(Locale.ROOT);
                BleSensorFormats.Reading r = BleScan.read(result.getScanRecord());
                if (r == null || !r.hasClimate() || !due.containsKey(address)) {
                    return;
                }
                synchronized (heard) {
                    heard.put(address, r);
                    if (heard.size() == due.size()) {
                        all.countDown();
                    }
                }
            }

            @Override
            public void onScanFailed(int errorCode) {
                Log.w(TAG, "Background scan failed, code " + errorCode);
                all.countDown();
            }
        };
        List<ScanFilter> filters = new ArrayList<>();
        for (String address : due.keySet()) {
            filters.add(new ScanFilter.Builder().setDeviceAddress(address).build());
        }
        try {
            scanner.startScan(filters, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), cb);
            all.await(LISTEN_SECONDS, TimeUnit.SECONDS);
        } catch (SecurityException e) {
            Log.w(TAG, "Bluetooth permission refused");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            try {
                scanner.stopScan(cb);
            } catch (Exception ignored) {
                // Bluetooth was switched off meanwhile.
            }
        }
        synchronized (heard) {
            return new HashMap<>(heard);
        }
    }
}
