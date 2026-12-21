package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "livestock_animals",
        foreignKeys = @ForeignKey(entity = Farm.class, parentColumns = "id", childColumns = "farmId", onDelete = ForeignKey.CASCADE),
        indices = {@Index(value = {"farmId", "tagNumber"}, unique = true), @Index("rfidTag")})
public class LivestockAnimal {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long farmId;
    @NonNull
    public String tagNumber = "";
    public String species;
    public String breed;
    public String sex;
    public String birthDate;
    public String sireTag;
    public String damTag;
    public String rfidTag;
    /** ACTIVE, SOLD, DECEASED. */
    public String status = "ACTIVE";
    public String notes;
    public long createdAt;
    public long updatedAt;
}
