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
        tableName = "place",
        foreignKeys = {
                @ForeignKey(
                        entity = CandidateEntity.class,
                        parentColumns = {"id"},
                        childColumns = {"candidateId"},
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index("candidateId"),
                @Index(value = {"uuid"}, unique = true)
        }
)
public class PlaceEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long candidateId;

    @NonNull
    public String name;

    @NonNull
    public String category;

    @Nullable
    public String address;

    @Nullable
    public Double lat;

    @Nullable
    public Double lng;

    public long estCost;

    @NonNull
    public String source;

    @NonNull
    public String note;

    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String uuid;

    @ColumnInfo(defaultValue = "0")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public int dirty;

    public PlaceEntity(
            long id,
            long candidateId,
            @NonNull String name,
            @NonNull String category,
            @Nullable String address,
            @Nullable Double lat,
            @Nullable Double lng,
            long estCost,
            @NonNull String source,
            @NonNull String note,
            @NonNull String uuid,
            long updatedAt,
            int dirty
    ) {
        this.id = id;
        this.candidateId = candidateId;
        this.name = name;
        this.category = category;
        this.address = address;
        this.lat = lat;
        this.lng = lng;
        this.estCost = estCost;
        this.source = source;
        this.note = note;
        this.uuid = uuid;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
    }

    @Ignore
    public PlaceEntity(
            long candidateId,
            @NonNull String name,
            @NonNull String category,
            @Nullable String address,
            @Nullable Double lat,
            @Nullable Double lng,
            long estCost,
            @NonNull String source,
            long updatedAt
    ) {
        this(
                0L, candidateId, name, category, address, lat, lng, estCost,
                source, "", UUID.randomUUID().toString(), updatedAt, 1
        );
    }
}
