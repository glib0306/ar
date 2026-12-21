package com.aaris.ar;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLUtils;

import com.aaris.scene.LineModel;
import com.aaris.gltf.GltfModel;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * A model uploaded to the GPU: triangle parts from a glTF file, or coloured lines from a line model.
 * Create, draw and release it on the GL thread only.
 */
public final class GpuModel {
    private static final String VS = "uniform mat4 u_Mvp; uniform mat4 u_Model; attribute vec3 a_Pos; attribute vec3 a_Nrm;"
            + "attribute vec2 a_Uv; attribute vec4 a_Col; varying vec3 v_Nrm; varying vec2 v_Uv; varying vec4 v_Col;"
            + "void main(){ gl_Position = u_Mvp * vec4(a_Pos, 1.0); v_Nrm = mat3(u_Model) * a_Nrm; v_Uv = a_Uv; v_Col = a_Col;"
            + " gl_PointSize = 1.0; }";
    private static final String FS = "precision mediump float; uniform vec4 u_Color; uniform vec3 u_Light; uniform float u_Lit;"
            + "uniform float u_UseTex; uniform sampler2D u_Tex; uniform vec4 u_Tint; varying vec3 v_Nrm; varying vec2 v_Uv; varying vec4 v_Col;"
            + "void main(){ vec4 c = u_Color * v_Col; if (u_UseTex > 0.5) { c *= texture2D(u_Tex, v_Uv); }"
            + " float d = u_Lit > 0.5 ? 0.45 + 0.55 * abs(dot(normalize(v_Nrm), u_Light)) : 1.0;"
            + " vec3 rgb = mix(c.rgb * d, u_Tint.rgb, u_Tint.a); gl_FragColor = vec4(rgb, c.a); }";

    private static int program;
    private static int aPos;
    private static int aNrm;
    private static int aUv;
    private static int aCol;
    private static int uMvp;
    private static int uModel;
    private static int uColor;
    private static int uLight;
    private static int uLit;
    private static int uUseTex;
    private static int uTex;
    private static int uTint;

    private static final class Piece {
        int vbo;        // interleaved pos(3) nrm(3) uv(2) col(4)
        int ibo;
        int count;
        int mode;
        int indexType;
        float[] color;
        int texture;
        boolean blend;
        boolean doubleSided;
        String name;
    }

    private final List<Piece> pieces = new ArrayList<>();
    private final List<Integer> textures = new ArrayList<>();

    /** Call once per new GL context (for example in onSurfaceCreated) before creating models. */
    public static void init() {
        program = GlUtil.program(VS, FS);
        aPos = GLES20.glGetAttribLocation(program, "a_Pos");
        aNrm = GLES20.glGetAttribLocation(program, "a_Nrm");
        aUv = GLES20.glGetAttribLocation(program, "a_Uv");
        aCol = GLES20.glGetAttribLocation(program, "a_Col");
        uMvp = GLES20.glGetUniformLocation(program, "u_Mvp");
        uModel = GLES20.glGetUniformLocation(program, "u_Model");
        uColor = GLES20.glGetUniformLocation(program, "u_Color");
        uLight = GLES20.glGetUniformLocation(program, "u_Light");
        uLit = GLES20.glGetUniformLocation(program, "u_Lit");
        uUseTex = GLES20.glGetUniformLocation(program, "u_UseTex");
        uTex = GLES20.glGetUniformLocation(program, "u_Tex");
        uTint = GLES20.glGetUniformLocation(program, "u_Tint");
    }

    public static GpuModel of(GltfModel m) {
        GpuModel g = new GpuModel();
        int[] tex = new int[m.images.size()];
        for (int i = 0; i < tex.length; i++) {
            tex[i] = m.images.get(i) == null ? 0 : uploadTexture(m.images.get(i).data);
            if (tex[i] != 0) {
                g.textures.add(tex[i]);
            }
        }
        for (GltfModel.Part p : m.parts) {
            int n = p.positions.length / 3;
            FloatBuffer fb = ByteBuffer.allocateDirect(n * 12 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            for (int i = 0; i < n; i++) {
                fb.put(p.positions, 3 * i, 3).put(p.normals, 3 * i, 3);
                if (p.uvs != null) {
                    fb.put(p.uvs, 2 * i, 2);
                } else {
                    fb.put(0f).put(0f);
                }
                if (p.colors != null) {
                    fb.put(p.colors, 4 * i, 4);
                } else {
                    fb.put(1f).put(1f).put(1f).put(1f);
                }
            }
            Piece piece = new Piece();
            piece.vbo = buffer(GLES20.GL_ARRAY_BUFFER, fb.position(0), n * 12 * 4);
            indices(piece, p.indices, n);
            piece.mode = GLES20.GL_TRIANGLES;
            piece.color = p.baseColor.clone();
            piece.texture = p.image >= 0 && p.image < tex.length ? tex[p.image] : 0;
            piece.blend = p.blend || p.baseColor[3] < 0.999f;
            piece.doubleSided = p.doubleSided;
            piece.name = p.name;
            g.pieces.add(piece);
        }
        return g;
    }

    public static GpuModel of(LineModel m) {
        GpuModel g = new GpuModel();
        int n = m.vertexCount();
        if (n == 0) {
            return g;
        }
        FloatBuffer fb = ByteBuffer.allocateDirect(n * 12 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for (int i = 0; i < n; i++) {
            int c = m.colors[i];
            fb.put(m.points, 3 * i, 3).put(0f).put(1f).put(0f).put(0f).put(0f)
                    .put(((c >> 16) & 0xFF) / 255f).put(((c >> 8) & 0xFF) / 255f).put((c & 0xFF) / 255f).put(1f);
        }
        Piece piece = new Piece();
        piece.vbo = buffer(GLES20.GL_ARRAY_BUFFER, fb.position(0), n * 12 * 4);
        int[] idx = new int[n];
        for (int i = 0; i < n; i++) {
            idx[i] = i;
        }
        indices(piece, idx, n);
        piece.mode = GLES20.GL_LINES;
        piece.color = new float[]{1, 1, 1, 1};
        g.pieces.add(piece);
        return g;
    }

    /** 16-bit indices when they fit (always supported in GLES 2), otherwise 32-bit (OES_element_index_uint). */
    private static void indices(Piece piece, int[] idx, int vertices) {
        if (vertices <= 65536) {
            java.nio.ShortBuffer sb = ByteBuffer.allocateDirect(idx.length * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
            for (int i : idx) {
                sb.put((short) i);
            }
            sb.position(0);
            piece.ibo = buffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, sb, idx.length * 2);
            piece.indexType = GLES20.GL_UNSIGNED_SHORT;
        } else {
            IntBuffer ib = ByteBuffer.allocateDirect(idx.length * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
            ib.put(idx).position(0);
            piece.ibo = buffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ib, idx.length * 4);
            piece.indexType = GLES20.GL_UNSIGNED_INT;
        }
        piece.count = idx.length;
    }

    private static int buffer(int target, java.nio.Buffer data, int bytes) {
        int[] id = new int[1];
        GLES20.glGenBuffers(1, id, 0);
        GLES20.glBindBuffer(target, id[0]);
        GLES20.glBufferData(target, bytes, data, GLES20.GL_STATIC_DRAW);
        GLES20.glBindBuffer(target, 0);
        return id[0];
    }

    private static int uploadTexture(byte[] encoded) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(encoded, 0, encoded.length, o);
        int sample = 1;
        // Texture management: limit textures to 2048 px so large models still fit in GPU memory.
        while (o.outWidth / sample > 2048 || o.outHeight / sample > 2048) {
            sample *= 2;
        }
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeByteArray(encoded, 0, encoded.length, o);
        if (bmp == null) {
            return 0;
        }
        int[] id = new int[1];
        GLES20.glGenTextures(1, id, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0);
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
        bmp.recycle();
        return id[0];
    }

    /**
     * Draws the model. pass 0 draws opaque parts, pass 1 transparent ones (draw all opaque models
     * first). highlight names a part to tint, or null; selected tints the whole model.
     */
    public void draw(float[] mvp, float[] model, int pass, String highlight, boolean selected) {
        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
        GLES20.glUniform3f(uLight, 0.35f, 0.85f, 0.40f);
        GLES20.glUniform1i(uTex, 0);
        int stride = 12 * 4;
        for (Piece p : pieces) {
            if (p.blend != (pass == 1)) {
                continue;
            }
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, p.vbo);
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0);
            GLES20.glEnableVertexAttribArray(aPos);
            GLES20.glVertexAttribPointer(aNrm, 3, GLES20.GL_FLOAT, false, stride, 12);
            GLES20.glEnableVertexAttribArray(aNrm);
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, 24);
            GLES20.glEnableVertexAttribArray(aUv);
            GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, stride, 32);
            GLES20.glEnableVertexAttribArray(aCol);
            GLES20.glUniform4fv(uColor, 1, p.color, 0);
            GLES20.glUniform1f(uLit, p.mode == GLES20.GL_TRIANGLES ? 1f : 0f);
            boolean hot = selected || (highlight != null && highlight.equals(p.name));
            GLES20.glUniform4f(uTint, 1f, 0.85f, 0.2f, hot ? 0.45f : 0f);
            if (p.texture != 0) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, p.texture);
                GLES20.glUniform1f(uUseTex, 1f);
            } else {
                GLES20.glUniform1f(uUseTex, 0f);
            }
            if (p.doubleSided || p.mode != GLES20.GL_TRIANGLES) {
                GLES20.glDisable(GLES20.GL_CULL_FACE);
            } else {
                GLES20.glEnable(GLES20.GL_CULL_FACE);
            }
            if (p.mode == GLES20.GL_LINES) {
                GLES20.glLineWidth(3f);
            }
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, p.ibo);
            GLES20.glDrawElements(p.mode, p.count, p.indexType, 0);
        }
        GLES20.glDisableVertexAttribArray(aPos);
        GLES20.glDisableVertexAttribArray(aNrm);
        GLES20.glDisableVertexAttribArray(aUv);
        GLES20.glDisableVertexAttribArray(aCol);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
    }

    public boolean hasTransparentParts() {
        for (Piece p : pieces) {
            if (p.blend) {
                return true;
            }
        }
        return false;
    }

    public void release() {
        for (Piece p : pieces) {
            GLES20.glDeleteBuffers(2, new int[]{p.vbo, p.ibo}, 0);
        }
        pieces.clear();
        for (int t : textures) {
            GLES20.glDeleteTextures(1, new int[]{t}, 0);
        }
        textures.clear();
    }
}
