package com.aaris.scene;

import java.util.List;

/** Coloured line segments in metres (x across, y up, z along): two points per segment. */
public final class LineModel {
    public final float[] points;
    public final int[] colors;
    public final float[] min = new float[3];
    public final float[] max = new float[3];

    public LineModel(float[] points, int[] colors) {
        this.points = points;
        this.colors = colors;
        bounds(points, min, max);
    }

    /** Builds a model from segments {x1,y1,z1,x2,y2,z2} and one colour per segment. */
    public static LineModel of(List<float[]> segments, List<Integer> segmentColors) {
        float[] pts = new float[segments.size() * 6];
        int[] cols = new int[segments.size() * 2];
        for (int i = 0; i < segments.size(); i++) {
            System.arraycopy(segments.get(i), 0, pts, i * 6, 6);
            cols[2 * i] = cols[2 * i + 1] = segmentColors.get(i);
        }
        return new LineModel(pts, cols);
    }

    /** Both models' segments in one model. */
    public static LineModel merge(LineModel a, LineModel b) {
        float[] pts = new float[a.points.length + b.points.length];
        System.arraycopy(a.points, 0, pts, 0, a.points.length);
        System.arraycopy(b.points, 0, pts, a.points.length, b.points.length);
        int[] cols = new int[a.colors.length + b.colors.length];
        System.arraycopy(a.colors, 0, cols, 0, a.colors.length);
        System.arraycopy(b.colors, 0, cols, a.colors.length, b.colors.length);
        return new LineModel(pts, cols);
    }

    public int vertexCount() {
        return points.length / 3;
    }

    /** Same shape moved so that it stands on y = 0 and is centred on x and z. */
    public LineModel centred() {
        float dx = -(min[0] + max[0]) / 2;
        float dy = -min[1];
        float dz = -(min[2] + max[2]) / 2;
        float[] p = points.clone();
        for (int i = 0; i < p.length; i += 3) {
            p[i] += dx;
            p[i + 1] += dy;
            p[i + 2] += dz;
        }
        return new LineModel(p, colors);
    }

    static void bounds(float[] p, float[] min, float[] max) {
        if (p.length == 0) {
            return;
        }
        min[0] = min[1] = min[2] = Float.MAX_VALUE;
        max[0] = max[1] = max[2] = -Float.MAX_VALUE;
        for (int i = 0; i < p.length; i += 3) {
            for (int k = 0; k < 3; k++) {
                min[k] = Math.min(min[k], p[i + k]);
                max[k] = Math.max(max[k], p[i + k]);
            }
        }
    }
}
