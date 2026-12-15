package com.bandingjalan.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "vehicle_profile")
public class VehicleProfileEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public double consumptionKmpl;
    public long fuelPricePerLiter;

    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String userId;

    @ColumnInfo(defaultValue = "0")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public int dirty;

    public VehicleProfileEntity(
            long id,
            double consumptionKmpl,
            long fuelPricePerLiter,
            @NonNull String userId,
            long updatedAt,
            int dirty
    ) {
        this.id = id;
        this.consumptionKmpl = consumptionKmpl;
        this.fuelPricePerLiter = fuelPricePerLiter;
        this.userId = userId;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
    }

    @Ignore
    public VehicleProfileEntity(
            double consumptionKmpl,
            long fuelPricePerLiter,
            @NonNull String userId,
            long updatedAt,
            int dirty
    ) {
        this(0L, consumptionKmpl, fuelPricePerLiter, userId, updatedAt, dirty);
    }
}
