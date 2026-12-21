package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.aaris.data.entity.AppSetting;
import com.aaris.data.entity.AuditLog;

import java.util.List;

@Dao
public interface SettingsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void put(AppSetting setting);

    @Query("SELECT value FROM app_settings WHERE `key` = :key")
    String get(String key);

    @Insert
    long insertAudit(AuditLog log);

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC, id DESC LIMIT :limit")
    List<AuditLog> recentAudit(int limit);
}
