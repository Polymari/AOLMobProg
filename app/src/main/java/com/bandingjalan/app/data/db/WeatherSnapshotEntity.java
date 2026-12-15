package com.bandingjalan.app.data.db;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "weather_snapshot",
        foreignKeys = {
                @ForeignKey(
                        entity = CandidateEntity.class,
                        parentColumns = {"id"},
                        childColumns = {"candidateId"},
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = {"candidateId", "date"}, unique = true)
        }
)
public class WeatherSnapshotEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long candidateId;

    @NonNull
    public String date;

    @Nullable
    public Double tempMin;

    @Nullable
    public Double tempMax;

    @Nullable
    public Integer precipProb;

    @Nullable
    public Integer weatherCode;

    public long fetchedAt;

    @ColumnInfo(defaultValue = "0")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public int dirty;

    public WeatherSnapshotEntity(
            long id,
            long candidateId,
            @NonNull String date,
            @Nullable Double tempMin,
            @Nullable Double tempMax,
            @Nullable Integer precipProb,
            @Nullable Integer weatherCode,
            long fetchedAt,
            long updatedAt,
            int dirty
    ) {
        this.id = id;
        this.candidateId = candidateId;
        this.date = date;
        this.tempMin = tempMin;
        this.tempMax = tempMax;
        this.precipProb = precipProb;
        this.weatherCode = weatherCode;
        this.fetchedAt = fetchedAt;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
    }

    @Ignore
    public WeatherSnapshotEntity(
            long candidateId,
            @NonNull String date,
            @Nullable Double tempMin,
            @Nullable Double tempMax,
            @Nullable Integer precipProb,
            @Nullable Integer weatherCode,
            long fetchedAt
    ) {
        this(0L, candidateId, date, tempMin, tempMax, precipProb, weatherCode, fetchedAt, fetchedAt, 1);
    }
}
