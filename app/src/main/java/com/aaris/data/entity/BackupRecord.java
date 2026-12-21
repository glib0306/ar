package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "backup_records")
public class BackupRecord {
    @PrimaryKey(autoGenerate = true)
    public long id;
    /** CREATE or RESTORE. */
    @NonNull
    public String kind = "CREATE";
    public String filePath;
    public long sizeBytes;
    public String sha256;
    /** OK or FAILED. */
    public String status;
    public String message;
    public long createdAt;
}
