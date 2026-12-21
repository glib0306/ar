package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M14: a planned or flown survey or spray mission over a field. */
@Entity(tableName = "drone_missions",
        foreignKeys = {@ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.SET_NULL)},
        indices = {@Index("fieldId")})
public class DroneMission {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    public Long fieldId;
    @NonNull
    public String purpose = "SURVEY";
    public double altitudeM;
    public double speedMs;
    public double swathM;
    public double sprayLPerHa;
    public double tankL;
    public double batteryMin;
    @NonNull
    public String status = "PLANNED";
    public String flownDate;
    public String notes;
    public long createdAt;
    public long updatedAt;
}
