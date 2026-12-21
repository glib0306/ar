package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M07: a batch of birds placed together. */
@Entity(tableName = "poultry_flocks")
public class PoultryFlock {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    @NonNull
    public String species = "Chicken";
    public String breed;
    @NonNull
    public String purpose = "LAYER";
    public String placedDate;
    public int placedCount;
    @NonNull
    public String status = "ACTIVE";
    public String notes;
    public long createdAt;
    public long updatedAt;
}
