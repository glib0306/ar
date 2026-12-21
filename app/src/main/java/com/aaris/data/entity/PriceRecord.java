package com.aaris.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A market price seen on a date, entered by the farmer (M10 Market & Price). */
@Entity(tableName = "price_records", indices = {@Index("product"), @Index("priceDate")})
public class PriceRecord {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String priceDate = "";
    @NonNull
    public String product = "";
    public String market;
    public double price;
    @NonNull
    public String unit = "kg";
    public String grade;
    public String notes;
    public long createdAt;
}
