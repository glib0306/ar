package com.aaris.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * A small software 3D viewer: draws a wireframe model in perspective. Drag to turn it, pinch to
 * zoom. It slowly turns by itself until touched. No 3D engine or network needed.
 */
public class Model3DView extends View {
    /** A model: line segments in metres (x across, y up, z along), each with a colour. */
    public static final class Model {
        final List<float[]> segments = new ArrayList<>();
        final List<Integer> colors = new ArrayList<>();

        public Model line(double x1, double y1, double z1, double x2, double y2, double z2, int color) {
            segments.add(new float[]{(float) x1, (float) y1, (float) z1, (float) x2, (float) y2, (float) z2});
            colors.add(color);
            return this;
        }

        /** Axis-aligned box from corner (x, y, z) with size (w, h, d). */
        public Model box(double x, double y, double z, double w, double h, double d, int color) {
            double[] xs = {x, x + w};
            double[] ys = {y, y + h};
            double[] zs = {z, z + d};
            for (double yy : ys) {
                for (double zz : zs) {
                    line(xs[0], yy, zz, xs[1], yy, zz, color);
                }
                for (double xx : xs) {
                    line(xx, yy, zs[0], xx, yy, zs[1], color);
                }
            }
            for (double xx : xs) {
                for (double zz : zs) {
                    line(xx, ys[0], zz, xx, ys[1], zz, color);
                }
            }
            return this;
        }

        /** Circle in the plane given by axis: 'x' (wheel facing sideways), 'y' (flat ring). */
        public Model circle(double cx, double cy, double cz, double r, char axis, int color) {
            int n = 24;
            for (int i = 0; i < n; i++) {
                double a1 = 2 * Math.PI * i / n;
                double a2 = 2 * Math.PI * (i + 1) / n;
                if (axis == 'x') {
                    line(cx, cy + r * Math.sin(a1), cz + r * Math.cos(a1), cx, cy + r * Math.sin(a2), cz + r * Math.cos(a2), color);
                } else {
                    line(cx + r * Math.cos(a1), cy, cz + r * Math.sin(a1), cx + r * Math.cos(a2), cy, cz + r * Math.sin(a2), color);
                }
            }
            return this;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector scaler;
    private Model model = new Model();
    private float cx;
    private float cy;
    private float cz;
    private float radius = 1;
    private float yaw = 0.6f;
    private float pitch = 0.45f;
    private float zoom = 1f;
    private float lastX;
    private float lastY;
    private boolean spinning = true;

    public Model3DView(Context c) {
        super(c);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        scaler = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                zoom = Math.max(0.3f, Math.min(5f, zoom * d.getScaleFactor()));
                invalidate();
                return true;
            }
        });
        setContentDescription("3D model. Drag to turn, pinch to zoom.");
    }

    public void setModel(Model m) {
        model = m;
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        for (float[] s : m.segments) {
            for (int i = 0; i < 6; i += 3) {
                minX = Math.min(minX, s[i]);
                maxX = Math.max(maxX, s[i]);
                minY = Math.min(minY, s[i + 1]);
                maxY = Math.max(maxY, s[i + 1]);
                minZ = Math.min(minZ, s[i + 2]);
                maxZ = Math.max(maxZ, s[i + 2]);
            }
        }
        if (m.segments.isEmpty()) {
            minX = minY = minZ = 0;
            maxX = maxY = maxZ = 1;
        }
        cx = (minX + maxX) / 2;
        cy = (minY + maxY) / 2;
        cz = (minZ + maxZ) / 2;
        radius = (float) Math.max(0.5, Math.sqrt(sq(maxX - minX) + sq(maxY - minY) + sq(maxZ - minZ)) / 2);
        zoom = 1f;
        spinning = true;
        invalidate();
    }

    private static float sq(float v) {
        return v * v;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        scaler.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                spinning = false;
                lastX = e.getX();
                lastY = e.getY();
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!scaler.isInProgress() && e.getPointerCount() == 1) {
                    yaw += (e.getX() - lastX) * 0.01f;
                    pitch = Math.max(-1.4f, Math.min(1.4f, pitch + (e.getY() - lastY) * 0.01f));
                    invalidate();
                }
                lastX = e.getX();
                lastY = e.getY();
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float focal = Math.min(w, h) * 0.9f;
        float dist = radius * 2.0f / zoom;
        float sy = (float) Math.sin(yaw);
        float cyw = (float) Math.cos(yaw);
        float sp = (float) Math.sin(pitch);
        float cp = (float) Math.cos(pitch);
        float stroke = Math.max(2f, Math.min(w, h) / 300f);
        float[] p1 = new float[3];
        float[] p2 = new float[3];
        for (int i = 0; i < model.segments.size(); i++) {
            float[] s = model.segments.get(i);
            project(s[0], s[1], s[2], sy, cyw, sp, cp, dist, p1);
            project(s[3], s[4], s[5], sy, cyw, sp, cp, dist, p2);
            if (p1[2] < 0.05f || p2[2] < 0.05f) {
                continue;
            }
            paint.setColor(model.colors.get(i));
            paint.setStrokeWidth(stroke);
            canvas.drawLine(w / 2 + focal * p1[0] / p1[2], h / 2 - focal * p1[1] / p1[2],
                    w / 2 + focal * p2[0] / p2[2], h / 2 - focal * p2[1] / p2[2], paint);
        }
        if (spinning) {
            yaw += 0.006f;
            postInvalidateOnAnimation();
        }
    }

    private void project(float x, float y, float z, float sy, float cyw, float sp, float cp, float dist, float[] out) {
        x -= cx;
        y -= cy;
        z -= cz;
        float x1 = x * cyw - z * sy;
        float z1 = x * sy + z * cyw;
        float y2 = y * cp - z1 * sp;
        float z2 = y * sp + z1 * cp;
        out[0] = x1;
        out[1] = y2;
        out[2] = z2 + dist;
    }
}
