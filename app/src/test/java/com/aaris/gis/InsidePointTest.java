package com.aaris.gis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class InsidePointTest {
    @Test
    public void squareGivesItsCentre() {
        List<double[]> sq = Arrays.asList(new double[]{-1.000, 36.000}, new double[]{-1.000, 36.001},
                new double[]{-1.001, 36.001}, new double[]{-1.001, 36.000});
        double[] c = GeoUtils.insidePoint(sq);
        assertEquals(-1.0005, c[0], 1e-7);
        assertEquals(36.0005, c[1], 1e-7);
    }

    @Test
    public void lShapeGivesAPointWellInside() {
        // The L field used on the emulator: the corner average lies 2 m from the inner corner.
        List<double[]> l = Arrays.asList(new double[]{-1.27995, 36.82000}, new double[]{-1.27995, 36.82120},
                new double[]{-1.28060, 36.82120}, new double[]{-1.28060, 36.82060},
                new double[]{-1.28030, 36.82060}, new double[]{-1.28030, 36.82000});
        double[] c = GeoUtils.insidePoint(l);
        assertTrue(GeoUtils.contains(l, c[0], c[1]));
        // At least 10 m from every edge.
        LocalFrame fr = new LocalFrame(c[0], c[1]);
        for (int i = 0; i < l.size(); i++) {
            double[] a = GeoProjector.enu(fr, l.get(i)[0], l.get(i)[1], 0);
            double[] b = GeoProjector.enu(fr, l.get((i + 1) % l.size())[0], l.get((i + 1) % l.size())[1], 0);
            double dx = b[0] - a[0];
            double dy = b[1] - a[1];
            double t = Math.max(0, Math.min(1, -(a[0] * dx + a[1] * dy) / (dx * dx + dy * dy)));
            assertTrue("edge " + i, Math.hypot(a[0] + dx * t, a[1] + dy * t) > 10);
        }
    }
}
