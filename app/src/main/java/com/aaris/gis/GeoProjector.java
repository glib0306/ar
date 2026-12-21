package com.aaris.gis;

/**
 * Location-based AR without ARCore: turns points given in east/north/up metres around the user
 * into screen pixels, from the phone's orientation (a rotation matrix as Android's SensorManager
 * gives it: world = R × device, world axes east, north, up) and the camera's focal length in
 * pixels. The phone is held in portrait with the back camera, so the camera looks along device -Z,
 * device X points right and device Y up the screen.
 */
public final class GeoProjector {
    /** Points closer than this in front of the camera are clipped (metres). */
    public static final double NEAR = 0.3;

    private final double[] r = new double[9];
    private double focalPx = 1000;
    private double cx = 540;
    private double cy = 960;
    private double cosOff = 1;
    private double sinOff;

    /**
     * @param rotation         row-major 3×3 device-to-world matrix
     * @param focalPx          focal length of the shown camera image, in screen pixels
     * @param width            view width in pixels
     * @param height           view height in pixels
     * @param headingOffsetDeg added to the compass heading: magnetic declination plus any correction
     *                         the user made by dragging
     */
    public void set(float[] rotation, double focalPx, int width, int height, double headingOffsetDeg) {
        for (int i = 0; i < 9; i++) {
            r[i] = rotation[i];
        }
        this.focalPx = focalPx;
        this.cx = width / 2.0;
        this.cy = height / 2.0;
        double off = Math.toRadians(headingOffsetDeg);
        cosOff = Math.cos(off);
        sinOff = Math.sin(off);
    }

    /**
     * Camera coordinates {right, up, forward} of a world point. The heading offset turns the world
     * about the vertical: with an offset of +10° a point that the compass puts due north is treated
     * as lying 10° west of north, which is what correcting a compass that reads 10° low needs.
     */
    public double[] toCamera(double east, double north, double up) {
        // Compass heading = magnetic heading + offset, so world bearings shift by -offset in the
        // sensor's frame: rotate the point by +offset about up (counter-clockwise seen from above).
        double e = east * cosOff - north * sinOff;
        double n = east * sinOff + north * cosOff;
        double dx = r[0] * e + r[3] * n + r[6] * up;
        double dy = r[1] * e + r[4] * n + r[7] * up;
        double dz = r[2] * e + r[5] * n + r[8] * up;
        return new double[]{dx, dy, -dz};
    }

    /** Screen {x, y, distance ahead} of a world point, or null when it is behind the camera. */
    public double[] project(double east, double north, double up) {
        double[] c = toCamera(east, north, up);
        if (c[2] < NEAR) {
            return null;
        }
        return screen(c);
    }

    private double[] screen(double[] c) {
        return new double[]{cx + c[0] / c[2] * focalPx, cy - c[1] / c[2] * focalPx, c[2]};
    }

    /**
     * Screen {x1, y1, x2, y2} of a straight world segment, clipped where it passes behind the
     * camera; null when all of it is behind.
     */
    public double[] segment(double[] a, double[] b) {
        double[] ca = toCamera(a[0], a[1], a[2]);
        double[] cb = toCamera(b[0], b[1], b[2]);
        boolean ina = ca[2] >= NEAR;
        boolean inb = cb[2] >= NEAR;
        if (!ina && !inb) {
            return null;
        }
        if (!ina || !inb) {
            double t = (NEAR - ca[2]) / (cb[2] - ca[2]);
            double[] cut = {ca[0] + (cb[0] - ca[0]) * t, ca[1] + (cb[1] - ca[1]) * t, NEAR};
            if (!ina) {
                ca = cut;
            } else {
                cb = cut;
            }
        }
        double[] pa = screen(ca);
        double[] pb = screen(cb);
        return new double[]{pa[0], pa[1], pb[0], pb[1]};
    }

    /** Where the camera looks, in degrees clockwise from north, including the heading offset. */
    public double headingDeg() {
        // Camera forward in world = R × (0, 0, -1) = minus the third column.
        double e = -r[2];
        double n = -r[5];
        double h = Math.toDegrees(Math.atan2(e, n)) + Math.toDegrees(Math.atan2(sinOff, cosOff));
        return ((h % 360) + 360) % 360;
    }

    /** Camera tilt: 0 level, negative looking down, -90 straight down. */
    public double pitchDeg() {
        return Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, -r[8]))));
    }

    /** {east, north, up} metres of a point relative to the user standing at the frame's origin. */
    public static double[] enu(LocalFrame frame, double lat, double lon, double up) {
        double[] xz = frame.toLocal(lat, lon);
        return new double[]{xz[0], -xz[1], up};
    }

    /** Compass bearing of a point at {east, north}, degrees clockwise from north. */
    public static double bearingDeg(double east, double north) {
        return ((Math.toDegrees(Math.atan2(east, north)) % 360) + 360) % 360;
    }

    /** Eight-point compass name for a bearing (N, NE, E, ...). */
    public static String compass(double bearingDeg) {
        String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return names[(int) Math.round(((bearingDeg % 360) + 360) % 360 / 45) % 8];
    }

    /**
     * Focal length in screen pixels of a camera image shown with "fill the view" scaling.
     *
     * @param focalMm        lens focal length
     * @param sensorShortMm  short side of the sensor (it runs across the screen in portrait)
     * @param sensorLongMm   long side of the sensor
     */
    public static double focalPx(double focalMm, double sensorShortMm, double sensorLongMm, int viewW, int viewH) {
        double aspect = sensorShortMm / sensorLongMm;          // image width / height in portrait
        double shownW = (double) viewW / viewH > aspect ? viewW : viewH * aspect;
        return focalMm * shownW / sensorShortMm;
    }
}
