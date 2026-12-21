package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.aaris.core.BleSensorFormats;
import com.aaris.core.BleSensorFormats.Reading;

import org.junit.Test;

public class BleSensorFormatsTest {
    private static byte[] hex(String s) {
        s = s.replace(" ", "");
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) {
            b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        }
        return b;
    }

    @Test
    public void bthomeTemperatureAndHumidity() {
        // Info 0x40 (v2, not encrypted); packet id 9; battery 97 %; temperature 0x0CA4 = 3236 × 0.01 = 32.36 °C; humidity 0x1388 = 50.00 %.
        Reading r = BleSensorFormats.parse(0xFCD2, hex("40 00 09 01 61 02 A4 0C 03 88 13"));
        assertEquals("BTHome", r.format);
        assertEquals(32.36, r.tempC, 1e-9);
        assertEquals(50.0, r.humidityPct, 1e-9);
        assertEquals(Integer.valueOf(97), r.batteryPct);
        assertTrue(r.hasClimate());
    }

    @Test
    public void bthomeNegativeTemperatureCo2AndLight() {
        // -5.5 °C as sint16 0.01 = -550 = 0xFDDA; illuminance 1234.56 lx = 123456 = 0x01E240; CO2 812 ppm = 0x032C.
        Reading r = BleSensorFormats.parse(0xFCD2, hex("40 02 DA FD 05 40 E2 01 12 2C 03"));
        assertEquals(-5.5, r.tempC, 1e-9);
        assertEquals(1234.56, r.lightLux, 1e-9);
        assertEquals(812.0, r.co2Ppm, 1e-9);
    }

    @Test
    public void bthomeStopsAtUnknownObjectButKeepsEarlierValues() {
        Reading r = BleSensorFormats.parse(0xFCD2, hex("40 02 E8 03 F0 01 02 03 03 10 27"));
        assertEquals(10.0, r.tempC, 1e-9);
        assertNull(r.humidityPct);
    }

    @Test
    public void encryptedBthomeIsRecognisedButNotRead() {
        Reading r = BleSensorFormats.parse(0xFCD2, hex("41 A4 72 66 C9 5F 73 00 11 22 33 78 23 72 14"));
        assertEquals("BTHome (encrypted)", r.format);
        assertFalse(r.hasClimate());
    }

    @Test
    public void pvvxFormat() {
        // MAC reversed, 21.37 °C = 2137 = 0x0859, 48.50 % = 4850 = 0x12F2, 2980 mV = 0x0BA4, 88 %, counter 5, flags 0.
        Reading r = BleSensorFormats.parse(0x181A, hex("11 22 33 38 C1 A4 59 08 F2 12 A4 0B 58 05 00"));
        assertEquals("pvvx", r.format);
        assertEquals(21.37, r.tempC, 1e-9);
        assertEquals(48.5, r.humidityPct, 1e-9);
        assertEquals(Integer.valueOf(88), r.batteryPct);
    }

    @Test
    public void atcFormat() {
        // MAC, -1.2 °C = -12 = 0xFFF4 big-endian, 63 %, 75 %, 2900 mV, counter.
        Reading r = BleSensorFormats.parse(0x181A, hex("A4 C1 38 33 22 11 FF F4 3F 4B 0B 54 07"));
        assertEquals("ATC", r.format);
        assertEquals(-1.2, r.tempC, 1e-9);
        assertEquals(63.0, r.humidityPct, 1e-9);
        assertEquals(Integer.valueOf(75), r.batteryPct);
    }

    @Test
    public void unknownServiceOrShortDataIsIgnored() {
        assertNull(BleSensorFormats.parse(0xFE95, hex("30 58 5B 05 01")));
        assertNull(BleSensorFormats.parse(0x181A, hex("01 02 03")));
        assertNull(BleSensorFormats.parse(0xFCD2, hex("20 02 00 00")));
    }
}
