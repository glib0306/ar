package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "ai_predictions",
        foreignKeys = @ForeignKey(entity = AiModel.class, parentColumns = "id", childColumns = "modelId", onDelete = ForeignKey.SET_NULL),
        indices = {@Index("modelId"), @Index("createdAt")})
public class AiPrediction {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public Long modelId;
    public String imagePath;
    public String topLabel;
    public float confidence;
    /** Top results as JSON: [{"label":..., "confidence":...}]. */
    public String resultsJson;
    public long inferenceMs;
    public long createdAt;
}
