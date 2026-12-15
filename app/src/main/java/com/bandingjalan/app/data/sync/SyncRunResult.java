package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

public final class SyncRunResult {
    public final boolean ok;
    public final int pushed;
    public final int applied;
    @NonNull public final String message;

    public SyncRunResult(boolean ok, int pushed, int applied, @NonNull String message) {
        this.ok = ok;
        this.pushed = pushed;
        this.applied = applied;
        this.message = message;
    }

    public SyncRunResult(boolean ok, @NonNull String message) {
        this(ok, 0, 0, message);
    }
}
