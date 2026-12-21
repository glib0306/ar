package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A farm job with a due date: work scheduling for machinery, greenhouses, vertical farms and the rest. */
@Entity(tableName = "farm_tasks", indices = {@Index("dueDate"), @Index("status")})
public class FarmTask {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String title = "";
    /** Module code the task belongs to (M04, M13 ...), or null for general farm work. */
    public String module;
    public String dueDate;
    @NonNull
    public String status = "OPEN";
    @NonNull
    public String priority = "NORMAL";
    public String assignee;
    public String notes;
    public long createdAt;
    public long updatedAt;
}
