package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pure LWW merge planner over SyncRecords. */
public final class SyncPlanner {

    private SyncPlanner() {}

    @NonNull
    public static SyncPlan plan(
            @NonNull List<SyncRecord> local,
            @NonNull List<SyncRecord> remote,
            @NonNull List<SyncRecord> tombstones
    ) {
        Map<String, SyncRecord> localByKey = new HashMap<>();
        for (SyncRecord r : local) localByKey.put(r.getKey(), r);
        Map<String, SyncRecord> remoteByKey = new HashMap<>();
        for (SyncRecord r : remote) remoteByKey.put(r.getKey(), r);
        Map<String, SyncRecord> tombstoneByKey = new HashMap<>();
        for (SyncRecord r : tombstones) tombstoneByKey.put(r.getKey(), r);

        List<SyncRecord> apply = new ArrayList<>();
        for (SyncRecord r : remote) {
            SyncRecord l = localByKey.get(r.getKey());
            SyncRecord t = tombstoneByKey.get(r.getKey());
            boolean shouldApply;
            if (r.deleted) {
                shouldApply = (l == null || r.updatedAt > l.updatedAt);
            } else if (t != null && t.updatedAt >= r.updatedAt) {
                shouldApply = false;
            } else if (l == null) {
                shouldApply = true;
            } else {
                shouldApply = r.updatedAt > l.updatedAt;
            }
            if (shouldApply) {
                apply.add(r);
            }
        }

        List<SyncRecord> push = new ArrayList<>();
        for (SyncRecord l : local) {
            if (!l.dirty || l.deleted) continue;
            SyncRecord r = remoteByKey.get(l.getKey());
            if (r == null || l.updatedAt >= r.updatedAt) {
                push.add(l);
            }
        }

        push.sort(Comparator.comparingInt(r -> tableRank(r.table)));
        apply.sort(Comparator.comparingLong(r -> r.updatedAt));
        return new SyncPlan(push, apply);
    }

    @NonNull
    public static List<SyncRecord> markPushed(@NonNull List<SyncRecord> records) {
        List<SyncRecord> out = new ArrayList<>(records.size());
        for (SyncRecord r : records) {
            out.add(r.withDirty(false));
        }
        return out;
    }

    private static int tableRank(@NonNull String table) {
        switch (table) {
            case "trip_group":
                return 0;
            case "candidate":
                return 1;
            case "place":
            case "budget_item":
                return 2;
            default:
                return 3;
        }
    }
}
