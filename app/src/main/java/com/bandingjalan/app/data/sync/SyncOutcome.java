package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import java.util.List;

public final class SyncOutcome {
    @NonNull public final SyncPlan plan;
    public final int acceptedPushes;
    @NonNull public final List<SyncRecord> pushedClean;
    public final long newLastPullAt;

    public SyncOutcome(
            @NonNull SyncPlan plan,
            int acceptedPushes,
            @NonNull List<SyncRecord> pushedClean,
            long newLastPullAt
    ) {
        this.plan = plan;
        this.acceptedPushes = acceptedPushes;
        this.pushedClean = pushedClean;
        this.newLastPullAt = newLastPullAt;
    }
}
