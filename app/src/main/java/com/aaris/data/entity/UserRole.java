package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "user_roles", primaryKeys = {"userId", "roleId"},
        foreignKeys = {
                @ForeignKey(entity = User.class, parentColumns = "id", childColumns = "userId", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = Role.class, parentColumns = "id", childColumns = "roleId", onDelete = ForeignKey.CASCADE)},
        indices = {@Index("roleId")})
public class UserRole {
    public long userId;
    public long roleId;
}
