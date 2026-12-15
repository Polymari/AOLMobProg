package com.bandingjalan.app.data.sync;

import androidx.annotation.NonNull;

import com.bandingjalan.app.data.db.BandingJalanDatabase;

/** First-login claimer: assigns legacy '' userId rows to the newly signed-in user. */
public final class SyncClaimer {
    private final BandingJalanDatabase database;

    public SyncClaimer(@NonNull BandingJalanDatabase database) {
        this.database = database;
    }

    public int claimLegacyRows(@NonNull String userId) {
        if (userId.trim().isEmpty()) return 0;
        long now = System.currentTimeMillis();
        int claimed = 0;
        claimed += database.homeOriginDao().claimLegacy(userId, now);
        claimed += database.vehicleProfileDao().claimLegacy(userId, now);
        claimed += database.tripGroupDao().claimLegacy(userId, now);
        claimed += database.candidateDao().markDirtyForGroupUser(userId, now);
        claimed += database.placeDao().markDirtyForGroupUser(userId, now);
        claimed += database.budgetItemDao().markDirtyForGroupUser(userId, now);
        claimed += database.weatherSnapshotDao().markDirtyForGroupUser(userId, now);
        claimed += database.decisionDao().markDirtyForGroupUser(userId, now);
        return claimed;
    }
}
