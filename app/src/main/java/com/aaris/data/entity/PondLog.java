package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M11: water reading, feeding, weight sample, mortality or harvest of a pond. */
@Entity(tableName = "pond_logs",
        foreignKeys = {@ForeignKey(entity = Pond.class, parentColumns = "id", childColumns = "pondId", onDelete = ForeignKey.CASCADE)},
        indices = {@Index("pondId")})
public class PondLog {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long pondId;
    @NonNull
    public String logType = "WATER";
    @NonNull
    public String logDate = "";
    public Double tempC;
    public Double ph;
    public Double doMgL;
    public Double ammoniaMgL;
    public Double quantity;
    public Double avgWeightG;
    public String notes;
    public long createdAt;
}
