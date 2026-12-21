package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "fields",
        foreignKeys = @ForeignKey(entity = Farm.class, parentColumns = "id", childColumns = "farmId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("farmId")})
public class Field {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long farmId;
    @NonNull
    public String name = "";
    public double areaM2;
    public double perimeterM;
    /** GPS_WALK, MANUAL, GEOJSON_IMPORT. Recorded per FR-006. */
    public String measurementMethod;
    /** Worst GPS accuracy among the boundary points, in metres; null when unknown. */
    public Double accuracyM;
    public String notes;
    public long createdAt;
    public long updatedAt;
}
