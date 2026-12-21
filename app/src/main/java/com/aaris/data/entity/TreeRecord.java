package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M12: one tagged tree with its measurements. */
@Entity(tableName = "trees",
        foreignKeys = {@ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.SET_NULL)},
        indices = {@Index("fieldId")})
public class TreeRecord {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String tagCode = "";
    public String species;
    public Long fieldId;
    public String plantedDate;
    public Double dbhCm;
    public Double heightM;
    @NonNull
    public String health = "HEALTHY";
    public Double latitude;
    public Double longitude;
    public String notes;
    public long createdAt;
    public long updatedAt;
}
