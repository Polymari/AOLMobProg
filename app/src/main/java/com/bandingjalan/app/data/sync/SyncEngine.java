package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import java.io.IOException;
import java.util.List;

public final class SyncEngine {
    private final RemoteDataSource remote;

    public SyncEngine(@NonNull RemoteDataSource remote) {
        this.remote = remote;
    }

    @NonNull
    public SyncOutcome syncOnce(
            @NonNull String userId,
            @NonNull List<SyncRecord> local,
            @NonNull List<SyncRecord> tombstones,
            long lastPullAt
    ) throws IOException {
        List<SyncRecord> remoteRows = remote.pull(userId, lastPullAt);
        SyncPlan plan = SyncPlanner.plan(local, remoteRows, tombstones);
        int accepted = plan.push.isEmpty() ? 0 : remote.push(userId, plan.push);
        long newSince = lastPullAt;
        for (SyncRecord r : remoteRows) {
            if (r.updatedAt > newSince) newSince = r.updatedAt;
        }
        for (SyncRecord r : plan.push) {
            if (r.updatedAt > newSince) newSince = r.updatedAt;
        }
        return new SyncOutcome(plan, accepted, SyncPlanner.markPushed(plan.push), newSince);
    }
}
