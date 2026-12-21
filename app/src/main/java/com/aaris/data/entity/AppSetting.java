package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "app_settings")
public class AppSetting {
    @PrimaryKey
    @NonNull
    public String key = "";
    public String value;
}
