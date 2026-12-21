package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M11: a pond, tank, cage or recirculating system and its stocking. */
@Entity(tableName = "ponds")
public class Pond {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    @NonNull
    public String pondType = "EARTHEN";
    public double lengthM;
    public double widthM;
    public double depthM;
    public String species;
    public String stockedDate;
    public int stockedCount;
    public String notes;
    public long createdAt;
    public long updatedAt;
}
