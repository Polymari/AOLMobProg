package com.bandingjalan.app.data.db;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.UUID;

@Entity(
        tableName = "candidate",
        foreignKeys = {
                @ForeignKey(
                        entity = TripGroupEntity.class,
                        parentColumns = {"id"},
                        childColumns = {"groupId"},
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index("groupId"),
                @Index(value = {"uuid"}, unique = true)
        }
)
public class CandidateEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long groupId;

    @NonNull
    public String source;

    @NonNull
    public String name;

    @Nullable
    public String admin1;

    @Nullable
    public Double lat;

    @Nullable
    public Double lng;

    @Nullable
    public Double distanceM;

    @Nullable
    public Double durationS;

    @NonNull
    public String activityTags;

    @Nullable
    public Integer expectedCrowd;

    @NonNull
    public String note;

    public long createdAt;

    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String uuid;

    @ColumnInfo(defaultValue = "0")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public int dirty;

    public CandidateEntity(
            long id,
            long groupId,
            @NonNull String source,
            @NonNull String name,
            @Nullable String admin1,
            @Nullable Double lat,
            @Nullable Double lng,
            @Nullable Double distanceM,
            @Nullable Double durationS,
            @NonNull String activityTags,
            @Nullable Integer expectedCrowd,
            @NonNull String note,
            long createdAt,
            @NonNull String uuid,
            long updatedAt,
            int dirty
    ) {
        this.id = id;
        this.groupId = groupId;
        this.source = source;
        this.name = name;
        this.admin1 = admin1;
        this.lat = lat;
        this.lng = lng;
        this.distanceM = distanceM;
        this.durationS = durationS;
        this.activityTags = activityTags;
        this.expectedCrowd = expectedCrowd;
        this.note = note;
        this.createdAt = createdAt;
        this.uuid = uuid;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
    }

    @Ignore
    public CandidateEntity(
            long groupId,
            @NonNull String source,
            @NonNull String name,
            @Nullable String admin1,
            @Nullable Double lat,
            @Nullable Double lng,
            @NonNull String activityTags,
            long createdAt
    ) {
        this(
                0L, groupId, source, name, admin1, lat, lng,
                null, null, activityTags, null, "",
                createdAt, UUID.randomUUID().toString(), createdAt, 1
        );
    }
}
