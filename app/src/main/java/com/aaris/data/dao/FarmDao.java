package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.aaris.data.entity.CropPlan;
import com.aaris.data.entity.Farm;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.FieldBoundaryPoint;

import java.util.List;

@Dao
public interface FarmDao {
    @Insert
    long insertFarm(Farm farm);

    @Update
    void updateFarm(Farm farm);

    @Query("SELECT * FROM farms ORDER BY id LIMIT 1")
    Farm firstFarm();

    @Query("SELECT * FROM farms ORDER BY name")
    List<Farm> allFarms();

    @Insert
    long insertField(Field field);

    @Update
    void updateField(Field field);

    @Delete
    void deleteField(Field field);

    @Query("SELECT * FROM fields WHERE id = :id")
    Field findField(long id);

    @Query("SELECT * FROM fields WHERE farmId = :farmId ORDER BY name")
    List<Field> fieldsForFarm(long farmId);

    @Query("SELECT * FROM fields ORDER BY name")
    List<Field> allFields();

    @Query("SELECT COUNT(*) FROM fields")
    int countFields();

    @Query("SELECT COALESCE(SUM(areaM2), 0) FROM fields")
    double totalFieldAreaM2();

    @Insert
    void insertPoints(List<FieldBoundaryPoint> points);

    @Query("DELETE FROM field_boundaries WHERE fieldId = :fieldId")
    void deletePoints(long fieldId);

    @Query("SELECT * FROM field_boundaries WHERE fieldId = :fieldId ORDER BY seq")
    List<FieldBoundaryPoint> pointsForField(long fieldId);

    @Insert
    long insertCropPlan(CropPlan plan);

    @Query("DELETE FROM crop_plans WHERE id = :id")
    void deleteCropPlan(long id);

    @Query("SELECT COUNT(*) FROM crop_plans")
    int countCropPlans();

    @Query("SELECT cp.*, f.name AS fieldName, c.commonName AS cropName FROM crop_plans cp "
            + "JOIN fields f ON f.id = cp.fieldId JOIN crop_species c ON c.id = cp.cropSpeciesId "
            + "ORDER BY cp.createdAt DESC")
    List<CropPlanRow> cropPlanRows();
}
