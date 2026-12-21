package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M04: a greenhouse layout with its dimensions and planting density. */
@Entity(tableName = "greenhouse_designs",
        foreignKeys = {@ForeignKey(entity = CropSpecies.class, parentColumns = "id", childColumns = "cropSpeciesId", onDelete = ForeignKey.SET_NULL)},
        indices = {@Index("cropSpeciesId")})
public class GreenhouseDesign {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    @NonNull
    public String roofType = "GABLE";
    public double widthM;
    public double lengthM;
    public double wallHeightM;
    public double ridgeHeightM;
    public double growingPct = 75;
    public Double rowSpacingCm;
    public Double plantSpacingCm;
    public Long cropSpeciesId;
    public String notes;
    public long createdAt;
    public long updatedAt;
}
