package com.aaris;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.aaris.gis.TileGrid;
import com.aaris.gis.WebMercator;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class MapTilesTest {
    @Test
    public void mercatorRoundTrips() {
        assertEquals(WebMercator.HALF, WebMercator.x(180), 1e-6);
        assertEquals(0, WebMercator.y(0), 1e-9);
        assertEquals(WebMercator.HALF, WebMercator.y(WebMercator.MAX_LAT), 1);
        assertEquals(45.0, WebMercator.lat(WebMercator.y(45.0)), 1e-9);
        assertEquals(-122.4, WebMercator.lon(WebMercator.x(-122.4)), 1e-9);
    }

    @Test
    public void xyzTileOfAKnownPlace() {
        // Central London at zoom 10 is tile 511/340 in the XYZ scheme used by OpenStreetMap.
        double x = WebMercator.x(-0.1276);
        double y = WebMercator.y(51.5072);
        assertArrayEquals(new int[]{511, 340, 511, 340}, TileGrid.xyz(10, 256).visible(x, y, x, y));
        // The whole world at zoom 1 is 2 x 2 tiles.
        double h = WebMercator.HALF;
        assertArrayEquals(new int[]{0, 0, 1, 1}, TileGrid.xyz(1, 256).visible(-h, -h, h - 1, h - 1));
    }

    @Test
    public void tileBoundsMatchTheGrid() {
        double[] b = new double[4];
        TileGrid.xyz(1, 256).mercatorBounds(1, 0, b);
        assertEquals(0, b[0], 1e-6);
        assertEquals(0, b[1], 1e-6);
        assertEquals(WebMercator.HALF, b[2], 1e-6);
        assertEquals(WebMercator.HALF, b[3], 1e-6);
    }

    @Test
    public void choosesTheCoarsestLevelThatIsSharpEnough() {
        List<TileGrid> levels = new ArrayList<>();
        for (int z = 0; z <= 18; z++) {
            levels.add(TileGrid.xyz(z, 256));
        }
        double z15 = TileGrid.xyz(15, 256).mercatorMetresPerPixel();
        assertEquals(15, TileGrid.choose(levels, z15).zoom);
        // Tiles may be stretched up to 1.5 times before the next finer level is used.
        assertEquals(15, TileGrid.choose(levels, z15 / 1.4).zoom);
        assertEquals(16, TileGrid.choose(levels, z15 / 1.6).zoom);
        // Zoomed in past the finest level: draw the finest, enlarged.
        assertEquals(18, TileGrid.choose(levels, 0.01).zoom);
        assertNull(TileGrid.choose(new ArrayList<>(), 1));
    }

    @Test
    public void geographicGridIsPlacedInMercator() {
        // The usual EPSG:4326 GeoPackage pyramid: zoom 0 is two 180-degree tiles side by side.
        TileGrid g = new TileGrid(0, TileGrid.EPSG_WGS84, -180, 90, 180, 180, 2, 1, 256);
        double x = WebMercator.x(-0.1276);
        double y = WebMercator.y(51.5072);
        assertArrayEquals(new int[]{0, 0, 0, 0}, g.visible(x, y, x, y));
        double[] b = new double[4];
        g.mercatorBounds(1, 0, b);
        assertEquals(0, b[0], 1e-6);
        assertEquals(WebMercator.HALF, b[2], 1e-6);
        assertEquals(WebMercator.HALF, b[3], 1);
        // A regional pyramid (10x10 tiles of 0.01 degrees from 10 E, 51 N) is not visible over London,
        // and a view over part of it is clipped to its tiles.
        TileGrid region = new TileGrid(5, TileGrid.EPSG_WGS84, 10, 51, 0.01, 0.01, 10, 10, 256);
        assertNull(region.visible(x, y, x, y));
        assertArrayEquals(new int[]{5, 0, 9, 4}, region.visible(WebMercator.x(10.055), WebMercator.y(50.955),
                WebMercator.x(10.5), WebMercator.y(52)));
    }
}
