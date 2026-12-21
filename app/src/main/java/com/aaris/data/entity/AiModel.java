package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "ai_models", indices = {@Index(value = {"name", "version"}, unique = true)})
public class AiModel {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    @NonNull
    public String version = "1";
    /** PLANT, DISEASE, PEST, FRUIT, LIVESTOCK, INSECT, SOIL, OTHER. */
    public String task;
    public String modelType;
    public String filePath;
    public String labelsPath;
    public String sha256;
    public int inputWidth;
    public int inputHeight;
    public String inputDataType;
    public int outputClasses;
    public float inputMean = 127.5f;
    public float inputStd = 127.5f;
    public String datasetReference;
    public String license;
    public String evaluationNotes;
    public String supportedAppVersion;
    public long importedAt;
}
