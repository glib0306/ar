package com.aaris.gltf;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.aaris.scene.Ray;

import org.junit.Test;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;

public class GltfModelTest {
    private static byte[] asset(String name) throws Exception {
        File f = new File("src/main/assets/models3d/" + name);
        if (!f.exists()) {
            f = new File("app/src/main/assets/models3d/" + name);
        }
        return Files.readAllBytes(f.toPath());
    }

    @Test
    public void bundledModelsParseWithNamedParts() throws Exception {
        String[] files = {"plant_anatomy.glb", "cow_anatomy.glb", "fruit_tree.glb", "raised_bed.glb", "beehive.glb", "tractor.glb"};
        for (String f : files) {
            GltfModel m = GltfModel.parse(asset(f));
            assertTrue(f, m.parts.size() >= 4);
            assertTrue(f, m.triangleCount > 50);
            assertTrue(f, m.skipped().isEmpty());
            for (GltfModel.Part p : m.parts) {
                assertNotNull(f, p.name);
                assertNotNull(f, p.description);
                assertEquals(p.positions.length, p.normals.length);
            }
            assertTrue(f + " stands on the ground", Math.abs(m.min[1]) < 0.3f);
        }
        GltfModel cow = GltfModel.parse(asset("cow_anatomy.glb"));
        assertEquals("Dairy cow (external anatomy)", cow.title);
        assertEquals(1.45f, cow.max[1], 0.05f);
    }

    /** A one-triangle .gltf with an embedded buffer, a translated and scaled node, and no normals. */
    private static byte[] triangleGltf(String nodeExtra) {
        ByteBuffer b = ByteBuffer.allocate(36 + 6 + 2).order(ByteOrder.LITTLE_ENDIAN);
        float[] pos = {0, 0, 0, 1, 0, 0, 0, 0, -1};
        for (float v : pos) {
            b.putFloat(v);
        }
        b.putShort((short) 0).putShort((short) 1).putShort((short) 2).putShort((short) 0);
        String data = Base64.getEncoder().encodeToString(b.array());
        String json = "{\"asset\":{\"version\":\"2.0\"},\"scene\":0,\"scenes\":[{\"nodes\":[0]}],"
                + "\"nodes\":[{\"name\":\"Leaf\",\"mesh\":0" + nodeExtra + "}],"
                + "\"meshes\":[{\"primitives\":[{\"attributes\":{\"POSITION\":0},\"indices\":1}]}],"
                + "\"accessors\":[{\"bufferView\":0,\"componentType\":5126,\"count\":3,\"type\":\"VEC3\"},"
                + "{\"bufferView\":1,\"componentType\":5123,\"count\":3,\"type\":\"SCALAR\"}],"
                + "\"bufferViews\":[{\"buffer\":0,\"byteOffset\":0,\"byteLength\":36},{\"buffer\":0,\"byteOffset\":36,\"byteLength\":6}],"
                + "\"buffers\":[{\"byteLength\":44,\"uri\":\"data:application/octet-stream;base64," + data + "\"}]}";
        return json.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void nodeTransformsAndComputedNormals() {
        GltfModel m = GltfModel.parse(triangleGltf(",\"translation\":[2,1,0],\"scale\":[2,2,2]"));
        GltfModel.Part p = m.parts.get(0);
        assertEquals("Leaf", p.name);
        assertArrayEquals(new float[]{2, 1, 0, 4, 1, 0, 2, 1, -2}, p.positions, 1e-5f);
        // Counter-clockwise seen from above: the normal points up.
        assertArrayEquals(new float[]{0, 1, 0}, new float[]{p.normals[0], p.normals[1], p.normals[2]}, 1e-5f);
        assertArrayEquals(new float[]{2, 1, -2}, m.min, 1e-5f);
    }

    @Test
    public void rotationQuaternionTurnsTheModel() {
        // 90° about y: +x goes to -z.
        float s = (float) Math.sqrt(0.5);
        GltfModel m = GltfModel.parse(triangleGltf(",\"rotation\":[0," + s + ",0," + s + "]"));
        float[] v = m.parts.get(0).positions;
        assertEquals(0, v[3], 1e-5f);
        assertEquals(-1, v[5], 1e-5f);
    }

    @Test
    public void refusesWhatItCannotDraw() {
        expectError("{\"asset\":{\"version\":\"2.0\"},\"extensionsRequired\":[\"KHR_draco_mesh_compression\"]}", "KHR_draco");
        expectError("{\"asset\":{\"version\":\"1.0\"}}", "2.0");
        expectError("hello", "not a glTF");
        expectError("{\"asset\":{\"version\":\"2.0\"},\"buffers\":[{\"byteLength\":4,\"uri\":\"model.bin\"}]}", "separate file");
        byte[] glb = new byte[24];
        ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN).putInt(0x46546C67).putInt(2).putInt(4000);
        try {
            GltfModel.parse(glb);
            fail();
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("incomplete"));
        }
    }

    private static void expectError(String json, String part) {
        try {
            GltfModel.parse(json.getBytes(StandardCharsets.UTF_8));
            fail("expected an error for " + json);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(part));
        }
    }

    @Test
    public void stripsBecomeTriangles() {
        int[] t = GltfModel.triangles(new int[]{0, 1, 2, 3}, 5);
        assertArrayEquals(new int[]{0, 1, 2, 1, 3, 2}, t);
        assertArrayEquals(new int[]{0, 1, 2, 0, 2, 3}, GltfModel.triangles(new int[]{0, 1, 2, 3}, 6));
    }

    @Test
    public void tappingAModelFindsThePartUnderTheFinger() throws Exception {
        GltfModel tree = GltfModel.parse(asset("fruit_tree.glb"));
        // Looking straight down from above the centre hits the canopy first.
        Ray down = new Ray(new float[]{0, 10, 0}, new float[]{0, -1, 0});
        float[] hit = down.pick(tree);
        assertNotNull(hit);
        assertEquals("Canopy", tree.parts.get((int) hit[1]).name);
        // Horizontally at 0.5 m height the trunk is the only thing there.
        Ray side = new Ray(new float[]{5, 0.5f, 0}, new float[]{-1, 0, 0});
        hit = side.pick(tree);
        assertNotNull(hit);
        assertEquals("Trunk", tree.parts.get((int) hit[1]).name);
        assertEquals(5 - 0.11f, hit[0], 0.02f);
        assertNull(new Ray(new float[]{5, 0.5f, 0}, new float[]{1, 0, 0}).pick(tree));
    }

    @Test
    public void placedObjectsAreTappedInTheirOwnSpace() {
        float[] m = Mat.placement(3, 0, -2, (float) Math.toRadians(90), 2f);
        Ray world = new Ray(new float[]{3, 5, -2}, new float[]{0, -1, 0});
        Ray local = world.toLocal(m);
        assertArrayEquals(new float[]{0, 2.5f, 0}, local.origin, 1e-4f);
        assertArrayEquals(new float[]{0, -1, 0}, local.dir, 1e-4f);
        float[] p = Mat.transformPoint(m, 1, 0, 0);
        assertArrayEquals(new float[]{3, 0, -4}, p, 1e-4f);
        Ray r = new Ray(new float[]{0, 2, 0}, new float[]{0, -1, -1});
        float t = r.hitPlaneY(0);
        assertArrayEquals(new float[]{0, 0, -2}, r.at(t), 1e-4f);
        assertTrue(Float.isNaN(new Ray(new float[]{0, 2, 0}, new float[]{0, 1, 0}).hitPlaneY(0)));
    }
}
