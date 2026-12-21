package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "audit_logs", indices = {@Index("createdAt")})
public class AuditLog {
    @PrimaryKey(autoGenerate = true)
    public long id;
    /** Kept as a plain value so audit history survives user deletion. */
    public Long userId;
    public String username;
    @NonNull
    public String action = "";
    public String entity;
    public Long entityId;
    public String details;
    public long createdAt;
}
