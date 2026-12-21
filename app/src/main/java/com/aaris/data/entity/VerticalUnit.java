package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M05: a vertical farming rack, tower, A-frame or container unit. */
@Entity(tableName = "vertical_units",
        foreignKeys = {@ForeignKey(entity = CropSpecies.class, parentColumns = "id", childColumns = "cropSpeciesId", onDelete = ForeignKey.SET_NULL)},
        indices = {@Index("cropSpeciesId")})
public class VerticalUnit {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    @NonNull
    public String systemType = "RACK";
    public double lengthM;
    public double widthM;
    public int tiers;
    public double spacingCm;
    public Integer cycleDays;
    public Long cropSpeciesId;
    public String notes;
    public long createdAt;
    public long updatedAt;
}
