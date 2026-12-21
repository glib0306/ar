package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * One placed model in an AR project (SRS 7.2 ar_anchors). The position is in metres from the
 * project's origin, the point the user taps when the layout is placed or restored; x points to the
 * right and z toward the user as seen when the origin was set, y up.
 */
@Entity(tableName = "ar_anchors",
        foreignKeys = @ForeignKey(entity = ArProject.class, parentColumns = "id", childColumns = "projectId",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("projectId")})
public class ArAnchor {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long projectId;
    /** What is placed: asset:&lt;file&gt;, model:&lt;id&gt;, design:&lt;kind&gt;:&lt;id or template&gt; or field:&lt;id&gt;. */
    @NonNull
    public String modelKey = "";
    /** Annotation shown next to the object, or null. */
    public String label;
    public float x;
    public float y;
    public float z;
    public float yawDeg;
    public float scale = 1f;
    public long createdAt;
}
