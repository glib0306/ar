package com.aaris.gis;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the GeoPackage geometry encoding (OGC 12-128r18, section 2.1.3): a "GP" header with
 * the SRS id and an optional envelope, followed by ISO WKB. Keeps polygon outer rings and
 * points; lines are read past. Coordinates stay in the layer's own units as {x, y}.
 */
public final class GpkgGeometry {
    /** Refuse absurd counts in damaged blobs instead of exhausting memory. */
    public static final int MAX_PARTS = 100_000;

    public final int srsId;
    public final List<List<double[]>> polygons = new ArrayList<>();
    public final List<double[]> points = new ArrayList<>();

    private GpkgGeometry(int srsId) {
        this.srsId = srsId;
    }

    public static GpkgGeometry parse(byte[] blob) {
        if (blob == null || blob.length < 8 || blob[0] != 'G' || blob[1] != 'P') {
            throw new IllegalArgumentException("Not a GeoPackage geometry");
        }
        int flags = blob[3] & 0xFF;
        ByteBuffer b = ByteBuffer.wrap(blob);
        b.order((flags & 1) == 1 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        b.position(4);
        GpkgGeometry g = new GpkgGeometry(b.getInt());
        int envelope = (flags >> 1) & 7;
        int envelopeDoubles;
        switch (envelope) {
            case 0:
                envelopeDoubles = 0;
                break;
            case 1:
                envelopeDoubles = 4;
                break;
            case 2:
            case 3:
                envelopeDoubles = 6;
                break;
            case 4:
                envelopeDoubles = 8;
                break;
            default:
                throw new IllegalArgumentException("Invalid envelope code " + envelope);
        }
        b.position(8 + envelopeDoubles * 8);
        boolean empty = (flags & 0x10) != 0;
        if (!empty && b.hasRemaining()) {
            g.readWkb(b);
        }
        return g;
    }

    private void readWkb(ByteBuffer b) {
        b.order(b.get() == 1 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        long raw = b.getInt() & 0xFFFFFFFFL;
        boolean z = (raw & 0x80000000L) != 0;
        boolean m = (raw & 0x40000000L) != 0;
        int type = (int) (raw & 0x0FFFFFFFL);
        int dims = type / 1000;
        type %= 1000;
        if (dims == 1 || dims == 3) {
            z = true;
        }
        if (dims == 2 || dims == 3) {
            m = true;
        }
        int ordinates = 2 + (z ? 1 : 0) + (m ? 1 : 0);
        switch (type) {
            case 1:
                double[] p = readPoint(b, ordinates);
                if (!Double.isNaN(p[0]) && !Double.isNaN(p[1])) {
                    points.add(p);
                }
                break;
            case 2:
                readPoints(b, ordinates);
                break;
            case 3:
                readPolygon(b, ordinates);
                break;
            case 4:
            case 5:
            case 6:
            case 7:
                int parts = count(b, 5);
                for (int i = 0; i < parts; i++) {
                    readWkb(b);
                }
                break;
            default:
                throw new IllegalArgumentException("Unsupported geometry type " + type);
        }
    }

    private void readPolygon(ByteBuffer b, int ordinates) {
        int rings = count(b, 4);
        for (int i = 0; i < rings; i++) {
            List<double[]> ring = readPoints(b, ordinates);
            if (i == 0) {
                if (ring.size() > 1) {
                    double[] first = ring.get(0);
                    double[] last = ring.get(ring.size() - 1);
                    if (first[0] == last[0] && first[1] == last[1]) {
                        ring.remove(ring.size() - 1);
                    }
                }
                if (ring.size() >= 3) {
                    polygons.add(ring);
                }
            }
        }
    }

    private static List<double[]> readPoints(ByteBuffer b, int ordinates) {
        int n = count(b, ordinates * 8);
        List<double[]> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            out.add(readPoint(b, ordinates));
        }
        return out;
    }

    private static double[] readPoint(ByteBuffer b, int ordinates) {
        double x = b.getDouble();
        double y = b.getDouble();
        for (int k = 2; k < ordinates; k++) {
            b.getDouble();
        }
        return new double[]{x, y};
    }

    /** Reads an element count and checks that that many elements of minBytes each could fit. */
    private static int count(ByteBuffer b, int minBytes) {
        long n = b.getInt() & 0xFFFFFFFFL;
        if (n > MAX_PARTS || n * minBytes > b.remaining()) {
            throw new IllegalArgumentException("Geometry is damaged or too large");
        }
        return (int) n;
    }
}
