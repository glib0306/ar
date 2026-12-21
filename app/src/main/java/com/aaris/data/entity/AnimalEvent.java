package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "animal_health_events",
        foreignKeys = @ForeignKey(entity = LivestockAnimal.class, parentColumns = "id", childColumns = "animalId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("animalId")})
public class AnimalEvent {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long animalId;
    /** HEALTH, VACCINATION, BREEDING, PRODUCTION, WEIGHT. */
    @NonNull
    public String eventType = "HEALTH";
    public String eventDate;
    public String description;
    public Double value;
    public String unit;
    public long createdAt;
}
