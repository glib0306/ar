package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "permissions", indices = {@Index(value = "code", unique = true)})
public class Permission {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String code = "";
    public String description;
}
