package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.aaris.core.QrCodes;
import com.google.zxing.common.BitMatrix;

import org.junit.Test;

public class QrCodesTest {
    @Test
    public void labelRoundTripsThroughThePixels() {
        String text = QrCodes.payload(QrCodes.ANIMAL, "C-102 Ñandú");
        BitMatrix m = QrCodes.encode(text, 300);
        int[] px = new int[m.getWidth() * m.getHeight()];
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                px[y * m.getWidth() + x] = m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
            }
        }
        assertEquals(text, QrCodes.decodeArgb(px, m.getWidth(), m.getHeight()));

        byte[] luma = new byte[px.length];
        for (int i = 0; i < px.length; i++) {
            luma[i] = (byte) (px[i] == 0xFF000000 ? 20 : 235);
        }
        assertEquals(text, QrCodes.decodeLuma(luma, m.getWidth(), m.getWidth(), m.getHeight()));
    }

    @Test
    public void invertedLabelIsReadToo() {
        BitMatrix m = QrCodes.encode("COW-7", 200);
        int[] px = new int[m.getWidth() * m.getHeight()];
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                px[y * m.getWidth() + x] = m.get(x, y) ? 0xFFFFFFFF : 0xFF000000;
            }
        }
        assertEquals("COW-7", QrCodes.decodeArgb(px, m.getWidth(), m.getHeight()));
    }

    @Test
    public void blankImageHasNoCode() {
        int[] px = new int[100 * 100];
        java.util.Arrays.fill(px, 0xFFFFFFFF);
        assertNull(QrCodes.decodeArgb(px, 100, 100));
    }

    @Test
    public void parsesOwnAndForeignCodes() {
        QrCodes.Parsed own = QrCodes.parse(" aaris:animal:C:12 ");
        assertEquals("ANIMAL", own.kind);
        assertEquals("C:12", own.id);
        QrCodes.Parsed plain = QrCodes.parse("UK123456700042");
        assertNull(plain.kind);
        assertEquals("UK123456700042", plain.id);
        assertNull(QrCodes.parse("  "));
        assertNull(QrCodes.parse("AARIS:ANIMAL:").kind);
    }
}
