package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** An imported GLB/glTF model (SRS 9). The file is kept under files/models3d. */
@Entity(tableName = "models_3d", indices = {@Index(value = "fileName", unique = true)})
public class Model3DAsset {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    @NonNull
    public String fileName = "";
    @NonNull
    public String sha256 = "";
    public long sizeBytes;
    public int vertexCount;
    public int triangleCount;
    public int partCount;
    public int textureCount;
    /** Model height in its own units (metres when the author used metres). */
    public float heightM;
    public String copyright;
    public long importedAt;
}
