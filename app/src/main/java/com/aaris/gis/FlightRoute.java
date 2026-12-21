package com.aaris.gis;

import java.util.ArrayList;
import java.util.List;

/**
 * Drone flight route over a field (M14): parallel lanes one swath apart along the field's longest
 * side, flown back and forth. Turn paths are straight hops between lane ends; a real flight
 * controller adds its own turn curves and take-off/landing legs.
 */
public final class FlightRoute {
    /** Waypoints as {lat, lon}. */
    public final List<double[]> waypoints;
    /** Same waypoints in metres around the field centre ({x east, z south}). */
    public final List<double[]> local;
    public final int lanes;
    /** Route length in metres, lanes and hops between them. */
    public final double lengthM;
    /** Lane length only (the covered strips), in metres. */
    public final double laneM;

    private FlightRoute(List<double[]> waypoints, List<double[]> local, int lanes, double lengthM, double laneM) {
        this.waypoints = waypoints;
        this.local = local;
        this.lanes = lanes;
        this.lengthM = lengthM;
        this.laneM = laneM;
    }

    /** Plans a route over a boundary ({lat, lon} points) with lanes {@code swathM} apart. */
    public static FlightRoute plan(List<double[]> ringLatLon, double swathM) {
        if (ringLatLon.size() < 3) {
            throw new IllegalArgumentException("The field has no boundary.");
        }
        if (!(swathM > 0)) {
            throw new IllegalArgumentException("Enter the swath (pass width).");
        }
        LocalFrame frame = LocalFrame.around(ringLatLon);
        List<double[]> poly = frame.toLocal(ringLatLon);
        List<Strips.Segment> lanes = Strips.lines(poly, swathM, Strips.longestEdgeAngle(poly));
        if (lanes.size() > 5000) {
            throw new IllegalArgumentException("More than 5000 lanes: check the swath width.");
        }
        List<double[]> local = Strips.serpentine(lanes);
        List<double[]> latLon = new ArrayList<>(local.size());
        for (double[] p : local) {
            latLon.add(frame.toLatLon(p[0], p[1]));
        }
        int count = 0;
        int last = Integer.MIN_VALUE;
        for (Strips.Segment s : lanes) {
            if (s.line != last) {
                count++;
                last = s.line;
            }
        }
        return new FlightRoute(latLon, local, count, Strips.routeLength(local), Strips.totalLength(lanes));
    }

    /** Minutes in the air at {@code speedMs}, with {@code turnS} seconds per turn between lanes. */
    public double minutes(double speedMs, double turnS) {
        if (!(speedMs > 0)) {
            return 0;
        }
        return (lengthM / speedMs + Math.max(0, lanes - 1) * Math.max(0, turnS)) / 60.0;
    }
}
