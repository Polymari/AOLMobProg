package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.List;

public final class SyncPlan {
    @NonNull public final List<SyncRecord> push;
    @NonNull public final List<SyncRecord> apply;

    public SyncPlan(@NonNull List<SyncRecord> push, @NonNull List<SyncRecord> apply) {
        this.push = Collections.unmodifiableList(push);
        this.apply = Collections.unmodifiableList(apply);
    }
}
