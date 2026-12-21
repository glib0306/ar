package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.aaris.data.entity.BackupRecord;

import java.util.List;

@Dao
public interface BackupDao {
    @Insert
    long insert(BackupRecord record);

    @Query("SELECT * FROM backup_records ORDER BY createdAt DESC")
    List<BackupRecord> all();

    @Query("SELECT * FROM backup_records WHERE kind = 'CREATE' AND status = 'OK' ORDER BY createdAt DESC LIMIT 1")
    BackupRecord lastSuccessfulBackup();
}
