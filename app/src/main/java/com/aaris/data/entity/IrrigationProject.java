package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "irrigation_projects",
        foreignKeys = @ForeignKey(entity = Field.class, parentColumns = "id", childColumns = "fieldId", onDelete = ForeignKey.SET_NULL),
        indices = {@Index("fieldId")})
public class IrrigationProject {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public Long fieldId;
    @NonNull
    public String name = "";
    public String waterSource;
    /** DRIP, SPRINKLER, MICRO_SPRAY, FURROW, CENTER_PIVOT. */
    public String method;
    public double areaM2;
    /** Daily crop water requirement, mm/day. */
    public double dailyNeedMm;
    public int emitterCount;
    public double emitterFlowLph;
    /** Application efficiency, 0-1. */
    public double efficiency = 0.9;
    public String schedule;
    public String notes;
    public long createdAt;
    public long updatedAt;
}
