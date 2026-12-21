package com.aaris.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

/** Device GNSS position from the platform LocationManager; needs no network or Google services. */
public final class LocationTracker implements LocationListener {
    public interface Listener {
        void onFix(Location location);
    }

    private final Context context;
    private final LocationManager manager;
    private Listener listener;
    private Location last;
    private boolean running;

    public LocationTracker(Context context) {
        this.context = context.getApplicationContext();
        this.manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
    }

    public boolean hasPermission() {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    public boolean start(Listener l) {
        listener = l;
        if (running || manager == null || !hasPermission()) {
            return running;
        }
        boolean any = false;
        for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            if (manager.getAllProviders().contains(provider)) {
                manager.requestLocationUpdates(provider, 1000, 0f, this, Looper.getMainLooper());
                Location known = manager.getLastKnownLocation(provider);
                if (known != null && (last == null || known.getTime() > last.getTime())) {
                    last = known;
                }
                any = true;
            }
        }
        running = any;
        return any;
    }

    public void stop() {
        if (running && manager != null) {
            manager.removeUpdates(this);
        }
        running = false;
    }

    /** Most recent fix, or null. Fixes older than two minutes are ignored. */
    public Location last() {
        if (last == null || System.currentTimeMillis() - last.getTime() > 120_000) {
            return null;
        }
        return last;
    }

    public boolean enabled() {
        return manager != null && manager.isProviderEnabled(LocationManager.GPS_PROVIDER);
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        // Prefer GPS: only accept a network fix if it is better than what we have.
        if (last == null || LocationManager.GPS_PROVIDER.equals(location.getProvider())
                || location.getAccuracy() < last.getAccuracy() || location.getTime() - last.getTime() > 10_000) {
            last = location;
        }
        if (listener != null) {
            listener.onFix(last);
        }
    }

    // Required on Android 10, where these are not default methods.
    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
    }
}
