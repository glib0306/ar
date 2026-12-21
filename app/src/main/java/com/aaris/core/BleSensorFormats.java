package com.aaris.core;

import java.util.Locale;

/**
 * Reads climate values that Bluetooth LE sensors broadcast in their advertisements, so no pairing
 * or connection is needed (SRS FR-007). Supported open formats:
 * <ul>
 *   <li>BTHome v2, unencrypted (service data UUID 0xFCD2): Shelly BLU H&T and many DIY and
 *       custom-firmware sensors.</li>
 *   <li>pvvx custom format (service data 0x181A, 15 bytes) and ATC1441 format (0x181A, 13 bytes):
 *       the open firmware for common LCD thermometers.</li>
 * </ul>
 * Encrypted BTHome packets and vendor formats are reported as not readable. Pure Java.
 */
public final class BleSensorFormats {
    public static final int UUID_BTHOME = 0xFCD2;
    public static final int UUID_ENV_SENSING = 0x181A;

    private BleSensorFormats() {
    }

    /** Decoded values; any may be null. */
    public static final class Reading {
        public String format;
        public Double tempC;
        public Double humidityPct;
        public Double pressureHpa;
        public Double lightLux;
        public Double co2Ppm;
        public Double moisturePct;
        /** Electrical conductivity in µS/cm. */
        public Double conductivityUs;
        public Integer batteryPct;

        public boolean hasClimate() {
            return tempC != null || humidityPct != null || co2Ppm != null || lightLux != null || moisturePct != null
                    || conductivityUs != null || pressureHpa != null;
        }

        public String summary() {
            StringBuilder sb = new StringBuilder();
            add(sb, tempC, "%.1f °C");
            add(sb, humidityPct, "%.0f %% RH");
            add(sb, co2Ppm, "%.0f ppm CO₂");
            add(sb, lightLux, "%.0f lx");
            add(sb, moisturePct, "%.0f %% soil moisture");
            add(sb, conductivityUs, "%.0f µS/cm");
            add(sb, pressureHpa, "%.1f hPa");
            if (batteryPct != null) {
                add(sb, (double) batteryPct, "battery %.0f %%");
            }
            return sb.length() == 0 ? "no climate values" : sb.toString();
        }

        private static void add(StringBuilder sb, Double v, String fmt) {
            if (v != null) {
                if (sb.length() > 0) {
                    sb.append(" · ");
                }
                sb.append(String.format(Locale.US, fmt, v));
            }
        }
    }

    /**
     * Parses one service-data entry of an advertisement. Returns null when the format is not
     * known, and a Reading with format "BTHome (encrypted)" and no values for encrypted packets.
     */
    public static Reading parse(int uuid16, byte[] data) {
        if (data == null) {
            return null;
        }
        if (uuid16 == UUID_BTHOME) {
            return bthome(data);
        }
        if (uuid16 == UUID_ENV_SENSING) {
            if (data.length == 15 || data.length == 16) {
                return pvvx(data);
            }
            if (data.length == 13) {
                return atc(data);
            }
        }
        return null;
    }

    private static int u8(byte[] d, int i) {
        return d[i] & 0xFF;
    }

    private static int u16le(byte[] d, int i) {
        return u8(d, i) | u8(d, i + 1) << 8;
    }

    private static int s16le(byte[] d, int i) {
        return (short) u16le(d, i);
    }

    private static int u24le(byte[] d, int i) {
        return u16le(d, i) | u8(d, i + 2) << 16;
    }

    /** pvvx: MAC[6] reversed, temp sint16 0.01 °C, humidity uint16 0.01 %, battery mV uint16, battery %, counter, flags. */
    private static Reading pvvx(byte[] d) {
        Reading r = new Reading();
        r.format = "pvvx";
        r.tempC = s16le(d, 6) / 100.0;
        r.humidityPct = u16le(d, 8) / 100.0;
        r.batteryPct = u8(d, 12);
        return sane(r);
    }

    /** ATC1441: MAC[6], temp sint16 big-endian 0.1 °C, humidity %, battery %, battery mV, counter. */
    private static Reading atc(byte[] d) {
        Reading r = new Reading();
        r.format = "ATC";
        r.tempC = (short) (u8(d, 6) << 8 | u8(d, 7)) / 10.0;
        r.humidityPct = (double) u8(d, 8);
        r.batteryPct = u8(d, 9);
        return sane(r);
    }

    /** BTHome v2: info byte (bit 0 encrypted, bits 5-7 version 2), then object id + value pairs in id order. */
    private static Reading bthome(byte[] d) {
        if (d.length < 1 || (u8(d, 0) >> 5) != 2) {
            return null;
        }
        Reading r = new Reading();
        if ((u8(d, 0) & 1) != 0) {
            r.format = "BTHome (encrypted)";
            return r;
        }
        r.format = "BTHome";
        int i = 1;
        while (i < d.length) {
            int id = u8(d, i++);
            int len = objectLength(id);
            if (len < 0 || i + len > d.length) {
                break;   // unknown object: its size is unknown, so the rest cannot be read
            }
            switch (id) {
                case 0x01:
                    r.batteryPct = u8(d, i);
                    break;
                case 0x02:
                    r.tempC = s16le(d, i) / 100.0;
                    break;
                case 0x45:
                    r.tempC = s16le(d, i) / 10.0;
                    break;
                case 0x03:
                    r.humidityPct = u16le(d, i) / 100.0;
                    break;
                case 0x2E:
                    r.humidityPct = (double) u8(d, i);
                    break;
                case 0x04:
                    r.pressureHpa = u24le(d, i) / 100.0;
                    break;
                case 0x05:
                    r.lightLux = u24le(d, i) / 100.0;
                    break;
                case 0x12:
                    r.co2Ppm = (double) u16le(d, i);
                    break;
                case 0x14:
                    r.moisturePct = u16le(d, i) / 100.0;
                    break;
                case 0x2F:
                    r.moisturePct = (double) u8(d, i);
                    break;
                case 0x56:
                    r.conductivityUs = (double) u16le(d, i);
                    break;
                default:
                    break;
            }
            i += len;
        }
        return sane(r);
    }

    /** Byte length of a BTHome v2 object, or -1 if not known here. */
    static int objectLength(int id) {
        if (id >= 0x15 && id <= 0x2D) {
            return 1;   // binary sensors
        }
        switch (id) {
            case 0x00: case 0x01: case 0x09: case 0x0F: case 0x10: case 0x11: case 0x2E: case 0x2F: case 0x3A:
                return 1;
            case 0x02: case 0x03: case 0x06: case 0x07: case 0x08: case 0x0C: case 0x0D: case 0x0E: case 0x12:
            case 0x13: case 0x14: case 0x3C: case 0x3D: case 0x3F: case 0x40: case 0x41: case 0x43: case 0x44:
            case 0x45: case 0x47: case 0x48: case 0x49: case 0x4A: case 0x51: case 0x52: case 0x56:
                return 2;
            case 0x04: case 0x05: case 0x0A: case 0x0B: case 0x42: case 0x4B:
                return 3;
            case 0x3E: case 0x4C: case 0x4D: case 0x4E: case 0x4F: case 0x50:
                return 4;
            default:
                return -1;
        }
    }

    /** Drops values outside what any climate sensor reports (a sign of another format on the same UUID). */
    private static Reading sane(Reading r) {
        if (r.tempC != null && (r.tempC < -50 || r.tempC > 100)) {
            r.tempC = null;
        }
        if (r.humidityPct != null && (r.humidityPct < 0 || r.humidityPct > 100)) {
            r.humidityPct = null;
        }
        if (r.moisturePct != null && (r.moisturePct < 0 || r.moisturePct > 100)) {
            r.moisturePct = null;
        }
        if (r.batteryPct != null && (r.batteryPct < 0 || r.batteryPct > 100)) {
            r.batteryPct = null;
        }
        return r;
    }
}
