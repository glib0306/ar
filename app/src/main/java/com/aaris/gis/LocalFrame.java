package com.aaris.gis;

import java.util.ArrayList;
import java.util.List;

/**
 * Local metres around a reference point (x east, z south, so that -z is north as in the 3D
 * views). An equirectangular approximation: well under 0.1 % error across a farm.
 */
public final class LocalFrame {
    public final double lat0;
    public final double lon0;
    private final double kx;
    private static final double KZ = 110_540;

    public LocalFrame(double lat0, double lon0) {
        this.lat0 = lat0;
        this.lon0 = lon0;
        this.kx = 111_320 * Math.cos(Math.toRadians(lat0));
    }

    /** A frame centred on the average of the points ({lat, lon}). */
    public static LocalFrame around(List<double[]> latLon) {
        double lat = 0;
        double lon = 0;
        for (double[] p : latLon) {
            lat += p[0];
            lon += p[1];
        }
        return new LocalFrame(lat / latLon.size(), lon / latLon.size());
    }

    /** {x, z} in metres for a {lat, lon}. */
    public double[] toLocal(double lat, double lon) {
        return new double[]{(lon - lon0) * kx, -(lat - lat0) * KZ};
    }

    public List<double[]> toLocal(List<double[]> latLon) {
        List<double[]> out = new ArrayList<>(latLon.size());
        for (double[] p : latLon) {
            out.add(toLocal(p[0], p[1]));
        }
        return out;
    }

    /** {lat, lon} for local {x, z}. */
    public double[] toLatLon(double x, double z) {
        return new double[]{lat0 - z / KZ, lon0 + x / kx};
    }
}
