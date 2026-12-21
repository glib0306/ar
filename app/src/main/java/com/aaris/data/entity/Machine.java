package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M13: a tractor, implement or other machine with its service interval. */
@Entity(tableName = "machines")
public class Machine {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    @NonNull
    public String machineType = "Tractor";
    public String makeModel;
    public Integer year;
    public String fuelType;
    public double meterHours;
    public Double serviceIntervalHours;
    public Double lastServiceHours;
    @NonNull
    public String status = "ACTIVE";
    public String notes;
    public long createdAt;
    public long updatedAt;
}
