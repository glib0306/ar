package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "farms",
        foreignKeys = @ForeignKey(entity = User.class, parentColumns = "id", childColumns = "ownerUserId", onDelete = ForeignKey.SET_NULL),
        indices = {@Index("ownerUserId")})
public class Farm {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    public String location;
    public String farmType;
    public Long ownerUserId;
    public long createdAt;
    public long updatedAt;
}
