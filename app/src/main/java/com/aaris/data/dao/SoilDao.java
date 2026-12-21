package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.aaris.data.entity.IrrigationProject;
import com.aaris.data.entity.SoilSample;

import java.util.List;

@Dao
public interface SoilDao {
    @Insert
    long insertSample(SoilSample sample);

    @Update
    void updateSample(SoilSample sample);

    @Delete
    void deleteSample(SoilSample sample);

    @Query("SELECT * FROM soil_samples ORDER BY createdAt DESC")
    List<SoilSample> allSamples();

    @Query("SELECT * FROM soil_samples ORDER BY createdAt DESC LIMIT 1")
    SoilSample latestSample();

    @Query("SELECT COUNT(*) FROM soil_samples")
    int countSamples();

    @Insert
    long insertIrrigation(IrrigationProject project);

    @Update
    void updateIrrigation(IrrigationProject project);

    @Delete
    void deleteIrrigation(IrrigationProject project);

    @Query("SELECT * FROM irrigation_projects ORDER BY name")
    List<IrrigationProject> allIrrigation();

    @Query("SELECT COUNT(*) FROM irrigation_projects")
    int countIrrigation();
}
