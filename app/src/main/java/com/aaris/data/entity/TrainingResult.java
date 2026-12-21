package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** M18: score of one knowledge quiz. */
@Entity(tableName = "training_results")
public class TrainingResult {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public Long userId;
    public String username;
    @NonNull
    public String topic = "";
    public int score;
    public int total;
    public long takenAt;
}
