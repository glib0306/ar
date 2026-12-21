package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A video, document or 3D file on the phone added to the learning library (M18, M20). */
@Entity(tableName = "media_items", indices = {@Index("category")})
public class MediaItem {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String title = "";
    @NonNull
    public String category = "General";
    /** Content URI with a persisted read permission. */
    @NonNull
    public String uri = "";
    public String mimeType;
    public String notes;
    public long createdAt;
}
