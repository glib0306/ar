package com.aaris.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import com.aaris.scene.Ray;
import com.aaris.scene.SceneObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Non-AR 3D view (FR-003 non-AR fallback, SRS 9 3D navigation): an orbiting camera over a ground
 * grid with metre squares. In layout mode objects can be placed, selected, moved, turned and
 * resized; in viewer mode tapping a model names the part under the finger.
 *
 * Gestures: one finger turns the view (or drags the selected object); two fingers pinch to zoom
 * (or resize the selected object) and twist to turn the view (or the selected object).
 */
public class SceneView extends FrameLayout implements GLSurfaceView.Renderer {
    interface Listener {
        /** A tap on empty ground at (x, z), in metres. */
        void onGroundTap(float x, float z);

        /** The selection changed (null when nothing is selected). */
        void onSelect(SceneObject o);

        /** An object was moved, turned or resized by a gesture that just ended. */
        void onEdited(SceneObject o);

        /** Viewer mode: a part was tapped (null for empty space). */
        void onPart(String name, String description);
    }

    private final GLSurfaceView gl;
    private final LabelOverlay overlay;
    final SceneRenderer renderer = new SceneRenderer(true);
    private final List<SceneObject> objects = Collections.synchronizedList(new ArrayList<>());
    private Listener listener;
    private boolean editable = true;
    private long selectedId;
    private volatile String highlight;
    private long nextTempId = -1;

    // Camera (UI thread writes, GL thread reads a snapshot).
    private float targetX;
    private float targetY;
    private float targetZ;
    private float yaw = 0.7f;
    private float pitch = 0.55f;
    private float distance = 8f;
    private int width = 1;
    private int height = 1;

    // Gesture state.
    private float lastX;
    private float lastY;
    private float downX;
    private float downY;
    private long downAt;
    private boolean dragging;
    private boolean draggingObject;
    private float lastSpan;
    private float lastAngle;
    private boolean twoFinger;
    private boolean moved;

    public SceneView(Context c) {
        super(c);
        gl = new GLSurfaceView(c);
        gl.setEGLContextClientVersion(2);
        gl.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        gl.setPreserveEGLContextOnPause(true);
        gl.setRenderer(this);
        gl.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        addView(gl, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        overlay = new LabelOverlay(c);
        addView(overlay, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setContentDescription("3D view. Drag to turn, pinch to zoom.");
    }

    void setListener(Listener l) {
        listener = l;
    }

    /** Layout mode (true) or single-model viewer (false). */
    void setEditable(boolean editable) {
        this.editable = editable;
    }

    void onResume() {
        gl.onResume();
    }

    void onPause() {
        gl.onPause();
    }

    // ------------------------------------------------------------------ content

    void setObjects(List<SceneObject> list) {
        synchronized (objects) {
            objects.clear();
            for (SceneObject o : list) {
                if (o.id == 0) {
                    o.id = nextTempId--;
                }
                objects.add(o);
            }
        }
        selectedId = 0;
        refresh();
    }

    List<SceneObject> objects() {
        synchronized (objects) {
            return new ArrayList<>(objects);
        }
    }

    SceneObject add(SceneObject o) {
        if (o.id == 0) {
            o.id = nextTempId--;
        }
        objects.add(o);
        select(o);
        return o;
    }

    void remove(SceneObject o) {
        objects.remove(o);
        if (o.id == selectedId) {
            select(null);
        }
        refresh();
    }

    SceneObject selected() {
        synchronized (objects) {
            for (SceneObject o : objects) {
                if (o.id == selectedId) {
                    return o;
                }
            }
        }
        return null;
    }

    void select(SceneObject o) {
        selectedId = o == null ? 0 : o.id;
        if (listener != null) {
            listener.onSelect(o);
        }
        refresh();
    }

    void provide(SceneModels.Loaded l) {
        renderer.provide(l);
        refresh();
    }

    /** Points the camera at the middle of everything placed, far enough to see it all. */
    void frameAll() {
        float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
        float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        boolean any = false;
        for (SceneObject o : objects()) {
            SceneModels.Loaded l = renderer.model(o.modelKey);
            if (l == null) {
                continue;
            }
            any = true;
            float r = Math.max(Math.max(Math.abs(l.min[0]), Math.abs(l.max[0])), Math.max(Math.abs(l.min[2]), Math.abs(l.max[2]))) * o.scale;
            min[0] = Math.min(min[0], o.x - r);
            max[0] = Math.max(max[0], o.x + r);
            min[1] = Math.min(min[1], o.y + l.min[1] * o.scale);
            max[1] = Math.max(max[1], o.y + l.max[1] * o.scale);
            min[2] = Math.min(min[2], o.z - r);
            max[2] = Math.max(max[2], o.z + r);
        }
        if (!any) {
            targetX = targetY = targetZ = 0;
            distance = 8f;
        } else {
            targetX = (min[0] + max[0]) / 2;
            targetY = (min[1] + max[1]) / 2;
            targetZ = (min[2] + max[2]) / 2;
            float size = Math.max(max[0] - min[0], Math.max(max[1] - min[1], max[2] - min[2]));
            distance = Math.max(1.2f, size * 1.6f);
        }
        refresh();
    }

    void refresh() {
        gl.requestRender();
        overlay.postInvalidateOnAnimation();
    }

    // ------------------------------------------------------------------ camera

    private float[] eye() {
        float cp = (float) Math.cos(pitch);
        return new float[]{targetX + distance * cp * (float) Math.sin(yaw), targetY + distance * (float) Math.sin(pitch),
                targetZ + distance * cp * (float) Math.cos(yaw)};
    }

    private float[] viewMatrix() {
        float[] e = eye();
        float[] v = new float[16];
        Matrix.setLookAtM(v, 0, e[0], e[1], e[2], targetX, targetY, targetZ, 0, 1, 0);
        return v;
    }

    private float[] projMatrix() {
        float[] p = new float[16];
        Matrix.perspectiveM(p, 0, 50f, width / (float) Math.max(1, height), Math.max(0.01f, distance / 200f), distance * 20f + 100f);
        return p;
    }

    private Ray rayAt(float sx, float sy) {
        float[] vp = new float[16];
        Matrix.multiplyMM(vp, 0, projMatrix(), 0, viewMatrix(), 0);
        float[] inv = new float[16];
        Matrix.invertM(inv, 0, vp, 0);
        float nx = sx / width * 2f - 1f;
        float ny = 1f - sy / height * 2f;
        float[] near = new float[4];
        float[] far = new float[4];
        Matrix.multiplyMV(near, 0, inv, 0, new float[]{nx, ny, -1, 1}, 0);
        Matrix.multiplyMV(far, 0, inv, 0, new float[]{nx, ny, 1, 1}, 0);
        for (int i = 0; i < 3; i++) {
            near[i] /= near[3];
            far[i] /= far[3];
        }
        return new Ray(new float[]{near[0], near[1], near[2]}, new float[]{far[0] - near[0], far[1] - near[1], far[2] - near[2]});
    }

    /** Nearest object under the screen point, and the part name for glTF models. */
    private Object[] pick(float sx, float sy) {
        Ray ray = rayAt(sx, sy);
        float best = Float.MAX_VALUE;
        Object[] hit = null;
        for (SceneObject o : objects()) {
            SceneModels.Loaded l = renderer.model(o.modelKey);
            if (l == null) {
                continue;
            }
            float[] m = o.matrix();
            Ray local = ray.toLocal(m);
            float boxT = local.box(l.min, l.max);
            if (boxT < 0) {
                continue;
            }
            String part = null;
            float t;
            if (l.gltf != null) {
                float[] p = local.pick(l.gltf);
                if (p == null) {
                    continue;
                }
                t = p[0] * o.scale;
                part = l.gltf.parts.get((int) p[1]).name;
            } else {
                t = boxT * o.scale; // line models: the bounding box is the tap target
            }
            if (t < best) {
                best = t;
                hit = new Object[]{o, part, l.gltf != null ? l.gltf.parts.get(partIndex(l, part)).description : null};
            }
        }
        return hit;
    }

    private static int partIndex(SceneModels.Loaded l, String name) {
        for (int i = 0; i < l.gltf.parts.size(); i++) {
            if (l.gltf.parts.get(i).name != null && l.gltf.parts.get(i).name.equals(name)) {
                return i;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ gestures

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        getParent().requestDisallowInterceptTouchEvent(true);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = lastX = e.getX();
                downY = lastY = e.getY();
                downAt = e.getEventTime();
                moved = false;
                dragging = true;
                twoFinger = false;
                SceneObject sel = selected();
                draggingObject = false;
                if (editable && sel != null) {
                    Object[] hit = pick(e.getX(), e.getY());
                    draggingObject = hit != null && hit[0] == sel;
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() == 2) {
                    twoFinger = true;
                    draggingObject = false;
                    lastSpan = span(e);
                    lastAngle = angle(e);
                }
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (twoFinger && e.getPointerCount() >= 2) {
                    float sp = span(e);
                    float an = angle(e);
                    float factor = lastSpan > 10 ? sp / lastSpan : 1f;
                    float turn = an - lastAngle;
                    if (turn > Math.PI) {
                        turn -= 2 * Math.PI;
                    } else if (turn < -Math.PI) {
                        turn += 2 * Math.PI;
                    }
                    SceneObject sel = editable ? selected() : null;
                    if (sel != null) {
                        sel.scale *= factor;
                        sel.yawDeg -= (float) Math.toDegrees(turn);
                        sel.clamp();
                    } else {
                        distance = Math.max(0.3f, Math.min(800f, distance / factor));
                        yaw -= turn;
                    }
                    lastSpan = sp;
                    lastAngle = an;
                    moved = true;
                    refresh();
                    return true;
                }
                if (!dragging || twoFinger) {
                    return true;
                }
                float dx = e.getX() - lastX;
                float dy = e.getY() - lastY;
                if (Math.abs(e.getX() - downX) + Math.abs(e.getY() - downY) > 12) {
                    moved = true;
                }
                if (draggingObject && moved) {
                    SceneObject sel = selected();
                    Ray r = rayAt(e.getX(), e.getY());
                    float t = sel == null ? Float.NaN : r.hitPlaneY(sel.y);
                    if (!Float.isNaN(t)) {
                        float[] p = r.at(t);
                        // Keep the object under the finger within the visible grid.
                        sel.x = Math.max(-200, Math.min(200, p[0]));
                        sel.z = Math.max(-200, Math.min(200, p[2]));
                    }
                } else if (moved) {
                    yaw -= dx * 0.008f;
                    pitch = Math.max(0.05f, Math.min(1.5f, pitch + dy * 0.008f));
                }
                lastX = e.getX();
                lastY = e.getY();
                refresh();
                return true;
            }
            case MotionEvent.ACTION_UP: {
                boolean tap = !moved && !twoFinger && e.getEventTime() - downAt < 500;
                if (tap) {
                    performClick();
                    onTap(e.getX(), e.getY());
                } else if ((draggingObject || twoFinger) && editable && selected() != null && listener != null) {
                    listener.onEdited(selected());
                }
                dragging = false;
                draggingObject = false;
                twoFinger = false;
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                draggingObject = false;
                twoFinger = false;
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void onTap(float x, float y) {
        Object[] hit = pick(x, y);
        if (!editable) {
            highlight = hit == null ? null : (String) hit[1];
            if (listener != null) {
                listener.onPart(highlight, hit == null ? null : (String) hit[2]);
            }
            refresh();
            return;
        }
        if (hit != null) {
            select((SceneObject) hit[0]);
            return;
        }
        if (selectedId != 0) {
            select(null);
        }
        Ray r = rayAt(x, y);
        float t = r.hitPlaneY(0);
        if (!Float.isNaN(t) && listener != null) {
            float[] p = r.at(t);
            listener.onGroundTap(p[0], p[2]);
        }
    }

    private static float span(MotionEvent e) {
        return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
    }

    private static float angle(MotionEvent e) {
        return (float) Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0));
    }

    // ------------------------------------------------------------------ GL

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        GLES20.glClearColor(0.043f, 0.122f, 0.078f, 1f);
        renderer.onSurfaceCreated();
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int w, int h) {
        GLES20.glViewport(0, 0, w, h);
        width = w;
        height = h;
        post(this::refresh);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        List<SceneRenderer.LabelSpot> spots = renderer.draw(objects(), viewMatrix(), projMatrix(), null, selectedId,
                highlight, width, height);
        overlay.setSpots(spots);
    }

    /** Labels drawn over the 3D view. */
    static final class LabelOverlay extends View {
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private volatile List<SceneRenderer.LabelSpot> spots = new ArrayList<>();

        LabelOverlay(Context c) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            text.setTextSize(13 * d);
            text.setColor(0xFFFFFFFF);
            line.setStrokeWidth(1.5f * d);
            line.setColor(0xCC3DDC5A);
            setWillNotDraw(false);
        }

        void setSpots(List<SceneRenderer.LabelSpot> s) {
            spots = s;
            postInvalidateOnAnimation();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float d = getResources().getDisplayMetrics().density;
            for (SceneRenderer.LabelSpot s : spots) {
                float w = text.measureText(s.text);
                // Keep the label on screen even when the top of the model is above the view.
                float top = Math.max(26 * d, Math.min(getHeight() - 8 * d, s.y - 34 * d));
                float x = Math.max(w / 2 + 10 * d, Math.min(getWidth() - w / 2 - 10 * d, s.x));
                RectF r = new RectF(x - w / 2 - 8 * d, top - 16 * d, x + w / 2 + 8 * d, top + 6 * d);
                box.setColor(s.selected ? 0xE6B8860B : 0xD90B1F14);
                if (s.y > top + 6 * d) {
                    canvas.drawLine(x, top + 6 * d, s.x, s.y, line);
                }
                canvas.drawRoundRect(r, 6 * d, 6 * d, box);
                canvas.drawText(s.text, x - w / 2, top, text);
            }
        }
    }
}
