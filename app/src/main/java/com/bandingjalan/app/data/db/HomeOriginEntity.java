package com.bandingjalan.app.data.db;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "home_origin")
public class HomeOriginEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name;

    @Nullable
    public String admin1;

    public double lat;
    public double lng;

    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String userId;

    @ColumnInfo(defaultValue = "0")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public int dirty;

    public HomeOriginEntity(
            long id,
            @NonNull String name,
            @Nullable String admin1,
            double lat,
            double lng,
            @NonNull String userId,
            long updatedAt,
            int dirty
    ) {
        this.id = id;
        this.name = name;
        this.admin1 = admin1;
        this.lat = lat;
        this.lng = lng;
        this.userId = userId;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
    }

    @Ignore
    public HomeOriginEntity(
            @NonNull String name,
            @Nullable String admin1,
            double lat,
            double lng,
            @NonNull String userId,
            long updatedAt,
            int dirty
    ) {
        this(0L, name, admin1, lat, lng, userId, updatedAt, dirty);
    }
}
