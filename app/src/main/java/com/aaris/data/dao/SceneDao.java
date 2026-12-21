package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.aaris.data.entity.ArAnchor;
import com.aaris.data.entity.ArProject;
import com.aaris.data.entity.Model3DAsset;

import java.util.List;

@Dao
public abstract class SceneDao {
    @Insert
    public abstract long insertProject(ArProject p);

    @Update
    public abstract void updateProject(ArProject p);

    @Delete
    public abstract void deleteProject(ArProject p);

    @Query("SELECT * FROM ar_projects ORDER BY updatedAt DESC")
    public abstract List<ArProject> projects();

    @Query("SELECT * FROM ar_projects WHERE id = :id")
    public abstract ArProject project(long id);

    @Query("SELECT * FROM ar_anchors WHERE projectId = :projectId ORDER BY id")
    public abstract List<ArAnchor> anchors(long projectId);

    @Query("SELECT COUNT(*) FROM ar_anchors WHERE projectId = :projectId")
    public abstract int anchorCount(long projectId);

    @Query("DELETE FROM ar_anchors WHERE projectId = :projectId")
    abstract void clearAnchors(long projectId);

    @Insert
    abstract void insertAnchors(List<ArAnchor> anchors);

    /** Replaces the project's objects in one transaction. */
    @Transaction
    public void saveLayout(ArProject p, List<ArAnchor> anchors) {
        updateProject(p);
        clearAnchors(p.id);
        for (ArAnchor a : anchors) {
            a.id = 0;
            a.projectId = p.id;
        }
        insertAnchors(anchors);
    }

    @Insert
    public abstract long insertAsset(Model3DAsset a);

    @Delete
    public abstract void deleteAsset(Model3DAsset a);

    @Query("SELECT * FROM models_3d ORDER BY name COLLATE NOCASE")
    public abstract List<Model3DAsset> assets();

    @Query("SELECT * FROM models_3d WHERE id = :id")
    public abstract Model3DAsset asset(long id);

    @Query("SELECT * FROM models_3d WHERE sha256 = :sha LIMIT 1")
    public abstract Model3DAsset assetBySha(String sha);
}
