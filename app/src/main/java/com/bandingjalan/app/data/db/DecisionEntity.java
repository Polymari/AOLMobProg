package com.bandingjalan.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "decision",
        foreignKeys = {
                @ForeignKey(
                        entity = TripGroupEntity.class,
                        parentColumns = {"id"},
                        childColumns = {"groupId"},
                        onDelete = ForeignKey.CASCADE
                ),
                @ForeignKey(
                        entity = CandidateEntity.class,
                        parentColumns = {"id"},
                        childColumns = {"candidateId"},
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index("groupId"),
                @Index("candidateId")
        }
)
public class DecisionEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long groupId;
    public long candidateId;

    @NonNull
    public String plannedDate;

    public long createdAt;

    @ColumnInfo(defaultValue = "0")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public int dirty;

    public DecisionEntity(
            long id,
            long groupId,
            long candidateId,
            @NonNull String plannedDate,
            long createdAt,
            long updatedAt,
            int dirty
    ) {
        this.id = id;
        this.groupId = groupId;
        this.candidateId = candidateId;
        this.plannedDate = plannedDate;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
    }

    @Ignore
    public DecisionEntity(
            long groupId,
            long candidateId,
            @NonNull String plannedDate,
            long createdAt,
            long updatedAt,
            int dirty
    ) {
        this(0L, groupId, candidateId, plannedDate, createdAt, updatedAt, dirty);
    }
}
