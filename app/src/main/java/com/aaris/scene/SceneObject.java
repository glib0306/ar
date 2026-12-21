package com.aaris.scene;

import com.aaris.gltf.Mat;

/** A model placed in a scene: position in metres from the scene origin, turn and size. */
public final class SceneObject {
    public long id;
    public String modelKey;
    public String label;
    public float x;
    public float y;
    public float z;
    public float yawDeg;
    public float scale = 1f;

    public SceneObject() {
    }

    public SceneObject(String modelKey, float x, float y, float z, float yawDeg, float scale, String label) {
        this.modelKey = modelKey;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yawDeg = yawDeg;
        this.scale = scale;
        this.label = label;
    }

    public float[] matrix() {
        return Mat.placement(x, y, z, (float) Math.toRadians(yawDeg), scale);
    }

    public SceneObject copy() {
        SceneObject o = new SceneObject(modelKey, x, y, z, yawDeg, scale, label);
        o.id = id;
        return o;
    }

    /** Keeps size between 1 % and 50× and the turn within 0–360°. */
    public void clamp() {
        scale = Math.max(0.01f, Math.min(50f, scale));
        yawDeg = ((yawDeg % 360f) + 360f) % 360f;
    }
}
