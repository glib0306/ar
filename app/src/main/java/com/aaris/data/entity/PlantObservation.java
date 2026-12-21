package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "plant_observations",
        foreignKeys = {
                @ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.SET_NULL),
                @ForeignKey(entity = CropSpecies.class, parentColumns = "id", childColumns = "cropSpeciesId", onDelete = ForeignKey.SET_NULL),
                @ForeignKey(entity = AiPrediction.class, parentColumns = "id", childColumns = "aiPredictionId", onDelete = ForeignKey.SET_NULL),
                @ForeignKey(entity = User.class, parentColumns = "id", childColumns = "userId", onDelete = ForeignKey.SET_NULL)},
        indices = {@Index("fieldId"), @Index("cropSpeciesId"), @Index("aiPredictionId"), @Index("userId"), @Index("createdAt")})
public class PlantObservation {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public Long fieldId;
    public Long cropSpeciesId;
    public Long aiPredictionId;
    public Long userId;
    /** CROP, DISEASE, PEST, MEASUREMENT, GENERAL. */
    @NonNull
    public String category = "GENERAL";
    /** 0 = none, 1 = low, 2 = moderate, 3 = high. */
    public int severity;
    public String title;
    public String notes;
    /** Path in app-private storage. Images are never stored as BLOBs (SRS 7.3). */
    public String imagePath;
    public Double latitude;
    public Double longitude;
    public Double locationAccuracyM;
    public long createdAt;
}
