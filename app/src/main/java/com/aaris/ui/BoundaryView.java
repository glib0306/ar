package com.aaris.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import com.aaris.gis.GeoUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Offline map of a field boundary: points are projected onto a local flat plane around the
 * centroid and scaled to fit, with a scale bar. No map tiles are needed.
 */
public class BoundaryView extends View {
    private final List<double[]> points = new ArrayList<>();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BoundaryView(Context c) {
        this(c, null);
    }

    public BoundaryView(Context c, AttributeSet a) {
        super(c, a);
        fill.setColor(Color.argb(70, 76, 175, 80));
        edge.setColor(Color.rgb(46, 125, 50));
        edge.setStrokeWidth(Ui.dp(c, 2.5f));
        edge.setStyle(Paint.Style.STROKE);
        dot.setColor(Color.rgb(109, 76, 65));
        label.setColor(Ui.attr(c, android.R.attr.textColorPrimary));
        label.setTextSize(Ui.dp(c, 12));
        grid.setColor(Color.argb(40, 128, 128, 128));
        grid.setStrokeWidth(1);
    }

    public void setPoints(List<double[]> pts) {
        points.clear();
        points.addAll(pts);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        for (int i = 1; i < 6; i++) {
            canvas.drawLine(w * i / 6f, 0, w * i / 6f, h, grid);
            canvas.drawLine(0, h * i / 6f, w, h * i / 6f, grid);
        }
        if (points.isEmpty()) {
            canvas.drawText("Add at least 3 boundary points", Ui.dp(getContext(), 12), h / 2f, label);
            return;
        }
        double lat0 = 0;
        double lon0 = 0;
        for (double[] p : points) {
            lat0 += p[0];
            lon0 += p[1];
        }
        lat0 /= points.size();
        lon0 /= points.size();
        double k = Math.toRadians(1) * GeoUtils.EARTH_RADIUS_M;
        double cos = Math.cos(Math.toRadians(lat0));
        float[][] xy = new float[points.size()][2];
        double maxExtent = 1;
        for (int i = 0; i < points.size(); i++) {
            double x = (points.get(i)[1] - lon0) * k * cos;
            double y = (points.get(i)[0] - lat0) * k;
            xy[i][0] = (float) x;
            xy[i][1] = (float) y;
            maxExtent = Math.max(maxExtent, Math.max(Math.abs(x), Math.abs(y)));
        }
        float pad = Ui.dp(getContext(), 24);
        float scale = (float) ((Math.min(w, h) / 2f - pad) / maxExtent);
        Path path = new Path();
        for (int i = 0; i < xy.length; i++) {
            float sx = w / 2f + xy[i][0] * scale;
            float sy = h / 2f - xy[i][1] * scale;
            xy[i][0] = sx;
            xy[i][1] = sy;
            if (i == 0) {
                path.moveTo(sx, sy);
            } else {
                path.lineTo(sx, sy);
            }
        }
        if (xy.length >= 3) {
            path.close();
            canvas.drawPath(path, fill);
        }
        canvas.drawPath(path, edge);
        float r = Ui.dp(getContext(), 4);
        for (int i = 0; i < xy.length; i++) {
            canvas.drawCircle(xy[i][0], xy[i][1], r, dot);
            canvas.drawText(String.valueOf(i + 1), xy[i][0] + r * 1.5f, xy[i][1] - r, label);
        }
        // Scale bar: a round number of metres close to a quarter of the width.
        double metresPerPx = 1 / scale;
        double target = metresPerPx * w / 4;
        double bar = Math.pow(10, Math.floor(Math.log10(target)));
        if (bar * 5 <= target) {
            bar *= 5;
        } else if (bar * 2 <= target) {
            bar *= 2;
        }
        float barPx = (float) (bar * scale);
        float y = h - Ui.dp(getContext(), 10);
        canvas.drawLine(pad, y, pad + barPx, y, edge);
        canvas.drawText(bar >= 1000 ? String.format(Locale.US, "%.0f km", bar / 1000) : String.format(Locale.US, "%.0f m", bar),
                pad, y - Ui.dp(getContext(), 6), label);
        canvas.drawText("N ↑", w - Ui.dp(getContext(), 36), Ui.dp(getContext(), 18), label);
    }
}
