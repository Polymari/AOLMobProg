package com.bandingjalan.app.data.sync

import com.bandingjalan.app.data.db.BandingJalanDatabase

/**
 * FA-3 claim rule (FullApp spec §5.2): rows created before sign-in carry
 * `user_id = ''`; the first signed-in user claims them — preferences and
 * trip groups get the user stamp directly, child rows (candidates, places,
 * budgets, snapshots, decisions) are marked dirty through their group so
 * they ride along on the next push. Blank user id is a no-op (signed out).
 */
class SyncClaimer(private val database: BandingJalanDatabase) {

    /** Returns the number of rows claimed/marked. */
    suspend fun claimLegacyRows(userId: String): Int {
        if (userId.isBlank()) return 0
        val now = System.currentTimeMillis()
        var claimed = 0
        claimed += database.homeOriginDao().claimLegacy(userId, now)
        claimed += database.vehicleProfileDao().claimLegacy(userId, now)
        claimed += database.tripGroupDao().claimLegacy(userId, now)
        claimed += database.candidateDao().markDirtyForGroupUser(userId, now)
        claimed += database.placeDao().markDirtyForGroupUser(userId, now)
        claimed += database.budgetItemDao().markDirtyForGroupUser(userId, now)
        claimed += database.weatherSnapshotDao().markDirtyForGroupUser(userId, now)
        claimed += database.decisionDao().markDirtyForGroupUser(userId, now)
        return claimed
    }
}
