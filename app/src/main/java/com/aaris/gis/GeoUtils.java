package com.aaris.gis;

import java.util.List;

/**
 * Geodesic helpers on a spherical Earth (WGS84 equatorial radius). Area error for fields of
 * a few km is well below phone GPS error, which is the real accuracy limit (FR-006).
 * Points are double[]{latitude, longitude} in degrees.
 */
public final class GeoUtils {
    public static final double EARTH_RADIUS_M = 6378137.0;
    public static final double M2_PER_HECTARE = 10_000.0;

    private GeoUtils() {
    }

    public static double distanceM(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1);
        double p2 = Math.toRadians(lat2);
        double dp = p2 - p1;
        double dl = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * EARTH_RADIUS_M * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** Perimeter of the closed ring. */
    public static double perimeterM(List<double[]> ring) {
        int n = ring.size();
        if (n < 2) {
            return 0;
        }
        double total = 0;
        for (int i = 0; i < n; i++) {
            double[] a = ring.get(i);
            double[] b = ring.get((i + 1) % n);
            if (n == 2 && i == 1) {
                break;
            }
            total += distanceM(a[0], a[1], b[0], b[1]);
        }
        return total;
    }

    /**
     * Area of a simple polygon on the sphere (Chamberlain and Duquette, 2007, JPL).
     * The ring may be clockwise or counter-clockwise and must not repeat its first point.
     */
    public static double areaM2(List<double[]> ring) {
        int n = ring.size();
        if (n < 3) {
            return 0;
        }
        double total = 0;
        for (int i = 0; i < n; i++) {
            double[] p1 = ring.get(i);
            double[] p2 = ring.get((i + 1) % n);
            total += Math.toRadians(normalizeLon(p2[1] - p1[1]))
                    * (2 + Math.sin(Math.toRadians(p1[0])) + Math.sin(Math.toRadians(p2[0])));
        }
        return Math.abs(total * EARTH_RADIUS_M * EARTH_RADIUS_M / 2.0);
    }

    /** Shoelace area for local planar points {x, z} in metres, such as AR anchors. */
    public static double planarAreaM2(List<float[]> xz) {
        int n = xz.size();
        if (n < 3) {
            return 0;
        }
        double sum = 0;
        for (int i = 0; i < n; i++) {
            float[] a = xz.get(i);
            float[] b = xz.get((i + 1) % n);
            sum += (double) a[0] * b[1] - (double) b[0] * a[1];
        }
        return Math.abs(sum) / 2.0;
    }

    /**
     * Whether a point lies inside a ring of {lat, lon} points (ray casting on the plate carrée,
     * accurate for farm-sized polygons that do not cross the antimeridian).
     */
    public static boolean contains(List<double[]> ring, double lat, double lon) {
        boolean in = false;
        for (int i = 0, j = ring.size() - 1; i < ring.size(); j = i++) {
            double[] a = ring.get(i);
            double[] b = ring.get(j);
            if ((a[0] > lat) != (b[0] > lat) && lon < (b[1] - a[1]) * (lat - a[0]) / (b[0] - a[0]) + a[1]) {
                in = !in;
            }
        }
        return in;
    }

    private static double normalizeLon(double d) {
        while (d > 180) {
            d -= 360;
        }
        while (d < -180) {
            d += 360;
        }
        return d;
    }

    public static boolean isValidLatLon(double lat, double lon) {
        return !Double.isNaN(lat) && !Double.isNaN(lon) && lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }

    public static String formatArea(double m2) {
        if (m2 >= M2_PER_HECTARE) {
            return String.format(java.util.Locale.US, "%.2f ha (%.0f m²)", m2 / M2_PER_HECTARE, m2);
        }
        return String.format(java.util.Locale.US, "%.1f m²", m2);
    }

    /**
     * {lat, lon} of the field's centre of area, or, for shapes such as an L whose centre lies
     * outside them, the middle of the longest east-west line across the field.
     */
    public static double[] insidePoint(List<double[]> ring) {
        LocalFrame fr = LocalFrame.around(ring);
        List<double[]> xz = fr.toLocal(ring);
        double a = 0;
        double cx = 0;
        double cz = 0;
        for (int i = 0; i < xz.size(); i++) {
            double[] p = xz.get(i);
            double[] q = xz.get((i + 1) % xz.size());
            double cross = p[0] * q[1] - q[0] * p[1];
            a += cross;
            cx += (p[0] + q[0]) * cross;
            cz += (p[1] + q[1]) * cross;
        }
        if (Math.abs(a) > 1e-9) {
            double[] c = fr.toLatLon(cx / (3 * a), cz / (3 * a));
            if (contains(ring, c[0], c[1])) {
                return c;
            }
        }
        double minZ = Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (double[] p : xz) {
            minZ = Math.min(minZ, p[1]);
            maxZ = Math.max(maxZ, p[1]);
        }
        try {
            Strips.Segment best = null;
            for (Strips.Segment s : Strips.lines(xz, Math.max(0.5, (maxZ - minZ) / 20), 0)) {
                if (best == null || s.length() > best.length()) {
                    best = s;
                }
            }
            if (best != null) {
                return fr.toLatLon((best.x1 + best.x2) / 2, (best.z1 + best.z2) / 2);
            }
        } catch (IllegalArgumentException ignored) {
            // degenerate ring: use the average of the corners
        }
        return new double[]{fr.lat0, fr.lon0};
    }
}
