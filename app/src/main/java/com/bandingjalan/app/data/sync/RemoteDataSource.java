package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.util.List;

public interface RemoteDataSource {
    /** Rows for userId changed after sinceEpochMs, oldest first. */
    @NonNull
    List<SyncRecord> pull(@NonNull String userId, long sinceEpochMs) throws IOException;

    /** Upsert records for userId; returns how many were accepted (LWW). */
    int push(@NonNull String userId, @NonNull List<SyncRecord> records) throws IOException;
}
