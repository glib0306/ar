package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M13: service, repair, fuel or use record of a machine. */
@Entity(tableName = "machine_logs",
        foreignKeys = {@ForeignKey(entity = Machine.class, parentColumns = "id", childColumns = "machineId", onDelete = ForeignKey.CASCADE)},
        indices = {@Index("machineId")})
public class MachineLog {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long machineId;
    @NonNull
    public String logType = "SERVICE";
    @NonNull
    public String logDate = "";
    public Double meterHours;
    public Double litres;
    public Double cost;
    public String notes;
    public long createdAt;
}
