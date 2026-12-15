package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** In-memory remote double with the same LWW acceptance rule as SyncPlanner. */
public final class FakeRemoteDataSource implements RemoteDataSource {
    private static final class Stored {
        final String userId;
        final SyncRecord record;

        Stored(String userId, SyncRecord record) {
            this.userId = userId;
            this.record = record;
        }
    }

    private final Map<String, Stored> store = new LinkedHashMap<>();

    @NonNull
    @Override
    public List<SyncRecord> pull(@NonNull String userId, long sinceEpochMs) {
        List<SyncRecord> out = new ArrayList<>();
        for (Stored s : store.values()) {
            if (s.userId.equals(userId) && s.record.updatedAt > sinceEpochMs) {
                out.add(s.record);
            }
        }
        out.sort(Comparator.comparingLong(r -> r.updatedAt));
        return out;
    }

    @Override
    public int push(@NonNull String userId, @NonNull List<SyncRecord> records) {
        int accepted = 0;
        for (SyncRecord record : records) {
            String key = userId + "|" + record.getKey();
            Stored existing = store.get(key);
            if (existing == null || record.updatedAt >= existing.record.updatedAt) {
                store.put(key, new Stored(userId, record));
                accepted++;
            }
        }
        return accepted;
    }

    @NonNull
    public List<SyncRecord> allFor(@NonNull String userId) {
        List<SyncRecord> out = new ArrayList<>();
        for (Stored s : store.values()) {
            if (s.userId.equals(userId)) {
                out.add(s.record);
            }
        }
        return out;
    }
}
