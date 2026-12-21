package com.aaris;

import static org.junit.Assert.assertEquals;

import com.aaris.gis.GeoUtils;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class GeoUtilsTest {
    /** Builds a north-aligned square of the given side (m) at a latitude. */
    private static List<double[]> square(double lat, double lon, double side) {
        double dLat = Math.toDegrees(side / GeoUtils.EARTH_RADIUS_M);
        double dLon = dLat / Math.cos(Math.toRadians(lat + dLat / 2));
        return new ArrayList<>(Arrays.asList(
                new double[]{lat, lon}, new double[]{lat, lon + dLon},
                new double[]{lat + dLat, lon + dLon}, new double[]{lat + dLat, lon}));
    }

    @Test
    public void hundredMetreSquareIsOneHectare() {
        for (double lat : new double[]{0, 45, -33.9, 60}) {
            List<double[]> sq = square(lat, 10, 100);
            assertEquals("lat " + lat, 10_000, GeoUtils.areaM2(sq), 25);
            assertEquals("lat " + lat, 400, GeoUtils.perimeterM(sq), 1.5);
        }
    }

    @Test
    public void orientationDoesNotChangeArea() {
        List<double[]> sq = square(12, 77, 250);
        double a = GeoUtils.areaM2(sq);
        java.util.Collections.reverse(sq);
        assertEquals(a, GeoUtils.areaM2(sq), 1e-6);
    }

    @Test
    public void oneDegreeCellAtEquator() {
        // R^2 * dLon * (sin(1 deg) - sin(0)) = 12,391.4 km^2
        List<double[]> cell = Arrays.asList(new double[]{0, 0}, new double[]{0, 1}, new double[]{1, 1}, new double[]{1, 0});
        assertEquals(1.23914e10, GeoUtils.areaM2(cell), 1e7);
    }

    @Test
    public void degenerateInputs() {
        assertEquals(0, GeoUtils.areaM2(new ArrayList<>()), 0);
        assertEquals(0, GeoUtils.areaM2(Arrays.asList(new double[]{1, 1}, new double[]{2, 2})), 0);
    }

    @Test
    public void haversineKnownDistance() {
        // One degree of latitude on this sphere: R * pi / 180.
        assertEquals(111_319.5, GeoUtils.distanceM(0, 0, 1, 0), 1);
    }

    @Test
    public void planarShoelace() {
        List<float[]> rect = Arrays.asList(new float[]{0, 0}, new float[]{4, 0}, new float[]{4, 2.5f}, new float[]{0, 2.5f});
        assertEquals(10, GeoUtils.planarAreaM2(rect), 1e-6);
    }

    @Test
    public void pointInField() {
        java.util.List<double[]> tri = java.util.Arrays.asList(
                new double[]{51.98, 5.66}, new double[]{51.98, 5.67}, new double[]{51.99, 5.665});
        org.junit.Assert.assertTrue(GeoUtils.contains(tri, 51.982, 5.665));
        org.junit.Assert.assertFalse(GeoUtils.contains(tri, 51.989, 5.661));
        org.junit.Assert.assertFalse(GeoUtils.contains(tri, 51.97, 5.665));
    }
}
