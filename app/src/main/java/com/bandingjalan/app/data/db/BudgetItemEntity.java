package com.bandingjalan.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.UUID;

@Entity(
        tableName = "budget_item",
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
public class BudgetItemEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long candidateId;

    @NonNull
    public String label;

    public long estCost;
    public int qty;

    @NonNull
    @ColumnInfo(defaultValue = "''")
    public String uuid;

    @ColumnInfo(defaultValue = "0")
    public long updatedAt;

    @ColumnInfo(defaultValue = "1")
    public int dirty;

    public BudgetItemEntity(
            long id,
            long candidateId,
            @NonNull String label,
            long estCost,
            int qty,
            @NonNull String uuid,
            long updatedAt,
            int dirty
    ) {
        this.id = id;
        this.candidateId = candidateId;
        this.label = label;
        this.estCost = estCost;
        this.qty = qty;
        this.uuid = uuid;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
    }

    @Ignore
    public BudgetItemEntity(
            long candidateId,
            @NonNull String label,
            long estCost,
            int qty,
            long updatedAt
    ) {
        this(0L, candidateId, label, estCost, qty, UUID.randomUUID().toString(), updatedAt, 1);
    }
}
