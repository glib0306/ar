package com.aaris.gis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parallel lines clipped to a field: crop rows (planting layouts) and drone flight lanes.
 * Works in local metres (x east, z south, as {@link LocalFrame} gives them).
 */
public final class Strips {
    /** One piece of a line inside the field, from (x1, z1) to (x2, z2). */
    public static final class Segment {
        public final double x1;
        public final double z1;
        public final double x2;
        public final double z2;
        /** Index of the line this piece belongs to, counted across the field. */
        public final int line;

        Segment(double x1, double z1, double x2, double z2, int line) {
            this.x1 = x1;
            this.z1 = z1;
            this.x2 = x2;
            this.z2 = z2;
            this.line = line;
        }

        public double length() {
            return Math.hypot(x2 - x1, z2 - z1);
        }
    }

    private Strips() {
    }

    /** Direction (radians, in the x-z plane) of the polygon's longest edge: rows usually run along it. */
    public static double longestEdgeAngle(List<double[]> poly) {
        double best = -1;
        double angle = 0;
        for (int i = 0; i < poly.size(); i++) {
            double[] a = poly.get(i);
            double[] b = poly.get((i + 1) % poly.size());
            double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (len > best) {
                best = len;
                angle = Math.atan2(b[1] - a[1], b[0] - a[0]);
            }
        }
        return angle;
    }

    /**
     * Lines at {@code spacing} metres running at {@code angle}, the first half a spacing in from the
     * edge, clipped to the polygon (points as {x, z}). Concave fields give several pieces per line.
     */
    public static List<Segment> lines(List<double[]> poly, double spacing, double angle) {
        List<Segment> out = new ArrayList<>();
        if (poly.size() < 3 || !(spacing > 0)) {
            return out;
        }
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        // Rotate so the lines are horizontal: u along the line, v across it.
        int n = poly.size();
        double[] u = new double[n];
        double[] v = new double[n];
        double vMin = Double.MAX_VALUE;
        double vMax = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double[] p = poly.get(i);
            u[i] = p[0] * c + p[1] * s;
            v[i] = -p[0] * s + p[1] * c;
            vMin = Math.min(vMin, v[i]);
            vMax = Math.max(vMax, v[i]);
        }
        if ((vMax - vMin) / spacing > 100_000) {
            throw new IllegalArgumentException("Too many lines for this field; check the spacing.");
        }
        int line = 0;
        for (double y = vMin + spacing / 2; y < vMax; y += spacing, line++) {
            List<Double> xs = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                double v1 = v[i];
                double v2 = v[j];
                if ((v1 <= y && v2 > y) || (v2 <= y && v1 > y)) {   // half-open: shared vertices count once
                    xs.add(u[i] + (y - v1) / (v2 - v1) * (u[j] - u[i]));
                }
            }
            Collections.sort(xs);
            for (int k = 0; k + 1 < xs.size(); k += 2) {
                double a = xs.get(k);
                double b = xs.get(k + 1);
                if (b - a < 1e-6) {
                    continue;
                }
                out.add(new Segment(a * c - y * s, a * s + y * c, b * c - y * s, b * s + y * c, line));
            }
        }
        return out;
    }

    /** Plant positions along the pieces, {@code spacing} apart and half a spacing in from each end. */
    public static long plantCount(List<Segment> rows, double spacing) {
        long count = 0;
        for (Segment r : rows) {
            count += (long) Math.floor(r.length() / spacing);
        }
        return count;
    }

    /** Total length of the pieces in metres. */
    public static double totalLength(List<Segment> rows) {
        double sum = 0;
        for (Segment r : rows) {
            sum += r.length();
        }
        return sum;
    }

    /**
     * A back-and-forth (boustrophedon) route over the lanes: each lane flown in turn, alternating
     * direction, as a list of {x, z} waypoints. Pieces of the same lane are flown in order.
     */
    public static List<double[]> serpentine(List<Segment> lanes) {
        List<double[]> route = new ArrayList<>();
        boolean forward = true;
        int i = 0;
        while (i < lanes.size()) {
            int line = lanes.get(i).line;
            List<Segment> same = new ArrayList<>();
            while (i < lanes.size() && lanes.get(i).line == line) {
                same.add(lanes.get(i++));
            }
            if (!forward) {
                Collections.reverse(same);
            }
            for (Segment sg : same) {
                if (forward) {
                    route.add(new double[]{sg.x1, sg.z1});
                    route.add(new double[]{sg.x2, sg.z2});
                } else {
                    route.add(new double[]{sg.x2, sg.z2});
                    route.add(new double[]{sg.x1, sg.z1});
                }
            }
            forward = !forward;
        }
        return route;
    }

    /** Length of a route through the waypoints, in metres. */
    public static double routeLength(List<double[]> route) {
        double sum = 0;
        for (int i = 1; i < route.size(); i++) {
            sum += Math.hypot(route.get(i)[0] - route.get(i - 1)[0], route.get(i)[1] - route.get(i - 1)[1]);
        }
        return sum;
    }
}
