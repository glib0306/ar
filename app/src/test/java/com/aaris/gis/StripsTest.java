package com.aaris.gis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class StripsTest {
    private static List<double[]> square(double size) {
        return Arrays.asList(new double[]{0, 0}, new double[]{size, 0}, new double[]{size, size}, new double[]{0, size});
    }

    @Test
    public void rowsAndPlantsInASquare() {
        List<Strips.Segment> rows = Strips.lines(square(10), 1.0, 0);
        assertEquals(10, rows.size());
        assertEquals(100, Strips.totalLength(rows), 1e-6);
        assertEquals(200, Strips.plantCount(rows, 0.5));
        assertEquals(0.5, rows.get(0).z1, 1e-9);   // first row half a spacing in
    }

    @Test
    public void rotatedRowsCoverTheSameArea() {
        // Rows at 45° across a 10 m square: total row length × spacing ≈ area.
        List<Strips.Segment> rows = Strips.lines(square(10), 0.5, Math.PI / 4);
        assertEquals(100, Strips.totalLength(rows) * 0.5, 2.0);
    }

    @Test
    public void concaveFieldGivesTwoPiecesPerLine() {
        // A U shape: 0..30 wide, 0..20 deep, with a 10 m wide notch from z = 10 to 20 in the middle.
        List<double[]> u = Arrays.asList(new double[]{0, 0}, new double[]{30, 0}, new double[]{30, 20},
                new double[]{20, 20}, new double[]{20, 10}, new double[]{10, 10}, new double[]{10, 20}, new double[]{0, 20});
        List<Strips.Segment> rows = Strips.lines(u, 2.0, 0);
        long lower = rows.stream().filter(r -> r.z1 < 10).count();
        long upper = rows.stream().filter(r -> r.z1 > 10).count();
        assertEquals(5, lower);
        assertEquals(10, upper);   // 5 lines, 2 pieces each
        assertEquals(30 * 10 + 20 * 10, Strips.totalLength(rows) * 2, 1e-6);
    }

    @Test
    public void serpentineAlternatesDirection() {
        List<Strips.Segment> lanes = Strips.lines(square(10), 5.0, 0);
        List<double[]> route = Strips.serpentine(lanes);
        assertEquals(4, route.size());
        assertEquals(0, route.get(0)[0], 1e-9);
        assertEquals(10, route.get(1)[0], 1e-9);
        assertEquals(10, route.get(2)[0], 1e-9);   // second lane starts where the first ended
        assertEquals(0, route.get(3)[0], 1e-9);
        assertEquals(10 + 5 + 10, Strips.routeLength(route), 1e-9);
    }

    @Test
    public void flightRouteOverARealField() {
        // About 100 m (east-west) × 50 m near Nairobi; 10 m swath → lanes along the long side.
        double lat = -1.28;
        double lon = 36.82;
        double dLat = 50 / 110_540.0;
        double dLon = 100 / (111_320 * Math.cos(Math.toRadians(lat)));
        List<double[]> ring = Arrays.asList(new double[]{lat, lon}, new double[]{lat, lon + dLon},
                new double[]{lat + dLat, lon + dLon}, new double[]{lat + dLat, lon});
        FlightRoute r = FlightRoute.plan(ring, 10);
        assertEquals(5, r.lanes);
        assertEquals(500, r.laneM, 1.0);
        assertEquals(500 + 4 * 10, r.lengthM, 1.0);
        assertEquals(10, r.waypoints.size());
        assertEquals((540 / 5.0 + 4 * 6) / 60.0, r.minutes(5, 6), 0.01);
    }

    @Test
    public void longestEdgeAndLocalFrame() {
        List<double[]> rect = Arrays.asList(new double[]{0, 0}, new double[]{0, 40}, new double[]{10, 40}, new double[]{10, 0});
        assertEquals(Math.PI / 2, Math.abs(Strips.longestEdgeAngle(rect)), 1e-9);
        LocalFrame f = new LocalFrame(-1.28, 36.82);
        double[] p = f.toLocal(-1.279, 36.821);
        assertTrue(p[0] > 110 && p[0] < 112);     // 0.001° of longitude near the equator ≈ 111 m east
        assertTrue(p[1] < -110 && p[1] > -111);   // north is -z
        double[] back = f.toLatLon(p[0], p[1]);
        assertEquals(-1.279, back[0], 1e-9);
        assertEquals(36.821, back[1], 1e-9);
    }
}
