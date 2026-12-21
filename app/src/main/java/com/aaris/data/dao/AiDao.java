package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;

import com.aaris.data.entity.AiModel;
import com.aaris.data.entity.AiPrediction;
import com.aaris.data.entity.AssistantMessage;

import java.util.List;

@Dao
public interface AiDao {
    @Insert
    long insertModel(AiModel model);

    @Delete
    void deleteModel(AiModel model);

    @Query("SELECT * FROM ai_models ORDER BY name, version")
    List<AiModel> allModels();

    @Query("SELECT * FROM ai_models WHERE id = :id")
    AiModel findModel(long id);

    @Query("SELECT * FROM ai_models WHERE name = :name AND version = :version")
    AiModel findModel(String name, String version);

    @Query("SELECT COUNT(*) FROM ai_models")
    int countModels();

    @Insert
    long insertPrediction(AiPrediction prediction);

    @Query("SELECT * FROM ai_predictions ORDER BY createdAt DESC LIMIT :limit")
    List<AiPrediction> recentPredictions(int limit);

    @Insert
    long insertMessage(AssistantMessage message);

    @Query("SELECT * FROM assistant_messages WHERE userId = :userId ORDER BY createdAt, id")
    List<AssistantMessage> messagesForUser(long userId);

    @Query("DELETE FROM assistant_messages WHERE userId = :userId")
    void clearMessages(long userId);
}
