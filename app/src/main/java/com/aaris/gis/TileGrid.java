package com.aaris.gis;

import java.util.List;

/**
 * One zoom level of a raster tile pyramid, in the pyramid's own coordinate system
 * (EPSG:3857 metres or EPSG:4326 degrees). Rows count down from the top edge, as in
 * GeoPackage and XYZ tiles. MBTiles stores rows from the bottom; its reader flips them.
 */
public final class TileGrid {
    public static final int EPSG_MERCATOR = 3857;
    public static final int EPSG_WGS84 = 4326;

    public final int zoom;
    public final int srs;
    /** Left edge of column 0 and top edge of row 0. */
    public final double originX;
    public final double originY;
    /** Width and height of one tile in the pyramid's units. */
    public final double spanX;
    public final double spanY;
    public final int cols;
    public final int rows;
    public final int tilePx;

    public TileGrid(int zoom, int srs, double originX, double originY, double spanX, double spanY,
                    int cols, int rows, int tilePx) {
        this.zoom = zoom;
        this.srs = srs;
        this.originX = originX;
        this.originY = originY;
        this.spanX = spanX;
        this.spanY = spanY;
        this.cols = cols;
        this.rows = rows;
        this.tilePx = tilePx;
    }

    /** The standard XYZ / MBTiles grid for a zoom level: 2^z by 2^z tiles over the Mercator world. */
    public static TileGrid xyz(int zoom, int tilePx) {
        int n = 1 << zoom;
        double span = 2 * WebMercator.HALF / n;
        return new TileGrid(zoom, EPSG_MERCATOR, -WebMercator.HALF, WebMercator.HALF, span, span, n, n, tilePx);
    }

    /** Web Mercator metres covered by one tile pixel (horizontal). */
    public double mercatorMetresPerPixel() {
        double spanMetres = srs == EPSG_WGS84 ? WebMercator.x(spanX) : spanX;
        return spanMetres / tilePx;
    }

    /**
     * Picks the level to draw for a view showing {@code viewMetresPerPixel} Mercator metres per
     * screen pixel: the coarsest level whose tiles are stretched no more than 1.5 times, or the
     * finest level when the view is zoomed in past all of them. Returns null for an empty list.
     */
    public static TileGrid choose(List<TileGrid> levels, double viewMetresPerPixel) {
        TileGrid best = null;
        TileGrid finest = null;
        for (TileGrid g : levels) {
            double mpp = g.mercatorMetresPerPixel();
            if (finest == null || mpp < finest.mercatorMetresPerPixel()) {
                finest = g;
            }
            if (mpp <= viewMetresPerPixel * 1.5 && (best == null || mpp > best.mercatorMetresPerPixel())) {
                best = g;
            }
        }
        return best != null ? best : finest;
    }

    /**
     * Tiles that intersect a view given in Mercator metres, as {firstCol, firstRow, lastCol, lastRow},
     * or null when the view is outside the grid.
     */
    public int[] visible(double minX, double minY, double maxX, double maxY) {
        double x0 = minX;
        double x1 = maxX;
        double y0 = minY;
        double y1 = maxY;
        if (srs == EPSG_WGS84) {
            x0 = WebMercator.lon(minX);
            x1 = WebMercator.lon(maxX);
            y0 = WebMercator.lat(minY);
            y1 = WebMercator.lat(maxY);
        }
        int c0 = (int) Math.floor((x0 - originX) / spanX);
        int c1 = (int) Math.floor((x1 - originX) / spanX);
        int r0 = (int) Math.floor((originY - y1) / spanY);
        int r1 = (int) Math.floor((originY - y0) / spanY);
        if (c1 < 0 || r1 < 0 || c0 >= cols || r0 >= rows) {
            return null;
        }
        return new int[]{Math.max(0, c0), Math.max(0, r0), Math.min(cols - 1, c1), Math.min(rows - 1, r1)};
    }

    /** Bounds of one tile in Mercator metres: {minX, minY, maxX, maxY}. */
    public void mercatorBounds(int col, int row, double[] out) {
        double left = originX + col * spanX;
        double right = left + spanX;
        double top = originY - row * spanY;
        double bottom = top - spanY;
        if (srs == EPSG_WGS84) {
            out[0] = WebMercator.x(left);
            out[1] = WebMercator.y(bottom);
            out[2] = WebMercator.x(right);
            out[3] = WebMercator.y(top);
        } else {
            out[0] = left;
            out[1] = bottom;
            out[2] = right;
            out[3] = top;
        }
    }
}
