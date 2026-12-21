package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** One pesticide, fungicide or herbicide application, with its safety intervals (M02, M16, M17). */
@Entity(tableName = "spray_records",
        foreignKeys = {@ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.SET_NULL)},
        indices = {@Index("fieldId"), @Index("sprayDate")})
public class SprayRecord {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String sprayDate = "";
    public Long fieldId;
    public String crop;
    /** Pest, disease or weed targeted. */
    public String target;
    @NonNull
    public String product = "";
    @NonNull
    public String kind = "INSECTICIDE";
    public Double rate;
    public String rateUnit;
    public Double waterLPerHa;
    /** Pre-harvest interval in days from the label. */
    public Integer phiDays;
    /** Re-entry interval in hours from the label. */
    public Integer reiHours;
    public String operator;
    public String notes;
    public long createdAt;
}
