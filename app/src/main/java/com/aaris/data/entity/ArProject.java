package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** A saved 3D/AR layout (FR-003: save and restore AR project configurations). */
@Entity(tableName = "ar_projects")
public class ArProject {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    public String notes;
    public Long createdBy;
    public long createdAt;
    public long updatedAt;
}
