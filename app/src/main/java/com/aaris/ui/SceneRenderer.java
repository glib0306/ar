package com.aaris.ui;

import android.opengl.GLES20;
import android.opengl.Matrix;

import com.aaris.ar.GpuModel;
import com.aaris.scene.LineModel;
import com.aaris.scene.SceneObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws placed models with OpenGL ES 2 (shared by the 3D layout view and the AR view).
 * Models arrive from a background loader through {@link #provide} and are uploaded on the GL thread.
 */
final class SceneRenderer {
    /** Where an object's label goes on screen, in pixels. */
    static final class LabelSpot {
        final String text;
        final float x;
        final float y;
        final boolean selected;

        LabelSpot(String text, float x, float y, boolean selected) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.selected = selected;
        }
    }

    private final Map<String, SceneModels.Loaded> loaded = new HashMap<>();
    private final Map<String, GpuModel> gpu = new HashMap<>();
    private GpuModel grid;
    private final boolean drawGrid;
    private final float[] mvp = new float[16];
    private final float[] vp = new float[16];

    SceneRenderer(boolean drawGrid) {
        this.drawGrid = drawGrid;
    }

    /** Any thread: makes a loaded model available for drawing. */
    synchronized void provide(SceneModels.Loaded l) {
        loaded.put(l.key, l);
        GpuModel old = gpu.remove(l.key);
        if (old != null) {
            pendingRelease.add(old);
        }
    }

    synchronized SceneModels.Loaded model(String key) {
        return loaded.get(key);
    }

    private final List<GpuModel> pendingRelease = new ArrayList<>();

    /** GL thread: call from onSurfaceCreated. Earlier GPU objects died with the old context. */
    synchronized void onSurfaceCreated() {
        GpuModel.init();
        gpu.clear();
        pendingRelease.clear();
        grid = drawGrid ? GpuModel.of(grid(30, 1f)) : null;
    }

    private static LineModel grid(int half, float step) {
        List<float[]> segs = new ArrayList<>();
        List<Integer> cols = new ArrayList<>();
        for (int i = -half; i <= half; i++) {
            int c = i == 0 ? 0xFF3DDC5A : (i % 5 == 0 ? 0xFF2E6B3E : 0xFF173D24);
            segs.add(new float[]{i * step, 0, -half * step, i * step, 0, half * step});
            cols.add(c);
            segs.add(new float[]{-half * step, 0, i * step, half * step, 0, i * step});
            cols.add(c);
        }
        return LineModel.of(segs, cols);
    }

    /**
     * GL thread: draws all objects. origin is an extra transform applied to every object (the AR
     * anchor pose), or null. Returns label positions for objects that have a label.
     */
    synchronized List<LabelSpot> draw(List<SceneObject> objects, float[] view, float[] proj, float[] origin,
                                      long selectedId, String highlightPart, int width, int height) {
        for (GpuModel g : pendingRelease) {
            g.release();
        }
        pendingRelease.clear();
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthMask(true);
        GLES20.glDisable(GLES20.GL_BLEND);
        if (grid != null) {
            float[] model = origin != null ? origin : identity();
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
            grid.draw(mvp, model, 0, null, false);
        }
        List<LabelSpot> labels = new ArrayList<>();
        List<float[]> transparent = new ArrayList<>();
        List<GpuModel> transparentModels = new ArrayList<>();
        List<Boolean> transparentSel = new ArrayList<>();
        for (SceneObject o : objects) {
            GpuModel g = gpuFor(o.modelKey);
            if (g == null) {
                continue;
            }
            float[] model = o.matrix();
            if (origin != null) {
                float[] m = new float[16];
                Matrix.multiplyMM(m, 0, origin, 0, model, 0);
                model = m;
            }
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
            boolean sel = o.id == selectedId && selectedId != 0;
            g.draw(mvp, model, 0, highlightPart, sel);
            if (g.hasTransparentParts()) {
                transparent.add(model);
                transparentModels.add(g);
                transparentSel.add(sel);
            }
            if (o.label != null && !o.label.isEmpty()) {
                SceneModels.Loaded l = loaded.get(o.modelKey);
                float top = l == null ? 1f : l.max[1];
                float[] world = new float[4];
                Matrix.multiplyMV(world, 0, model, 0, new float[]{0, top, 0, 1}, 0);
                float[] clip = new float[4];
                Matrix.multiplyMV(clip, 0, vp, 0, world, 0);
                if (clip[3] > 0.01f) {
                    float sx = (clip[0] / clip[3] * 0.5f + 0.5f) * width;
                    float sy = (1f - (clip[1] / clip[3] * 0.5f + 0.5f)) * height;
                    labels.add(new LabelSpot(o.label, sx, sy, sel));
                }
            }
        }
        if (!transparent.isEmpty()) {
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glDepthMask(false);
            for (int i = 0; i < transparent.size(); i++) {
                Matrix.multiplyMM(mvp, 0, vp, 0, transparent.get(i), 0);
                transparentModels.get(i).draw(mvp, transparent.get(i), 1, highlightPart, transparentSel.get(i));
            }
            GLES20.glDepthMask(true);
            GLES20.glDisable(GLES20.GL_BLEND);
        }
        return labels;
    }

    private GpuModel gpuFor(String key) {
        GpuModel g = gpu.get(key);
        if (g == null) {
            SceneModels.Loaded l = loaded.get(key);
            if (l == null) {
                return null;
            }
            g = l.gltf != null ? GpuModel.of(l.gltf) : GpuModel.of(l.lines);
            gpu.put(key, g);
        }
        return g;
    }

    /** GL thread: frees GPU memory (on pause of the surface or when leaving). */
    synchronized void release() {
        for (GpuModel g : gpu.values()) {
            g.release();
        }
        gpu.clear();
        if (grid != null) {
            grid.release();
            grid = null;
        }
    }

    private static float[] identity() {
        float[] m = new float[16];
        Matrix.setIdentityM(m, 0);
        return m;
    }
}
