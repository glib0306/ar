package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * A climate or water reading taken at a site (greenhouse, vertical farm, poultry house, irrigation
 * block), by hand or from the phone's sensors. Any value may be missing.
 */
@Entity(tableName = "env_readings", indices = {@Index("site"), @Index("takenAt")})
public class EnvReading {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String site = "";
    public long takenAt;
    public Double tempC;
    public Double humidityPct;
    public Double co2Ppm;
    public Double lightLux;
    public Double soilMoisturePct;
    public Double ec;
    public Double ph;
    /** What was done in response (vents opened, pump on 30 min ...), the manual control log. */
    public String action;
    public String notes;
}
