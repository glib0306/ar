package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "soil_samples",
        foreignKeys = @ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.SET_NULL),
        indices = {@Index("fieldId")})
public class SoilSample {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public Long fieldId;
    @NonNull
    public String sampleCode = "";
    /** LAB, FIELD_METER or IMAGE_ESTIMATE: keeps lab results apart from estimates (M08). */
    @NonNull
    public String source = "LAB";
    public String sampledDate;
    public Double depthCm;
    public Double ph;
    public Double ecDsM;
    public Double organicMatterPct;
    public Double nitrogenPpm;
    public Double phosphorusPpm;
    public Double potassiumPpm;
    public String texture;
    public Double moisturePct;
    public Double latitude;
    public Double longitude;
    public String notes;
    public long createdAt;
}
