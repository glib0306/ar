package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M10: one harvest of a crop, with quantity and grade. */
@Entity(tableName = "harvest_records",
        foreignKeys = {@ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.SET_NULL), @ForeignKey(entity = CropSpecies.class, parentColumns = "id", childColumns = "cropSpeciesId", onDelete = ForeignKey.SET_NULL)},
        indices = {@Index("fieldId"), @Index("cropSpeciesId")})
public class HarvestRecord {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public Long fieldId;
    public Long cropSpeciesId;
    @NonNull
    public String harvestDate = "";
    public double quantityKg;
    public Double areaM2;
    public String grade;
    public String notes;
    public long createdAt;
}
