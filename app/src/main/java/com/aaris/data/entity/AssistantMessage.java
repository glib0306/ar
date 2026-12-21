package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "assistant_messages",
        foreignKeys = @ForeignKey(entity = User.class, parentColumns = "id", childColumns = "userId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("userId")})
public class AssistantMessage {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public long userId;
    /** "user" or "assistant". */
    @NonNull
    public String role = "user";
    public String text;
    public long createdAt;
}
