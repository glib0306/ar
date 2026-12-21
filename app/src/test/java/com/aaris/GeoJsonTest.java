package com.aaris;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import com.aaris.gis.GeoJson;
import com.aaris.gis.GeoUtils;

import org.json.JSONException;
import org.junit.Test;

import java.util.List;

public class GeoJsonTest {
    private static final String FC = "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\","
            + "\"properties\":{\"name\":\"North block\"},\"geometry\":{\"type\":\"Polygon\",\"coordinates\":"
            + "[[[10.0,45.0],[10.001,45.0],[10.001,45.001],[10.0,45.001],[10.0,45.0]]]}},"
            + "{\"type\":\"Feature\",\"properties\":{},\"geometry\":{\"type\":\"Point\",\"coordinates\":[1,2]}}]}";

    @Test
    public void parsesPolygonAndSkipsPoints() throws Exception {
        List<GeoJson.NamedPolygon> polys = GeoJson.parse(FC);
        assertEquals(1, polys.size());
        assertEquals("North block", polys.get(0).name);
        assertEquals(4, polys.get(0).ring.size()); // closing point removed
        assertEquals(45.0, polys.get(0).ring.get(0)[0], 0); // lat first
        assertEquals(10.0, polys.get(0).ring.get(0)[1], 0);
    }

    @Test
    public void writeThenReadKeepsArea() throws Exception {
        List<GeoJson.NamedPolygon> polys = GeoJson.parse(FC);
        double area = GeoUtils.areaM2(polys.get(0).ring);
        List<GeoJson.NamedPolygon> again = GeoJson.parse(GeoJson.write(polys));
        assertEquals(area, GeoUtils.areaM2(again.get(0).ring), 1e-6);
        assertEquals("North block", again.get(0).name);
    }

    @Test
    public void rejectsInvalidCoordinates() {
        try {
            GeoJson.parse("{\"type\":\"Polygon\",\"coordinates\":[[[0,95],[1,1],[2,2],[0,95]]]}");
            fail();
        } catch (JSONException expected) {
            // ok
        }
    }
}
