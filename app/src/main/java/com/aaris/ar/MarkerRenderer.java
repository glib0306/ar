package com.aaris.ar;

import android.opengl.GLES20;

import java.nio.FloatBuffer;
import java.util.List;

/** Draws anchor markers as points joined by lines in world space. */
public final class MarkerRenderer {
    private static final String VS = "uniform mat4 u_Mvp; uniform float u_Size; attribute vec4 a_Position;"
            + "void main(){ gl_Position = u_Mvp * a_Position; gl_PointSize = u_Size; }";
    private static final String FS = "precision mediump float; uniform vec4 u_Color;"
            + "void main(){ gl_FragColor = u_Color; }";
    private static final int MAX = 64;

    private final FloatBuffer buf = GlUtil.floats(MAX * 3 + 3);
    private int program;
    private int aPos;
    private int uMvp;
    private int uColor;
    private int uSize;

    public void create() {
        program = GlUtil.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "a_Position");
        uMvp = GLES20.glGetUniformLocation(program, "u_Mvp");
        uColor = GLES20.glGetUniformLocation(program, "u_Color");
        uSize = GLES20.glGetUniformLocation(program, "u_Size");
    }

    /** points: world positions {x,y,z}; closed draws the polygon outline back to the first point. */
    public void draw(List<float[]> points, float[] viewProj, boolean closed) {
        int n = Math.min(points.size(), MAX);
        if (n == 0) {
            return;
        }
        buf.clear();
        for (int i = 0; i < n; i++) {
            buf.put(points.get(i));
        }
        if (closed && n >= 3) {
            buf.put(points.get(0));
        }
        int count = buf.position() / 3;
        buf.position(0);
        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, viewProj, 0);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, buf);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glLineWidth(6f);
        GLES20.glUniform4f(uColor, 0.30f, 0.90f, 0.35f, 1f);
        GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, count);
        GLES20.glUniform1f(uSize, 28f);
        GLES20.glUniform4f(uColor, 1f, 1f, 1f, 1f);
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, n);
        GLES20.glDisableVertexAttribArray(aPos);
    }
}
