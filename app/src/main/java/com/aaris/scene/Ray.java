package com.aaris.scene;

import com.aaris.gltf.GltfModel;
import com.aaris.gltf.Mat;

/** Rays for tapping 3D content: screen to world, ground-plane hits and triangle picking. */
public final class Ray {
    public final float[] origin;
    public final float[] dir;

    public Ray(float[] origin, float[] dir) {
        this.origin = origin;
        float len = (float) Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]);
        this.dir = new float[]{dir[0] / len, dir[1] / len, dir[2] / len};
    }

    /** Distance along the ray to the horizontal plane y = h, or NaN when it is not hit in front. */
    public float hitPlaneY(float h) {
        if (Math.abs(dir[1]) < 1e-6f) {
            return Float.NaN;
        }
        float t = (h - origin[1]) / dir[1];
        return t > 0 ? t : Float.NaN;
    }

    public float[] at(float t) {
        return new float[]{origin[0] + dir[0] * t, origin[1] + dir[1] * t, origin[2] + dir[2] * t};
    }

    /** The ray in the local space of an object placed with the given model matrix (rigid + uniform scale). */
    public Ray toLocal(float[] model) {
        float[] inv = invertPlacement(model);
        float[] o = Mat.transformPoint(inv, origin[0], origin[1], origin[2]);
        float[] e = Mat.transformPoint(inv, origin[0] + dir[0], origin[1] + dir[1], origin[2] + dir[2]);
        return new Ray(o, new float[]{e[0] - o[0], e[1] - o[1], e[2] - o[2]});
    }

    /** Inverse of a matrix made of rotation, uniform scale and translation. */
    static float[] invertPlacement(float[] m) {
        float s2 = m[0] * m[0] + m[1] * m[1] + m[2] * m[2];
        float[] inv = new float[16];
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                inv[c * 4 + r] = m[r * 4 + c] / s2; // transpose divided by scale²
            }
        }
        for (int r = 0; r < 3; r++) {
            inv[12 + r] = -(inv[r] * m[12] + inv[4 + r] * m[13] + inv[8 + r] * m[14]);
        }
        inv[15] = 1;
        return inv;
    }

    /**
     * Nearest triangle of a glTF model hit by this ray (in the model's local space).
     * Returns {distance, part index} or null.
     */
    public float[] pick(GltfModel model) {
        float best = Float.MAX_VALUE;
        int bestPart = -1;
        for (int p = 0; p < model.parts.size(); p++) {
            GltfModel.Part part = model.parts.get(p);
            float[] v = part.positions;
            int[] idx = part.indices;
            for (int t = 0; t + 2 < idx.length; t += 3) {
                float d = triangle(v, 3 * idx[t], 3 * idx[t + 1], 3 * idx[t + 2]);
                if (d > 0 && d < best) {
                    best = d;
                    bestPart = p;
                }
            }
        }
        return bestPart < 0 ? null : new float[]{best, bestPart};
    }

    /** Möller–Trumbore, both faces. Returns the distance or -1. */
    float triangle(float[] v, int a, int b, int c) {
        float e1x = v[b] - v[a];
        float e1y = v[b + 1] - v[a + 1];
        float e1z = v[b + 2] - v[a + 2];
        float e2x = v[c] - v[a];
        float e2y = v[c + 1] - v[a + 1];
        float e2z = v[c + 2] - v[a + 2];
        float px = dir[1] * e2z - dir[2] * e2y;
        float py = dir[2] * e2x - dir[0] * e2z;
        float pz = dir[0] * e2y - dir[1] * e2x;
        float det = e1x * px + e1y * py + e1z * pz;
        if (Math.abs(det) < 1e-12f) {
            return -1;
        }
        float inv = 1f / det;
        float tx = origin[0] - v[a];
        float ty = origin[1] - v[a + 1];
        float tz = origin[2] - v[a + 2];
        float u = (tx * px + ty * py + tz * pz) * inv;
        if (u < 0 || u > 1) {
            return -1;
        }
        float qx = ty * e1z - tz * e1y;
        float qy = tz * e1x - tx * e1z;
        float qz = tx * e1y - ty * e1x;
        float w = (dir[0] * qx + dir[1] * qy + dir[2] * qz) * inv;
        if (w < 0 || u + w > 1) {
            return -1;
        }
        float t = (e2x * qx + e2y * qy + e2z * qz) * inv;
        return t > 1e-5f ? t : -1;
    }

    /** Whether the ray passes through an axis-aligned box; returns the entry distance or -1. */
    public float box(float[] min, float[] max) {
        float t0 = 0;
        float t1 = Float.MAX_VALUE;
        for (int k = 0; k < 3; k++) {
            if (Math.abs(dir[k]) < 1e-9f) {
                if (origin[k] < min[k] || origin[k] > max[k]) {
                    return -1;
                }
                continue;
            }
            float a = (min[k] - origin[k]) / dir[k];
            float b = (max[k] - origin[k]) / dir[k];
            t0 = Math.max(t0, Math.min(a, b));
            t1 = Math.min(t1, Math.max(a, b));
            if (t0 > t1) {
                return -1;
            }
        }
        return t0;
    }
}
