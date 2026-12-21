package com.aaris.data.dao;

import androidx.room.Embedded;

import com.aaris.data.entity.CropPlan;

/** A crop plan joined with its field and crop names, for lists. */
public class CropPlanRow {
    @Embedded
    public CropPlan plan;
    public String fieldName;
    public String cropName;
}
