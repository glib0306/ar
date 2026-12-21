package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A tip or question shared between the users of this phone's farm (M18 Knowledge Community). */
@Entity(tableName = "community_notes", indices = {@Index("topic"), @Index("parentId")})
public class CommunityNote {
    @PrimaryKey(autoGenerate = true)
    public long id;
    /** The note this one answers, or null for a new topic. */
    public Long parentId;
    @NonNull
    public String topic = "General";
    @NonNull
    public String text = "";
    @NonNull
    public String author = "";
    public long createdAt;
}
