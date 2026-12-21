package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "field_boundaries",
        foreignKeys = @ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("fieldId")})
public class FieldBoundaryPoint {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long fieldId;
    public int seq;
    public double latitude;
    public double longitude;
    public Double accuracyM;
}
