package com.aaris.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.LruCache;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.aaris.gis.GeoUtils;
import com.aaris.gis.TileGrid;
import com.aaris.gis.WebMercator;
import com.aaris.service.MapService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Offline slippy map in Web Mercator: an imported raster tile map underneath (optional), field
 * boundaries, geotagged observations and the phone's GPS position on top. Pan, pinch and
 * double-tap to zoom. Tiles are decoded on a background thread and kept in a memory cache.
 */
public class FarmMapView extends View {
    public static final int BACKGROUND = 0xFF0B1F14;

    /** A field outline in Mercator metres. */
    public static final class Shape {
        public final Object tag;
        public final String label;
        final double[] xs;
        final double[] ys;

        public Shape(Object tag, String label, List<double[]> latLonRing) {
            this.tag = tag;
            this.label = label;
            xs = new double[latLonRing.size()];
            ys = new double[latLonRing.size()];
            for (int i = 0; i < xs.length; i++) {
                xs[i] = WebMercator.x(latLonRing.get(i)[1]);
                ys[i] = WebMercator.y(latLonRing.get(i)[0]);
            }
        }

        boolean contains(double x, double y) {
            boolean in = false;
            for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
                if ((ys[i] > y) != (ys[j] > y) && x < (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i]) + xs[i]) {
                    in = !in;
                }
            }
            return in;
        }
    }

    /** A point marker (observation) in Mercator metres. */
    public static final class Marker {
        public final Object tag;
        final double x;
        final double y;
        final int color;

        public Marker(Object tag, double lat, double lon, int color) {
            this.tag = tag;
            this.x = WebMercator.x(lon);
            this.y = WebMercator.y(lat);
            this.color = color;
        }
    }

    public interface Listener {
        /** A tap: the tapped marker or shape tag, or null; and the position in degrees. */
        void onTap(Object tag, double lat, double lon);

        void onLongPress(double lat, double lon);
    }

    private static final double MIN_MPP = 0.03;
    private static final double MAX_MPP = 2 * WebMercator.HALF / 256;
    private static final int MAX_TILES_PER_FRAME = 300;

    private double cx;
    private double cy;
    private double mpp = MAX_MPP;
    private boolean placed;

    private MapService.TileSource source;
    private int generation;
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final Set<Long> pending = new HashSet<>();
    private final LruCache<Long, Bitmap> tiles;
    private final LruCache<Long, Boolean> missing = new LruCache<>(4096);

    private final List<Shape> shapes = new ArrayList<>();
    private final List<Marker> markers = new ArrayList<>();
    /** Drone routes in Web Mercator metres: {xs, ys} per route. */
    private final List<double[][]> routes = new ArrayList<>();
    private final Paint routePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Path routePath = new android.graphics.Path();
    private double meX = Double.NaN;
    private double meY;
    private float meAccuracyM;
    private String attribution;
    private Listener listener;

    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fieldFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fieldEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint meHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint smallText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF dst = new RectF();
    private final double[] bounds = new double[4];

    private final ScaleGestureDetector scaler;
    private final GestureDetector gestures;

    public FarmMapView(Context c) {
        super(c);
        int cacheBytes = (int) Math.min(64L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 6);
        tiles = new LruCache<Long, Bitmap>(cacheBytes) {
            @Override
            protected int sizeOf(Long key, Bitmap value) {
                return value.getByteCount();
            }
        };
        gridPaint.setColor(0x332E7D4A);
        gridPaint.setStrokeWidth(Ui.dp(c, 1));
        fieldFill.setColor(Color.argb(60, 61, 220, 90));
        fieldEdge.setColor(Chrome.GLOW);
        fieldEdge.setStyle(Paint.Style.STROKE);
        fieldEdge.setStrokeWidth(Ui.dp(c, 2.5f));
        routePaint.setColor(Chrome.AMBER);
        routePaint.setStyle(Paint.Style.STROKE);
        routePaint.setStrokeWidth(Ui.dp(c, 2f));
        routePaint.setStrokeJoin(Paint.Join.ROUND);
        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextSize(Ui.dp(c, 13));
        labelPaint.setFakeBoldText(true);
        haloPaint.set(labelPaint);
        haloPaint.setColor(0xCC000000);
        haloPaint.setStyle(Paint.Style.STROKE);
        haloPaint.setStrokeWidth(Ui.dp(c, 3));
        markerEdge.setColor(Color.WHITE);
        markerEdge.setStyle(Paint.Style.STROKE);
        markerEdge.setStrokeWidth(Ui.dp(c, 1.5f));
        mePaint.setColor(0xFF42A5F5);
        meHalo.setColor(0x3342A5F5);
        smallText.setColor(Chrome.TEXT_DIM);
        smallText.setTextSize(Ui.dp(c, 11));
        scaler = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                zoomAround(d.getFocusX(), d.getFocusY(), 1 / d.getScaleFactor());
                return true;
            }
        });
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (scaler.isInProgress()) {
                    return false;
                }
                cx += dx * mpp;
                cy -= dy * mpp;
                clampCenter();
                invalidate();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                zoomAround(e.getX(), e.getY(), 0.5);
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                performClick();
                if (listener != null) {
                    double x = toX(e.getX());
                    double y = toY(e.getY());
                    listener.onTap(hit(e.getX(), e.getY(), x, y), WebMercator.lat(y), WebMercator.lon(x));
                }
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                if (listener != null) {
                    listener.onLongPress(WebMercator.lat(toY(e.getY())), WebMercator.lon(toX(e.getX())));
                }
            }
        });
    }

    public void setListener(Listener l) {
        listener = l;
    }

    /** Replaces the base map. The view takes ownership of the source and closes it. */
    public void setSource(MapService.TileSource s) {
        MapService.TileSource old = source;
        source = s;
        generation++;
        tiles.evictAll();
        missing.evictAll();
        pending.clear();
        attribution = s == null ? null : s.layer.attribution;
        if (old != null) {
            loader.execute(old::close);
        }
        invalidate();
    }

    public void setShapes(List<Shape> list) {
        shapes.clear();
        shapes.addAll(list);
        invalidate();
    }

    /** Drone flight routes, each a list of {lat, lon} waypoints, drawn over the fields. */
    public void setRoutes(List<List<double[]>> list) {
        routes.clear();
        for (List<double[]> r : list) {
            double[] xs = new double[r.size()];
            double[] ys = new double[r.size()];
            for (int i = 0; i < xs.length; i++) {
                xs[i] = WebMercator.x(r.get(i)[1]);
                ys[i] = WebMercator.y(r.get(i)[0]);
            }
            routes.add(new double[][]{xs, ys});
        }
        invalidate();
    }

    public void setMarkers(List<Marker> list) {
        markers.clear();
        markers.addAll(list);
        invalidate();
    }

    public void setMyLocation(double lat, double lon, float accuracyM) {
        meX = WebMercator.x(lon);
        meY = WebMercator.y(lat);
        meAccuracyM = accuracyM;
        invalidate();
    }

    public boolean hasMyLocation() {
        return !Double.isNaN(meX);
    }

    public boolean isPlaced() {
        return placed;
    }

    /** Centres on a point at a ground resolution of about {@code metresPerPixel}. */
    public void centerOn(double lat, double lon, double metresPerPixel) {
        cx = WebMercator.x(lon);
        cy = WebMercator.y(lat);
        mpp = clampMpp(metresPerPixel / Math.max(0.05, WebMercator.groundScale(lat)));
        placed = true;
        invalidate();
    }

    /** Fits a box in degrees into the view with a margin. Call after layout. */
    public void fit(double south, double west, double north, double east) {
        double x0 = WebMercator.x(west);
        double x1 = WebMercator.x(east);
        double y0 = WebMercator.y(south);
        double y1 = WebMercator.y(north);
        int w = Math.max(1, getWidth());
        int h = Math.max(1, getHeight());
        cx = (x0 + x1) / 2;
        cy = (y0 + y1) / 2;
        mpp = clampMpp(Math.max((x1 - x0) / (w * 0.8), (y1 - y0) / (h * 0.7)));
        placed = true;
        invalidate();
    }

    public void release() {
        MapService.TileSource s = source;
        source = null;
        if (s != null) {
            loader.execute(s::close);
        }
        loader.shutdown();
        tiles.evictAll();
    }

    // ------------------------------------------------------------------ geometry

    private double toX(float px) {
        return cx + (px - getWidth() / 2f) * mpp;
    }

    private double toY(float py) {
        return cy - (py - getHeight() / 2f) * mpp;
    }

    private float sx(double x) {
        return (float) (getWidth() / 2f + (x - cx) / mpp);
    }

    private float sy(double y) {
        return (float) (getHeight() / 2f - (y - cy) / mpp);
    }

    private static double clampMpp(double v) {
        return Math.max(MIN_MPP, Math.min(MAX_MPP, v));
    }

    private void clampCenter() {
        cx = Math.max(-WebMercator.HALF, Math.min(WebMercator.HALF, cx));
        cy = Math.max(-WebMercator.HALF, Math.min(WebMercator.HALF, cy));
    }

    private void zoomAround(float fx, float fy, double factor) {
        double x = toX(fx);
        double y = toY(fy);
        mpp = clampMpp(mpp * factor);
        cx = x - (fx - getWidth() / 2f) * mpp;
        cy = y + (fy - getHeight() / 2f) * mpp;
        clampCenter();
        invalidate();
    }

    private Object hit(float px, float py, double x, double y) {
        float r = Ui.dp(getContext(), 22);
        Marker best = null;
        float bestD = r * r;
        for (Marker m : markers) {
            float dx = sx(m.x) - px;
            float dy = sy(m.y) - py;
            float d = dx * dx + dy * dy;
            if (d <= bestD) {
                bestD = d;
                best = m;
            }
        }
        if (best != null) {
            return best.tag;
        }
        for (int i = shapes.size() - 1; i >= 0; i--) {
            if (shapes.get(i).contains(x, y)) {
                return shapes.get(i).tag;
            }
        }
        return null;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        boolean a = scaler.onTouchEvent(e);
        boolean b = gestures.onTouchEvent(e);
        return a || b || super.onTouchEvent(e);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(BACKGROUND);
        int w = getWidth();
        int h = getHeight();
        double minX = toX(0);
        double maxX = toX(w);
        double minY = toY(h);
        double maxY = toY(0);
        double groundMpp = mpp * WebMercator.groundScale(WebMercator.lat(cy));

        drawGrid(canvas, minX, minY, maxX, maxY, w, h);
        MapService.TileSource src = source;
        if (src != null) {
            TileGrid level = TileGrid.choose(src.levels, mpp);
            TileGrid coarser = null;
            for (TileGrid g : src.levels) {
                if (g.zoom < level.zoom && (coarser == null || g.zoom > coarser.zoom)) {
                    coarser = g;
                }
            }
            if (coarser != null) {
                drawLevel(canvas, src, coarser, minX, minY, maxX, maxY, false);
            }
            drawLevel(canvas, src, level, minX, minY, maxX, maxY, true);
        }

        for (Shape s : shapes) {
            if (s.xs.length < 3) {
                continue;
            }
            path.reset();
            for (int i = 0; i < s.xs.length; i++) {
                if (i == 0) {
                    path.moveTo(sx(s.xs[0]), sy(s.ys[0]));
                } else {
                    path.lineTo(sx(s.xs[i]), sy(s.ys[i]));
                }
            }
            path.close();
            canvas.drawPath(path, fieldFill);
            canvas.drawPath(path, fieldEdge);
        }
        for (double[][] r : routes) {
            routePath.reset();
            for (int i = 0; i < r[0].length; i++) {
                if (i == 0) {
                    routePath.moveTo(sx(r[0][0]), sy(r[1][0]));
                } else {
                    routePath.lineTo(sx(r[0][i]), sy(r[1][i]));
                }
            }
            canvas.drawPath(routePath, routePaint);
            if (r[0].length > 0) {
                markerPaint.setColor(Chrome.GLOW);
                canvas.drawCircle(sx(r[0][0]), sy(r[1][0]), Ui.dp(getContext(), 5), markerPaint);
            }
        }
        for (Shape s : shapes) {
            drawShapeLabel(canvas, s);
        }

        float mr = Ui.dp(getContext(), 7);
        for (Marker m : markers) {
            float x = sx(m.x);
            float y = sy(m.y);
            if (x < -mr || y < -mr || x > w + mr || y > h + mr) {
                continue;
            }
            markerPaint.setColor(m.color);
            canvas.drawCircle(x, y, mr, markerPaint);
            canvas.drawCircle(x, y, mr, markerEdge);
        }

        if (!Double.isNaN(meX)) {
            float x = sx(meX);
            float y = sy(meY);
            float acc = (float) (meAccuracyM / groundMpp);
            if (acc > Ui.dp(getContext(), 8)) {
                canvas.drawCircle(x, y, acc, meHalo);
            }
            canvas.drawCircle(x, y, Ui.dp(getContext(), 8), markerEdge);
            canvas.drawCircle(x, y, Ui.dp(getContext(), 7), mePaint);
        }

        drawScaleBar(canvas, groundMpp, h);
        if (attribution != null && !attribution.isEmpty()) {
            float tw = smallText.measureText(attribution);
            canvas.drawText(attribution, Math.max(Ui.dp(getContext(), 8), w - tw - Ui.dp(getContext(), 8)),
                    h - Ui.dp(getContext(), 8), smallText);
        }
    }

    private void drawShapeLabel(Canvas canvas, Shape s) {
        if (s.label == null || s.xs.length < 3) {
            return;
        }
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (int i = 0; i < s.xs.length; i++) {
            minX = Math.min(minX, s.xs[i]);
            maxX = Math.max(maxX, s.xs[i]);
            minY = Math.min(minY, s.ys[i]);
            maxY = Math.max(maxY, s.ys[i]);
        }
        float widthPx = (float) ((maxX - minX) / mpp);
        float tw = labelPaint.measureText(s.label);
        if (widthPx < Ui.dp(getContext(), 24)) {
            return;
        }
        float x = sx((minX + maxX) / 2) - tw / 2;
        float y = sy((minY + maxY) / 2) + labelPaint.getTextSize() / 3;
        canvas.drawText(s.label, x, y, haloPaint);
        canvas.drawText(s.label, x, y, labelPaint);
    }

    private void drawLevel(Canvas canvas, MapService.TileSource src, TileGrid g,
                           double minX, double minY, double maxX, double maxY, boolean request) {
        int[] r = g.visible(minX, minY, maxX, maxY);
        if (r == null || (long) (r[2] - r[0] + 1) * (r[3] - r[1] + 1) > MAX_TILES_PER_FRAME) {
            return;
        }
        for (int row = r[1]; row <= r[3]; row++) {
            for (int col = r[0]; col <= r[2]; col++) {
                long key = key(g.zoom, col, row);
                Bitmap bm = tiles.get(key);
                if (bm == null) {
                    if (request && missing.get(key) == null) {
                        request(src, g, col, row, key);
                    }
                    continue;
                }
                g.mercatorBounds(col, row, bounds);
                dst.set(sx(bounds[0]), sy(bounds[3]), sx(bounds[2]), sy(bounds[1]));
                canvas.drawBitmap(bm, null, dst, tilePaint);
            }
        }
    }

    private static long key(int zoom, int col, int row) {
        return ((long) zoom << 52) | ((long) col << 26) | row;
    }

    private void request(MapService.TileSource src, TileGrid g, int col, int row, long key) {
        if (pending.contains(key) || pending.size() > 64) {
            return;
        }
        pending.add(key);
        int gen = generation;
        loader.execute(() -> {
            Bitmap bm = null;
            try {
                byte[] data = src.tile(g, col, row);
                if (data != null) {
                    bm = BitmapFactory.decodeByteArray(data, 0, data.length);
                }
            } catch (RuntimeException ignored) {
                // A damaged tile is left blank.
            }
            Bitmap result = bm;
            post(() -> {
                if (gen != generation) {
                    if (result != null) {
                        result.recycle();
                    }
                    return;
                }
                pending.remove(key);
                if (result != null) {
                    tiles.put(key, result);
                } else {
                    missing.put(key, Boolean.TRUE);
                }
                invalidate();
            });
        });
    }

    /** Light lines every "round" distance so the map reads as a map even without tiles. */
    private void drawGrid(Canvas canvas, double minX, double minY, double maxX, double maxY, int w, int h) {
        double step = niceStep(mpp * Math.min(w, h) / 4);
        double gx = Math.floor(minX / step) * step;
        for (double x = gx; x <= maxX; x += step) {
            float px = sx(x);
            canvas.drawLine(px, 0, px, h, gridPaint);
        }
        double gy = Math.floor(minY / step) * step;
        for (double y = gy; y <= maxY; y += step) {
            float py = sy(y);
            canvas.drawLine(0, py, w, py, gridPaint);
        }
    }

    private static double niceStep(double target) {
        double p = Math.pow(10, Math.floor(Math.log10(target)));
        if (p * 5 <= target) {
            return p * 5;
        }
        if (p * 2 <= target) {
            return p * 2;
        }
        return p;
    }

    private void drawScaleBar(Canvas canvas, double groundMpp, int h) {
        float pad = Ui.dp(getContext(), 12);
        double bar = niceStep(groundMpp * getWidth() / 4);
        float barPx = (float) (bar / groundMpp);
        float y = h - Ui.dp(getContext(), 26);
        canvas.drawLine(pad, y, pad + barPx, y, fieldEdge);
        canvas.drawLine(pad, y - Ui.dp(getContext(), 5), pad, y + Ui.dp(getContext(), 5), fieldEdge);
        canvas.drawLine(pad + barPx, y - Ui.dp(getContext(), 5), pad + barPx, y + Ui.dp(getContext(), 5), fieldEdge);
        String text = bar >= 1000 ? String.format(Locale.US, "%s km", trim(bar / 1000)) : String.format(Locale.US, "%s m", trim(bar));
        canvas.drawText(text, pad, y - Ui.dp(getContext(), 8), haloPaint);
        canvas.drawText(text, pad, y - Ui.dp(getContext(), 8), labelPaint);
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }

    /** Area text for map labels. */
    public static String areaLabel(String name, double areaM2) {
        return name + " · " + (areaM2 >= GeoUtils.M2_PER_HECTARE
                ? String.format(Locale.US, "%.2f ha", areaM2 / GeoUtils.M2_PER_HECTARE)
                : String.format(Locale.US, "%.0f m²", areaM2));
    }
}
