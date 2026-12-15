package com.bandingjalan.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;

@Entity(
        tableName = "tombstone",
        primaryKeys = {"uuid", "entityTable"},
        indices = {@Index("deletedAt")}
)
public class TombstoneEntity {
    @NonNull
    public String uuid;

    @NonNull
    public String entityTable;

    public long deletedAt;

    public TombstoneEntity(@NonNull String uuid, @NonNull String entityTable, long deletedAt) {
        this.uuid = uuid;
        this.entityTable = entityTable;
        this.deletedAt = deletedAt;
    }
}
