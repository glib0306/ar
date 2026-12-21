package com.aaris.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;

import com.aaris.data.entity.MapLayer;

import java.util.List;

@Dao
public interface MapDao {
    @Insert
    long insert(MapLayer layer);

    @Delete
    void delete(MapLayer layer);

    @Query("SELECT * FROM map_layers ORDER BY name COLLATE NOCASE")
    List<MapLayer> all();

    @Query("SELECT * FROM map_layers WHERE id = :id")
    MapLayer find(long id);

    @Query("SELECT COUNT(*) FROM map_layers")
    int count();
}
