package com.aaris.gltf;

/**
 * Column-major 4x4 matrices, as glTF and OpenGL store them. Pure Java so it also runs in unit tests
 * (android.opengl.Matrix does not).
 */
public final class Mat {
    private Mat() {
    }

    public static float[] identity() {
        float[] m = new float[16];
        m[0] = m[5] = m[10] = m[15] = 1f;
        return m;
    }

    /** a × b. */
    public static float[] multiply(float[] a, float[] b) {
        float[] out = new float[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0;
                for (int k = 0; k < 4; k++) {
                    sum += a[k * 4 + row] * b[col * 4 + k];
                }
                out[col * 4 + row] = sum;
            }
        }
        return out;
    }

    /** Translation × rotation (unit quaternion x, y, z, w) × scale. */
    public static float[] trs(float[] t, float[] q, float[] s) {
        float x = q[0];
        float y = q[1];
        float z = q[2];
        float w = q[3];
        float len = (float) Math.sqrt(x * x + y * y + z * z + w * w);
        if (len > 0) {
            x /= len;
            y /= len;
            z /= len;
            w /= len;
        }
        float[] m = new float[16];
        m[0] = (1 - 2 * (y * y + z * z)) * s[0];
        m[1] = (2 * (x * y + z * w)) * s[0];
        m[2] = (2 * (x * z - y * w)) * s[0];
        m[4] = (2 * (x * y - z * w)) * s[1];
        m[5] = (1 - 2 * (x * x + z * z)) * s[1];
        m[6] = (2 * (y * z + x * w)) * s[1];
        m[8] = (2 * (x * z + y * w)) * s[2];
        m[9] = (2 * (y * z - x * w)) * s[2];
        m[10] = (1 - 2 * (x * x + y * y)) * s[2];
        m[12] = t[0];
        m[13] = t[1];
        m[14] = t[2];
        m[15] = 1;
        return m;
    }

    /** Translation, then a turn of yaw radians about the vertical axis, then uniform scale. */
    public static float[] placement(float x, float y, float z, float yawRad, float scale) {
        float half = yawRad / 2;
        return trs(new float[]{x, y, z}, new float[]{0, (float) Math.sin(half), 0, (float) Math.cos(half)},
                new float[]{scale, scale, scale});
    }

    public static float[] transformPoint(float[] m, float x, float y, float z) {
        return new float[]{
                m[0] * x + m[4] * y + m[8] * z + m[12],
                m[1] * x + m[5] * y + m[9] * z + m[13],
                m[2] * x + m[6] * y + m[10] * z + m[14]};
    }

    /** Applies a 3x3 matrix (given as 9 column-major values) and normalises the result. */
    public static float[] transformDirection(float[] n3, float x, float y, float z) {
        float nx = n3[0] * x + n3[3] * y + n3[6] * z;
        float ny = n3[1] * x + n3[4] * y + n3[7] * z;
        float nz = n3[2] * x + n3[5] * y + n3[8] * z;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len == 0) {
            return new float[]{0, 1, 0};
        }
        return new float[]{nx / len, ny / len, nz / len};
    }

    /** Inverse transpose of the upper-left 3x3, for transforming normals. */
    public static float[] normalMatrix(float[] m) {
        float a = m[0];
        float b = m[4];
        float c = m[8];
        float d = m[1];
        float e = m[5];
        float f = m[9];
        float g = m[2];
        float h = m[6];
        float i = m[10];
        float det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g);
        if (Math.abs(det) < 1e-12f) {
            return new float[]{1, 0, 0, 0, 1, 0, 0, 0, 1};
        }
        float inv = 1f / det;
        // Inverse transpose: the cofactor matrix divided by the determinant, column-major.
        return new float[]{
                (e * i - f * h) * inv, -(b * i - c * h) * inv, (b * f - c * e) * inv,
                -(d * i - f * g) * inv, (a * i - c * g) * inv, -(a * f - c * d) * inv,
                (d * h - e * g) * inv, -(a * h - b * g) * inv, (a * e - b * d) * inv};
    }

    public static float determinant3(float[] m) {
        return m[0] * (m[5] * m[10] - m[9] * m[6]) - m[4] * (m[1] * m[10] - m[9] * m[2]) + m[8] * (m[1] * m[6] - m[5] * m[2]);
    }
}
