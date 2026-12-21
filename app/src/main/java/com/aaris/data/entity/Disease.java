package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "diseases",
        foreignKeys = @ForeignKey(entity = CropSpecies.class, parentColumns = "id", childColumns = "cropSpeciesId", onDelete = ForeignKey.SET_NULL),
        indices = {@Index("cropSpeciesId")})
public class Disease {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    /** DISEASE, PEST or DISORDER. */
    @NonNull
    public String category = "DISEASE";
    public Long cropSpeciesId;
    public String causalAgent;
    public String symptoms;
    public String conditions;
    public String treatmentReference;
}
