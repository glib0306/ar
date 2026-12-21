package com.aaris.ui;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.aaris.core.Async;
import com.aaris.core.BleSensorFormats;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.data.entity.SensorDevice;
import com.aaris.service.FarmLogService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bluetooth climate sensors (SRS FR-007). Listens to the readings that BTHome and pvvx/ATC
 * sensors broadcast (no pairing, no internet), lets the user place a sensor at a site, and writes
 * its values into that site's climate log, by hand or at a set interval while this screen is open.
 */
public class SensorsActivity extends BaseActivity {

    /** Latest broadcast seen from one device during this visit. */
    private static final class Seen {
        String address;
        String name;
        int rssi;
        long at;
        BleSensorFormats.Reading reading;
    }

    private final Map<String, Seen> seen = new LinkedHashMap<>();
    private final Map<String, SensorDevice> mine = new LinkedHashMap<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout body;
    private TextView status;
    private LinearLayout mineBox;
    private LinearLayout nearbyBox;
    private BluetoothLeScanner scanner;
    private boolean scanning;
    private boolean renderQueued;
    private final List<String> logging = new ArrayList<>();

    private final ActivityResultLauncher<String[]> permissions =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), r -> startScan());

    private final ScanCallback callback = new ScanCallback() {
        @Override
        public void onScanResult(int type, ScanResult result) {
            onResult(result);
        }

        @Override
        public void onBatchScanResults(List<ScanResult> results) {
            for (ScanResult r : results) {
                onResult(r);
            }
        }

        @Override
        public void onScanFailed(int errorCode) {
            ui.post(() -> {
                scanning = false;
                status.setText(String.format(Locale.US,
                        I18n.t("Bluetooth scan failed (code %d). Turn Bluetooth off and on, then reopen this screen."), errorCode));
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        ScrollView sv = new ScrollView(this);
        body = Ui.column(this, 14);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        TextView title = Chrome.text(this, "Bluetooth sensors", 22, Chrome.WHITE, true);
        Chrome.glow(title);
        body.addView(title);
        body.addView(Chrome.text(this, "AARIS reads the values that climate sensors broadcast over Bluetooth: BTHome sensors "
                + "(for example Shelly BLU H&T) and thermometers running the open pvvx or ATC firmware. No pairing and no "
                + "internet. Add a sensor, say where it hangs, and its readings go into that site's climate log.", 14,
                Chrome.TEXT_DIM, false));
        status = Chrome.text(this, "", 14, Chrome.AMBER, false);
        status.setPadding(0, Ui.dp(this, 10), 0, 0);
        body.addView(status);
        mineBox = Chrome.section(this, "Your sensors");
        body.addView(mineBox);
        nearbyBox = Chrome.section(this, "Nearby, not added");
        body.addView(nearbyBox);
        backgroundBox = Chrome.section(this, "Logging with the app closed");
        body.addView(backgroundBox);
        body.addView(Chrome.text(this, "While this screen is open, readings are logged at each sensor's interval. With "
                + "background logging on, Android wakes AARIS about every 15 minutes (less often in battery saver) to "
                + "listen for your sensors for up to 20 seconds. Sensors with encrypted broadcasts or a maker's own "
                + "format cannot be read.", 12, Chrome.TEXT_DIM, false));
        loadMine();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!redirected) {
            startScan();
            renderBackground();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopScan();
    }

    private void loadMine() {
        call(() -> Result.ok(s.logs.sensors()), list -> {
            mine.clear();
            for (SensorDevice d : list) {
                mine.put(d.address, d);
            }
            render();
        });
    }

    private String[] neededPermissions() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.ACCESS_FINE_LOCATION}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    private boolean granted(String p) {
        return ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED;
    }

    private void startScan() {
        if (scanning) {
            return;
        }
        BluetoothManager bm = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
        if (adapter == null || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            status.setText("This phone has no Bluetooth LE, so sensors cannot be read here. Readings can still be typed into the climate logs.");
            return;
        }
        for (String p : neededPermissions()) {
            if (!granted(p)) {
                status.setText("AARIS needs permission to find nearby Bluetooth devices.");
                if (!permissionsAsked) {
                    permissionsAsked = true;
                    permissions.launch(neededPermissions());
                } else {
                    showAction("Grant permission", v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.fromParts("package", getPackageName(), null))));
                }
                return;
            }
        }
        if (!adapter.isEnabled()) {
            status.setText("Bluetooth is off.");
            showAction("Open Bluetooth settings", v -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && !locationOn()) {
            status.setText("On this Android version, Bluetooth scanning also needs Location turned on.");
            showAction("Open location settings", v -> startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
            return;
        }
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) {
            status.setText("Bluetooth is starting. Reopen this screen in a moment.");
            return;
        }
        try {
            scanner.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback);
            scanning = true;
            hideAction();
            status.setText("Listening for sensors…");
            render();
        } catch (SecurityException e) {
            status.setText("Bluetooth permission was refused.");
        }
    }

    private LinearLayout backgroundBox;
    private final ActivityResultLauncher<String> backgroundPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> enableBackground());

    private void renderBackground() {
        call(() -> Result.ok(s.logs.backgroundLogging(s.settings)), this::renderBackground);
    }

    private void renderBackground(boolean on) {
        if (backgroundBox.getChildCount() > 1) {
            backgroundBox.removeViews(1, backgroundBox.getChildCount() - 1);
        }
        String missing = com.aaris.service.SensorLogWorker.missingPermission(this);
        String state = !on ? I18n.t("Off. Readings are logged only while this screen is open.")
                : missing == null ? I18n.t("On. Added sensors are logged at their interval, even with the app closed.")
                : String.format(Locale.US, I18n.t("On, but Android has not allowed it: %s."),
                        Manifest.permission.ACCESS_BACKGROUND_LOCATION.equals(missing)
                                ? I18n.t("location access must be set to \"Allow all the time\"")
                                : I18n.t("Bluetooth permission is missing"));
        backgroundBox.addView(line("Background logging", state));
        backgroundBox.addView(Chrome.action(this, on ? "Turn off background logging" : "Turn on background logging",
                Glyph.Kind.GEAR, s.session.has(Perm.RECORD_CREATE), v -> {
                    if (on) {
                        setBackground(false);
                    } else {
                        enableBackground();
                    }
                }));
    }

    /** Asks for what a background scan needs, one step at a time, then switches logging on. */
    private void enableBackground() {
        for (String p : neededPermissions()) {
            if (!granted(p)) {
                permissions.launch(neededPermissions());
                return;
            }
        }
        if (!granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            if (backgroundAsked) {
                new AppDialog(this).setTitle("Allow location all the time")
                        .setMessage("Android lets an app listen for Bluetooth sensors in the background only when its "
                                + "location access is \"Allow all the time\". AARIS does not record where you are. "
                                + "Open the app settings, then Permissions > Location.")
                        .setPositiveButton("Open settings", (x, y) -> startActivity(new Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", getPackageName(), null))))
                        .setNegativeButton("Cancel", null).show();
                return;
            }
            new AppDialog(this).setTitle("Background logging")
                    .setMessage("To hear your sensors while AARIS is closed, Android needs location access set to "
                            + "\"Allow all the time\". AARIS uses it only for Bluetooth scanning and does not record "
                            + "where you are.")
                    .setPositiveButton("Continue", (x, y) -> {
                        backgroundAsked = true;
                        backgroundPermission.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
                    })
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        setBackground(true);
    }

    private boolean backgroundAsked;

    private void setBackground(boolean on) {
        call(() -> s.logs.setBackgroundLogging(s.settings, on), x -> {
            com.aaris.service.SensorLogWorker.schedule(this, on);
            toast(on ? I18n.t("Background logging is on.") : I18n.t("Background logging is off."));
            renderBackground();
        });
    }

    private boolean permissionsAsked;
    private android.view.View actionView;

    private void showAction(String label, android.view.View.OnClickListener l) {
        hideAction();
        actionView = Chrome.action(this, label, Glyph.Kind.GEAR, true, l);
        body.addView(actionView, body.indexOfChild(status) + 1);
    }

    private void hideAction() {
        if (actionView != null) {
            body.removeView(actionView);
            actionView = null;
        }
    }

    private boolean locationOn() {
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        return lm != null && lm.isLocationEnabled();
    }

    private void stopScan() {
        if (scanning && scanner != null) {
            try {
                scanner.stopScan(callback);
            } catch (SecurityException | IllegalStateException ignored) {
                // Bluetooth was turned off or the permission withdrawn; nothing left to stop.
            }
        }
        scanning = false;
        if (mineBox != null) {
            render();
        }
    }

    private void onResult(ScanResult result) {
        ScanRecord rec = result.getScanRecord();
        BleSensorFormats.Reading reading = com.aaris.core.BleScan.read(rec);
        if (reading == null) {
            return;
        }
        String address = result.getDevice().getAddress();
        String name = rec.getDeviceName();
        BleSensorFormats.Reading r = reading;
        ui.post(() -> {
            Seen x = seen.get(address);
            if (x == null) {
                x = new Seen();
                x.address = address;
                seen.put(address, x);
            }
            if (name != null) {
                x.name = name;
            }
            x.rssi = result.getRssi();
            x.at = System.currentTimeMillis();
            // An advertisement may carry only some values (e.g. a button press); keep the last full reading.
            if (r.hasClimate() || x.reading == null) {
                x.reading = r;
            }
            autoLog(x);
            queueRender();
        });
    }

    private void autoLog(Seen x) {
        SensorDevice d = mine.get(x.address);
        if (d == null || d.logEveryMin <= 0 || x.reading == null || !x.reading.hasClimate() || logging.contains(d.address)
                || !s.session.has(Perm.RECORD_CREATE)) {
            return;
        }
        if (System.currentTimeMillis() - d.lastLoggedAt < d.logEveryMin * 60_000L) {
            return;
        }
        log(d, x.reading, false);
    }

    private void log(SensorDevice d, BleSensorFormats.Reading reading, boolean byHand) {
        logging.add(d.address);
        Async.call(() -> s.logs.logFromSensor(d, reading), r -> {
            logging.remove(d.address);
            if (!alive()) {
                return;
            }
            if (r.isOk()) {
                if (byHand) {
                    toast(String.format(Locale.US, I18n.t("Saved to the %s climate log."),
                            I18n.t(d.site).toLowerCase(Locale.ROOT)));
                }
                queueRender();
            } else if (byHand) {
                toast(r.error);
            } else {
                // Automatic logging failed (for example a value out of range): wait a full interval before retrying.
                d.lastLoggedAt = System.currentTimeMillis();
            }
        });
    }

    private void queueRender() {
        if (!renderQueued) {
            renderQueued = true;
            ui.postDelayed(() -> {
                renderQueued = false;
                if (alive()) {
                    render();
                }
            }, 1000);
        }
    }

    private void render() {
        while (mineBox.getChildCount() > 1) {
            mineBox.removeViewAt(1);
        }
        while (nearbyBox.getChildCount() > 1) {
            nearbyBox.removeViewAt(1);
        }
        if (mine.isEmpty()) {
            mineBox.addView(note("None yet. Tap a sensor below to add it."));
        }
        for (SensorDevice d : mine.values()) {
            Seen x = seen.get(d.address);
            String now = x == null || x.reading == null ? I18n.t("not heard since this screen opened")
                    : x.reading.summary() + " · " + ago(x.at);
            String logged = d.lastLoggedAt == 0 ? I18n.t("nothing logged yet")
                    : String.format(Locale.US, I18n.t("last logged %s"), Ui.isoDateTime(d.lastLoggedAt));
            String every = d.logEveryMin > 0 ? String.format(Locale.US, I18n.t("logs every %d min"), d.logEveryMin)
                    : I18n.t("logs by hand only");
            TextView t = line(d.name + " · " + I18n.t(d.site), now + "\n" + logged + " · " + every);
            t.setOnClickListener(v -> openMine(d));
            mineBox.addView(t);
        }
        int nearby = 0;
        for (Seen x : seen.values()) {
            if (mine.containsKey(x.address)) {
                continue;
            }
            nearby++;
            String label = (x.name == null ? x.address : x.name + " · " + x.address);
            TextView t = line(label, x.reading.format + " · " + x.reading.summary() + " · "
                    + String.format(Locale.US, I18n.t("signal %d dBm"), x.rssi));
            t.setOnClickListener(v -> openNew(x));
            nearbyBox.addView(t);
        }
        if (nearby == 0) {
            nearbyBox.addView(note(scanning ? I18n.t("No other readable sensors heard yet. Sensors broadcast every few seconds; keep the "
                    + "phone within about 10 m.") : I18n.t("Not listening.")));
        }
    }

    private static String ago(long at) {
        long s = Math.max(0, (System.currentTimeMillis() - at) / 1000);
        return s < 60 ? String.format(Locale.US, I18n.t("%d s ago"), s)
                : String.format(Locale.US, I18n.t("%d min ago"), s / 60);
    }

    private TextView note(String text) {
        TextView t = Chrome.text(this, text, 14, Chrome.TEXT_DIM, false);
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return t;
    }

    private TextView line(String title, String detail) {
        // Styled text is skipped by the on-screen translator, so translate the parts here.
        title = I18n.t(title);
        detail = detail == null ? null : I18n.t(detail);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(title);
        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, title.length(), 0);
        if (detail != null) {
            int start = sb.length();
            sb.append("\n").append(detail);
            sb.setSpan(new android.text.style.ForegroundColorSpan(Chrome.TEXT_DIM), start, sb.length(), 0);
        }
        TextView t = Chrome.text(this, sb, 15, Chrome.WHITE, false);
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        return t;
    }

    private Form form(SensorDevice d, String suggestedName) {
        String[] sites = FarmLogService.SITES.toArray(new String[0]);
        Form f = new Form(this)
                .text("name", "Name (e.g. Greenhouse 1 north)", true)
                .choice("site", "Placed at", sites)
                .integer("every", "Log every … minutes (0 = only by hand)", true);
        f.set("name", d != null ? d.name : suggestedName).set("site", d != null ? d.site : sites[0])
                .set("every", d != null ? d.logEveryMin : 15);
        return f;
    }

    private void openNew(Seen x) {
        if (!s.session.has(Perm.RECORD_CREATE)) {
            toast("Your role cannot add sensors.");
            return;
        }
        Form f = form(null, x.name);
        showForm(String.format(Locale.US, I18n.t("Add sensor %s"), x.address), f, () -> {
            SensorDevice d = new SensorDevice();
            d.address = x.address;
            fill(d, f);
            d.format = x.reading.format;
            return s.logs.save(d);
        });
    }

    private void openMine(SensorDevice d) {
        Seen x = seen.get(d.address);
        AlertDialog.Builder b = new AppDialog(this).setTitle(d.name)
                .setMessage(d.address + "\n" + I18n.t(d.site) + (d.format == null ? "" : " · " + d.format)
                        + "\n\n" + (x == null || x.reading == null ? I18n.t("Not heard since this screen opened.") : x.reading.summary()));
        if (x != null && x.reading != null && x.reading.hasClimate() && s.session.has(Perm.RECORD_CREATE)) {
            b.setPositiveButton("Log now", (dlg, w) -> log(d, x.reading, true));
        }
        if (s.session.has(Perm.RECORD_EDIT)) {
            b.setNeutralButton("Edit", (dlg, w) -> {
                Form f = form(d, d.name);
                showForm("Edit sensor", f, () -> {
                    fill(d, f);
                    return s.logs.save(d);
                });
            });
        }
        if (s.session.has(Perm.RECORD_DELETE)) {
            b.setNegativeButton("Remove", (dlg, w) -> confirm("Remove sensor", String.format(Locale.US,
                    I18n.t("Stop using %s? Readings already in the climate log stay."), d.name), () -> call(() -> s.logs.delete(d), ok -> loadMine())));
        }
        b.show();
    }

    private static void fill(SensorDevice d, Form f) {
        d.name = f.str("name");
        d.site = f.str("site");
        Integer every = f.integer("every");
        d.logEveryMin = every == null ? 0 : every;
    }

    private interface Save {
        Result<?> run();
    }

    private void showForm(String title, Form f, Save save) {
        AlertDialog dialog = new AppDialog(this).setTitle(title).setView(f.view())
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String err = f.validate();
            if (err != null) {
                toast(err);
                return;
            }
            call(() -> {
                @SuppressWarnings("unchecked") Result<Object> r = (Result<Object>) save.run();
                return r;
            }, ok -> {
                dialog.dismiss();
                loadMine();
            });
        }));
        dialog.show();
    }
}
