package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "role_permissions", primaryKeys = {"roleId", "permissionId"},
        foreignKeys = {
                @ForeignKey(entity = Role.class, parentColumns = "id", childColumns = "roleId", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = Permission.class, parentColumns = "id", childColumns = "permissionId", onDelete = ForeignKey.CASCADE)},
        indices = {@Index("permissionId")})
public class RolePermission {
    public long roleId;
    public long permissionId;
}
