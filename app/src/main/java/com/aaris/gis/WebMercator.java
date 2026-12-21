package com.aaris.gis;

/**
 * Spherical Web Mercator (EPSG:3857), the projection of almost every offline tile map.
 * x and y are in projected metres; the world spans -HALF..HALF on both axes.
 */
public final class WebMercator {
    public static final double R = 6378137.0;
    public static final double HALF = Math.PI * R;
    public static final double MAX_LAT = 85.0511287798066;

    private WebMercator() {
    }

    public static double x(double lon) {
        return Math.toRadians(lon) * R;
    }

    public static double y(double lat) {
        double l = Math.max(-MAX_LAT, Math.min(MAX_LAT, lat));
        return Math.log(Math.tan(Math.PI / 4 + Math.toRadians(l) / 2)) * R;
    }

    public static double lon(double x) {
        return Math.toDegrees(x / R);
    }

    public static double lat(double y) {
        return Math.toDegrees(2 * Math.atan(Math.exp(y / R)) - Math.PI / 2);
    }

    /** Ground metres represented by one projected metre at this latitude. */
    public static double groundScale(double lat) {
        return Math.cos(Math.toRadians(lat));
    }
}
