package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "users", indices = {@Index(value = "username", unique = true)})
public class User {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String username = "";
    public String displayName;
    /** PBKDF2 hash, never the password itself. */
    public String passwordHash;
    public String pinHash;
    public boolean biometricEnabled;
    public boolean active = true;
    public long createdAt;
    public long lastLoginAt;
}
