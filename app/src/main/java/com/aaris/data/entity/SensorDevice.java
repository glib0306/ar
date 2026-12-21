package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * A Bluetooth sensor the user added (SRS data model "sensor_devices"). Its readings go into the
 * climate log (env_readings) of the site it is placed at.
 */
@Entity(tableName = "sensor_devices", indices = {@Index(value = "address", unique = true)})
public class SensorDevice {
    @PrimaryKey(autoGenerate = true)
    public long id;
    /** Bluetooth address, e.g. A4:C1:38:12:34:56. */
    @NonNull
    public String address = "";
    public String name;
    /** Climate-log site: Greenhouse, Vertical farm, Poultry house or Irrigation. */
    public String site;
    /** Advertisement format last seen: BTHome, pvvx or ATC. */
    public String format;
    /** Minutes between automatic log entries while the sensor screen is open; 0 = only by hand. */
    public int logEveryMin = 15;
    public long lastLoggedAt;
    public long createdAt;
}
