package com.aaris.service;

import android.content.Context;

import com.aaris.core.Perm;
import com.aaris.ui.I18n;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.ArAnchor;
import com.aaris.data.entity.ArProject;
import com.aaris.data.entity.Model3DAsset;
import com.aaris.gltf.GltfModel;
import com.aaris.scene.SceneObject;
import com.aaris.security.Hashing;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 3D and AR projects (FR-003, SRS 9): saved layouts of placed models, and imported GLB/glTF models
 * kept in files/models3d.
 */
public final class SceneService extends BaseService {
    public static final long MAX_MODEL_BYTES = 64L * 1024 * 1024;
    public static final int MAX_OBJECTS = 200;

    private final Context context;

    public SceneService(Context context, AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
        this.context = context.getApplicationContext();
    }

    // ------------------------------------------------------------------ projects

    public List<ArProject> projects() {
        return db.scenes().projects();
    }

    public ArProject project(long id) {
        return db.scenes().project(id);
    }

    public int objectCount(long projectId) {
        return db.scenes().anchorCount(projectId);
    }

    public List<SceneObject> objects(long projectId) {
        List<SceneObject> out = new ArrayList<>();
        for (ArAnchor a : db.scenes().anchors(projectId)) {
            SceneObject o = new SceneObject(a.modelKey, a.x, a.y, a.z, a.yawDeg, a.scale, a.label);
            o.id = a.id;
            out.add(o);
        }
        return out;
    }

    /** Creates (project.id == 0) or updates a project and replaces its objects. */
    public Result<ArProject> save(ArProject project, List<SceneObject> objects) {
        Result<ArProject> denied = deny(project.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        if (blank(project.name)) {
            return Result.fail("Enter a name for the layout.");
        }
        if (objects.size() > MAX_OBJECTS) {
            return Result.fail(String.format(Locale.US, I18n.t("A layout can hold up to %d objects."), MAX_OBJECTS));
        }
        long now = System.currentTimeMillis();
        project.name = project.name.trim();
        project.notes = trimOrNull(project.notes);
        project.updatedAt = now;
        boolean created = project.id == 0;
        if (created) {
            project.createdAt = now;
            project.createdBy = session.userId();
            project.id = db.scenes().insertProject(project);
        }
        List<ArAnchor> rows = new ArrayList<>();
        for (SceneObject o : objects) {
            if (!Float.isFinite(o.x) || !Float.isFinite(o.y) || !Float.isFinite(o.z) || !Float.isFinite(o.scale)
                    || !Float.isFinite(o.yawDeg)) {
                continue;
            }
            o.clamp();
            ArAnchor a = new ArAnchor();
            a.modelKey = o.modelKey;
            a.label = trimOrNull(o.label);
            a.x = o.x;
            a.y = o.y;
            a.z = o.z;
            a.yawDeg = o.yawDeg;
            a.scale = o.scale;
            a.createdAt = now;
            rows.add(a);
        }
        db.scenes().saveLayout(project, rows);
        audit.log(created ? "CREATE_AR_PROJECT" : "UPDATE_AR_PROJECT", "ar_projects", project.id,
                project.name + " · " + rows.size() + " object(s)");
        return Result.ok(project);
    }

    public Result<Void> delete(ArProject project) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.scenes().deleteProject(project);
        audit.log("DELETE_AR_PROJECT", "ar_projects", project.id, project.name);
        return Result.ok(null);
    }

    // ------------------------------------------------------------------ imported models

    public File modelsDir() {
        File dir = new File(context.getFilesDir(), "models3d");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    public List<Model3DAsset> assets() {
        return db.scenes().assets();
    }

    public Model3DAsset asset(long id) {
        return db.scenes().asset(id);
    }

    public File file(Model3DAsset a) {
        return new File(modelsDir(), a.fileName);
    }

    /** Reads an imported model's file and checks it against the checksum taken at import. */
    public byte[] read(Model3DAsset a) throws IOException {
        byte[] data = readAll(new FileInputStream(file(a)), MAX_MODEL_BYTES);
        if (!Hashing.hex(Hashing.newDigest().digest(data)).equalsIgnoreCase(a.sha256)) {
            throw new IOException(I18n.t("The model file was changed or damaged since it was imported. Import it again."));
        }
        return data;
    }

    /** Imports a .glb or self-contained .gltf after checking that AARIS can draw it. */
    public Result<Model3DAsset> importModel(InputStream in, String displayName) {
        Result<Model3DAsset> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        try {
            byte[] data = readAll(in, MAX_MODEL_BYTES);
            GltfModel m = GltfModel.parse(data);
            String sha = Hashing.hex(Hashing.newDigest().digest(data));
            Model3DAsset existing = db.scenes().assetBySha(sha);
            if (existing != null) {
                return Result.fail(String.format(Locale.US, I18n.t("This model is already in the library as \"%s\"."), existing.name));
            }
            boolean glb = data.length >= 4 && data[0] == 'g' && data[1] == 'l' && data[2] == 'T' && data[3] == 'F';
            Model3DAsset a = new Model3DAsset();
            a.name = name(displayName, m);
            a.fileName = UUID.randomUUID() + (glb ? ".glb" : ".gltf");
            a.sha256 = sha;
            a.sizeBytes = data.length;
            a.vertexCount = m.vertexCount;
            a.triangleCount = m.triangleCount;
            a.partCount = m.parts.size();
            int textures = 0;
            for (GltfModel.Image img : m.images) {
                if (img != null) {
                    textures++;
                }
            }
            a.textureCount = textures;
            a.heightM = m.max[1] - m.min[1];
            a.copyright = m.copyright;
            a.importedAt = System.currentTimeMillis();
            File dest = new File(modelsDir(), a.fileName);
            try (FileOutputStream out = new FileOutputStream(dest)) {
                out.write(data);
            }
            try {
                a.id = db.scenes().insertAsset(a);
            } catch (RuntimeException e) {
                //noinspection ResultOfMethodCallIgnored
                dest.delete();
                throw e;
            }
            audit.log("IMPORT_3D_MODEL", "models_3d", a.id, a.name + " · " + a.triangleCount + " triangles · sha256=" + sha);
            return Result.ok(a);
        } catch (IllegalArgumentException e) {
            return Result.fail(e.getMessage());
        } catch (IOException e) {
            return Result.fail(String.format(Locale.US, I18n.t("The model could not be read: %s"), e.getMessage()));
        }
    }

    public Result<Void> deleteAsset(Model3DAsset a) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.scenes().deleteAsset(a);
        //noinspection ResultOfMethodCallIgnored
        file(a).delete();
        audit.log("DELETE_3D_MODEL", "models_3d", a.id, a.name);
        return Result.ok(null);
    }

    static String name(String displayName, GltfModel m) {
        if (m.title != null && !m.title.trim().isEmpty()) {
            return m.title.trim();
        }
        String n = displayName == null ? "" : displayName.trim();
        int dot = n.lastIndexOf('.');
        if (dot > 0) {
            String ext = n.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (ext.equals("glb") || ext.equals("gltf")) {
                n = n.substring(0, dot);
            }
        }
        return n.isEmpty() ? "Imported model" : n;
    }

    static byte[] readAll(InputStream in, long max) throws IOException {
        try (InputStream src = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[64 * 1024];
            long total = 0;
            int n;
            while ((n = src.read(buf)) > 0) {
                total += n;
                if (total > max) {
                    throw new IOException(String.format(Locale.US, I18n.t("the file is larger than %d MB."), max >> 20));
                }
                out.write(buf, 0, n);
            }
            if (total == 0) {
                throw new IOException(I18n.t("the file is empty."));
            }
            return out.toByteArray();
        }
    }
}
