package com.aaris.gltf;

import com.aaris.ui.I18n;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * A glTF 2.0 model read from a .glb file or a self-contained .gltf file (buffers as data: URIs),
 * flattened to triangle parts in model space (SRS 9: 3D assets in GLB/glTF).
 *
 * Supported: triangle meshes (also strips and fans), node hierarchies with matrix or TRS
 * transforms, normals (computed when missing), COLOR_0, base colour factors and base colour
 * textures (PNG/JPEG, kept as encoded bytes), alpha blending. Not supported: animation, skins,
 * morph targets, sparse accessors and compressed meshes (Draco, meshopt), which are refused with
 * a message rather than drawn wrongly.
 */
public final class GltfModel {
    public static final int MAX_VERTICES = 1_500_000;
    private static final int GLB_MAGIC = 0x46546C67; // "glTF"
    private static final int CHUNK_JSON = 0x4E4F534A;
    private static final int CHUNK_BIN = 0x004E4942;

    /** One drawable piece: a primitive with its node transform applied. */
    public static final class Part {
        public String name;
        public String description;
        /** x,y,z per vertex, model space (metres when the author used metres). */
        public float[] positions;
        public float[] normals;
        /** u,v per vertex, or null. */
        public float[] uvs;
        /** r,g,b,a per vertex, or null. */
        public float[] colors;
        public int[] indices;
        public float[] baseColor = {1f, 1f, 1f, 1f};
        /** Index into {@link GltfModel#images}, or -1. */
        public int image = -1;
        public boolean blend;
        public boolean doubleSided;
    }

    /** An embedded texture image, still encoded (PNG or JPEG). */
    public static final class Image {
        public final String mimeType;
        public final byte[] data;

        Image(String mimeType, byte[] data) {
            this.mimeType = mimeType;
            this.data = data;
        }
    }

    public final List<Part> parts = new ArrayList<>();
    public final List<Image> images = new ArrayList<>();
    public String title;
    public String notes;
    public String copyright;
    public final float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
    public final float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
    public int vertexCount;
    public int triangleCount;

    private JSONObject json;
    private final List<byte[]> buffers = new ArrayList<>();
    private final List<String> skipped = new ArrayList<>();

    private GltfModel() {
    }

    /** Things in the file that were left out (for example line primitives). Empty when complete. */
    public List<String> skipped() {
        return skipped;
    }

    /** Parses a .glb or .gltf file. Throws IllegalArgumentException with a readable message. */
    public static GltfModel parse(byte[] file) {
        GltfModel m = new GltfModel();
        try {
            if (file.length >= 12 && ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN).getInt(0) == GLB_MAGIC) {
                m.readGlb(file);
            } else {
                String text = new String(file, StandardCharsets.UTF_8).trim();
                if (!text.startsWith("{")) {
                    throw new IllegalArgumentException("This is not a glTF model (.glb or .gltf).");
                }
                m.json = new JSONObject(text);
            }
            m.build();
        } catch (JSONException e) {
            throw new IllegalArgumentException("The model's description (JSON) is damaged.");
        } catch (IndexOutOfBoundsException | java.nio.BufferUnderflowException e) {
            throw new IllegalArgumentException("The model refers to data outside its buffers. The file may be damaged.");
        }
        if (m.parts.isEmpty()) {
            throw new IllegalArgumentException("The model contains no triangle meshes to show.");
        }
        return m;
    }

    private void readGlb(byte[] file) throws JSONException {
        ByteBuffer b = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
        int version = b.getInt(4);
        if (version != 2) {
            throw new IllegalArgumentException("Only glTF 2.0 is supported (this file is version " + version + ").");
        }
        long length = b.getInt(8) & 0xFFFFFFFFL;
        if (length > file.length) {
            throw new IllegalArgumentException("The model file is incomplete (perhaps it did not finish copying).");
        }
        int at = 12;
        while (at + 8 <= length) {
            int chunkLength = b.getInt(at);
            int type = b.getInt(at + 4);
            if (chunkLength < 0 || at + 8L + chunkLength > length) {
                throw new IllegalArgumentException("The model file is damaged (bad chunk length).");
            }
            if (type == CHUNK_JSON && json == null) {
                json = new JSONObject(new String(file, at + 8, chunkLength, StandardCharsets.UTF_8));
            } else if (type == CHUNK_BIN && buffers.isEmpty()) {
                byte[] bin = new byte[chunkLength];
                System.arraycopy(file, at + 8, bin, 0, chunkLength);
                buffers.add(bin);
            }
            at += 8 + chunkLength;
        }
        if (json == null) {
            throw new IllegalArgumentException("The model file has no glTF description.");
        }
    }

    private void build() throws JSONException {
        JSONObject asset = json.optJSONObject("asset");
        if (asset == null || !asset.optString("version", "").startsWith("2")) {
            throw new IllegalArgumentException("Only glTF 2.0 is supported.");
        }
        copyright = asset.optString("copyright", null);
        JSONArray required = json.optJSONArray("extensionsRequired");
        if (required != null && required.length() > 0) {
            List<String> names = new ArrayList<>();
            for (int i = 0; i < required.length(); i++) {
                String ext = required.getString(i);
                if (!"KHR_materials_unlit".equals(ext)) {
                    names.add(ext);
                }
            }
            if (!names.isEmpty()) {
                throw new IllegalArgumentException("The model needs " + String.join(", ", names)
                        + ", which AARIS cannot read. Export it again without compression.");
            }
        }
        loadBuffers();
        loadImages();

        JSONArray scenes = json.optJSONArray("scenes");
        JSONArray roots;
        if (scenes != null && scenes.length() > 0) {
            JSONObject scene = scenes.getJSONObject(Math.min(Math.max(0, json.optInt("scene", 0)), scenes.length() - 1));
            title = I18n.t(scene.optString("name", null));
            JSONObject extras = scene.optJSONObject("extras");
            notes = extras == null ? null : I18n.t(extras.optString("notes", null));
            roots = scene.optJSONArray("nodes");
        } else {
            roots = null;
        }
        JSONArray nodes = json.optJSONArray("nodes");
        if (roots == null) {
            // No scene: draw every node that is not a child of another.
            roots = new JSONArray();
            if (nodes != null) {
                boolean[] child = new boolean[nodes.length()];
                for (int i = 0; i < nodes.length(); i++) {
                    JSONArray ch = nodes.getJSONObject(i).optJSONArray("children");
                    for (int k = 0; ch != null && k < ch.length(); k++) {
                        int c = ch.getInt(k);
                        if (c >= 0 && c < child.length) {
                            child[c] = true;
                        }
                    }
                }
                for (int i = 0; i < child.length; i++) {
                    if (!child[i]) {
                        roots.put(i);
                    }
                }
            }
        }
        float[] identity = Mat.identity();
        for (int i = 0; i < roots.length(); i++) {
            visit(roots.getInt(i), identity, null, 0);
        }
        if (vertexCount == 0) {
            min[0] = min[1] = min[2] = 0;
            max[0] = max[1] = max[2] = 0;
        }
    }

    private void loadBuffers() throws JSONException {
        JSONArray arr = json.optJSONArray("buffers");
        if (arr == null) {
            return;
        }
        List<byte[]> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject b = arr.getJSONObject(i);
            String uri = b.optString("uri", null);
            if (uri == null) {
                if (i == 0 && !buffers.isEmpty()) {
                    out.add(buffers.get(0));
                    continue;
                }
                throw new IllegalArgumentException("The model's binary data is missing.");
            }
            out.add(dataUri(uri, "The model uses a separate file (" + uri + "). Choose the .glb version of the model, "
                    + "or a .gltf with its data embedded."));
        }
        buffers.clear();
        buffers.addAll(out);
    }

    private static byte[] dataUri(String uri, String externalMessage) {
        if (!uri.startsWith("data:")) {
            throw new IllegalArgumentException(externalMessage);
        }
        int comma = uri.indexOf(',');
        if (comma < 0 || !uri.substring(0, comma).endsWith(";base64")) {
            throw new IllegalArgumentException("The model's embedded data is not base64.");
        }
        try {
            return Base64.getDecoder().decode(uri.substring(comma + 1));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("The model's embedded data is damaged.");
        }
    }

    private void loadImages() throws JSONException {
        JSONArray arr = json.optJSONArray("images");
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject img = arr.getJSONObject(i);
            byte[] data = null;
            String mime = img.optString("mimeType", null);
            if (img.has("bufferView")) {
                data = view(img.getInt("bufferView"));
            } else if (img.has("uri")) {
                String uri = img.getString("uri");
                if (uri.startsWith("data:")) {
                    data = dataUri(uri, "");
                    if (mime == null) {
                        mime = uri.substring(5, Math.max(5, uri.indexOf(';')));
                    }
                } else {
                    skipped.add("texture " + uri + " (separate file)");
                }
            }
            images.add(data == null ? null : new Image(mime, data));
        }
    }

    private byte[] view(int index) throws JSONException {
        JSONObject v = json.getJSONArray("bufferViews").getJSONObject(index);
        byte[] buf = buffers.get(v.getInt("buffer"));
        int off = v.optInt("byteOffset", 0);
        int len = v.getInt("byteLength");
        if (off < 0 || len < 0 || off + (long) len > buf.length) {
            throw new IndexOutOfBoundsException();
        }
        byte[] out = new byte[len];
        System.arraycopy(buf, off, out, 0, len);
        return out;
    }

    private void visit(int nodeIndex, float[] parent, String inheritedName, int depth) throws JSONException {
        if (depth > 64) {
            throw new IllegalArgumentException("The model's node tree is too deep or loops back on itself.");
        }
        JSONObject node = json.getJSONArray("nodes").getJSONObject(nodeIndex);
        float[] world = Mat.multiply(parent, localMatrix(node));
        String name = node.optString("name", null);
        if (name == null || name.isEmpty()) {
            name = inheritedName;
        }
        String description = null;
        JSONObject extras = node.optJSONObject("extras");
        if (extras != null) {
            description = I18n.t(extras.optString("description", null));
        }
        if (node.has("skin") || node.has("weights")) {
            skipped.add("skin or morph data on " + (name == null ? "a node" : name) + " (drawn in rest pose)");
        }
        if (node.has("mesh")) {
            JSONObject mesh = json.getJSONArray("meshes").getJSONObject(node.getInt("mesh"));
            String partName = I18n.t(name != null ? name : mesh.optString("name", "Part " + (parts.size() + 1)));
            JSONArray prims = mesh.getJSONArray("primitives");
            for (int p = 0; p < prims.length(); p++) {
                Part part = primitive(prims.getJSONObject(p), world);
                if (part != null) {
                    part.name = partName;
                    part.description = description;
                    parts.add(part);
                }
            }
        }
        JSONArray children = node.optJSONArray("children");
        for (int i = 0; children != null && i < children.length(); i++) {
            visit(children.getInt(i), world, name, depth + 1);
        }
    }

    private static float[] localMatrix(JSONObject node) throws JSONException {
        JSONArray m = node.optJSONArray("matrix");
        if (m != null && m.length() == 16) {
            float[] out = new float[16];
            for (int i = 0; i < 16; i++) {
                out[i] = (float) m.getDouble(i);
            }
            return out;
        }
        float[] t = vec(node.optJSONArray("translation"), new float[]{0, 0, 0});
        float[] r = vec(node.optJSONArray("rotation"), new float[]{0, 0, 0, 1});
        float[] s = vec(node.optJSONArray("scale"), new float[]{1, 1, 1});
        return Mat.trs(t, r, s);
    }

    private static float[] vec(JSONArray a, float[] fallback) throws JSONException {
        if (a == null || a.length() != fallback.length) {
            return fallback;
        }
        float[] out = new float[fallback.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = (float) a.getDouble(i);
        }
        return out;
    }

    private Part primitive(JSONObject prim, float[] world) throws JSONException {
        int mode = prim.optInt("mode", 4);
        if (mode < 4 || mode > 6) {
            skipped.add(mode == 0 ? "points" : "lines");
            return null;
        }
        JSONObject attrs = prim.getJSONObject("attributes");
        if (!attrs.has("POSITION")) {
            return null;
        }
        Part part = new Part();
        float[] pos = floats(attrs.getInt("POSITION"), 3);
        int n = pos.length / 3;
        if (vertexCount + n > MAX_VERTICES) {
            throw new IllegalArgumentException("The model is too detailed for a phone (over "
                    + MAX_VERTICES / 1000 + " thousand vertices). Simplify it before importing.");
        }
        float[] nrm = attrs.has("NORMAL") ? floats(attrs.getInt("NORMAL"), 3) : null;
        if (nrm != null && nrm.length != pos.length) {
            nrm = null;
        }
        part.uvs = attrs.has("TEXCOORD_0") ? floats(attrs.getInt("TEXCOORD_0"), 2) : null;
        if (part.uvs != null && part.uvs.length / 2 != n) {
            part.uvs = null;
        }
        if (attrs.has("COLOR_0")) {
            part.colors = colors(attrs.getInt("COLOR_0"), n);
        }
        int[] idx;
        if (prim.has("indices")) {
            idx = ints(prim.getInt("indices"));
            for (int i : idx) {
                if (i < 0 || i >= n) {
                    throw new IllegalArgumentException("The model's triangles refer to missing vertices.");
                }
            }
        } else {
            idx = new int[n];
            for (int i = 0; i < n; i++) {
                idx[i] = i;
            }
        }
        idx = triangles(idx, mode);
        // Transform into model space.
        float[] normalMatrix = Mat.normalMatrix(world);
        for (int i = 0; i < n; i++) {
            float[] p = Mat.transformPoint(world, pos[3 * i], pos[3 * i + 1], pos[3 * i + 2]);
            System.arraycopy(p, 0, pos, 3 * i, 3);
            for (int k = 0; k < 3; k++) {
                min[k] = Math.min(min[k], p[k]);
                max[k] = Math.max(max[k], p[k]);
            }
            if (nrm != null) {
                float[] q = Mat.transformDirection(normalMatrix, nrm[3 * i], nrm[3 * i + 1], nrm[3 * i + 2]);
                System.arraycopy(q, 0, nrm, 3 * i, 3);
            }
        }
        if (Mat.determinant3(world) < 0) {
            // A mirroring transform flips the winding.
            for (int i = 0; i + 2 < idx.length; i += 3) {
                int t = idx[i + 1];
                idx[i + 1] = idx[i + 2];
                idx[i + 2] = t;
            }
        }
        part.positions = pos;
        part.normals = nrm != null ? nrm : computeNormals(pos, idx);
        part.indices = idx;
        material(prim, part);
        vertexCount += n;
        triangleCount += idx.length / 3;
        return part;
    }

    private void material(JSONObject prim, Part part) throws JSONException {
        if (!prim.has("material")) {
            part.baseColor = new float[]{0.8f, 0.8f, 0.8f, 1f};
            return;
        }
        JSONObject mat = json.getJSONArray("materials").getJSONObject(prim.getInt("material"));
        part.doubleSided = mat.optBoolean("doubleSided", false);
        part.blend = "BLEND".equals(mat.optString("alphaMode", "OPAQUE"));
        JSONObject pbr = mat.optJSONObject("pbrMetallicRoughness");
        if (pbr != null) {
            JSONArray f = pbr.optJSONArray("baseColorFactor");
            if (f != null && f.length() == 4) {
                for (int i = 0; i < 4; i++) {
                    part.baseColor[i] = (float) f.getDouble(i);
                }
            }
            JSONObject tex = pbr.optJSONObject("baseColorTexture");
            if (tex != null && part.uvs != null) {
                JSONArray textures = json.optJSONArray("textures");
                int t = tex.optInt("index", -1);
                if (textures != null && t >= 0 && t < textures.length()) {
                    int source = textures.getJSONObject(t).optInt("source", -1);
                    if (source >= 0 && source < images.size() && images.get(source) != null) {
                        part.image = source;
                    }
                }
            }
        }
        if (part.name == null) {
            part.name = mat.optString("name", null);
        }
    }

    static int[] triangles(int[] idx, int mode) {
        if (mode == 4) {
            int usable = idx.length - idx.length % 3;
            if (usable == idx.length) {
                return idx;
            }
            int[] out = new int[usable];
            System.arraycopy(idx, 0, out, 0, usable);
            return out;
        }
        int count = Math.max(0, idx.length - 2);
        int[] out = new int[count * 3];
        for (int i = 0; i < count; i++) {
            if (mode == 5) { // strip: alternate winding
                boolean even = i % 2 == 0;
                out[3 * i] = idx[i];
                out[3 * i + 1] = even ? idx[i + 1] : idx[i + 2];
                out[3 * i + 2] = even ? idx[i + 2] : idx[i + 1];
            } else { // fan
                out[3 * i] = idx[0];
                out[3 * i + 1] = idx[i + 1];
                out[3 * i + 2] = idx[i + 2];
            }
        }
        return out;
    }

    static float[] computeNormals(float[] pos, int[] idx) {
        float[] n = new float[pos.length];
        for (int t = 0; t + 2 < idx.length; t += 3) {
            int a = 3 * idx[t];
            int b = 3 * idx[t + 1];
            int c = 3 * idx[t + 2];
            float ux = pos[b] - pos[a];
            float uy = pos[b + 1] - pos[a + 1];
            float uz = pos[b + 2] - pos[a + 2];
            float vx = pos[c] - pos[a];
            float vy = pos[c + 1] - pos[a + 1];
            float vz = pos[c + 2] - pos[a + 2];
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            for (int v : new int[]{a, b, c}) {
                n[v] += nx;
                n[v + 1] += ny;
                n[v + 2] += nz;
            }
        }
        for (int i = 0; i < n.length; i += 3) {
            float len = (float) Math.sqrt(n[i] * n[i] + n[i + 1] * n[i + 1] + n[i + 2] * n[i + 2]);
            if (len > 0) {
                n[i] /= len;
                n[i + 1] /= len;
                n[i + 2] /= len;
            } else {
                n[i + 1] = 1;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ accessors

    private static int components(String type) {
        switch (type) {
            case "SCALAR":
                return 1;
            case "VEC2":
                return 2;
            case "VEC3":
                return 3;
            case "VEC4":
                return 4;
            default:
                throw new IllegalArgumentException("Unsupported accessor type " + type + ".");
        }
    }

    private static int componentBytes(int componentType) {
        switch (componentType) {
            case 5120:
            case 5121:
                return 1;
            case 5122:
            case 5123:
                return 2;
            case 5125:
            case 5126:
                return 4;
            default:
                throw new IllegalArgumentException("Unsupported component type " + componentType + ".");
        }
    }

    /** Reads an accessor as floats, applying normalisation for integer types. */
    private float[] floats(int accessorIndex, int expectComponents) throws JSONException {
        return read(accessorIndex, expectComponents, true);
    }

    private float[] colors(int accessorIndex, int n) throws JSONException {
        JSONObject acc = json.getJSONArray("accessors").getJSONObject(accessorIndex);
        int comps = components(acc.getString("type"));
        float[] raw = read(accessorIndex, comps, true);
        if (raw.length / comps != n || (comps != 3 && comps != 4)) {
            return null;
        }
        float[] out = new float[n * 4];
        for (int i = 0; i < n; i++) {
            out[4 * i] = raw[comps * i];
            out[4 * i + 1] = raw[comps * i + 1];
            out[4 * i + 2] = raw[comps * i + 2];
            out[4 * i + 3] = comps == 4 ? raw[comps * i + 3] : 1f;
        }
        return out;
    }

    private int[] ints(int accessorIndex) throws JSONException {
        float[] f = read(accessorIndex, 1, false);
        int[] out = new int[f.length];
        for (int i = 0; i < f.length; i++) {
            out[i] = (int) f[i];
        }
        return out;
    }

    private float[] read(int accessorIndex, int expectComponents, boolean normalizeIntegers) throws JSONException {
        JSONObject acc = json.getJSONArray("accessors").getJSONObject(accessorIndex);
        if (acc.has("sparse")) {
            throw new IllegalArgumentException("The model uses sparse accessors, which AARIS cannot read.");
        }
        int count = acc.getInt("count");
        int comps = components(acc.getString("type"));
        if (comps != expectComponents) {
            throw new IllegalArgumentException("The model has an attribute of the wrong shape.");
        }
        int ctype = acc.getInt("componentType");
        int size = componentBytes(ctype);
        if (count < 0 || count > MAX_VERTICES * 6) {
            throw new IllegalArgumentException("The model is too large.");
        }
        float[] out = new float[count * comps];
        if (!acc.has("bufferView")) {
            return out; // all zeros, as the specification says
        }
        JSONObject view = json.getJSONArray("bufferViews").getJSONObject(acc.getInt("bufferView"));
        byte[] buf = buffers.get(view.getInt("buffer"));
        int base = view.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0);
        int stride = view.optInt("byteStride", 0);
        if (stride == 0) {
            stride = comps * size;
        }
        long last = base + (long) (count - 1) * stride + (long) comps * size;
        int viewEnd = view.optInt("byteOffset", 0) + view.getInt("byteLength");
        if (count > 0 && (base < 0 || last > viewEnd || viewEnd > buf.length)) {
            throw new IndexOutOfBoundsException();
        }
        boolean normalized = normalizeIntegers && acc.optBoolean("normalized", ctype != 5126 && expectComponents != 1);
        ByteBuffer b = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < count; i++) {
            int at = base + i * stride;
            for (int c = 0; c < comps; c++) {
                int p = at + c * size;
                float v;
                switch (ctype) {
                    case 5126:
                        v = b.getFloat(p);
                        break;
                    case 5120:
                        v = normalized ? Math.max(b.get(p) / 127f, -1f) : b.get(p);
                        break;
                    case 5121:
                        v = normalized ? (b.get(p) & 0xFF) / 255f : (b.get(p) & 0xFF);
                        break;
                    case 5122:
                        v = normalized ? Math.max(b.getShort(p) / 32767f, -1f) : b.getShort(p);
                        break;
                    case 5123:
                        v = normalized ? (b.getShort(p) & 0xFFFF) / 65535f : (b.getShort(p) & 0xFFFF);
                        break;
                    default: // 5125
                        long u = b.getInt(p) & 0xFFFFFFFFL;
                        v = u;
                        break;
                }
                out[i * comps + c] = v;
            }
        }
        return out;
    }
}
