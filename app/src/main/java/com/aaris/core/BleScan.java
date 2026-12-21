package com.aaris.core;

import android.bluetooth.le.ScanRecord;
import android.os.ParcelUuid;

import java.util.Map;
import java.util.UUID;

/** Reads a climate reading out of a Bluetooth LE advertisement (shared by the sensor screen and the background worker). */
public final class BleScan {
    private static final long BLUETOOTH_BASE_LOW = 0x800000805F9B34FBL;
    private static final long BLUETOOTH_BASE_HIGH_MASK = 0x0000FFFF00000000L;

    private BleScan() {
    }

    /** The 16-bit id of a UUID on the Bluetooth base UUID, or -1 for any other UUID. */
    public static int uuid16(ParcelUuid p) {
        UUID u = p.getUuid();
        if (u.getLeastSignificantBits() != BLUETOOTH_BASE_LOW || (u.getMostSignificantBits() & ~BLUETOOTH_BASE_HIGH_MASK) != 0x1000L) {
            return -1;
        }
        return (int) ((u.getMostSignificantBits() & BLUETOOTH_BASE_HIGH_MASK) >>> 32);
    }

    /** The first readable sensor value set in the record's service data, or null. */
    public static BleSensorFormats.Reading read(ScanRecord rec) {
        if (rec == null || rec.getServiceData() == null) {
            return null;
        }
        for (Map.Entry<ParcelUuid, byte[]> e : rec.getServiceData().entrySet()) {
            int id = uuid16(e.getKey());
            BleSensorFormats.Reading r = id < 0 ? null : BleSensorFormats.parse(id, e.getValue());
            if (r != null) {
                return r;
            }
        }
        return null;
    }
}
