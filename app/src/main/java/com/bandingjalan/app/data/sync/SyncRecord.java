package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import java.util.Objects;

/** Room row projected for LWW cloud sync. */
public final class SyncRecord {
    @NonNull public final String table;
    @NonNull public final String uuid;
    public final long updatedAt;
    public final boolean dirty;
    public final boolean deleted;
    @NonNull public final String payload;

    public SyncRecord(
            @NonNull String table,
            @NonNull String uuid,
            long updatedAt,
            boolean dirty,
            boolean deleted,
            @NonNull String payload
    ) {
        this.table = table;
        this.uuid = uuid;
        this.updatedAt = updatedAt;
        this.dirty = dirty;
        this.deleted = deleted;
        this.payload = payload;
    }

    public SyncRecord(
            @NonNull String table,
            @NonNull String uuid,
            long updatedAt,
            boolean dirty,
            boolean deleted
    ) {
        this(table, uuid, updatedAt, dirty, deleted, "");
    }

    @NonNull
    public String getKey() {
        return table + "|" + uuid;
    }

    @NonNull
    public SyncRecord withDirty(boolean newDirty) {
        return new SyncRecord(table, uuid, updatedAt, newDirty, deleted, payload);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SyncRecord)) return false;
        SyncRecord that = (SyncRecord) o;
        return updatedAt == that.updatedAt
                && dirty == that.dirty
                && deleted == that.deleted
                && table.equals(that.table)
                && uuid.equals(that.uuid)
                && payload.equals(that.payload);
    }

    @Override
    public int hashCode() {
        return Objects.hash(table, uuid, updatedAt, dirty, deleted, payload);
    }
}
