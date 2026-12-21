package com.aaris.gis;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Minimal GeoJSON (RFC 7946) reader and writer for field boundaries.
 * Reads Polygon and MultiPolygon outer rings from a FeatureCollection, Feature or bare geometry.
 * GeoJSON positions are [longitude, latitude]; this class converts to {lat, lon}.
 */
public final class GeoJson {
    /** Refuse absurd inputs instead of exhausting memory (NFR-004 file validation). */
    public static final int MAX_POINTS_PER_RING = 20_000;

    public static final class NamedPolygon {
        public final String name;
        public final List<double[]> ring;

        public NamedPolygon(String name, List<double[]> ring) {
            this.name = name;
            this.ring = ring;
        }
    }

    private GeoJson() {
    }

    public static List<NamedPolygon> parse(String text) throws JSONException {
        JSONObject root = new JSONObject(text);
        List<NamedPolygon> out = new ArrayList<>();
        String type = root.optString("type");
        if ("FeatureCollection".equals(type)) {
            JSONArray features = root.getJSONArray("features");
            for (int i = 0; i < features.length(); i++) {
                readFeature(features.getJSONObject(i), i + 1, out);
            }
        } else if ("Feature".equals(type)) {
            readFeature(root, 1, out);
        } else {
            readGeometry(root, "Imported field", out);
        }
        return out;
    }

    private static void readFeature(JSONObject feature, int index, List<NamedPolygon> out) throws JSONException {
        JSONObject props = feature.optJSONObject("properties");
        String name = null;
        if (props != null) {
            name = props.optString("name", null);
            if (name == null || name.isEmpty()) {
                name = props.optString("NAME", null);
            }
        }
        if (name == null || name.isEmpty()) {
            name = "Imported field " + index;
        }
        JSONObject geometry = feature.optJSONObject("geometry");
        if (geometry != null) {
            readGeometry(geometry, name, out);
        }
    }

    private static void readGeometry(JSONObject geometry, String name, List<NamedPolygon> out) throws JSONException {
        String type = geometry.optString("type");
        if ("Polygon".equals(type)) {
            out.add(new NamedPolygon(name, readRing(geometry.getJSONArray("coordinates").getJSONArray(0))));
        } else if ("MultiPolygon".equals(type)) {
            JSONArray polys = geometry.getJSONArray("coordinates");
            for (int i = 0; i < polys.length(); i++) {
                String partName = polys.length() > 1 ? name + " (" + (i + 1) + ")" : name;
                out.add(new NamedPolygon(partName, readRing(polys.getJSONArray(i).getJSONArray(0))));
            }
        }
        // Points and lines are not field boundaries and are skipped.
    }

    private static List<double[]> readRing(JSONArray coords) throws JSONException {
        if (coords.length() > MAX_POINTS_PER_RING) {
            throw new JSONException("Polygon has too many points");
        }
        List<double[]> ring = new ArrayList<>();
        for (int i = 0; i < coords.length(); i++) {
            JSONArray pos = coords.getJSONArray(i);
            double lon = pos.getDouble(0);
            double lat = pos.getDouble(1);
            if (!GeoUtils.isValidLatLon(lat, lon)) {
                throw new JSONException("Invalid coordinate at position " + i);
            }
            ring.add(new double[]{lat, lon});
        }
        if (ring.size() > 1) {
            double[] first = ring.get(0);
            double[] last = ring.get(ring.size() - 1);
            if (first[0] == last[0] && first[1] == last[1]) {
                ring.remove(ring.size() - 1);
            }
        }
        if (ring.size() < 3) {
            throw new JSONException("A polygon needs at least 3 distinct points");
        }
        return ring;
    }

    public static String write(List<NamedPolygon> polygons) throws JSONException {
        JSONArray features = new JSONArray();
        for (NamedPolygon p : polygons) {
            JSONArray ring = new JSONArray();
            for (double[] pt : p.ring) {
                ring.put(new JSONArray().put(pt[1]).put(pt[0]));
            }
            if (!p.ring.isEmpty()) {
                double[] first = p.ring.get(0);
                ring.put(new JSONArray().put(first[1]).put(first[0]));
            }
            JSONObject geometry = new JSONObject()
                    .put("type", "Polygon")
                    .put("coordinates", new JSONArray().put(ring));
            JSONObject props = new JSONObject()
                    .put("name", p.name)
                    .put("area_m2", Double.parseDouble(String.format(Locale.US, "%.1f", GeoUtils.areaM2(p.ring))));
            features.put(new JSONObject().put("type", "Feature").put("properties", props).put("geometry", geometry));
        }
        return new JSONObject().put("type", "FeatureCollection").put("features", features).toString(2);
    }
}
