package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * An imported offline map (FR-008, M20). The tiles stay in their own SQLite file under
 * files/maps; this row is the database reference to it (SRS 7.3).
 */
@Entity(tableName = "map_layers", indices = {@Index(value = "fileName", unique = true)})
public class MapLayer {
    public static final String MBTILES = "MBTILES";
    public static final String GEOPACKAGE = "GEOPACKAGE";

    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name = "";
    /** File name inside files/maps. */
    @NonNull
    public String fileName = "";
    /** MBTILES or GEOPACKAGE. */
    @NonNull
    public String format = MBTILES;
    /** GeoPackage tile table; null for MBTiles. */
    public String tileTable;
    /** 3857 or 4326. */
    public int srs;
    public int minZoom;
    public int maxZoom;
    /** Tile width in pixels (256 or 512 in most files). */
    public int tilePx;
    /** png, jpg or webp. */
    public String imageFormat;
    /** Coverage in degrees; null when the file does not say. */
    public Double west;
    public Double south;
    public Double east;
    public Double north;
    public long tileCount;
    public long sizeBytes;
    public String attribution;
    public long importedAt;
}
