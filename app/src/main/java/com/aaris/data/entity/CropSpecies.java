package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "crop_species", indices = {@Index(value = "commonName", unique = true)})
public class CropSpecies {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String commonName = "";
    public String scientificName;
    public String family;
    /** Optimal growing temperature range, deg C. */
    public Double tempMinC;
    public Double tempMaxC;
    /** Approximate seasonal crop water need, mm. Climate dependent. */
    public Double waterMmSeason;
    public Double soilPhMin;
    public Double soilPhMax;
    public String soilNotes;
    public String nutrientNotes;
    public Double rowSpacingCm;
    public Double plantSpacingCm;
    public Integer daysToMaturity;
    public String growthStages;
    public String notes;
}
