package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.aaris.data.entity.AnimalEvent;
import com.aaris.data.entity.LivestockAnimal;

import java.util.List;

@Dao
public interface LivestockDao {
    @Insert
    long insertAnimal(LivestockAnimal animal);

    @Update
    void updateAnimal(LivestockAnimal animal);

    @Delete
    void deleteAnimal(LivestockAnimal animal);

    @Query("SELECT * FROM livestock_animals WHERE farmId = :farmId ORDER BY tagNumber")
    List<LivestockAnimal> animalsForFarm(long farmId);

    @Query("SELECT * FROM livestock_animals WHERE id = :id")
    LivestockAnimal findAnimal(long id);

    @Query("SELECT * FROM livestock_animals WHERE rfidTag = :rfid LIMIT 1")
    LivestockAnimal findByRfid(String rfid);

    @Query("SELECT * FROM livestock_animals WHERE farmId = :farmId AND tagNumber = :tag LIMIT 1")
    LivestockAnimal findByTag(long farmId, String tag);

    @Query("SELECT COUNT(*) FROM livestock_animals WHERE status = 'ACTIVE'")
    int countActiveAnimals();

    @Insert
    long insertEvent(AnimalEvent event);

    @Update
    void updateEvent(AnimalEvent event);

    @Delete
    void deleteEvent(AnimalEvent event);

    @Query("SELECT * FROM animal_health_events WHERE animalId = :animalId ORDER BY eventDate DESC, id DESC")
    List<AnimalEvent> eventsForAnimal(long animalId);
}
