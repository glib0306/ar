package com.aaris.core;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.NotFoundException;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * QR identification labels (SRS M06 "Support QR identification"). Labels made by AARIS carry
 * "AARIS:KIND:ID", for example "AARIS:ANIMAL:C-102". A QR code from elsewhere (for example a
 * printed ear tag that only holds the tag number) is read as a plain ID. Pure Java, no Android.
 */
public final class QrCodes {
    public static final String PREFIX = "AARIS:";
    public static final String ANIMAL = "ANIMAL";
    public static final String MACHINE = "MACHINE";

    private QrCodes() {
    }

    /** What a scanned code names: kind is null when the code was not made by AARIS. */
    public static final class Parsed {
        public final String kind;
        public final String id;

        Parsed(String kind, String id) {
            this.kind = kind;
            this.id = id;
        }
    }

    public static String payload(String kind, String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("A label needs an ID.");
        }
        return PREFIX + kind.toUpperCase(Locale.ROOT) + ":" + id.trim();
    }

    /** Returns null for empty text. */
    public static Parsed parse(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String t = text.trim();
        if (t.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            int colon = t.indexOf(':', PREFIX.length());
            if (colon > PREFIX.length() && colon < t.length() - 1) {
                return new Parsed(t.substring(PREFIX.length(), colon).toUpperCase(Locale.ROOT), t.substring(colon + 1).trim());
            }
        }
        return new Parsed(null, t);
    }

    /** Square QR matrix with a quiet zone of 2 modules; error correction M (15 %) survives dirt and scratches. */
    public static BitMatrix encode(String text, int sizePx) {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 2);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        try {
            return new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints);
        } catch (WriterException e) {
            throw new IllegalArgumentException("Text too long for a QR label.", e);
        }
    }

    /** Decodes the luminance (Y) plane of a camera frame; null when no QR code is found. */
    public static String decodeLuma(byte[] y, int rowStride, int width, int height) {
        return decode(new PlanarYUVLuminanceSource(y, rowStride, height, 0, 0, width, height, false));
    }

    /** Decodes ARGB pixels (for example a photo); null when no QR code is found. */
    public static String decodeArgb(int[] pixels, int width, int height) {
        return decode(new RGBLuminanceSource(width, height, pixels));
    }

    private static String decode(LuminanceSource source) {
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.CHARACTER_SET, "UTF-8");
        QRCodeReader reader = new QRCodeReader();
        for (LuminanceSource s : new LuminanceSource[]{source, source.invert()}) {
            try {
                return reader.decode(new BinaryBitmap(new HybridBinarizer(s)), hints).getText();
            } catch (NotFoundException e) {
                reader.reset();
            } catch (ReaderException e) {
                reader.reset();
            }
        }
        // A clean digital image (screenshot, saved label) with nothing but the code: read it module by module.
        hints.put(DecodeHintType.PURE_BARCODE, Boolean.TRUE);
        try {
            return reader.decode(new BinaryBitmap(new HybridBinarizer(source)), hints).getText();
        } catch (ReaderException e) {
            return null;
        }
    }
}
