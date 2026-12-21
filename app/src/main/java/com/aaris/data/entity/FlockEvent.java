package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M07: eggs, mortality, sales, feed, weight, vaccination or health record of a flock. */
@Entity(tableName = "flock_events",
        foreignKeys = {@ForeignKey(entity = PoultryFlock.class, parentColumns = "id", childColumns = "flockId", onDelete = ForeignKey.CASCADE)},
        indices = {@Index("flockId")})
public class FlockEvent {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long flockId;
    @NonNull
    public String eventType = "EGGS";
    @NonNull
    public String eventDate = "";
    public Double quantity;
    public String description;
    public long createdAt;
}
