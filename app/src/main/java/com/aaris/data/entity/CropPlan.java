package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "crop_plans",
        foreignKeys = {
                @ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = CropSpecies.class, parentColumns = "id", childColumns = "cropSpeciesId", onDelete = ForeignKey.RESTRICT)},
        indices = {@Index("fieldId"), @Index("cropSpeciesId")})
public class CropPlan {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long fieldId;
    public long cropSpeciesId;
    public String season;
    public double rowSpacingCm;
    public double plantSpacingCm;
    public double plantedAreaM2;
    public long plantCount;
    public int rowCount;
    public String plannedDate;
    public String notes;
    public long createdAt;
}
