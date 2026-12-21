package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.data.entity.PlantObservation;

import java.util.List;

@Dao
public interface CropDao {
    @Insert
    long insertCrop(CropSpecies crop);

    @Update
    void updateCrop(CropSpecies crop);

    @Delete
    void deleteCrop(CropSpecies crop);

    @Query("SELECT * FROM crop_species ORDER BY commonName")
    List<CropSpecies> allCrops();

    @Query("SELECT * FROM crop_species WHERE id = :id")
    CropSpecies findCrop(long id);

    @Query("SELECT COUNT(*) FROM crop_species")
    int countCrops();

    @Insert
    long insertDisease(Disease disease);

    @Update
    void updateDisease(Disease disease);

    @Delete
    void deleteDisease(Disease disease);

    @Query("SELECT * FROM diseases ORDER BY category, name")
    List<Disease> allDiseases();

    @Query("SELECT * FROM diseases WHERE cropSpeciesId = :cropId ORDER BY category, name")
    List<Disease> diseasesForCrop(long cropId);

    @Insert
    long insertObservation(PlantObservation observation);

    @Update
    void updateObservation(PlantObservation observation);

    @Delete
    void deleteObservation(PlantObservation observation);

    @Query("SELECT * FROM plant_observations ORDER BY createdAt DESC LIMIT :limit")
    List<PlantObservation> recentObservations(int limit);

    @Query("SELECT COUNT(*) FROM plant_observations")
    int countObservations();

    @Query("SELECT COUNT(*) FROM plant_observations WHERE category = :category")
    int countObservationsByCategory(String category);
}
