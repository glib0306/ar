package com.aaris.ar;

import android.opengl.GLES11Ext;
import android.opengl.GLES20;

import com.google.ar.core.Coordinates2d;
import com.google.ar.core.Frame;

import java.nio.FloatBuffer;

/** Draws the ARCore camera image as a full-screen background. */
public final class BackgroundRenderer {
    private static final String VS = "attribute vec4 a_Position; attribute vec2 a_TexCoord; varying vec2 v_TexCoord;"
            + "void main(){ gl_Position = a_Position; v_TexCoord = a_TexCoord; }";
    private static final String FS = "#extension GL_OES_EGL_image_external : require\n"
            + "precision mediump float; varying vec2 v_TexCoord; uniform samplerExternalOES sTexture;"
            + "void main(){ gl_FragColor = texture2D(sTexture, v_TexCoord); }";
    private static final float[] QUAD = {-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f};

    private final FloatBuffer quad = GlUtil.floats(8);
    private final FloatBuffer texCoords = GlUtil.floats(8);
    private int textureId = -1;
    private int program;
    private int aPos;
    private int aTex;

    public int textureId() {
        return textureId;
    }

    public void create() {
        int[] tex = new int[1];
        GLES20.glGenTextures(1, tex, 0);
        textureId = tex[0];
        int target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
        GLES20.glBindTexture(target, textureId);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        quad.put(QUAD).position(0);
        program = GlUtil.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "a_Position");
        aTex = GLES20.glGetAttribLocation(program, "a_TexCoord");
    }

    public void draw(Frame frame) {
        if (frame.hasDisplayGeometryChanged()) {
            quad.position(0);
            texCoords.position(0);
            frame.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, quad,
                    Coordinates2d.TEXTURE_NORMALIZED, texCoords);
        }
        if (frame.getTimestamp() == 0) {
            return; // no camera image yet
        }
        quad.position(0);
        texCoords.position(0);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthMask(false);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId);
        GLES20.glUseProgram(program);
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, quad);
        GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 0, texCoords);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glEnableVertexAttribArray(aTex);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(aPos);
        GLES20.glDisableVertexAttribArray(aTex);
        GLES20.glDepthMask(true);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
    }
}
