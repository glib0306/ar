package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.aaris.data.entity.CommunityNote;
import com.aaris.data.entity.EnvReading;
import com.aaris.data.entity.FarmTask;
import com.aaris.data.entity.MediaItem;
import com.aaris.data.entity.PriceRecord;
import com.aaris.data.entity.SensorDevice;
import com.aaris.data.entity.SprayRecord;

import java.util.List;

/** Day-to-day farm logs: tasks, sprays, prices, readings, notes, media (version 3) and Bluetooth sensors (version 4). */
@Dao
public interface LogDao {
    @Insert
    long insertTask(FarmTask x);

    @Update
    void updateTask(FarmTask x);

    @Delete
    void deleteTask(FarmTask x);

    @Query("SELECT * FROM farm_tasks ORDER BY status = 'DONE', dueDate IS NULL, dueDate, id")
    List<FarmTask> allTasks();

    @Query("SELECT COUNT(*) FROM farm_tasks WHERE status != 'DONE'")
    int countOpenTasks();

    @Query("SELECT COUNT(*) FROM farm_tasks WHERE status != 'DONE' AND dueDate IS NOT NULL AND dueDate < :today")
    int countOverdueTasks(String today);

    @Insert
    long insertSpray(SprayRecord x);

    @Update
    void updateSpray(SprayRecord x);

    @Delete
    void deleteSpray(SprayRecord x);

    @Query("SELECT * FROM spray_records ORDER BY sprayDate DESC, id DESC")
    List<SprayRecord> allSprays();

    @Insert
    long insertPrice(PriceRecord x);

    @Update
    void updatePrice(PriceRecord x);

    @Delete
    void deletePrice(PriceRecord x);

    @Query("SELECT * FROM price_records ORDER BY priceDate DESC, id DESC")
    List<PriceRecord> allPrices();

    @Insert
    long insertReading(EnvReading x);

    @Update
    void updateReading(EnvReading x);

    @Delete
    void deleteReading(EnvReading x);

    @Query("SELECT * FROM env_readings WHERE site = :site ORDER BY takenAt DESC")
    List<EnvReading> readings(String site);

    @Query("SELECT COUNT(*) FROM env_readings")
    int countReadings();

    @Insert
    long insertNote(CommunityNote x);

    @Delete
    void deleteNote(CommunityNote x);

    @Query("DELETE FROM community_notes WHERE parentId = :parentId")
    void deleteReplies(long parentId);

    @Query("SELECT * FROM community_notes WHERE parentId IS NULL ORDER BY createdAt DESC")
    List<CommunityNote> topics();

    @Query("SELECT * FROM community_notes WHERE parentId = :parentId ORDER BY createdAt")
    List<CommunityNote> replies(long parentId);

    @Query("SELECT COUNT(*) FROM community_notes WHERE parentId = :parentId")
    int countReplies(long parentId);

    @Insert
    long insertMedia(MediaItem x);

    @Update
    void updateMedia(MediaItem x);

    @Delete
    void deleteMedia(MediaItem x);

    @Query("SELECT * FROM media_items ORDER BY category, title")
    List<MediaItem> allMedia();

    @Insert
    long insertSensor(SensorDevice x);

    @Update
    void updateSensor(SensorDevice x);

    @Delete
    void deleteSensor(SensorDevice x);

    @Query("SELECT * FROM sensor_devices ORDER BY name, address")
    List<SensorDevice> allSensors();

    @Query("SELECT * FROM sensor_devices WHERE address = :address LIMIT 1")
    SensorDevice sensorByAddress(String address);
}
