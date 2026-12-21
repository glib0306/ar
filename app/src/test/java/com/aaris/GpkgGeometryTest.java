package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aaris.gis.GpkgGeometry;

import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class GpkgGeometryTest {
    /** GeoPackage header: magic, version 0, flags, srs id, optional XY envelope. */
    private static ByteBuffer header(ByteOrder order, int srs, boolean envelope, int wkbBytes) {
        ByteBuffer b = ByteBuffer.allocate(8 + (envelope ? 32 : 0) + wkbBytes).order(order);
        b.put((byte) 'G').put((byte) 'P').put((byte) 0);
        int flags = (order == ByteOrder.LITTLE_ENDIAN ? 1 : 0) | (envelope ? 1 << 1 : 0);
        b.put((byte) flags).putInt(srs);
        if (envelope) {
            b.putDouble(0).putDouble(1).putDouble(0).putDouble(1);
        }
        return b;
    }

    private static void ring(ByteBuffer b, double[][] pts, boolean z) {
        b.putInt(pts.length);
        for (double[] p : pts) {
            b.putDouble(p[0]).putDouble(p[1]);
            if (z) {
                b.putDouble(123);
            }
        }
    }

    private static final double[][] SQUARE = {{10, 50}, {10.001, 50}, {10.001, 50.001}, {10, 50.001}, {10, 50}};

    @Test
    public void readsAPolygonWithEnvelope() {
        ByteBuffer b = header(ByteOrder.LITTLE_ENDIAN, 4326, true, 1 + 4 + 4 + 4 + 5 * 16);
        b.put((byte) 1).putInt(3).putInt(1);
        ring(b, SQUARE, false);
        GpkgGeometry g = GpkgGeometry.parse(b.array());
        assertEquals(4326, g.srsId);
        assertEquals(1, g.polygons.size());
        // The closing point is dropped, as for GeoJSON imports.
        assertEquals(4, g.polygons.get(0).size());
        assertEquals(10.001, g.polygons.get(0).get(1)[0], 1e-12);
        assertEquals(50.0, g.polygons.get(0).get(1)[1], 1e-12);
    }

    @Test
    public void readsAMultiPolygonWithZAndHoles() {
        // ISO WKB MultiPolygon Z (1006) holding two Polygon Z (1003); the first has a hole.
        int poly1 = 1 + 4 + 4 + (4 + 5 * 24) * 2;
        int poly2 = 1 + 4 + 4 + 4 + 5 * 24;
        ByteBuffer b = header(ByteOrder.BIG_ENDIAN, 3857, false, 1 + 4 + 4 + poly1 + poly2);
        b.put((byte) 0).putInt(1006).putInt(2);
        b.put((byte) 0).putInt(1003).putInt(2);
        ring(b, SQUARE, true);
        ring(b, SQUARE, true);
        b.put((byte) 0).putInt(1003).putInt(1);
        ring(b, SQUARE, true);
        GpkgGeometry g = GpkgGeometry.parse(b.array());
        assertEquals(3857, g.srsId);
        assertEquals("holes are not separate fields", 2, g.polygons.size());
        assertEquals(50.001, g.polygons.get(1).get(2)[1], 1e-12);
    }

    @Test
    public void readsPointsAndSkipsLines() {
        ByteBuffer b = header(ByteOrder.LITTLE_ENDIAN, 4326, false, 1 + 4 + 4 + (1 + 4 + 16) + (1 + 4 + 4 + 2 * 16));
        b.put((byte) 1).putInt(7).putInt(2);
        b.put((byte) 1).putInt(1).putDouble(5).putDouble(6);
        b.put((byte) 1).putInt(2).putInt(2).putDouble(0).putDouble(0).putDouble(1).putDouble(1);
        GpkgGeometry g = GpkgGeometry.parse(b.array());
        assertEquals(1, g.points.size());
        assertEquals(6, g.points.get(0)[1], 0);
        assertTrue(g.polygons.isEmpty());
    }

    @Test
    public void refusesDamagedBlobs() {
        try {
            GpkgGeometry.parse(new byte[]{'X', 'P', 0, 1, 0, 0, 0, 0});
            fail();
        } catch (IllegalArgumentException expected) {
            // not a GeoPackage geometry
        }
        ByteBuffer b = header(ByteOrder.LITTLE_ENDIAN, 4326, false, 1 + 4 + 4 + 4);
        b.put((byte) 1).putInt(3).putInt(1).putInt(1_000_000);
        try {
            GpkgGeometry.parse(b.array());
            fail();
        } catch (IllegalArgumentException expected) {
            // a ring claiming a million points in a few bytes
        }
    }
}
