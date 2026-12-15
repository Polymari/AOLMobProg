package com.bandingjalan.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.UUID;

@Entity(
        tableName = "trip_group",
        indices = {@Index(value = {"uuid"}, unique = true)}
)
public class TripGroupEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String name;

    public int peopleCount;
    public long totalBudget;

    @NonNull
    public String activityTags;

    public long createdAt;

    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String uuid;

    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String userId;

    @ColumnInfo(defaultValue = "0")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public int dirty;

    public TripGroupEntity(
            long id,
            @NonNull String name,
            int peopleCount,
            long totalBudget,
            @NonNull String activityTags,
            long createdAt,
            @NonNull String uuid,
            @NonNull String userId,
            long updatedAt,
            int dirty
    ) {
        this.id = id;
        this.name = name;
        this.peopleCount = peopleCount;
        this.totalBudget = totalBudget;
        this.activityTags = activityTags;
        this.createdAt = createdAt;
        this.uuid = uuid;
        this.userId = userId;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
    }

    @Ignore
    public TripGroupEntity(
            @NonNull String name,
            int peopleCount,
            long totalBudget,
            @NonNull String activityTags,
            long createdAt,
            @NonNull String userId,
            long updatedAt,
            int dirty
    ) {
        this(0L, name, peopleCount, totalBudget, activityTags, createdAt, UUID.randomUUID().toString(), userId, updatedAt, dirty);
    }
}
